"""科普问答：意图识别 + 知识库作答 + 可选人设润色。

设计取舍（重要，答辩要讲）：
  - 不做「让大模型自由发挥」，而是「先解析意图，再从结构化知识库取事实」。
    事实永远来自 knowledge.json，模型（如果有）只负责措辞。
    这样既满足「能听懂用户问什么」，又不会瞎编。
  - 意图识别用关键词 + 鸟名匹配，零依赖、毫秒级、可解释；
    想升级成小模型分类器时，只需替换 resolve_intent()。

对外开放：
    kb = Knowledge()
    kb.answer("麻雀吃什么？")           -> {"intent":"diet", "text":"...", "bird":{...}, "images":[...]}
    kb.answer("它保护级别多高", sci="Passer montanus")
"""

from __future__ import annotations

import json
import os
from pathlib import Path

from . import config as C
from .taxonomy import Taxonomy

_INTENT_FIELD = {
    "habitat": "habitat",
    "diet": "diet",
    "size": "size",
    "conservation": "conservation",
    "call": "call",
    "migrate": "migration",
    "compare": "lookalikes",
}

_INTENT_LABEL = {
    "habitat": "栖息与分布",
    "diet": "食性",
    "size": "体型",
    "conservation": "保护状况",
    "call": "鸣叫",
    "migrate": "迁徙",
    "compare": "易混种辨析",
    "identify": "识别",
    "unknown": "",
}


def _key_variants(name: str) -> tuple[str, str]:
    """把 slug / 学名统一成 knowledge.json 的两种可能键。

    `ASIAN_CRESTED_IBIS` → ("ASIAN_CRESTED_IBIS", "Asian Crested Ibis")
    """
    raw = (name or "").strip()
    return raw, raw.replace("_", " ").title()


class Knowledge:
    def __init__(self, deliverable_dir: str | Path | None = None):
        d = Path(deliverable_dir) if deliverable_dir else C.DELIV
        self.dir = d
        self.tax = Taxonomy(d)
        p = d / C.KNOWLEDGE_NAME
        self.db: dict[str, dict] = {}
        if p.is_file():
            self.db = json.loads(p.read_text(encoding="utf-8"))
        pp = d / C.PERSONA_NAME
        self.persona = dict(C.DEFAULT_PERSONA)
        if pp.is_file():
            try:
                self.persona.update(json.loads(pp.read_text(encoding="utf-8")))
            except Exception:                                  # noqa: BLE001
                pass

    # ------------------------------------------------------------ 意图
    def resolve_intent(self, question: str) -> str:
        q = question or ""
        for intent, kws in C.INTENT_KEYWORDS.items():
            if any(k in q for k in kws):
                return intent
        return "unknown"

    # ------------------------------------------------------------ 事实
    def facts_for(self, entry: dict | None, intent: str) -> dict:
        if not entry:
            return {}
        rec = (self.db.get(entry["sci"])
               or self.db.get(entry.get("class_name", ""))
               or self.db.get(_key_variants(entry["sci"])[1])
               or self.db.get(_key_variants(entry.get("class_name", ""))[1])
               or {})
        field = _INTENT_FIELD.get(intent)
        out: dict = {"intent_label": _INTENT_LABEL.get(intent, "")}
        if field and rec.get(field):
            out["value"] = rec[field]
        if rec.get("facts"):
            out["facts"] = list(rec["facts"])[:3]
        out["images"] = self.tax.images_for(entry)
        return out

    # ------------------------------------------------------------ 作答
    def answer(self, question: str, sci: str | None = None, with_images: bool = True) -> dict:
        intent = self.resolve_intent(question)
        entries = self.tax.find_all_in_text(question)
        entry = self.tax.get(sci) or (entries[0] if entries else None)

        if entry is None:
            # 没认出鸟：如果意图明确，反过来提示「你想问谁」，别只丢一句认不出
            if intent not in ("unknown", "identify"):
                label = _INTENT_LABEL.get(intent, "这一点")
                names = "、".join(self._sample_names(6))
                me = self.persona.get("self_call") or "恋恋"
                you = self.persona.get("user_call") or "老大"
                return {"intent": intent, "intent_label": label, "bird": None,
                        "text": f"{you}想问哪种鸟的{label}？{me}现在认得的有：{names} 等，"
                                f"说个名字或者给{me}张照片都行。",
                        "facts": {}, "images": []}
            return {"intent": "unknown", "bird": None,
                    "text": self.persona.get("fallback_unknown_bird")
                            or "恋恋还没认出这是哪种鸟，老大给张照片，或者说个名字？",
                    "facts": {}, "images": []}

        # 辨析题：句子里出现两只，就拿来直接对比（这是「理解问题」最直观的体现）
        if intent == "compare" and len(entries) >= 2:
            other = entries[1] if entries[0] is entry else entries[0]
            facts = self.facts_for(entry, intent)
            text = self._compose_compare(entry, other)
            return {"intent": "compare", "intent_label": _INTENT_LABEL["compare"],
                    "bird": {"sci": entry["sci"], "zh": entry.get("zh"), "en": entry.get("en")},
                    "text": text, "facts": facts,
                    "images": facts.get("images", []) if with_images else [],
                    "compare_with": {"sci": other["sci"], "zh": other.get("zh"), "en": other.get("en")}}

        facts = self.facts_for(entry, intent)
        name = entry.get("zh") or entry.get("en") or entry["sci"]
        text = self._compose(name, intent, facts, question)
        return {
            "intent": intent,
            "intent_label": _INTENT_LABEL.get(intent, ""),
            "bird": {"sci": entry["sci"], "zh": entry.get("zh"), "en": entry.get("en")},
            "text": text,
            "facts": facts,
            "images": facts.get("images", []) if with_images else [],
        }

    def _sample_names(self, n: int = 6) -> list[str]:
        """给「没认出鸟」时举例用：优先有中文名、有知识库条目的。"""
        out: list[str] = []
        for e in self.tax.entries:
            zh = e.get("zh")
            if not zh or zh in out:
                continue
            if self.db.get(e.get("sci")) or self.db.get(e.get("class_name", "")):
                out.append(zh)
            if len(out) >= n:
                break
        if not out:
            out = [e["zh"] for e in self.tax.entries if e.get("zh")][:n]
        return out

    def _rec(self, entry: dict) -> dict:
        return self.db.get(entry["sci"]) or self.db.get(entry.get("class_name", "")) or {}

    def _compose_compare(self, a: dict, b: dict) -> str:
        """两只鸟的辨析：各给一句资料里的辨识要点，再补一句方法论。"""
        na = a.get("zh") or a.get("en") or a["sci"]
        nb = b.get("zh") or b.get("en") or b["sci"]
        ra, rb = self._rec(a), self._rec(b)
        da = ra.get("lookalikes") or ra.get("size") or (ra.get("facts") or [""])[0]
        db_ = rb.get("lookalikes") or rb.get("size") or (rb.get("facts") or [""])[0]
        parts = []
        if da:
            parts.append(f"{na}——{da}")
        if db_:
            parts.append(f"{nb}——{db_}")
        if parts:
            core = f"{na}和{nb}怎么分？" + "；".join(self._dot(p) for p in parts) + "。"
        else:
            core = f"{na}和{nb}的详细资料我还没收全，先按外形和叫声对比。"
        core += "看法：先看体型和配色，再看喙形与尾羽，最后听叫声。"
        return self._persona_wrap(core)

    # ------------------------------------------------------------ 措辞
    @staticmethod
    def _dot(text: str) -> str:
        """资料里的句子多自带句号，拼接前统一剥掉尾部标点，避免出现「。。」。"""
        return (text or "").rstrip().rstrip("。．.；;，, ")

    def _compose(self, name: str, intent: str, facts: dict, question: str) -> str:
        value = self._dot(facts.get("value") or "")
        me = self.persona.get("self_call") or "恋恋"
        if intent == "identify":
            core = f"这是{name}。"
        elif value:
            core = f"{name}的{_INTENT_LABEL.get(intent, '')}：{self._dot(value)}。"
        elif facts.get("facts"):
            core = f"{name}：" + "；".join(self._dot(f) for f in facts["facts"][:2]) + "。"
        else:
            tail = self.persona.get("fallback_no_entry") or f"{name}这条{me}还没收进来，先记下这个缺口。"
            core = f"关于{name}的{_INTENT_LABEL.get(intent, '这一点')}，{tail}"

        extra = (facts.get("facts") or [None])[0]
        if extra and self._dot(extra) not in core:
            core += f"顺带一提：{self._dot(extra)}。"

        if os.environ.get("BIRDEXAM_LLM") == "1":
            polished = self._llm_polish(core, name, question)
            if polished:
                return polished
        return self._persona_wrap(core)

    def _persona_wrap(self, text: str) -> str:
        p = self.persona
        me = p.get("self_call") or p.get("name") or "我"
        you = p.get("user_call") or "你"
        # 只有配置了口头禅才加，避免每条都重复同一句话
        tail = p.get("signature")
        head = f"{me}来答{you}：" if p.get("verbose", True) else ""
        return f"{head}{text}" + (f"　—{tail}" if tail else "")

    def _llm_polish(self, draft: str, name: str, question: str) -> str | None:
        """可选：本地 ollama 润色。失败就返回 None，走模板。"""
        try:
            import urllib.request
            p = self.persona
            prompt = (
                f"你叫{p.get('name')}，风格：{p.get('style')}。\n"
                f"规则：{'；'.join(p.get('rules', []))}\n"
                f"用户问题：{question}\n可用事实：{draft}\n请改写成一到两句自然的中文回答。"
            )
            body = json.dumps({"model": os.environ.get("BIRDEXAM_LLM_MODEL", "qwen2.5:1.5b-instruct"),
                               "prompt": prompt, "stream": False}).encode()
            req = urllib.request.Request("http://127.0.0.1:11434/api/generate", body,
                                         {"Content-Type": "application/json"})
            with urllib.request.urlopen(req, timeout=20) as r:
                return json.loads(r.read())["response"].strip()
        except Exception:                                       # noqa: BLE001
            return None


if __name__ == "__main__":
    kb = Knowledge()
    for q in ["麻雀吃什么？", "这是什么东西", "白鹭的保护级别", "麻雀和白鹭怎么区分"]:
        a = kb.answer(q)
        print(f"Q: {q}\n  intent={a['intent']}  bird={a['bird'] and a['bird']['zh']}\n  A: {a['text']}\n")
