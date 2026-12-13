"""评估：top1/top5、每类指标、易混种、拒识阈值标定。

用法：
    python -m birdai.evaluate                 # 用 ONNX（交付物，推荐）
    python -m birdai.evaluate --from-ckpt     # 用 PyTorch best.pt
    python -m birdai.evaluate --limit 200     # 只测前 200 张

产物（写进 deliverables/ 和 runs/）：
    deliverables/threshold.json     拒识阈值 + 阈值-覆盖率-精度对照表
    runs/<backbone>/metrics.json    top1/top5/每类 P-R-F1/易混种
    runs/<backbone>/confusion.txt   易混种文本报告（不需要 matplotlib）
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np
import torch

from . import config as C
from .dataset import load_splits


def _test_items(classes: list[str]) -> list[tuple[Path, int]]:
    """扫 data/raw/test/<类名>/*，按训练时的 classes 顺序编号。"""
    idx = {c: i for i, c in enumerate(classes)}
    root = C.RAW / "test"
    exts = {".jpg", ".jpeg", ".png", ".webp", ".bmp"}
    items: list[tuple[Path, int]] = []
    if not root.is_dir():
        return items
    for d in sorted(p for p in root.iterdir() if p.is_dir()):
        ci = idx.get(d.name)
        if ci is None:
            continue
        for f in sorted(d.iterdir()):
            if f.suffix.lower() in exts:
                items.append((f, ci))
    return items


def collect_probs(use_onnx: bool, run_dir: Path, limit: int, split: str = "valid",
                  data_root: str = ""):
    """返回 (probs[num, cls], labels[num], classes, paths)。

    注意：classes 必须与 ckpt 里的顺序一致，否则 probs 的列与 labels 错位。
    """
    _, val_ds, classes, _ = load_splits(data_root=(data_root or None))
    if split == "test":
        items = _test_items(classes)
        paths = [p for p, _ in items]
        labels = np.array([c for _, c in items])
        n = min(len(paths), limit) if limit > 0 else len(paths)
        paths, labels = paths[:n], labels[:n]
    else:
        n = min(len(val_ds), limit) if limit > 0 else len(val_ds)
        idxs = list(range(n))
        paths = [val_ds.items[i][0] for i in idxs]
        labels = np.array([val_ds.items[i][1] for i in idxs])

    if use_onnx:
        from .classify import BirdClassifier
        clf = BirdClassifier()
        probs = np.stack([clf.predict_probs(p) for p in paths])
    else:
        from .model import build_model
        ckpt = torch.load(run_dir / "best.pt", map_location="cpu", weights_only=False)
        classes = list(ckpt["classes"])          # 以 ckpt 为准，保证列顺序
        # 数据集目录可能比 ckpt 多出类别（后来补的图目录）→ 按目录名反查 ckpt 索引并丢弃未知类
        ci = {c: i for i, c in enumerate(classes)}
        keep = [i for i, p in enumerate(paths) if p.parent.name in ci]
        if len(keep) != len(paths):
            print(f"[warn] {len(paths) - len(keep)} 张图所属类别不在 ckpt 里，已排除")
            paths = [paths[i] for i in keep]
            n = len(paths)
        labels = np.array([ci[p.parent.name] for p in paths])
        m = build_model(len(ckpt["classes"]), ckpt["backbone"], pretrained=False)
        m.load_state_dict(ckpt["state_dict"])
        m.eval()
        from .dataset import eval_transform
        tf = eval_transform()
        from PIL import Image
        outs = []
        with torch.no_grad():
            for i in range(0, n, 16):
                batch = torch.stack([tf(Image.open(p).convert("RGB")) for p in paths[i:i + 16]])
                outs.append(torch.softmax(m(batch), dim=1).numpy())
        probs = np.concatenate(outs)
    return probs, labels, classes, paths


def topk_acc(probs: np.ndarray, labels: np.ndarray, k: int) -> float:
    order = np.argsort(-probs, axis=1)[:, :k]
    return float((order == labels[:, None]).any(axis=1).mean())


def per_class_report(probs: np.ndarray, labels: np.ndarray, classes: list[str]) -> list[dict]:
    pred = probs.argmax(1)
    rows = []
    for c in range(len(classes)):
        tp = int(((pred == c) & (labels == c)).sum())
        fp = int(((pred == c) & (labels != c)).sum())
        fn = int(((pred != c) & (labels == c)).sum())
        p = tp / (tp + fp) if tp + fp else 0.0
        r = tp / (tp + fn) if tp + fn else 0.0
        f = 2 * p * r / (p + r) if p + r else 0.0
        rows.append({"idx": c, "class": classes[c], "support": int((labels == c).sum()),
                     "precision": round(p, 4), "recall": round(r, 4), "f1": round(f, 4)})
    return rows


def top_confusions(probs: np.ndarray, labels: np.ndarray, classes: list[str], k: int = 20):
    pred = probs.argmax(1)
    pair: dict[tuple[int, int], int] = {}
    for t, p in zip(labels, pred):
        if t != p:
            pair[(int(t), int(p))] = pair.get((int(t), int(p)), 0) + 1
    rows = sorted(pair.items(), key=lambda kv: -kv[1])[:k]
    return [{"true": classes[t], "pred": classes[p], "n": n} for (t, p), n in rows]


def calibrate(probs: np.ndarray, labels: np.ndarray) -> dict:
    """在验证集上标定拒识阈值。

    口径：把 top1 概率 < t 的样本判为「拒识」，剩下的按 top1 判对错。
      目标 = 选择性精度（selective accuracy）尽量高，同时覆盖率不能太低。
    规则：先找满足 selective_acc >= 0.95 的最小 t（覆盖率最高）；找不到就取 selective_acc 最大者。
    """
    top1_p = probs.max(1)
    correct = (probs.argmax(1) == labels)
    table = []
    for t in np.arange(0.30, 0.96, 0.025):
        keep = top1_p >= t
        cov = float(keep.mean())
        sacc = float(correct[keep].mean()) if keep.any() else 0.0
        table.append({"t": round(float(t), 3), "coverage": round(cov, 4),
                      "selective_acc": round(sacc, 4)})
    good = [r for r in table if r["selective_acc"] >= 0.95 and r["coverage"] >= 0.3]
    pick = min(good, key=lambda r: r["t"]) if good else max(table, key=lambda r: r["selective_acc"])
    t = max(pick["t"], C.MIN_THRESHOLD)
    keep = top1_p >= t
    return {
        "unknown_threshold": round(float(t), 3),
        "selective_acc": round(float(correct[keep].mean()) if keep.any() else 0.0, 4),
        "coverage": round(float(keep.mean()), 4),
        "calibrated_on": "validation split",
        "table": table,
    }


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--from-ckpt", action="store_true")
    ap.add_argument("--run", default="")
    ap.add_argument("--limit", type=int, default=0)
    ap.add_argument("--no-write", action="store_true")
    ap.add_argument("--data", default="", help="数据集根目录（须与训练时一致）")
    ap.add_argument("--split", choices=["valid", "test"], default="valid",
                    help="valid=训练时每轮验证的集；test=完全没参与训练的体检集")
    args = ap.parse_args()

    run_dir = Path(args.run) if args.run else (C.RUNS / C.BACKBONE)
    probs, labels, classes, _ = collect_probs(not args.from_ckpt, run_dir, args.limit, args.split, args.data)
    n = len(labels)
    top1, top5 = topk_acc(probs, labels, 1), topk_acc(probs, labels, 5)
    print(f"[{args.split}] 样本 {n}  类别 {len(classes)}")
    print(f"top1 = {top1:.4f}   top5 = {top5:.4f}")

    rows = per_class_report(probs, labels, classes)
    worst = sorted(rows, key=lambda r: r["f1"])[:10]
    print("\n最差的 10 个类（F1 升序）：")
    for r in worst:
        print(f"  {r['class']:<34} P={r['precision']:.3f} R={r['recall']:.3f} F1={r['f1']:.3f} n={r['support']}")

    conf = top_confusions(probs, labels, classes)
    print("\n最易混的 10 组（真值 -> 误判）：")
    for c in conf[:10]:
        print(f"  {c['true']:<34} -> {c['pred']:<34} {c['n']}")

    cal = calibrate(probs, labels)
    print(f"\n拒识阈值 = {cal['unknown_threshold']}  覆盖率={cal['coverage']:.3f}  "
          f"选择性精度={cal['selective_acc']:.4f}")

    if args.no_write:
        return
    run_dir.mkdir(parents=True, exist_ok=True)
    (run_dir / "metrics.json").write_text(json.dumps({
        "n": n, "num_classes": len(classes), "top1": round(top1, 4), "top5": round(top5, 4),
        "per_class": rows, "top_confusions": conf, "calibration": cal,
        "source": "onnx" if not args.from_ckpt else "ckpt",
    }, ensure_ascii=False, indent=2), encoding="utf-8")
    (run_dir / "confusion.txt").write_text(
        "\n".join(f"{c['true']} -> {c['pred']}  x{c['n']}" for c in conf), encoding="utf-8")
    (C.DELIV / C.THRESHOLD_NAME).write_text(json.dumps(cal, ensure_ascii=False, indent=2),
                                            encoding="utf-8")
    print(f"\n已写 {run_dir/'metrics.json'}、{run_dir/'confusion.txt'}、{C.DELIV/C.THRESHOLD_NAME}")


if __name__ == "__main__":
    main()
