"""导出交付物：ONNX（float32 + int8）、classes.json、preprocess.json、threshold.json。

用法：
    python -m birdai.export                     # 用 runs/<backbone>/best.pt
    python -m birdai.export --run runs/resnet50 --skip-int8
    python -m birdai.export --name-map tools/name_map.json

关键校验（任何一步失败都要停下来看）：
  1) ONNX 与 PyTorch 在同一批验证图上的 logits 最大绝对误差 < 1e-3
  2) int8 相对 float32 的 top1 掉点 <= 1.5%，否则自动放弃 int8（交付 float32）
"""

from __future__ import annotations

import argparse
import json
import shutil
import tempfile
from pathlib import Path

import numpy as np
import torch

from . import config as C
from .dataset import eval_transform, load_splits
from .model import build_model


# ---------------------------------------------------------------- 工具
def _load_ckpt(run_dir: Path) -> dict:
    p = run_dir / "best.pt"
    if not p.is_file():
        raise FileNotFoundError(f"找不到 {p}，先跑 birdai.train")
    return torch.load(p, map_location="cpu", weights_only=False)


def _build_from_ckpt(ckpt: dict):
    m = build_model(len(ckpt["classes"]), ckpt["backbone"], pretrained=False)
    m.load_state_dict(ckpt["state_dict"])
    return m.eval()


def _drop_from_ckpt(ckpt: dict, drop: set[str]) -> dict:
    """从 ckpt 里剔除指定类（化石种/杂交种），同步切掉分类头对应行。"""
    if not drop:
        return ckpt
    classes: list[str] = list(ckpt["classes"])
    keep = [i for i, c in enumerate(classes) if c not in drop]
    if len(keep) == len(classes):
        print(f"  ⚠ 要剔除的 {len(drop)} 个类在 ckpt 里一个都没匹配上")
        return ckpt
    sd = dict(ckpt["state_dict"])
    n = len(classes)
    for k, v in list(sd.items()):
        if v.ndim >= 1 and v.shape[0] == n and ("classifier" in k or "fc" in k or "head" in k):
            sd[k] = v[keep].contiguous()
    out = dict(ckpt)
    out["classes"] = [classes[i] for i in keep]
    out["state_dict"] = sd
    print(f"  从 ckpt 剔除 {len(classes) - len(keep)} 类 → 剩 {len(keep)} 类")
    return out


def _val_batches(n_batches: int, batch: int):
    """取验证集前几批做数值对拍。"""
    _, val_ds, classes, _ = load_splits()
    loader = torch.utils.data.DataLoader(val_ds, batch_size=batch, shuffle=False)
    out = []
    for i, (x, y) in enumerate(loader):
        if i >= n_batches:
            break
        out.append((x, y))
    return out, classes


def _top1_agreement(logits_a: np.ndarray, logits_b: np.ndarray) -> float:
    a, b = logits_a.argmax(1), logits_b.argmax(1)
    return float((a == b).mean())


# ---------------------------------------------------------------- 主流程
def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--run", default="", help="训练产物目录，默认 runs/<backbone>")
    ap.add_argument("--name-map", default="", help="类别名 -> 中文名映射 JSON")
    ap.add_argument("--skip-int8", action="store_true")
    ap.add_argument("--drop-classes", default="", help="逗号分隔的类名，从 ckpt 里剔除（化石种等）")
    ap.add_argument("--batches", type=int, default=8, help="对拍用的验证批数")
    args = ap.parse_args()

    run_dir = Path(args.run) if args.run else (C.RUNS / C.BACKBONE)
    ckpt = _load_ckpt(run_dir)
    if args.drop_classes:
        drop = {x.strip() for x in args.drop_classes.split(",") if x.strip()}
        ckpt = _drop_from_ckpt(ckpt, drop)
    classes: list[str] = ckpt["classes"]
    model = _build_from_ckpt(ckpt)
    print(f"载入 {run_dir / 'best.pt'}：{len(classes)} 类，val_acc={ckpt.get('val_acc', '?')}")

    # ---- 1. 数值对拍数据
    batches, _ = _val_batches(args.batches, 8)
    if not batches:
        raise RuntimeError("验证集为空，无法对拍")

    # ---- 2. 导出 float32 ONNX
    C.DELIV.mkdir(parents=True, exist_ok=True)
    onnx_path = C.DELIV / C.ONNX_NAME
    dummy = torch.randn(1, 3, C.IMG_SIZE, C.IMG_SIZE)
    torch.onnx.export(
        model, dummy, str(onnx_path),
        input_names=["input"], output_names=["logits"],
        dynamic_axes={"input": {0: "batch"}, "logits": {0: "batch"}},
        opset_version=17, do_constant_folding=True, dynamo=False,
    )
    print(f"[1/4] float32 ONNX -> {onnx_path}  ({onnx_path.stat().st_size/1e6:.2f} MB)")

    # ---- 3. 与 PyTorch 对拍
    import onnxruntime as ort
    so = ort.SessionOptions()
    so.log_severity_level = 3
    sess = ort.InferenceSession(str(onnx_path), so, providers=["CPUExecutionProvider"])
    max_err, all_a, all_b = 0.0, [], []
    for x, _ in batches:
        with torch.no_grad():
            a = model(x).numpy()
        b = sess.run(None, {"input": x.numpy()})[0]
        max_err = max(max_err, float(np.abs(a - b).max()))
        all_a.append(a); all_b.append(b)
    la, lb = np.concatenate(all_a), np.concatenate(all_b)
    print(f"[2/4] ONNX vs PyTorch 最大误差={max_err:.2e}  top1 一致率={_top1_agreement(la, lb):.4f}")
    if max_err > 1e-3:
        raise RuntimeError(f"ONNX 与 PyTorch 数值不一致（{max_err:.2e}），导出可疑，停止")

    # ---- 4. int8 动态量化
    final_name = C.ONNX_NAME
    base_acc = (_top1_agreement(la, la), np.mean(la.argmax(1) == np.concatenate([y.numpy() for _, y in batches])))
    if not args.skip_int8:
        try:
            from onnxruntime.quantization import QuantType, quantize_dynamic
            int8_path = C.DELIV / C.ONNX_INT8_NAME
            quantize_dynamic(str(onnx_path), str(int8_path), weight_type=QuantType.QInt8)
            s8 = ort.InferenceSession(str(int8_path), so, providers=["CPUExecutionProvider"])
            b8 = np.concatenate([s8.run(None, {"input": x.numpy()})[0] for x, _ in batches])
            agree = _top1_agreement(la, b8)
            drop = (1 - agree) * 100
            print(f"[3/4] int8 量化 {int8_path.stat().st_size/1e6:.2f} MB  "
                  f"相对 float32 top1 一致率={agree:.4f}（掉点 {drop:.2f}%）")
            if drop <= 1.5:
                final_name = C.ONNX_INT8_NAME
                onnx_path.unlink(missing_ok=True)
            else:
                print("  ⚠ 掉点超过 1.5%，放弃 int8，交付 float32")
                int8_path.unlink(missing_ok=True)
        except Exception as e:                      # noqa: BLE001
            print(f"[3/4] int8 量化跳过：{type(e).__name__}: {e}")
    else:
        print("[3/4] 按要求跳过 int8")

    # ---- 5. classes.json / preprocess.json
    name_map = {}
    if args.name_map and Path(args.name_map).is_file():
        name_map = json.loads(Path(args.name_map).read_text(encoding="utf-8"))
    entries = []
    for i, raw in enumerate(classes):
        info = name_map.get(raw, {})
        entries.append({
            "idx": i, "class_name": raw,
            "sci": info.get("sci", raw),
            "en": info.get("en", raw),
            "zh": info.get("zh", raw),
            "aliases": info.get("aliases", []),
        })
    (C.DELIV / C.CLASSES_NAME).write_text(
        json.dumps({"count": len(entries), "model": final_name, "classes": entries},
                   ensure_ascii=False, indent=2), encoding="utf-8")
    preprocess = ckpt.get("preprocess")
    (C.DELIV / C.PREPROCESS_NAME).write_text(
        json.dumps(preprocess, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"[4/4] 写入 {C.CLASSES_NAME}（{len(entries)} 条）与 {C.PREPROCESS_NAME}")

    print("\n交付物：")
    for p in sorted(C.DELIV.glob("*")):
        if p.is_file():
            print(f"  {p.name:24} {p.stat().st_size/1e6:8.3f} MB")
    print("\n下一步：python -m birdai.selftest  →  python -m birdai.evaluate")


if __name__ == "__main__":
    main()
