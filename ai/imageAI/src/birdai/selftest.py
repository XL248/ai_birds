"""端到端自检：识别 + 知识卡片 + 问答。

换机器/换平台（Python→Java→Android）后必须跑这个，确认三件事：
  1) 模型能加载、能出结果
  2) 同一张图在两边 top1 一致（把这里的输出当基准）
  3) 知识库与配图能正确取出（不会出现「讲解 A 配 B 的图」）

用法：
    python -m birdai.selftest              # 从验证集抽 6 张
    python -m birdai.selftest a.jpg b.jpg  # 指定图片
    python -m birdai.selftest --n 10
"""

from __future__ import annotations

import argparse
import sys

from . import config as C
from .classify import BirdClassifier
from .knowledge import Knowledge


def _sample_from_val(n: int) -> list:
    try:
        _, val_ds, _, _ = __import__("birdai.dataset", fromlist=["load_splits"]).load_splits()
    except Exception:                                     # noqa: BLE001
        return []
    step = max(1, len(val_ds) // n)
    return [val_ds.items[i][0] for i in range(0, len(val_ds), step)][:n]


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("images", nargs="*")
    ap.add_argument("--n", type=int, default=6)
    args = ap.parse_args()

    clf = BirdClassifier()
    kb = Knowledge()
    print(f"模型 {clf.model_file}  类别 {len(clf.classes)}  阈值 {clf.threshold}")
    print(f"知识库条目 {len(kb.db)}  学名索引 {len(kb.tax)}\n")

    imgs = [p for p in args.images] or _sample_from_val(args.n)
    if not imgs:
        print("没有可用图片：把数据集放进 data/raw 或直接传图片路径")
        return

    hit = total = 0
    for p in imgs:
        r = clf.predict(p)
        truth_dir = p.parent.name if hasattr(p, "parent") else ""
        ok = bool(truth_dir) and truth_dir.lower() == r["top1"]["sci"].lower()
        hit += int(ok)
        total += 1
        top1 = r["top1"]
        print(f"{str(p)[-46:]:<46} status={r['status']:<7} "
              f"{top1['zh']:<10} {top1['prob']*100:5.2f}%  {r['latency_ms']:>3}ms  "
              f"{'✓' if ok else '·'} {truth_dir}")
        for i, c in enumerate(r["top5"][1:], 2):
            print(f"      {i}. {c['zh']:<12} {c['prob']*100:5.2f}%")

        ans = kb.answer(f"{top1['zh']}吃什么？", sci=top1["sci"])
        print(f"      问答[{ans['intent']}] {ans['text'][:70]}")
        print(f"      配图 {len(ans['images'])} 张\n")

    if total:
        print(f"文件名类别命中率 {hit}/{total}")

    print("—" * 60)
    for q in ["这是什么鸟", "它生活在哪里", "白鹭和麻雀怎么区分"]:
        a = kb.answer(q)
        print(f"Q: {q}\n  intent={a['intent']}  bird={(a['bird'] or {}).get('zh')}\n  A: {a['text']}\n")


if __name__ == "__main__":
    main()
