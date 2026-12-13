"""两阶段迁移学习训练脚本 —— 支持「每天 1~3 小时、分多次跑完」的断点续训。

## 常用命令

冒烟（几十秒，验证代码没坏）：
    python -m birdai.train --limit-batches 5 --epochs1 1 --epochs2 0

正常训练（跑完即止）：
    python -m birdai.train --backbone efficientnet_b0

**每天只跑 2 小时**（到点自动存盘退出，第二天同一条命令接着跑）：
    python -m birdai.train --time-budget 110m --resume

渐进分辨率（同一个模型，换分辨率接着练）：
    python -m birdai.train --time-budget 110m --resume --img-size 160 \\
        --from-ckpt runs/efficientnet_b0/last.pt

## 产物（runs/<backbone>/）
    best.pt      验证集最优权重（导出用这个）
    last.pt      完整断点（模型+优化器+调度器+AMP+epoch+history），续训用这个
    history.json 每轮指标（续训时自动追加，不覆盖）

## 断点续训的等价性
checkpoint 里存了 optimizer / scheduler / AMP scaler / epoch / best / history /
torch RNG，续训与「一次跑完」在数学上等价；每个 epoch 开头按 (seed, epoch) 重设
随机种子，所以数据顺序与 RandAugment 都可复现。
"""

from __future__ import annotations

import argparse
import json
import math
import sys
import time
import random

import numpy as np
from pathlib import Path

import torch
import torch.nn as nn
from torch.utils.data import DataLoader

from . import config as C
from .dataset import load_splits, preprocess_spec
from .model import (build_model, count_parameters, freeze_backbone,
                    head_parameters, unfreeze_all)


def _utf8_stdout() -> None:
    """Windows 控制台默认 GBK，遇到 emoji/特殊字符会 UnicodeEncodeError。"""
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8", errors="replace")
        except (AttributeError, ValueError):
            pass


def _utf8_stdout() -> None:
    """Windows console defaults to GBK; emoji would raise UnicodeEncodeError."""
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8", errors="replace")
        except (AttributeError, ValueError):
            pass


def _parse_budget(text: str) -> int:
    """'110m' / '2h' / '5400' -> 秒。0 或空 = 不限时。"""
    if not text:
        return 0
    t = text.strip().lower()
    if t.endswith("h"):
        return int(float(t[:-1]) * 3600)
    if t.endswith("m"):
        return int(float(t[:-1]) * 60)
    return int(float(t))


_WORKERS = C.NUM_WORKERS        # 可被 --workers 覆盖


def _loader(ds, batch: int, shuffle: bool) -> DataLoader:
    return DataLoader(
        ds, batch_size=batch, shuffle=shuffle,
        num_workers=_WORKERS, pin_memory=torch.cuda.is_available(),
        drop_last=False, persistent_workers=_WORKERS > 0,
        prefetch_factor=4 if _WORKERS > 0 else None,
    )


@torch.no_grad()
def _mix_batch(x, y):
    """按 MIX_PROB 概率做 Mixup 或 CutMix，返回 (x, y_a, y_b, lam)。"""
    if random.random() > C.MIX_PROB:
        return x, y, y, 1.0
    perm = torch.randperm(x.size(0), device=x.device)
    if random.random() < 0.5:                      # Mixup
        lam = float(np.random.beta(C.MIXUP_ALPHA, C.MIXUP_ALPHA))
        lam = max(lam, 1.0 - lam)
        x = lam * x + (1.0 - lam) * x[perm]
    else:                                          # CutMix
        lam = float(np.random.beta(C.CUTMIX_ALPHA, C.CUTMIX_ALPHA))
        lam = max(lam, 1.0 - lam)
        h, w = x.size(2), x.size(3)
        cut = int(round((1.0 - lam) ** 0.5 * h))
        if cut > 0:
            cy, cx = random.randint(0, h - cut), random.randint(0, w - cut)
            x[:, :, cy:cy + cut, cx:cx + cut] = x[perm][:, :, cy:cy + cut, cx:cx + cut]
        lam = 1.0 - (cut * cut) / float(h * w)
    return x, y, y[perm], lam


def _mix_loss(crit, logits, y_a, y_b, lam: float):
    return lam * crit(logits, y_a) + (1.0 - lam) * crit(logits, y_b)


def evaluate(model, loader, device, limit_batches: int = 0):
    model.eval()
    correct = total = 0
    loss_sum = 0.0
    crit = nn.CrossEntropyLoss()
    for i, (x, y) in enumerate(loader):
        if limit_batches and i >= limit_batches:
            break
        x, y = x.to(device, non_blocking=True), y.to(device, non_blocking=True)
        logits = model(x)
        loss_sum += crit(logits, y).item() * y.size(0)
        correct += (logits.argmax(1) == y).sum().item()
        total += y.size(0)
    return (correct / max(total, 1)), (loss_sum / max(total, 1))


def _scheduler(opt, steps_per_epoch: int, epochs: int, warmup_epochs: int, base_lr: float):
    total = max(steps_per_epoch * epochs, 1)
    warm = max(steps_per_epoch * warmup_epochs, 1)

    def fn(step: int) -> float:
        if step < warm:                                   # 线性 warmup
            return (step + 1) / warm
        prog = (step - warm) / max(total - warm, 1)        # 余弦退火到 0
        return 0.5 * (1 + math.cos(math.pi * prog))

    return torch.optim.lr_scheduler.LambdaLR(opt, fn)


def _save_ckpt(path: Path, model, opt, sched, scaler, *, stage, epoch, best,
               history, args, classes, finished: bool) -> None:
    tmp = path.with_suffix(".tmp")
    torch.save({
        "state_dict": {k: v.cpu() for k, v in model.state_dict().items()},
        "classes": classes, "backbone": args.backbone,
        "img_size": args.img_size, "preprocess": preprocess_spec(args.img_size),
        "stage": stage, "epoch": epoch, "best": best, "history": history,
        "optimizer": opt.state_dict(), "scheduler": sched.state_dict(),
        "scaler": scaler.state_dict(),
        "torch_rng": torch.get_rng_state(),
        "cuda_rng": torch.cuda.get_rng_state_all() if torch.cuda.is_available() else None,
        "finished": finished,
    }, tmp)
    tmp.replace(path)                      # 原子替换，断电不会留半截文件


def run_stage(model, train_loader, val_loader, device, *, epochs, lr, tag,
              out_dir: Path, history: list, best: dict, args,
              start_epoch: int = 1, resume=None, deadline: float = 0.0) -> bool:
    """跑一个阶段。返回 True=跑完，False=时间到（已存盘，下次接着跑）。"""
    crit = nn.CrossEntropyLoss(label_smoothing=C.LABEL_SMOOTHING)
    opt = torch.optim.AdamW([p for p in model.parameters() if p.requires_grad],
                            lr=lr, weight_decay=C.WEIGHT_DECAY)
    steps = len(train_loader) if not args.limit_batches else min(len(train_loader), args.limit_batches)
    sched = _scheduler(opt, steps, epochs, C.WARMUP_EPOCHS, lr)
    scaler = torch.amp.GradScaler("cuda", enabled=C.AMP and device.type == "cuda")

    # 续训：恢复优化器/调度器/AMP 状态，保证与一次跑完等价
    if resume and resume.get("stage") == tag:
        try:
            opt.load_state_dict(resume["optimizer"])
            sched.load_state_dict(resume["scheduler"])
            scaler.load_state_dict(resume["scaler"])
            print(f"[{tag}] 已恢复优化器/调度器状态，从 epoch {start_epoch} 继续"
                  f"（best val_acc={best.get('val_acc', float('nan')):.4f}）", flush=True)
        except (KeyError, ValueError) as e:                # noqa: BLE001
            print(f"[{tag}] 恢复优化器状态失败（{type(e).__name__}），退化为只载权重", flush=True)

    for ep in range(start_epoch, epochs + 1):
        # 每个 epoch 的随机性由 (seed, epoch) 决定 -> 续训可复现
        torch.manual_seed(C.SPLIT_SEED * 1000 + ep)
        model.train()
        t0 = time.time()
        run_loss, seen, correct = 0.0, 0, 0
        for i, (x, y) in enumerate(train_loader):
            if args.limit_batches and i >= args.limit_batches:
                break
            x, y = x.to(device, non_blocking=True), y.to(device, non_blocking=True)
            opt.zero_grad(set_to_none=True)
            xm, ya, yb, lam = _mix_batch(x, y)
            with torch.amp.autocast("cuda", enabled=C.AMP and device.type == "cuda"):
                logits = model(xm)
                loss = _mix_loss(crit, logits, ya, yb, lam)
            scaler.scale(loss).backward()
            scaler.unscale_(opt)
            torch.nn.utils.clip_grad_norm_(model.parameters(), 5.0)
            scale_before = scaler.get_scale()
            scaler.step(opt)
            scaler.update()
            if scaler.get_scale() >= scale_before:      # 未发生梯度溢出才推进 LR
                sched.step()

            run_loss += loss.item() * y.size(0)
            correct += (logits.argmax(1) == ya).sum().item()
            seen += y.size(0)

        tr_loss, tr_acc = run_loss / max(seen, 1), correct / max(seen, 1)
        va_acc, va_loss = evaluate(model, val_loader, device, args.limit_batches)
        dt = time.time() - t0
        rec = {"stage": tag, "epoch": ep, "img_size": args.img_size,
               "train_loss": round(tr_loss, 4), "train_acc": round(tr_acc, 4),
               "val_loss": round(va_loss, 4), "val_acc": round(va_acc, 4),
               "lr": round(opt.param_groups[0]["lr"], 6), "sec": round(dt, 1)}
        history.append(rec)
        print(f"[{tag}] ep{ep:02d}/{epochs} {args.img_size}px loss={tr_loss:.3f} "
              f"acc={tr_acc:.3f} | val loss={va_loss:.3f} acc={va_acc:.3f} | {dt:.0f}s",
              flush=True)

        if va_acc > best.get("val_acc", -1.0):
            best.update({"val_acc": va_acc, "stage": tag, "epoch": ep,
                         "img_size": args.img_size})
            torch.save({
                "state_dict": {k: v.cpu() for k, v in model.state_dict().items()},
                "classes": args.classes, "backbone": args.backbone,
                "img_size": args.img_size,
                "preprocess": preprocess_spec(args.img_size),
                "val_acc": va_acc,
            }, out_dir / "best.pt")
            print(f"  -> 新的 best（val_acc={va_acc:.4f}）已保存", flush=True)

        _save_ckpt(out_dir / "last.pt", model, opt, sched, scaler, stage=tag,
                   epoch=ep, best=best, history=history, args=args,
                   classes=args.classes, finished=False)

        if deadline and time.time() >= deadline:
            print(f"\n[时间预算用尽] 时间预算用尽，已存盘。下次加 --resume 从 epoch {ep + 1} 继续。", flush=True)
            return False

    _save_ckpt(out_dir / "last.pt", model, opt, sched, scaler, stage=tag,
               epoch=epochs, best=best, history=history, args=args,
               classes=args.classes, finished=True)
    return True


def main() -> None:
    _utf8_stdout()
    ap = argparse.ArgumentParser()
    ap.add_argument("--backbone", default=C.BACKBONE)
    ap.add_argument("--epochs1", type=int, default=C.STAGE1_EPOCHS, help="阶段一（冻结骨干）轮数")
    ap.add_argument("--epochs2", type=int, default=C.STAGE2_EPOCHS, help="阶段二（全量微调）轮数")
    ap.add_argument("--batch", type=int, default=C.BATCH_SIZE)
    ap.add_argument("--workers", type=int, default=C.NUM_WORKERS,
                    help="DataLoader 进程数；实测 8~12 最佳（0 会慢 4 倍）")
    ap.add_argument("--img-size", type=int, default=C.IMG_SIZE, help="输入分辨率（渐进分辨率用）")
    ap.add_argument("--limit-batches", type=int, default=0, help="仅跑前 N 个 batch（冒烟）")
    ap.add_argument("--no-pretrained", action="store_true", help="不加载 ImageNet 预训练")
    ap.add_argument("--out", default="")
    ap.add_argument("--stage", choices=["both", "stage1", "stage2"], default="both",
                    help="只跑某一阶段（渐进分辨率时用 stage2）")
    ap.add_argument("--time-budget", default="", help="本次会话最长训练时间，如 110m / 2h / 0=不限")
    ap.add_argument("--resume", action="store_true", help="从 last.pt 续训（含优化器状态）")
    ap.add_argument("--from-ckpt", default="", help="只载入权重（换分辨率/换阶段时用，重置优化器）")
    ap.add_argument("--data", default="", help="数据集根目录（默认 data/raw；扁平 <类名>/*.jpg 或 train|valid|test 三划分）")
    args = ap.parse_args()

    global _WORKERS
    _WORKERS = max(0, args.workers)

    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    out_dir = Path(args.out) if args.out else (C.RUNS / args.backbone)
    out_dir.mkdir(parents=True, exist_ok=True)

    budget = _parse_budget(args.time_budget)
    deadline = (time.time() + budget) if budget else 0.0

    # ---- 载入数据（按分辨率参数化）
    train_ds, val_ds, classes, layout = load_splits(args.img_size, data_root=(args.data or None))
    args.classes = classes
    print(f"数据布局={layout}  类别数={len(classes)}  "
          f"训练={len(train_ds)}  验证={len(val_ds)}  分辨率={args.img_size}", flush=True)
    print(f"设备={device}  骨干={args.backbone}"
          + (f"  时间预算={budget} 秒" if budget else ""), flush=True)

    train_loader = _loader(train_ds, args.batch, True)
    val_loader = _loader(val_ds, args.batch, False)

    model = build_model(len(classes), args.backbone, pretrained=not args.no_pretrained).to(device)
    total, trainable = count_parameters(model)
    print(f"参数量 total={total / 1e6:.2f}M  可训练={trainable / 1e6:.2f}M", flush=True)

    history: list[dict] = []
    best = {"val_acc": -1.0, "stage": "", "epoch": 0}
    resume = None
    start1 = start2 = 1

    # ---- 断点恢复
    ckpt_path = out_dir / "last.pt"
    if args.resume and ckpt_path.exists():
        resume = torch.load(ckpt_path, map_location="cpu", weights_only=False)
        model.load_state_dict(resume["state_dict"])
        history = resume.get("history", [])
        best = resume.get("best", best)
        stage, ep = resume.get("stage", "stage1"), resume.get("epoch", 1)
        if stage == "stage1":
            start1 = ep + 1 if not resume.get("finished") else args.epochs1 + 1
        else:
            start1 = args.epochs1 + 1
            start2 = ep + 1 if not resume.get("finished") else args.epochs2 + 1
        print(f"续训：上次到 {stage} ep{ep}（best={best.get('val_acc', -1):.4f}）", flush=True)
    elif args.from_ckpt:
        src = torch.load(args.from_ckpt, map_location="cpu", weights_only=False)
        _msd, _sd = model.state_dict(), src["state_dict"]
        _kept = {k: v for k, v in _sd.items() if k in _msd and v.shape == _msd[k].shape}
        _skip = [k for k in _sd if k not in _kept]
        model.load_state_dict(_kept, strict=False)
        if _skip:
            _old_c = list(src.get("classes") or [])
            _new_c = [c[0] if isinstance(c, (list, tuple)) else c for c in classes]
            _oi = {c: i for i, c in enumerate(_old_c)}
            _ow = _sd.get("classifier.1.weight"); _ob = _sd.get("classifier.1.bias")
            if _ow is not None and _ow.shape[1] == _msd["classifier.1.weight"].shape[1]:
                _nw = torch.zeros_like(_msd["classifier.1.weight"]); _nb = torch.zeros_like(_msd["classifier.1.bias"])
                _hit = 0
                for _i, _c in enumerate(_new_c):
                    _j = _oi.get(_c)
                    if _j is not None:
                        _nw[_i] = _ow[_j]; _nb[_i] = _ob[_j]; _hit += 1
                model.classifier[1].weight.data.copy_(_nw); model.classifier[1].bias.data.copy_(_nb)
                print(f"  分类头按类名对齐：{_hit}/{len(_new_c)} 个类继承旧权重，其余 {len(_new_c)-_hit} 个新类随机初始化")
            else:
                print(f"  类别数变化（{len(_old_c)}→{len(_new_c)}），分类头重建")
        _src_acc = src.get("val_acc", src.get("best", {}).get("val_acc", "n/a"))
        print(f"载入权重 {args.from_ckpt}（val_acc={_src_acc}），"
              f"换 {args.img_size}px 继续 —— 优化器重置", flush=True)
        start1 = 1 if args.stage in ("both", "stage1") else args.epochs1 + 1
        start2 = 1

    finished_all = True

    # ---- 阶段一：冻结骨干，只训分类头
    if args.stage in ("both", "stage1") and args.epochs1 > 0 and start1 <= args.epochs1:
        freeze_backbone(model, args.backbone)
        ok = run_stage(model, train_loader, val_loader, device, epochs=args.epochs1,
                       lr=C.STAGE1_LR, tag="stage1", out_dir=out_dir, history=history,
                       best=best, args=args, start_epoch=start1, resume=resume,
                       deadline=deadline)
        finished_all &= ok
        if not ok:
            _write_history(out_dir, args, classes, layout, best, history)
            return

    # ---- 阶段二：全量微调
    if args.stage in ("both", "stage2") and args.epochs2 > 0 and start2 <= args.epochs2:
        unfreeze_all(model)
        resume2 = resume if (resume and resume.get("stage") == "stage2") else None
        ok = run_stage(model, train_loader, val_loader, device, epochs=args.epochs2,
                       lr=C.STAGE2_LR, tag="stage2", out_dir=out_dir, history=history,
                       best=best, args=args, start_epoch=start2, resume=resume2,
                       deadline=deadline)
        finished_all &= ok
        if not ok:
            _write_history(out_dir, args, classes, layout, best, history)
            return

    _write_history(out_dir, args, classes, layout, best, history)
    print(f"\n完成。best: {best}\n产物目录：{out_dir}", flush=True)


def _write_history(out_dir: Path, args, classes, layout, best, history) -> None:
    (out_dir / "history.json").write_text(
        json.dumps({"backbone": args.backbone, "classes": classes, "layout": layout,
                    "best": best, "history": history}, ensure_ascii=False, indent=2),
        encoding="utf-8")


if __name__ == "__main__":
    main()
