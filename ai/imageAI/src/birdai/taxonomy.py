"""学名/中文名/别名索引，用于：
  1) 从用户问题里认出他问的是哪种鸟
  2) 把模型输出（sci）映射成科普卡片要用的键
"""

from __future__ import annotations

import json
import re
from pathlib import Path

from . import config as C
from .zh_names import ZH_NAMES

_PUNCT = re.compile(r"[\s，。！？、,.!?;；:：\"'“”‘’（）()\[\]【】]+")

# 内置中文名（离线可用；classes.json 缺失时靠它让问答有中文可答）
# 525 类全覆盖，表在 zh_names.py（由 tools/_merge_zh.py 生成）
BUILTIN_ZH = ZH_NAMES


def _slug_to_entry(slug: str) -> dict:
    """把 ASIAN_CRESTED_IBIS 这种目录名兜底成一条可搜索的类目。"""
    title = slug.replace("_", " ").title()
    return {
        "sci": title,                     # 只用于展示与配图目录（images_for 会转回 slug）
        "zh": BUILTIN_ZH.get(slug, ""),
        "en": title,
        "aliases": [slug, slug.replace("_", " "), title],
        "class_name": slug,
    }


def normalize(text: str) -> str:
    return _PUNCT.sub("", (text or "").lower())


class Taxonomy:
    def __init__(self, deliverable_dir: str | Path | None = None):
        d = Path(deliverable_dir) if deliverable_dir else C.DELIV
        p = d / C.CLASSES_NAME
        self.entries: list[dict] = []
        self.by_key: dict[str, dict] = {}
        self._alias: list[tuple[str, dict]] = []      # (规范化别名, entry)，按长度降序
        if p.is_file():
            meta = json.loads(p.read_text(encoding="utf-8"))
            self.entries = meta["classes"]
            # classes.json 里 zh 通常等于 slug，这里用内置词典补真中文名
            for e in self.entries:
                slug = e.get("class_name") or e.get("sci") or ""
                zh = BUILTIN_ZH.get(slug)
                if zh:
                    e["zh"] = zh
                elif not e.get("zh") or e.get("zh") == slug:
                    e["zh"] = slug.replace("_", " ").title()
        else:
            self.entries = self._fallback_entries()

        if self.entries:
            for e in self.entries:
                for k in (e.get("sci"), e.get("zh"), e.get("en")):
                    if k:
                        self.by_key[normalize(k)] = e
                for a in e.get("aliases", []) or []:
                    self._alias.append((normalize(a), e))
            self._alias.sort(key=lambda t: -len(t[0]))

    @staticmethod
    def _fallback_entries() -> list[dict]:
        """没有 deliverables/classes.json 时，用训练产物的类别名兜底（问答不至于全哑）。"""
        out: list[dict] = []
        seen: set[str] = set()
        import glob
        from pathlib import Path as _P
        for f in sorted(glob.glob(str(C.RUNS / "*" / "history.json"))):
            try:
                d = json.loads(_P(f).read_text(encoding="utf-8"))
            except Exception:                              # noqa: BLE001
                continue
            for slug in d.get("classes", []):
                if slug in seen:
                    continue
                seen.add(slug)
                out.append(_slug_to_entry(slug))
            if out:
                break
        return out

    def __len__(self) -> int:
        return len(self.entries)

    def get(self, key: str | None) -> dict | None:
        if not key:
            return None
        e = self.by_key.get(normalize(key))
        if e:
            return e
        for a, entry in self._alias:
            if a and normalize(key) == a:
                return entry
        return None

    def find_all_in_text(self, text: str, limit: int = 4) -> list[dict]:
        """在问题里找出所有提到的鸟，按它们在句子里出现的先后排序。

        用途：问句里常同时出现两只（「鸳鸯和绿头鸭怎么区分」），
        早出现的多半是主语，所以按位置排序而不是按词条顺序。
        """
        t = normalize(text)
        if not t:
            return []
        hits: list[tuple[int, dict]] = []
        seen: set[int] = set()
        for e in self.entries:
            best = -1
            for k in (e.get("zh"), e.get("en"), e.get("sci")):
                if not k:
                    continue
                nk = normalize(k)
                if nk:
                    pos = t.find(nk)
                    if pos >= 0 and (best < 0 or pos < best):
                        best = pos
            if best >= 0 and id(e) not in seen:
                seen.add(id(e))
                hits.append((best, e))
        for a, entry in self._alias:
            if not a:
                continue
            pos = t.find(a)
            if pos >= 0 and id(entry) not in seen:
                seen.add(id(entry))
                hits.append((pos, entry))
        hits.sort(key=lambda x: x[0])
        return [e for _, e in hits[:limit]]

    def find_in_text(self, text: str) -> dict | None:
        """在问题里找最先出现的那只鸟（兼容旧调用）。"""
        found = self.find_all_in_text(text, limit=1)
        return found[0] if found else None

    def images_for(self, entry: dict | None) -> list[str]:
        """配图：严格按学名目录取，绝不联网搜索（保证「配图准确」）。"""
        if not entry:
            return []
        slug = entry["sci"].replace(" ", "_").lower()
        d = C.DELIV / "images" / slug
        if not d.is_dir():
            return []
        exts = C.IMAGE_EXTS
        files = sorted(p.name for p in d.iterdir() if p.suffix.lower() in exts)
        return [f"images/{slug}/{n}" for n in files]
