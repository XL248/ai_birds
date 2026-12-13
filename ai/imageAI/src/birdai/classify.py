"""BirdClassifier —— 唯一对外推理入口。

返回结构（契约，定了就不再改）：
{
  "status": "ok" | "unknown",
  "top1": {"sci": str, "en": str, "zh": str, "prob": float},
  "top5": [{"sci","en","zh","prob"}, ...],
  "image_size": [w, h],
  "latency_ms": int,
  "model": "birds_int8.onnx"
}

嵌入式调用（Java 侧照抄这个 JSON）：
    clf = BirdClassifier()                 # 默认读 deliverables/
    r = clf.predict(bytes_or_path_or_pil)
    r = clf.predict_topk(img, k=3)
"""

from __future__ import annotations

import io
import json
import os
import time
from pathlib import Path

import numpy as np
from PIL import Image

from . import config as C


def _softmax(x: np.ndarray) -> np.ndarray:
    x = x - x.max(axis=1, keepdims=True)
    e = np.exp(x)
    return e / e.sum(axis=1, keepdims=True)


class BirdClassifier:
    def __init__(self, deliverable_dir: str | Path | None = None,
                 providers: list[str] | None = None):
        d = Path(deliverable_dir) if deliverable_dir else C.DELIV
        self.dir = d
        cls_p = d / C.CLASSES_NAME
        pre_p = d / C.PREPROCESS_NAME
        if not cls_p.is_file():
            raise FileNotFoundError(f"缺少 {cls_p}，先跑 python -m birdai.export")

        meta = json.loads(cls_p.read_text(encoding="utf-8"))
        self.classes: list[dict] = meta["classes"]
        # 中文名兜底：classes.json 里通常只有 slug，这里用内置词典 + 标题化补上
        from .taxonomy import BUILTIN_ZH
        for c in self.classes:
            slug = c.get("class_name") or c.get("name") or c.get("sci") or ""
            zh = BUILTIN_ZH.get(slug)
            if zh:
                c["zh"] = zh
            elif not c.get("zh") or c.get("zh") == slug:
                c["zh"] = slug.replace("_", " ").title()
        # 科索引：支持「种 → 科」的二级聚合识别
        self._fam_idx: list[str] | None = (
            [c.get("family") or "" for c in self.classes]
            if any(c.get("family") for c in self.classes) else None
        )
        self.model_file = meta.get("model", C.ONNX_INT8_NAME)
        self.pre = json.loads(pre_p.read_text(encoding="utf-8")) if pre_p.is_file() \
            else {"input_size": [C.IMG_SIZE, C.IMG_SIZE], "resize_size": C.RESIZE_SIZE,
                  "mean": list(C.IMAGENET_MEAN), "std": list(C.IMAGENET_STD),
                  "color_order": C.COLOR_ORDER}

        thr_p = d / C.THRESHOLD_NAME
        self.threshold = C.UNKNOWN_THRESHOLD
        if thr_p.is_file():
            self.threshold = float(json.loads(thr_p.read_text(encoding="utf-8"))
                                   .get("unknown_threshold", self.threshold))
        # 允许按部署环境覆盖：不同来源的照片分布不同，阈值必须能在现场调，
        # 例如 BIRDAI_UNKNOWN_THRESHOLD=0.5 python -m birdai.serve
        env_thr = os.environ.get("BIRDAI_UNKNOWN_THRESHOLD")
        if env_thr:
            self.threshold = max(0.0, min(0.99, float(env_thr)))

        import onnxruntime as ort
        so = ort.SessionOptions()
        so.graph_optimization_level = ort.GraphOptimizationLevel.ORT_ENABLE_ALL
        so.log_severity_level = 3
        self.sess = ort.InferenceSession(str(d / self.model_file), so,
                                         providers=providers or ["CPUExecutionProvider"])
        self.input_name = self.sess.get_inputs()[0].name

        # ---- 双模型集成：主模型（超集）+ 精修子模型（子集），融合提升精度 ----
        # sub/ 目录存在就自动启用；A ⊂ B，融合只让已知种更稳，不增加覆盖。
        self.sub_sess = None
        self._sub_to_main: list[int] = []
        self._sub_w = float(getattr(C, "ENSEMBLE_W_SUB", 0.35))
        sub_d = d / "sub"
        sub_onnx = sub_d / "birds_sub.onnx"
        sub_cls = sub_d / "classes_sub.json"
        if sub_onnx.is_file() and sub_cls.is_file():
            smeta = json.loads(sub_cls.read_text(encoding="utf-8"))
            sub_names = [c.get("class_name") or c.get("name") or c.get("sci") or ""
                         for c in smeta.get("classes", [])]
            main_names = [c.get("class_name") or c.get("name") or c.get("sci") or ""
                          for c in self.classes]
            midx = {n: i for i, n in enumerate(main_names)}
            self._sub_to_main = [midx[n] for n in sub_names if n in midx]
            if len(self._sub_to_main) >= len(sub_names) * 0.9:   # 映射得上才启用
                self.sub_sess = ort.InferenceSession(str(sub_onnx), so,
                                                     providers=providers or ["CPUExecutionProvider"])
                self.input_name_sub = self.sub_sess.get_inputs()[0].name
        w, h = self.pre["input_size"]
        self.size = (int(w), int(h))
        self.whole = bool(getattr(C, "EVAL_WHOLE", False))

    # ------------------------------------------------------------ 预处理
    def _preprocess(self, img: Image.Image) -> np.ndarray:
        if self.pre.get("color_order", "RGB") != "RGB":
            img = img.convert("RGB")
        else:
            img = img if img.mode == "RGB" else img.convert("RGB")

        W, H = self.size
        if self.whole:
            # 整图缩放：保留全幅内容（真实随手拍不会把脖子/头冠裁出画面）
            img = img.resize((W, H), Image.BILINEAR)
        else:
            rs = int(self.pre.get("resize_size", C.RESIZE_SIZE))
            # 短边缩放到 rs（与训练 eval_transform 的 Resize(rs) 一致）
            scale = rs / min(img.size)
            new = (max(1, round(img.size[0] * scale)), max(1, round(img.size[1] * scale)))
            img = img.resize(new, Image.BILINEAR)
            # center crop
            left = (new[0] - W) // 2
            top = (new[1] - H) // 2
            img = img.crop((left, top, left + W, top + H))

        x = np.asarray(img, dtype=np.float32) / 255.0
        mean = np.array(self.pre["mean"], dtype=np.float32)
        std = np.array(self.pre["std"], dtype=np.float32)
        x = (x - mean) / std
        return np.transpose(x, (2, 0, 1))[None, ...]        # NCHW

    def _to_image(self, image) -> Image.Image:
        if isinstance(image, Image.Image):
            return image
        if isinstance(image, (bytes, bytearray)):
            return Image.open(io.BytesIO(image))
        if hasattr(image, "read"):          # BytesIO / 已打开的文件对象（HTTP 上传）
            return Image.open(image)
        p = Path(image)
        if not p.is_file():
            raise FileNotFoundError(p)
        return Image.open(p)

    # ------------------------------------------------------------ 推理
    def _tta_batch(self, img: Image.Image) -> np.ndarray:
        """多裁剪 TTA：整图 + 5 块 75% 裁剪 + 水平翻转，拼成一个 batch。

        目的：真实照片里鸟可能只占一角/被裁到只剩局部，
        整图判断会失败，而某一块裁剪恰好框住关键部位时能认对。
        """
        variants = [self._preprocess(img)]
        iw, ih = img.size
        cw, ch = int(iw * 0.75) or iw, int(ih * 0.75) or ih
        boxes = [
            (0, 0, cw, ch),
            (iw - cw, 0, iw, ch),
            (0, ih - ch, cw, ih),
            (iw - cw, ih - ch, iw, ih),
            ((iw - cw) // 2, (ih - ch) // 2, (iw + cw) // 2, (ih + ch) // 2),
        ]
        for b in boxes:
            variants.append(self._preprocess(img.crop(b)))
        variants.append(self._preprocess(img.transpose(Image.FLIP_LEFT_RIGHT)))
        return np.concatenate(variants, 0)

    def predict_probs(self, image, tta: bool | None = None) -> np.ndarray:
        img = self._to_image(image)
        use_tta = getattr(C, "TTA_ENABLED", False) if tta is None else tta
        if use_tta:
            x = self._tta_batch(img)
            logits = self.sess.run(None, {self.input_name: x})[0]
            probs = _softmax(np.asarray(logits, dtype=np.float32))
            # 平均 + 最大 折中：既保留整体判断，又不丢"某一块很清楚"的证据
            w_max = float(getattr(C, "TTA_MAX_WEIGHT", 0.5))
            p = (1.0 - w_max) * probs.mean(0) + w_max * probs.max(0)
            x = self._preprocess(img)          # 子模型仍用整图，省算力
        else:
            x = self._preprocess(img)
            logits = self.sess.run(None, {self.input_name: x})[0]
            p = _softmax(np.asarray(logits, dtype=np.float32))[0]
        if self.sub_sess is not None:
            # 融合：P = (1-w)·P_主 + w·P_子（子模型概率按类名映射回主空间，其余类填 0）
            slogits = self.sub_sess.run(None, {self.input_name_sub: x})[0]
            sp = _softmax(np.asarray(slogits, dtype=np.float32))[0]
            fused = np.zeros_like(p)
            np.add.at(fused, self._sub_to_main, sp[:len(self._sub_to_main)])
            p = (1.0 - self._sub_w) * p + self._sub_w * fused
        return p

    def predict(self, image, topk: int = C.TOP_K) -> dict:
        t0 = time.perf_counter()
        img = self._to_image(image)
        probs = self.predict_probs(img)
        k = min(topk, len(self.classes))
        order = np.argsort(-probs)[:k]

        def item(i: int) -> dict:
            c = self.classes[int(i)]
            return {"sci": c["sci"], "en": c.get("en", ""), "zh": c["zh"],
                    "family": c.get("family", ""), "order": c.get("order", ""),
                    "prob": round(float(probs[int(i)]), 6)}

        top1 = item(order[0])
        # 候选榜：把「概率够看」的类按高低全列出来 —— 一张图里有几只鸟时，
        # 概率会被分摊到多个类，只报 top1 会把「都有戏」误判成「都不认识」。
        cand_min = getattr(C, "CANDIDATE_MIN", 0.12)
        cand_k = getattr(C, "CANDIDATE_TOPK", 8)
        full = np.argsort(-probs)
        candidates = [item(i) for i in full[:cand_k] if float(probs[int(i)]) >= cand_min]
        status, gate = self._judge(top1, candidates, cand_min)
        out = {
            "status": status,
            "top1": top1,
            "top5": [item(i) for i in order],
            "candidates": candidates,
            "is_multi": len(candidates) >= 2 and candidates[1]["prob"] >= cand_min,
            "image_size": list(img.size),
            "latency_ms": int((time.perf_counter() - t0) * 1000),
            "model": self.model_file,
            "threshold": round(self.threshold, 4),
            "gate": gate,
        }
        # 两级识别：把「种」的概率按「科」聚合 —— 科级准确率天然高于种级
        fam = self._family_probs(probs)
        if fam:
            out["family_top1"] = fam[0]
            out["family_top3"] = fam[:3]
        return out

    def _judge(self, top1: dict, candidates: list, cand_min: float) -> tuple[str, str]:
        """把「分数」判成 ok / multi / unknown，并给出判定依据。

        原实现只要「有第二个候选 ≥ cand_min」就判 multi，等于绕过了阈值：
        非鸟图片（网页截图、文档、风景）常常同时给出两个 0.12~0.25 的低分候选，
        于是永远走不到 unknown，用户看到的是「可能有多只鸟」而不是「认不出来」。

        现在 multi 要求三条同时成立，才算「图里确实有几只鸟，概率被分摊了」：
          1. top1 不低于阈值的一半且不低于 0.25 —— 图里真的有鸟；
          2. 第二候选也不低于 0.25 —— 不是尾巴上的噪声；
          3. 前两名合计不低于 0.60 —— 概率集中在这几个类，而不是摊在 1362 类上。
        任一条不满足就落回 unknown，前端提示「暂时无法确定」。
        """
        thr = self.threshold
        multi_top1_min = max(round(thr * 0.55, 4), 0.25)
        multi_top2_min = 0.25
        multi_pair_sum = 0.60
        if top1["prob"] >= thr:
            return "ok", f"top1 {top1['prob']:.3f} ≥ 阈值 {thr:.2f}"
        if (len(candidates) >= 2
                and top1["prob"] >= multi_top1_min
                and candidates[1]["prob"] >= multi_top2_min
                and top1["prob"] + candidates[1]["prob"] >= multi_pair_sum):
            return "multi", (f"top1 {top1['prob']:.3f} < 阈值 {thr:.2f}，"
                             f"但前二 {candidates[0]['prob']:.3f}+{candidates[1]['prob']:.3f} "
                             f"≥ {multi_pair_sum:.2f}，判为多目标")
        return "unknown", (f"top1 {top1['prob']:.3f} < 阈值 {thr:.2f}，"
                           f"候选不足以构成多目标（前二需各 ≥{multi_top2_min:.2f} 且合计 ≥{multi_pair_sum:.2f}）")

    def predict_multi(self, image, grid: int = 2, topk: int = C.TOP_K) -> dict:
        """多鸟识别：整图 + grid×grid 分块，逐块分类后按类聚合（取最高分）。

        为什么需要它：单标签 softmax 会把「一张图里两只鸟」的概率摊薄——
        各给 30~40%，全都过不了阈值，于是整体被判 unknown。
        切成块后每块各自归一化，不同位置的鸟就能分别拿到高分；
        再按类取 max 合并，就得到一个「多鸟候选榜」。
        """
        t0 = time.perf_counter()
        img = self._to_image(image)
        W, H = img.size
        crops: list[tuple[str, object]] = [("整图", img)]
        for i in range(grid):
            for j in range(grid):
                box = (W * j // grid, H * i // grid,
                       W * (j + 1) // grid, H * (i + 1) // grid)
                if box[2] - box[0] >= 32 and box[3] - box[1] >= 32:
                    crops.append((f"r{i}c{j}", img.crop(box)))

        best = np.zeros(len(self.classes), dtype=np.float32)
        region: dict[int, str] = {}
        for tag, cimg in crops:
            # 整图是「主体判断」的权威，块只用来「发现第二只鸟」：
            # 块内常只有半只鸟或纯背景，分数会虚高，故按 0.5 降权，
            # 让它能补出整图漏掉的第二只鸟，但不至于推翻整图的判断。
            w = 1.0 if tag == "整图" else 0.5
            p = self.predict_probs(cimg, tta=(tag == "整图")) * w
            upd = p > best
            best[upd] = p[upd]
            for idx in np.nonzero(upd)[0]:
                region[int(idx)] = tag

        def item(i: int) -> dict:
            c = self.classes[int(i)]
            return {"sci": c["sci"], "en": c.get("en", ""), "zh": c["zh"],
                    "family": c.get("family", ""), "order": c.get("order", ""),
                    "prob": round(float(best[int(i)]), 6),
                    "region": region.get(int(i), "")}

        cand_min = getattr(C, "CANDIDATE_MIN", 0.12)
        cand_k = getattr(C, "CANDIDATE_TOPK", 8)
        full = np.argsort(-best)
        candidates = [item(i) for i in full[:cand_k] if float(best[int(i)]) >= cand_min]
        top1 = item(int(full[0]))
        status, gate = self._judge(top1, candidates, cand_min)
        out = {
            "status": status,
            "top1": top1,
            "top5": [item(i) for i in full[: min(topk, len(self.classes))]],
            "candidates": candidates,
            "is_multi": status == "multi",
            "image_size": [W, H],
            "latency_ms": int((time.perf_counter() - t0) * 1000),
            "model": self.model_file,
            "threshold": round(self.threshold, 4),
            "mode": f"multi-{grid}x{grid}",
            "gate": gate,
        }
        fam = self._family_probs(best)
        if fam:
            out["family_top1"] = fam[0]
            out["family_top3"] = fam[:3]
        return out

    def _family_probs(self, probs: np.ndarray, topn: int = 3) -> list[dict]:
        """把类概率按 family 求和，返回 top-n 科。没有科信息时返回空列表。"""
        if self._fam_idx is None:
            return []                      # classes.json 没带科信息时跳过二级聚合
        agg: dict[str, float] = {}
        for i, p in enumerate(probs):
            f = self._fam_idx[i]
            if f:
                agg[f] = agg.get(f, 0.0) + float(p)
        if not agg:
            return []
        top = sorted(agg.items(), key=lambda x: -x[1])[:topn]
        # 科内最优种（便于展示「科 + 该科最可能的种」）
        best_in: dict[str, tuple[float, dict]] = {}
        order = np.argsort(-probs)[:min(20, len(probs))]
        for i in order:
            c = self.classes[int(i)]
            f = c.get("family") or ""
            if f and f not in best_in:
                best_in[f] = (float(probs[int(i)]), c)
        return [{
            "family": f,
            "prob": round(p, 6),
            "sci_zh": (best_in.get(f, (0, {}))[1].get("zh") or ""),
            "best_species": (best_in.get(f, (0, {}))[1].get("sci") or ""),
            "best_prob": round(best_in.get(f, (0, (0,)))[0], 6),
        } for f, p in top]

    def predict_topk(self, image, k: int = 3) -> list[dict]:
        return self.predict(image, topk=k)["top5"][:k]


# ---------------------------------------------------------------- 命令行
if __name__ == "__main__":
    import sys
    clf = BirdClassifier()
    for arg in sys.argv[1:]:
        r = clf.predict(arg)
        print(f"\n{arg}\n  status={r['status']}  latency={r['latency_ms']}ms")
        for i, c in enumerate(r["top5"], 1):
            print(f"  {i}. {c['zh']:<12} {c['sci']:<32} {c['prob']*100:5.2f}%")
