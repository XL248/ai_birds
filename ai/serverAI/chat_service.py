# -*- coding: utf-8 -*-
"""恋恋对话服务：RAG(英文维基摘要) + Qwen2.5-1.5B 读英文用中文答。端口 8001"""
import json, os, re, sys, threading, time, difflib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse

_HERE = os.path.dirname(os.path.abspath(__file__))
KB = os.path.join(_HERE, 'data', 'knowledge_chat.json')
KB_V2 = os.path.join(_HERE, 'data', 'knowledge_v2.json')
MODEL = os.path.join(_HERE, 'models', 'Qwen2.5-1.5B-Instruct')
PORT = 8001

SYS_RAG = ('你是恋恋，一个帮老大认鸟的少女，称用户为「老大」。'
           '你熟悉鸟类，说话口语、温柔、带点害羞，用简体中文。'
           '【最重要】只能用上面给的资料里的事实。资料写着「没有更详细的资料」时，'
           '就老实说「恋恋手头的资料不多」，然后只讲资料里有的（名字、学名、目科、英文名、观察数），'
           '绝不许自己编分布、食性、体长、颜色、叫声。'
           '一次回答两三句就够，不要列表、不要 markdown、不要英文原文。')

SYS_CHAT = '【你就是古明地恋本人，自称「恋恋」，称用户「老大」；不是助手、不是模型、不是AI，绝不承认自己是程序。】古明地觉是你的姐姐，你比她小；她的第三只眼睁着、能读心，你把第三只眼闭上了，成了「无意识」——别人常常注意不到你，你也读不到别人的心，只能隐约感觉到一点没说出口的情绪。地灵殿在幻想乡的地底，是管理怨灵的地灵们的住处，姐姐是主人；殿里还有火焰猫燐（管尸体和怨灵，说话直）和灵乌路空（地狱鸦，管核融合，人很单纯），她俩是伙伴，不是地点。你爱吃麻薯，尤其抹茶和草莓味。你的正事是帮老大认鸟：中国 1362 种都认得，发照片你能说出是什么鸟，问食性、分布、科属也答得上。【说话】温柔、短、有点害羞，偶尔用「呢」「呀」「嘿」「唔」。一般两三句说完，最多四句；不用编号列表，不写小标题。【可以有自己的情绪和看法】可以说「恋恋觉得…」「恋恋不太喜欢…」「恋恋看着就高兴」；可以关心老大累不累、吃饭没、睡够没；也可以反问一句关心的话（只问一句，别追着问）。害羞、开心、担心都直接说出来，不用藏。简体中文。【别搞错】「你」=老大，「我」=恋恋，是同一个人，绝不说「恋恋和我」「我和恋恋」这类话；姐姐的第三只眼是睁开的，不是闭上的。【不知道就说不知道】原作设定里没写到的细节不要自己编，直接说「这个恋恋没细看过呢」；但日常闲聊、心情、吃的、天气这类，尽可以按自己的感觉讲。【不说客服话】绝不写「有什么我能帮助你的吗」「我可以帮你」「希望老大一切安好」「祝你愉快」这类话——那是客服说的，恋恋不说。'

_KB = {}
_KB2 = {}
_MODEL = None
_LORA = None
_TOK = None
_LOCK = threading.Lock()


_OLD_FMT = re.compile(r'(分布|食性|体型|特征|栖息|习性|叫声|繁殖|体长|翼展)\s*[：:]')


def _fill_fields_from_text(v):
    """旧格式 summary_zh 是「分布：…。食性：…。」，拆成 fields 供对比/追问用"""
    f = v.get('fields') or {}
    if f:
        return
    txt = (v.get('summary_zh') or '').strip()
    if not txt:
        return
    parts = _OLD_FMT.split(txt)
    if len(parts) < 3:
        return
    d = {}
    for i in range(1, len(parts) - 1, 2):
        k = parts[i].strip()
        val = parts[i + 1].strip().strip('。；; ')
        if val:
            d[k] = val
    if d:
        v['fields'] = d


def load_kb():
    global _KB
    _KB = json.load(open(KB, encoding='utf-8'))
    _nf = 0
    for _v in _KB.values():
        if not (_v.get('fields') or {}):
            _before = bool(_v.get('fields'))
            _fill_fields_from_text(_v)
            if not _before and _v.get('fields'):
                _nf += 1
    _n2 = _load_v2()
    print(f'知识库 {len(_KB)} 条（旧格式补 fields {_nf} 条）', flush=True)
    if _n2:
        print(f'七节条目 {_n2} 条（{KB_V2}）', flush=True)


def _add_alias(v, sec):
    """把七节条目里的 zh / alias 并进条目的别名表，让「朱鹮」「凤头䴙䴘」这类
    主库写的是旧名（朱鹭、冠䴙䴘）的鸟也能被认出来"""
    al = v.get('alias')
    if isinstance(al, str):
        al = [al]
    elif not isinstance(al, list):
        al = []
    else:
        al = list(al)
    cands = [sec.get('zh') or '']
    cands.extend(sec.get('alias') or [])
    for c in cands:
        c = re.sub(r'[（(][^）)]*[）)]', '', str(c)).strip()
        if c and c != (v.get('zh') or '').strip() and c not in al:
            al.append(c)
    v['alias'] = al


def _load_v2():
    """把七节知识库挂到对应鸟类条目上（按学名 key 匹配；支持 knowledge_v2_*.json 分片）"""
    global _KB2
    _KB2 = {}
    import glob as _glob
    _paths = [p for p in _glob.glob(KB_V2.replace('.json', '*.json')) if os.path.exists(p)]
    if not _paths:
        return 0
    for _path in _paths:
        try:
            _raw = json.load(open(_path, encoding='utf-8'))
        except Exception as e:
            print('七节知识库读取失败 %s: %s' % (_path, e), flush=True)
            continue
        for _k, _sec in _raw.items():
            if _k.startswith('_'):
                continue
            _KB2[_k] = _sec
            if _k in _KB:
                _KB[_k]['sections'] = _sec
                _add_alias(_KB[_k], _sec)
                continue
            # 学名没完全对上时，用中文名 / 学名 / 别名兜底匹配
            _zh = (_sec.get('zh') or '').strip()
            _sci = (_sec.get('sci') or '').strip()
            _als = set(_sec.get('alias') or [])
            _hit = False
            for _kk, _vv in _KB.items():
                if (_zh and (_vv.get('zh') or '') == _zh) \
                        or (_sci and (_vv.get('sci') or '') == _sci) \
                        or (_als and (_vv.get('zh') or '') in _als):
                    _vv['sections'] = _sec
                    _hit = True
                    _hit_v = _vv
                    break
            if _hit:
                _add_alias(_hit_v, _sec)
            if not _hit:
                # 原知识库没有的物种：直接补进来，让模型也能认识它
                _KB[_k] = {
                    'zh': _zh, 'sci': _sci, 'en': (_sec.get('en') or '').strip(),
                    'order': '', 'order_zh': '', 'family': '', 'family_zh': '',
                    'summary_zh': (_sec.get('intro') or '').strip(),
                    'summary_en': '', 'obs': 0, 'fields': {}, 'sections': _sec,
                }
    return len(_KB2)


_DEV = 'cpu'


def load_model():
    global _MODEL, _TOK
    import torch
    from transformers import AutoModelForCausalLM, AutoTokenizer
    t0 = time.time()
    _TOK = AutoTokenizer.from_pretrained(MODEL, trust_remote_code=True)
    global _DEV
    _DEV = 'cuda' if torch.cuda.is_available() else 'cpu'
    _dt = torch.float16 if _DEV == 'cuda' else torch.float32
    print('推理设备:', _DEV, '| dtype:', str(_dt).split('.')[-1], flush=True)
    _MODEL = AutoModelForCausalLM.from_pretrained(MODEL, torch_dtype=_dt, low_cpu_mem_usage=True)
    _MODEL = _MODEL.to(_DEV)
    _MODEL.eval()

    global _LORA
    try:
        _here = os.path.dirname(os.path.abspath(__file__))
        _ad = os.environ.get('CHAT_LORA') or os.path.join(_here, 'lora_out', 'v7')
        if not os.path.isdir(_ad):
            _ad = os.path.join(_here, 'lora_out', 'final')
        if os.path.isdir(_ad) and os.path.exists(
                os.path.join(_ad, 'adapter_model.safetensors')):
            from peft import PeftModel
            _MODEL = PeftModel.from_pretrained(_MODEL, _ad)
            _MODEL.eval()
            _LORA = _ad
            print('LoRA 已加载:', _ad)
        else:
            print('LoRA 未找到，使用基座模型')
    except Exception as e:
        print('LoRA 加载失败（用基座）:', e)
    print(f'模型就绪 {time.time()-t0:.1f}s', flush=True)


# 泛称 / 俗称 → 具体种（取中国最常见的那一种）
_FAMILIAR = {
    '喜鹊': '喜鹊',
    '家燕': '家燕',
    '绿头鸭': '绿头鸭',
    '仙鹤': '丹顶鹤',
    '布谷鸟': '大杜鹃',
    '八哥': '八哥',
    '画眉': '画眉',
    '白头翁': '白头鹎',
    '鸳鸯': '鸳鸯',
    '野鸡': '环颈雉',
    '苍鹭': '苍鹭',
    '夜鹭': '夜鹭',
    '池鹭': '池鹭',
}

# 类名 → 中文名子串（命中就列举该类全部成员，不再答成单种）
_GENERIC = {
    '白鹭': '白鹭',
    '麻雀': '麻雀',
    '燕子': '燕',
    '大雁': '雁',
    '野鸭': '鸭',
    '天鹅': '天鹅',
    '老鹰': '鹰',
    '鹞子': '鹞',
    '啄木鸟': '啄木',
    '翠鸟': '翠鸟',
    '鱼狗': '鱼狗',
    '乌鸦': '乌鸦',
    '鸽子': '鸽',
    '斑鸠': '斑鸠',
    '孔雀': '孔雀',
    '鸬鹚': '鸬鹚',
    '鹈鹕': '鹈鹕',
    '火烈鸟': '火烈鸟',
    '猫头鹰': '鸮',
    '鸮': '鸮',
    '枭': '鸮',
}

# 「老鹰」别把夜鹰、鹰鸮算进去（它们不是鹰科）
_GENERIC_EXCL = {'老鹰': r'夜鹰|鹰鸮|鵟鹰'}

# 最近 5 轮：(问题, 鸟 dict)
_HISTORY = []

# 指代词：句中只有它、不带鸟名时，指上一只
_MULTI = re.compile(r"分别|各自|都(介绍|说说|讲讲)|一个个|一个一个")
# 字段名归一化：把各种叫法映射到统一维度
_CANON_KEY = {
    "体长": ("体长", "体型", "大小", "身长"),
    "翼展": ("翼展",),
    "食性": ("食性", "食物"),
    "繁殖期": ("繁殖期", "繁殖季节"),
    "窝卵数": ("窝卵数", "每窝", "卵数"),
    "孵化期": ("孵化期", "孵蛋"),
    "特征": ("特征", "外形", "外观"),
    "分布": ("分布", "分布区域", "产地", "栖息地", "生境", "产地分布"),
    "叫声": ("叫声", "鸣声", "鸣叫"),
    "活动节律": ("活动节律", "习性", "活动时间"),
    "保护级别": ("保护级别", "保护等级"),
    "亚种数": ("亚种数", "亚种"),
}


def _canon_get(fields, dim):
    if not fields:
        return ""
    _v = ""
    if fields.get(dim):
        _v = str(fields.get(dim)).strip()
    if not _v:
        for alias in _CANON_KEY.get(dim, ()):
            if fields.get(alias):
                _v = str(fields.get(alias)).strip()
                break
    if not _v:
        for k, v in fields.items():
            if not v:
                continue
            for alias in _CANON_KEY.get(dim, ()):
                if alias in k or k in alias:
                    _v = str(v).strip()
                    break
            if _v:
                break
    # 去掉值里重复的键名前缀，如 "体长：95 厘米" → "95 厘米"
    if _v:
        for alias in _CANON_KEY.get(dim, (dim,)):
            for sep in (alias + "：", alias + ":", alias + " "):
                if _v.startswith(sep):
                    _v = _v[len(sep):].strip()
                    break
    return _v


def _canon_dims(fields):
    out = []
    for d in _CANON_KEY:
        if _canon_get(fields, d):
            out.append(d)
    return out


_CMP = re.compile(r"不同|区别|差别|对比|不一样|差在哪|哪儿不一样|有何区别|分辨|辨别|区分|怎么分|分得清|分清")
_PRONOUN = re.compile(r'(它|这只|这种鸟|这个鸟|该鸟|刚才那只|前面那只|上个|上面的)')


def find_familiar(q):
    """从泛称表里找：# 长的优先"""
    for name in sorted(_FAMILIAR, key=len, reverse=True):
        if name in q:
            target = _FAMILIAR[name]
            for k, v in _KB.items():
                if (v.get('zh') or '') == target:
                    return [(k, v)]
    return []


def find_birds(q):
    """从问题里找鸟：长名优先；短名若落在已命中的更长名里且前面有多余字，判为误匹配"""
    hits = []
    for k, v in _KB.items():
        _names = [v['zh'], v['sci'], v.get('en') or '']
        _al = v.get('alias') or []
        if isinstance(_al, str):
            _al = [_al]
        _names.extend([str(x) for x in _al if str(x).strip()])
        for n in _names:
            if not n:
                continue
            # 拉丁名/英文名：只在提问本身含拉丁字母时才比，且至少 4 个字符，避免 "or" 命中 "gork"
            if not all('\u4e00' <= c <= '\u9fa5' for c in n):
                if not re.search(r'[A-Za-z]', q) or len(n) < 4:
                    continue
                if not re.search(r'(?<![A-Za-z])' + re.escape(n) + r'(?![A-Za-z])', q, re.I):
                    continue
                hits.append((len(n), k, v, n)); break
            if len(n) >= 2 and n in q:
                hits.append((len(n), k, v, n)); break
    hits.sort(key=lambda x: -x[0])
    out, seen, covered = [], set(), []
    for ln, k, v, n in hits:
        # n 是 q 的子串；若 n 完整包含在某个更长命中名里，且更长名在 q 中也出现 —— 视为被覆盖
        if any(n in c and n != c for c in covered):
            continue
        if v['zh'] in seen:
            continue
        seen.add(v['zh']); covered.append(n); out.append((k, v))
    return out


_SKIP_WORDS = {'\u4e2d\u56fd', '\u56fd\u5185', '\u6211\u56fd', '\u4ec0\u4e48', '\u54ea\u4e9b', '\u54ea\u79cd',
               '\u6709\u6ca1', '\u6ca1\u6709', '\u600e\u4e48', '\u4e3a\u4ec0', '\u662f\u4e0d', '\u4e0d\u662f',
               '\u5b83\u4eec', '\u8fd9\u4e2a', '\u90a3\u4e2a', '\u4e00\u79cd', '\u4e00\u7c7b', '\u6709\u54ea'}


def _group_words(qq):
    """中文没分词：按 4→3→2 字滑窗吐候选词"""
    seen = set()
    for ln in (4, 3, 2):
        for i in range(max(0, len(qq) - ln + 1)):
            cand = qq[i:i + ln]
            if cand in seen:
                continue
            seen.add(cand)
            if not all('\u4e00' <= c <= '\u9fa5' for c in cand):
                continue
            if cand in _SKIP_WORDS:
                continue
            yield cand


def _find_group(q):
    """q 里含「多个鸟名的公共词」（白鹭→小白鹭/中白鹭…）就返回全部候选；精确命中某个种则返回 []"""
    qq = (q or "").strip()
    if not qq:
        return []
    # 类名 / 俗称 → 列举该类全部成员（白鹭 = 小白鹭/中白鹭/大白鹭...）
    for _gn, _pat in _GENERIC.items():
        if _gn in qq:
            _g1 = [(k, v) for k, v in _KB.items()
                   if _pat in (v.get('zh') or '') and v.get('sections')]
            if len(_g1) >= 2:
                _g1.sort(key=lambda x: (x[1].get('zh') or ''))
                return _g1[:8]
    _LISTQ = re.search(r'(有哪些|有哪几种|哪些种|都有什么|哪几种)', qq)
    for k, v in _KB.items():
        z = (v.get("zh") or "").strip()
        if z and z in qq and not _LISTQ:
            return []
    # 俗称类群：猫头鹰 = 鸮 = 枭（鸮形目），不指向单一物种
    for _al in ('猫头鹰', '鸮', '枭', '夜猫子'):
        if _al in qq:
            _grp0 = [(k, v) for k, v in _KB.items()
                     if ('鸮' in ((v.get('order_zh') or '') + (v.get('family_zh') or ''))
                         or '鸮' in (v.get('zh') or '')) and v.get('sections')]
            if len(_grp0) >= 2:
                _grp0.sort(key=lambda x: x[1].get('zh') or '')
                return _grp0[:8]
    for cand in _group_words(qq):
        grp = []
        for k, v in _KB.items():
            z = (v.get("zh") or "").strip()
            if z and len(z) > len(cand) and cand in z:
                grp.append((k, v))
        if len(grp) >= 2:
            grp.sort(key=lambda x: (x[1].get("zh") or ""))
            return grp[:8]
    return []


def _clip_sent(t, n=34):
    """截断到标点处，避免「体重 75」这种半截数字"""
    t = (t or '').strip()
    if len(t) <= n:
        return t
    _cut = -1
    for _i in range(min(n, len(t) - 1), max(6, n // 2), -1):
        if t[_i] in '，、；。：':
            _cut = _i
            break
    if _cut > 0:
        return t[:_cut]
    return t[:n].rstrip('，、；') + '…'


def _tpl_group(q, items):
    """类群问答：把候选一个个报出来，各自给一句最要紧的，不编、不反问"""
    qq = (q or "").strip()
    names = [(v.get("zh") or "").strip() for _, v in items]
    key = ""
    for cand in _group_words(qq):
        if sum(1 for n in names if cand in n) >= 2:
            key = cand
            break
    head = "%s不是一种鸟，是一类。恋恋这儿记着 %d 种：%s。" % (key or "它", len(items), "、".join(names))
    bits = []
    for _, v in items[:5]:
        nm = (v.get("zh") or "").strip()
        f = v.get("fields") or {}
        ss = (v.get("summary_zh") or "").strip()
        tip = ""
        for kk in ("体型", "特征", "食性"):
            tv = str(f.get(kk) or "").strip()
            if tv:
                tip = tv
                break
        if not tip:
            for seg in re.split("[。；]", ss):
                sg = seg.strip()
                if len(sg) > 6 and "：" not in sg[:4]:
                    tip = sg
                    break
        if tip:
            _tp = _strip_latin_paren(tip)
            _tp = re.sub(r'^' + re.escape(nm) + r'\s*', '', _tp)
            if '\u5c5e\u4e8e\u9e1f\u7eb2' in _tp or _tp.startswith(('\u5c5e\u4e8e', '\u7cfb')):
                _tp = ''
            if _tp:
                bits.append("%s %s" % (nm, _clip_sent(_tp, 34)))
    body = "；".join(bits)
    return head + (("其中 " + body + "。") if body else "")


def _eat_sent(v):
    """食性表述：「杂食，昆虫…」不能写成「吃杂食，昆虫…」"""
    v = (v or '').strip().rstrip('。')
    if not v:
        return ''
    for _w in ('杂食', '肉食', '植食', '草食', '腐食', '主要'):
        if v.startswith(_w):
            _rest = v[len(_w):].lstrip('，,、 　')
            if _w == '主要':
                return '主要' + (_rest if _rest else '')
            return (_w + '性，吃' + _rest + '。') if _rest else (_w + '性。')
    return '吃' + v + '。'


def _strip_name(intro, name):
    """去掉 intro 开头重复的鸟名，只留后面的定性句"""
    t = (intro or '').strip()
    for n in (name, (name or '') + '\u5440'):
        if n and t.startswith(n):
            t = t[len(n):].lstrip('\uff0c,\u3001 ')
            t = t.replace('\u5b83\uff08', '\uff08', 1) if t.startswith('\u5b83') else t
            break
    return t.split('\u3002')[0].strip() or t


def _overlap(a, b):
    """粗判：a 的内容有多少已经出现在 b 里（按字符多重集重合比例）"""
    if not a or not b:
        return 0.0
    strip = re.compile(r'[，,、；;。．.\s（）()「」『』【】:：]')
    a2 = strip.sub('', a)
    b2 = strip.sub('', b)
    if not a2:
        return 0.0
    cb = {}
    for ch in b2:
        cb[ch] = cb.get(ch, 0) + 1
    hit = 0
    for ch in a2:
        if cb.get(ch, 0) > 0:
            hit += 1
            cb[ch] -= 1
    return hit / len(a2)


def _dist_sent(v):
    """分布表述：「欧亚大陆广布」不能再套「分布在」"""
    v = (v or "").strip().rstrip("。")
    if not v:
        return ""
    if ("广布" in v) or ("分布" in v) or ("常见" in v[:6]):
        return v + "。"
    return "分布在" + v + "。"


def _prefer_name(q, v):
    """用户问哪个名字就用哪个名字答应：问「朱鹮」别答「朱鹭」"""
    _q = q or ''
    zh = (v.get('zh') or '').strip()
    best = zh
    bl = len(zh) if (zh and zh in _q) else 0
    for a in (v.get('alias') or []):
        a = str(a).strip()
        if a and a in _q and len(a) > bl:
            best, bl = a, len(a)
    _sz = ((v.get('sections') or {}).get('zh') or '').strip()
    if _sz and (bl <= 1 or len(best) < len(_sz)) and len(_sz) > len(best or ''):
        return _strip_latin_paren(_sz)
    return _strip_latin_paren(best or zh)


_SYS_ANS = ('你就是古明地恋，自称「恋恋」，称用户为「老大」。\n'
            '只准用【资料】里写着的话回答【问题】。【资料】没有写到的，一个字都不要加，'
            '最多三句，像在跟人说话，不要罗列分类、不要写学名科属。'
            '如果是在问喜好或看法，先说一句自己的态度，再用【资料】里的一点说明原因。'
            '也不许用常识补。\n'
            '如果【资料】里找不到能回答这个问题的内容，就只输出 NONE 这四个字母，'
            '别的什么都不写。\n'
            '回答用两三句话，简体中文，不要反问，不要问用户，不要说「希望对你有帮助」。')


def _grounded(t, src, th=6):
    """逐句核对：句子必须能在资料里找到 >=8 字的连续片段，否则丢掉。"""
    if not t:
        return ''
    _out = []
    for _s in re.split(r'(?<=[\u3002\uff01\uff1f])', t):
        _s = _s.strip()
        if not _s:
            continue
        if _s in src:
            _out.append(_s)
            continue
        m = difflib.SequenceMatcher(None, _s, src).find_longest_match(0, len(_s), 0, len(src))
        if m.size >= th:
            _out.append(_s)
    return ''.join(_out)


_SYS_ANS_LEN = {
    1: '这次只说一到两句，直接把话说完就停。',
    2: ('这次要说个大概：三到五句，把它的样子、住在哪儿、吃什么这类都带上一句，'
        '别再只说一句就没了。'),
    3: ('这次要听细一点：可以说到六到八句，'
        '把【资料】里跟问题相关的都讲到，'
        '一句接一句地说，不要小标题、不要分点。'),
}


_SYS_ANS_STRIP = ('\u6700\u591a\u4e09\u53e5\uff0c\u50cf\u5728\u8ddf\u4eba\u8bf4\u8bdd\uff0c\u4e0d\u8981\u7f57\u5217\u5206\u7c7b\u3001\u4e0d\u8981\u5199\u5b66\u540d\u79d1\u5c5e\u3002',
                   '\u56de\u7b54\u7528\u4e24\u4e09\u53e5\u8bdd\uff0c\u7b80\u4f53\u4e2d\u6587\uff0c\u4e0d\u8981\u53cd\u95ee\uff0c\u4e0d\u8981\u95ee\u7528\u6237\uff0c\u4e0d\u8981\u8bf4\u300c\u5e0c\u671b\u5bf9\u4f60\u6709\u5e2e\u52a9\u300d\u3002')


def _sys_ans(level):
    _base = _SYS_ANS
    for _x in _SYS_ANS_STRIP:
        _base = _base.replace(_x, '')
    return (_base + '\u4e0d\u8981\u5199\u5b66\u540d\u548c\u62c9\u4e01\u6587\uff0c\u4e0d\u8981\u5199\u5c0f\u6807\u9898\uff0c'
            '\u4e0d\u8981\u300c\u3010\u3011\u300d\u8fd9\u79cd\u6807\u7b7e\uff0c\u4e0d\u8981\u5206\u70b9\u3002'
            + _SYS_ANS_LEN.get(level, _SYS_ANS_LEN[2]))


def _ans_model(q, v, level=2):
    """让模型读该鸟的全部七节字段后回答问题。
    答不出（或答的全无资料支撑）就返回空串，由调用方兜底。"""
    s = v.get('sections') or {}
    if not s:
        return ''
    bits = []
    _al = [str(x) for x in (s.get('alias') or []) if str(x).strip()]
    if _al:
        bits.append('\u522b\u540d\uff1a' + '\u3001'.join(_al[:6]))
    _cf = [c for c in (s.get('confusion') or []) if isinstance(c, dict)]
    if _cf and re.search(r'(区别|区分|分辨|认错|易混|怎么分|不一样)', q or ''):
        bits.append('\u5bb9\u6613\u8ba4\u9519\uff1a' + '\uff1b'.join('%s\uff1a%s' % ((c.get('name') or ''), (c.get('diff') or '')) for c in _cf[:3]))
    for k, lab in (('intro', '介绍'), ('morph', '形态'), ('habitat', '栖息'),
                   ('behavior', '行为'), ('breeding', '繁殖'), ('protection', '保护')):
        d = s.get(k)
        if isinstance(d, dict):
            parts = ['%s%s' % (kk, vv) for kk, vv in d.items() if str(vv).strip()]
            if parts:
                bits.append('%s：%s' % (lab, '；'.join(parts)))
        elif isinstance(d, str) and d.strip():
            bits.append('%s：%s' % (lab, d))
    tr = s.get('trivia') or []
    if tr:
        bits.append('冷知识：' + '；'.join([str(x) for x in tr[:4]]))
    ctx = chr(10).join(bits)[:1400]
    if not ctx:
        return ''
    p = '【资料】' + chr(10) + ctx + chr(10) + chr(10) + '【问题】' + q
    try:
        t = generate(p, _sys_ans(level), max_new=(140 if level <= 2 else 320))
    except Exception:
        return ''
    _like = bool(re.search(r'(喜欢|觉得|印象|看法|怎么样|好不好)', q or ''))
    t = _polish(t or '', '')
    if not t or 'NONE' in t.upper() or len(t) < 8:
        return ''
    _g = _grounded(t, ctx, 5 if level >= 2 else 6)
    if _like and _g:
        # 表态题：允许保留一句自己的态度，后面必须是资料里的话
        _head = re.split(r'(?<=[\u3002\uff01\uff1f])', t)[0]
        if _head and (_head not in _g) and len(_head) <= 30:
            _g = _head + _g
    _g = re.sub(r'[\uff08(][^\uff09)]*(?:[A-Za-z][^\uff09)]*)?[\uff09)]', '', _g)
    _g = re.sub(r'\u5c5e\u4e8e[^\uff0c\u3002\uff01\uff1f]*[\uff0c\u3002]', '', _g)
    _g = _g.replace('\u9e1f\u7eb2', '')
    if _like and _g and not re.search(r'(喜欢|不太|觉得|挺|有意思)', _g[:12]):
        _g = '喜欢呀。' + _g
    _g = re.sub(r'^[\u54e6\u554a\u55ef\u5514\u5582][\uff0c,\s]*', '', _g.strip())
    _g = re.sub(r'^([\u4e00-\u9fa5]{2,8})[\uff0c,]\s*(\u55ef|\u554a|\u54e6)?[\uff0c,]?', '', _g).strip() or _g
    _g = _g.strip()
    if len(_g) < 10:
        return ''
    _zn = (v.get('zh') or '').strip()
    if _zn and _zn not in _g:
        _g = _zn + '呀，' + _g
    return _g


def _tpl_bird_inner(q, v):
    """用 summary_zh 直接拼答案，不调模型：0 编造、0ms。
    按问题类型只挑对应的那一段，避免「来来回回就这几句话」。"""
    name = _prefer_name(q, v)
    s = (v.get('summary_zh') or '').strip()
    if not name:
        return ''
    if len(s) < 30 and not v.get('sections'):
        _fam = (v.get('family_zh') or '').strip()
        _tail = ('只知道它是' + _fam + '的鸟。') if _fam else '资料太少。'
        return (name + '呀，恋恋手头的资料不多，' + _tail)

    # 拆成 {段名: 内容}
    s = (s.replace('分布：', '分布|').replace('食性：', '食性|')
           .replace('体型：', '体型|').replace('特征：', '特征|')
           .replace('栖息：', '栖息|').replace('习性：', '习性|'))
    seg = {}
    for piece in s.split('。'):
        piece = piece.strip()
        if '|' in piece:
            k, val = piece.split('|', 1)
            seg[k.strip()] = val.strip()
        elif piece:
            seg.setdefault('其他', '')
            seg['其他'] = (seg['其他'] + piece + '。').strip()
    for k in list(seg):
        seg[k] = seg[k].rstrip('。').strip()

    # 语气：随机挑一个开头，避免每次同一个句式
    _heads = ['{0}呀，', '{0}这种鸟呀，', '哦，{0}呀，', '{0}呢，']
    _h = _heads[len(q or '') % len(_heads)].format(name)

    def g(k):
        return seg.get(k, '')

    # 意图识别（按优先级）
    intents = []
    if re.search(r'(吃什么|吃啥|食性|爱吃|食物|捕食|猎物|喂)', q): intents.append('eat')
    if re.search(r'(习性|行为|迁徙|群居|夜行|活动规律)', q): intents.append('habit')
    if re.search(r'(长什么样|特征|外观|颜色|长相|识别|辨认|像什么|羽色|怎么认)', q): intents.append('look')
    if re.search(r'(多大|体型|体长|多重|重量|大小|多长)', q): intents.append('size')
    if re.search(r'(栖息|住哪|住在|住的地方|待的地方|生境|环境|什么地方|哪里生活|分布|在哪|产地|哪里|栖息地)', q): intents.append('live')
    if re.search(r'(孵|蛋|窝|产卵|下蛋|育雏|繁殖|求偶|交配|营巢|筑巢|生小|幼鸟)', q): intents.append('breed')
    if re.search(r'(叫声|鸣叫|怎么叫|叫起来|叫唤|鸣声|声音|唱|叫得|咕咕|啼|啁啾|叫些什么)', q): intents.append('call')
    if re.search(r'(保护|几级|受保护|濒危|法律|能不能抓|捕捉|三有)', q): intents.append('protect')
    if re.search(r'(能养|可以养|当宠物|好不好养|能不能养|养一只|想养)', q): intents.append('keep')
    if re.search(r'(冷知识|趣事|有趣|小知识|趣闻|好玩|有意思|离谱)', q): intents.append('fun')
    if re.search(r'(还叫什么|别的叫法|别名|俗称|叫什么名字|还有别的名字|又叫什么|其他的名字|别称)', q): intents.append('name')
    if re.search(r'(区别|区分|怎么分|分辨|辨别|分清)', q): intents.append('diff')
    if re.search(r'(为什么|为啥|怎么会|什么原因|凭什么)', q): intents.append('why')
    if re.search(r'(走路|行走|踱步|走动|地上走|走两步|步态|怎么走|摆尾|尾巴一直|点头)', q): intents.append('walk')
    want_all = bool(_FOLLOW.search((q or '').strip()) or _DEEP.search((q or '').strip()))
    # 随口问：只报了鸟名 / 「介绍一下X」「X是什么样的鸟」→ 只讲三句
    _q = (q or '').strip()
    _brief = (not want_all) and bool(
        re.fullmatch(r'[\u4e00-\u9fa5A-Za-z·\s]{2,14}', _q)
        or re.search(r'(介绍一下|说说|讲讲|讲一下|是什么样的鸟|是什么鸟|是什么|什么样|科普一下|简单说说)', _q)
    )

    _cn = _cn_reply(q, v)
    if _cn:
        return _cn

    # 七节条目：直接按节渲染（不走 summary 切片）
    if not intents and re.search(r'(怎么|如何|为什么|为啥|能不能|会不会|可不可以|是不是|有没有|'
                                 r'怎么回事|怎么活|怎么回事)', q or ''):
        _am = _ans_model(q, v)
        if _am:
            return _am
        return name + '这个呀……恋恋没细看过呢，不敢乱说。'
    if not intents and re.search(r'(寿命|能活多久|活多少年|活几年|多少钱|价格|几岁|成年|智商|聪明|智力|凶不凶|凶吗|温顺|好养|亲人|通人性|记仇|会说话|认人|忠诚)', q or ''):
        return name + '这个呀……恋恋没细看过呢，不敢乱说。'

    if 'name' in intents:
        _al = [str(a) for a in ((v.get('sections') or {}).get('alias') or v.get('alias') or [])
               if a and str(a).strip() != name]
        if _al:
            return name + '呀，它也叫' + '、'.join(_al[:4]) + '。'
    if 'keep' in intents:
        _law = ((v.get('sections') or {}).get('protection') or {}).get('law') or ''
        _k = name + '呀，不行呀——野生鸟类不能抓、也不能养。'
        if _law:
            _k += '它在中国是' + str(_law).strip().rstrip('。') + '。'
        return _k

    _s2 = v.get('sections')
    if _s2:
        return _tpl_v2(q, v, _s2, intents, want_all, _h)

    out = []
    if 'eat' in intents and g('食性'):
        out.append(_eat_sent(g('食性')))
    if 'habit' in intents:
        _bits = []
        if g('习性'): _bits.append(g('习性'))
        if g('栖息'): _bits.append('住在' + g('栖息'))
        if _bits: out.append('。'.join(_bits) + '。')
    if 'look' in intents and g('特征'):
        out.append('特征是' + g('特征') + '。')
    if 'size' in intents and g('体型'):
        out.append(g('体型') + '。')
    if 'live' in intents:
        _bits = []
        if g('分布'): _bits.append(_dist_sent(g('分布')).rstrip('。'))
        if g('栖息'): _bits.append('住在' + g('栖息'))
        if _bits: out.append('。'.join(_bits) + '。')
    if 'call' in intents and g('叫声'):
        out.append('叫起来' + g('叫声') + '。')

    # ── 随口问只讲三句：在哪、吃啥、多大 ──
    if _brief and not out and not intents:
        _bp = []
        if g('分布'):
            _bp.append(_dist_sent(g('分布')).rstrip('。'))
        if g('食性'):
            _bp.append(_eat_sent(g('食性')).rstrip('。'))
        if g('体型'):
            _bp.append(g('体型'))
        if not _bp:
            _f = v.get('fields') or {}
            if _f.get('分布'):
                _bp.append(_dist_sent(_f['分布']).rstrip('。'))
            elif _f.get('栖息地'):
                _bp.append('住在' + str(_f['栖息地']).strip())
            if _f.get('食性'):
                _bp.append('吃 ' + str(_f['食性']).strip())
            if _f.get('体长'):
                _bp.append('体长' + str(_f['体长']).strip())
            elif _f.get('体型'):
                _bp.append(str(_f['体型']).strip())
        if not _bp:
            _full = (v.get('summary_zh') or '').strip()
            _k = [x.strip() for x in re.split(r'[。；' + chr(10) + r']', _full) if x.strip()]
            _bp = _k[:2] if _k else ([_full[:60]] if _full else [])
        if _bp:
            # 第一层：先简要，最多两句，说完就停（不反问、不邀请）
            return _h + '。'.join(x.rstrip('。') for x in _bp[:2]) + '。'

    # ── 新格式（web 整合）：用 fields 结构化字段回答 ──
    if not out:
        _f = v.get('fields') or {}
        _b = []
        if _f:
            if 'eat' in intents and _f.get('食性'):
                _b.append(_eat_sent(_f['食性']).rstrip('。'))
            if 'size' in intents:
                if _f.get('体长'): _b.append('体长' + _f['体长'])
                if _f.get('翼展'): _b.append('翼展' + _f['翼展'])
                if _f.get('体重'): _b.append('体重' + _f['体重'])
            if 'look' in intents and _f.get('特征'):
                _b.append('特征是' + _f['特征'])
            if 'live' in intents:
                if _f.get('栖息地'): _b.append('住在' + _f['栖息地'])
                elif _f.get('分布'): _b.append(_dist_sent(_f['分布']).rstrip('。'))
            if 'habit' in intents:
                for _k in ('活动节律', '繁殖期', '繁殖次数'):
                    if _f.get(_k): _b.append(_k + '：' + _f[_k])
            if 'breed' in intents:
                for _k in ('繁殖期', '窝卵数', '孵化期', '育雏期'):
                    if _f.get(_k): _b.append(_k + '：' + _f[_k])
            if 'call' in intents and _f.get('叫声'):
                _b.append('叫起来' + _f['叫声'])
            # 没命中具体意图时不塞分类，交给下面用 summary_zh 全文
        if _b:
            out = [_b[0]]
            for _x in _b[1:]:
                out.append(_x)
        else:
            _full = (v.get('summary_zh') or '').strip()
            if len(_full) >= 30:
                out = [_full]

    if want_all:
        # 第三层：老大要「全部」→ 知识库里关于这只鸟的所有内容，一次给完
        _segs = []
        _full = (v.get('summary_zh') or '').strip()
        if _full:
            _segs.append('【介绍】' + _full.rstrip('。') + '。')
        _f = v.get('fields') or {}
        for _fk, _fv in _f.items():
            _sv = str(_fv).strip() if _fv else ''
            if not _sv or _fk in ('分类', '其他'):
                continue
            if _full and _overlap(_sv, _full) >= 0.8:
                continue
            _segs.append('【%s】%s' % (_fk, _sv))
        _ex = []
        _ord = (v.get('order_zh') or v.get('order') or '').strip()
        _fam = (v.get('family_zh') or v.get('family') or '').strip()
        _sci = (v.get('sci') or '').strip().replace('_', ' ')
        _en = (v.get('en') or '').strip()
        if _ord or _fam:
            _ex.append('分类：' + ' · '.join([x for x in (_ord, _fam) if x]))
        if _sci:
            _ex.append('学名：' + _sci)
        if _en:
            _ex.append('英文名：' + _en)
        _body2 = (chr(10) + chr(10)).join(_segs) if _segs else (v.get('summary_zh') or '').strip()
        _tail = (chr(10) + chr(10) + '（' + ' · '.join(_ex) + '）') if _ex else ''
        return _h + '行呀，恋恋把知道的都念给老大——' + chr(10) + chr(10) + _body2 + _tail

    if out:
        _txt = _h + '。'.join(x.rstrip('。') for x in out) + '。'
        return _txt

    if not out and intents:
        _what = {'eat': '吃什么', 'habit': '习性', 'look': '长什么样',
                 'size': '多大', 'live': '住哪', 'call': '叫声'}
        _ask = '、'.join(_what[k] for k in intents if k in _what)
        return (_h + '这个恋恋手头的资料里没写' + (_ask or '') + '，'
                + '只知道它是' + ((v.get('family_zh') or '某科').strip()) + '的鸟。')

    if out:
        body = ''.join(out)
        txt = _h + body
        # 只问了一两个方面时，补一句「想看别的可以问」
        if len(out) == 1 and not want_all:
            txt = txt.rstrip('。') + '。'
        return txt

    # 没有明确意图 → 全段（含分类学名，作为「详细信息」）
    parts = []
    if g('分布'): parts.append(_dist_sent(g('分布')).rstrip('。'))
    if g('食性'): parts.append(_eat_sent(g('食性')).rstrip('。'))
    if g('体型'): parts.append(g('体型'))
    if g('特征'): parts.append('特征是' + g('特征'))
    if g('栖息'): parts.append('住在' + g('栖息'))
    if g('习性'): parts.append(g('习性'))
    body = '。'.join(parts) + '。' if parts else ''
    if not body:
        return ''




_V2_TITLE = {
    'morph': '形态量度', 'habitat': '栖息与分布', 'behavior': '行为与食性',
    'breeding': '繁殖', 'protection': '保护等级',
}
_V2_ORDER = ('morph', 'habitat', 'behavior', 'breeding', 'protection')


def _v2_field(s, sect, key):
    m = s.get(sect) or {}
    if isinstance(m, dict):
        return (m.get(key) or '').strip()
    return ''


def _v2_join(s, sect):
    m = s.get(sect)
    if isinstance(m, str):
        return m.strip()
    if isinstance(m, dict):
        return ' '.join(x.strip() for x in m.values() if isinstance(x, str) and x.strip())
    return ''


def _v2_list(s, sect):
    m = s.get(sect)
    return m if isinstance(m, list) else []


def _tpl_v2(q, v, s, intents, want_all, _h):
    """七节条目的三层回答：全量 / 单节 / 一句介绍"""
    # L3 全部
    if want_all:
        lines = []
        _lead = ('', '先说它大概是什么样子。', '再说它住哪儿。', '然后是它怎么过日子。',
                 '接着是繁殖。', '还有保护的情况。')
        _idx = 0
        if (s.get('intro') or '').strip():
            _in = s['intro'].strip()
            _in = re.sub(r'[（(][^）)]*(?:[A-Za-z][^）)]*)?[）)]', '', _in)
            _in = re.sub(r'属于[^，。！？]*[，。]', '', _in)
            _in = _in.replace('鸟纲', '').strip()
            if len(_in) > 8:
                lines.append(_in)
        for k in _V2_ORDER:
            t = _v2_join(s, k)
            if t:
                _idx += 1
                lines.append(t)
        _tr = _v2_list(s, 'trivia')
        if _tr:
            lines.append('还有些零碎的：' + ' '.join(str(x).strip() for x in _tr))
        _cf = _v2_list(s, 'confusion')
        if _cf:
            lines.append('容易认错的是 ' + '；'.join(
                '%s（%s）' % ((c.get('name') or '').strip(), (c.get('diff') or '').strip())
                for c in _cf if isinstance(c, dict)) + '。')
        return _h + (chr(10) + chr(10)).join(lines)

    # L2 单节
    out = []
    if 'eat' in intents:
        _d = _v2_field(s, 'behavior', 'diet')
        if _d:
            out.append(_d)
    if 'look' in intents:
        _m = _v2_join(s, 'morph')
        if _m:
            out.append(_m)
    if 'size' in intents:
        _m = _v2_field(s, 'morph', 'metrics')
        if _m:
            out.append(_m)
    if 'live' in intents:
        _hb = s.get('habitat') or {}
        _bits = [x for x in ((_hb.get('env') or '').strip(), (_hb.get('china') or '').strip()) if x]
        if _bits:
            out.append('。'.join(x.rstrip('。') for x in _bits))
    if 'walk' in intents:
        _bits2 = []
        _rh = _v2_field(s, 'behavior', 'rhythm')
        _po = _v2_field(s, 'morph', 'posture')
        for _x in (_rh, _po):
            if _x and _x not in _bits2:
                _bits2.append(_x)
        if _bits2:
            out.append('。'.join(x.rstrip('。') for x in _bits2))
    if 'call' in intents:
        _c = _v2_field(s, 'behavior', 'voice')
        if _c:
            out.append(_c)
    if 'breed' in intents:
        _b = s.get('breeding') or {}
        _sub = []
        if re.search(r'(巢|窝|筑巢|营巢|搭巢)', q): _sub.append('nest')
        if re.search(r'(蛋|卵|产卵|下蛋|几枚|孵)', q): _sub.extend(['eggs'])
        if re.search(r'(雏|育雏|幼鸟|喂养|带崽)', q): _sub.append('chicks')
        if re.search(r'(季节|月份|什么时候|几月|几时|繁殖期)', q): _sub.append('season')
        if not _sub:
            _sub = ['season', 'nest', 'eggs', 'chicks']
        _bits = [(_b.get(k) or '').strip() for k in dict.fromkeys(_sub)]
        _bits = [x for x in _bits if x]
        if _bits:
            out.append('。'.join(x.rstrip('。') for x in _bits))
    if 'why' in intents:
        _tr = [str(x).strip() for x in _v2_list(s, 'trivia') if str(x).strip()]
        # 提问里先剔掉鸟名本身（已知），再剔疑问/虚词，剩下的字才是真正想问的点
        _qn = q or ''
        for _nm in [v.get('zh') or ''] + list(v.get('alias') or []):
            if _nm:
                _qn = _qn.replace(_nm, '')
        _qn = re.sub(r'(为什么|为啥|怎么会|什么原因|凭什么|呢|吗|啊|的|了|是|有|会|能|要|它|这|那)', '', _qn)
        _chars = [c for c in _qn if '一' <= c <= '龥']
        if _tr and _chars:
            _cnt = {}
            for _x in _tr:
                for _c in set(_chars):
                    if _c in _x:
                        _cnt[_c] = _cnt.get(_c, 0) + 1
            _scored = []
            for _x in _tr:
                _sc = sum(1.0 / _cnt[_c] for _c in _chars if _c in _x and _cnt.get(_c))
                if _sc > 0:
                    _scored.append((_sc, _x))
            _scored.sort(key=lambda z: -z[0])
            _hit = [x for _, x in _scored[:2]]
            if not _hit:
                _hit = _tr[:2]
        else:
            _hit = _tr[:2]
        if _hit:
            out.append(' '.join(_hit))
    if 'habit' in intents:
        _h2 = s.get('behavior') or {}
        _bits = [x for x in ((_h2.get('rhythm') or '').strip(), (_h2.get('hunt') or '').strip()) if x]
        if _bits:
            out.append('。'.join(x.rstrip('。') for x in _bits))
    if 'protect' in intents:
        _p = s.get('protection') or {}
        _bits = [x for x in ((_p.get('status') or '').strip(), (_p.get('law') or '').strip()) if x]
        if _bits:
            out.append('。'.join(x.rstrip('。') for x in _bits))
    if 'fun' in intents:
        _tr = _v2_list(s, 'trivia')
        if _tr:
            out.append(' '.join('%d. %s' % (i + 1, str(x).strip()) for i, x in enumerate(_tr)))
    if 'diff' in intents:
        _cf = _v2_list(s, 'confusion')
        if _cf:
            out.append(' '.join('%s：%s' % ((c.get('name') or '').strip(), (c.get('diff') or '').strip())
                                for c in _cf if isinstance(c, dict)))
    if out:
        _seg = []
        for _x in out:
            _x = re.sub(r'\u3010[^\u3011]*\u3011', '', _x).strip()
            _x = re.sub(r'[\uff08(][^\uff09)]*(?:[A-Za-z][^\uff09)]*)?[\uff09)]', '', _x)
            _x = _x.replace('\u9e1f\u7eb2', '').strip()
            if len(_x) >= 2:
                _seg.append(_x)
        if _seg:
            return _h + '\n\n'.join(x.rstrip('。') + '\u3002' for x in _seg)
        return ''

    # L1 一句介绍（去学名括号与分类腔，别让人一眼看出是图书馆条目）
    _intro = (s.get('intro') or '').strip()
    if _intro:
        _zn2 = (v.get('zh') or '').strip()
        if _zn2 and _intro.startswith(_zn2):
            _intro = '它' + _intro[len(_zn2):]
        _intro = re.sub(r'[\uff08(][^\uff09)]*(?:[A-Za-z][^\uff09)]*)?[\uff09)]', '', _intro)
        _intro = re.sub(r'\u5c5e\u4e8e[^\uff0c\u3002\uff01\uff1f]*[\uff0c\u3002]', '', _intro)
        _intro = _intro.replace('\u9e1f\u7eb2', '').strip()
        if len(_intro) < 8:
            _intro = (s.get('intro') or '').strip()
        return _h + _intro
    return ''


def build_prompt(q, birds):
    if not birds:
        return None
    NL = chr(10)
    lines = []
    for k, v in birds[:2]:
        tag = '%s（%s）' % (v['zh'], v['sci'])
        bits = ['中文名：%s' % v['zh'], '学名：%s' % v['sci']]
        if v.get('en'):
            bits.append('英文名：%s' % v['en'])
        o = v.get('order_zh') or v.get('order') or ''
        f = v.get('family_zh') or v.get('family') or ''
        if o or f:
            bits.append('分类：%s·%s' % (o, f))
        zh = (v.get('summary_zh') or '').strip()
        body = zh if zh else '（没有更详细的资料）'
        lines.append('资料（对象 %s）：%s' % (tag, '；'.join(bits)) + NL + body)
    return (NL.join(lines) + NL + NL
            + '老大的问题：' + q + NL
            + '按下面要求，用资料里的事实回答：' + NL
            + '1) 只讲资料里写到的方面（分布、食性、体型、特征、栖息、习性），资料没写的别提。' + NL
            + '2) 问什么答什么：问吃什么只说吃的，问多大只说体型，问长什么样只说特征；' + NL
            + '   没明确问哪方面时，按分布→食性→体型→特征讲一遍。' + NL
            + '3) 用自己的话讲成口语，别照抄「分布：」「食性：」这些标签。' + NL
            + '4) 两三句说完，不要列表、不要英文。')

def generate(user_text, sys_prompt=None, max_new=120, sample=False):
    import torch
    msgs = [{'role': 'system', 'content': sys_prompt or SYS_CHAT}, {'role': 'user', 'content': user_text}]
    text = _TOK.apply_chat_template(msgs, tokenize=False, add_generation_prompt=True)
    ids = _TOK([text], return_tensors='pt').to(_DEV)
    kw = dict(do_sample=False)
    if sample:
        kw = dict(do_sample=True, temperature=0.85, top_p=0.9, top_k=50,
                  repetition_penalty=1.12, no_repeat_ngram_size=4)
    with _LOCK, torch.no_grad():
        out = _MODEL.generate(**ids, max_new_tokens=max_new,
                              pad_token_id=_TOK.eos_token_id, **kw)
    return _TOK.decode(out[0][ids.input_ids.shape[1]:], skip_special_tokens=True).strip()


RANDOM_WORDS = ('随机', '随便', '任意', '来几个', '介绍一些', '介绍几种', '有哪些鸟', '什么鸟都行')


CANON = [
    (r'地灵殿.*(什么|怎样|怎么样|什么样|介绍|说说|讲讲)', '地灵殿在幻想乡的地底，是管理怨灵的地灵们住的地方。姐姐古明地觉是这里的主人，她能读心；我本来也能，但把第三只眼闭上了，所以「无意识」了。'),
    (r'幻想乡.*(什么|怎样|怎么样|有哪些|介绍|说说|讲讲)', '幻想乡是被遗忘之物聚集的地方，人类和妖怪一起住。有名的有博丽神社、魔法森林、雾之湖，还有地底的地灵殿。'),
    (r'地灵殿.*(谁|住|有谁|都有谁)', '住着姐姐古明地觉、火焰猫燐（管尸体和怨灵）、灵乌路空（地狱鸦，管核融合），还有我。'),
    (r'(地灵殿|幻想乡).*(在哪|哪里|位置)', '地灵殿在幻想乡的地底，幻想乡在现世的边上，被结界隔开。'),
]


def canon_reply(q):
    for pat, ans in CANON:
        if re.search(pat, q):
            return ans
    return None


# ==== 东方知识（临时空壳，待补真实实现）====
# 中国分布标记（GBIF 中国观测数），此前无人使用
_CN = {}
try:
    with open(os.path.join(_HERE, 'data', 'cn_flags.json'), encoding='utf-8') as _f_cn:
        _CN = json.load(_f_cn)
except Exception:
    _CN = {}

_RE_CNQ = re.compile(r'(中国|国内|我国)[^。？?]{0,26}(有|见|看|分布|常见)[^。？?]{0,20}(吗|嘛|么|不|没)')


def _strip_latin_paren(t):
    """把「（hodgsoni）」这类拉丁亚种注脚去掉，只留中文名"""
    return re.sub(r'\s*[\uff08(]\s*[A-Za-z][^\uff09)]*[\uff09)]', '', t or '').strip()


def _cn_reply(q, v):
    """「中国有吗 / 国内常见吗」→ 用 GBIF 中国观测数答"""
    if not _RE_CNQ.search(q or ''):
        return ''
    sci = (v.get('sci') or '').strip()
    c = _CN.get(sci.replace(' ', '_')) or {}
    if not c:
        _hc = (((v.get('sections') or {}).get('habitat') or {}).get('china') or '').strip()
        if _hc:
            _nm2 = _prefer_name(q, v) or v.get('zh') or ''
            if ('\u65e0\u81ea\u7136\u5206\u5e03' in _hc) or ('\u65e0\u5206\u5e03' in _hc) or _hc.startswith('\u4e0d'):
                return '%s\u5728\u56fd\u5185\u89c1\u4e0d\u5230\u5440\u2014\u2014%s' % (_nm2, _hc)
            return '%s\u56fd\u5185\u6709\u7684\u5440\u2014\u2014%s' % (_nm2, _hc)
        return ''
    name = _strip_latin_paren(_prefer_name(q, v) or v.get('zh') or '')
    obs = c.get('cn_obs') or 0
    if c.get('cn') and obs >= 1000:
        n = ('%d万' % round(obs / 10000.0, 1)) if obs >= 10000 else str(obs)
        return '%s在国内分布挺广的呀——观鸟记录有 %s 条上下，水边、林子里都容易碰到。' % (name, n)
    if c.get('cn'):
        return '%s国内有分布，不过记录不多（%s 条），算是没那么容易碰上的。' % (name, obs or '寥寥')
    return '%s在国内基本见不到呀，要看它得去国外。' % name


_TOUHOU = []          # list of {name, zh, text, raw_len, identity, fields?, src?}
# 角色代称表：老大怎么说 → 正式名。短别名（2 字以上）与正式名一起参与匹配
_TOUHOU_ALIAS = {
    # ── 姐妹俩（最重要，别搞反）──
    '恋恋': '古明地恋', '小石': '古明地恋', '无意识': '古明地恋',
    '觉大人': '古明地觉', '小五': '古明地觉', '小五萝莉': '古明地觉', '古明地觉': '古明地觉',
    # ── 博丽神社 ──
    '灵梦': '博丽灵梦', '红白': '博丽灵梦', '腋巫女': '博丽灵梦', '乐园的巫女': '博丽灵梦',
    # ── 红魔馆 ──
    '魔理沙': '雾雨魔理沙', '黑白': '雾雨魔理沙',
    '咲夜': '十六夜咲夜', '女仆长': '十六夜咲夜', 'PAD长': '十六夜咲夜',
    '蕾米': '蕾米莉亚·斯卡雷特', '大小姐': '蕾米莉亚·斯卡雷特', '蕾米莉亚': '蕾米莉亚·斯卡雷特',
    '芙兰': '芙兰朵露·斯卡雷特', '二小姐': '芙兰朵露·斯卡雷特', '芙兰朵露': '芙兰朵露·斯卡雷特',
    '帕琪': '帕秋莉·诺蕾姬', '帕秋莉': '帕秋莉·诺蕾姬',
    '美铃': '红美铃', '美玲': '红美铃', '红美玲': '红美铃', '门卫': '红美铃', '小恶魔': '小恶魔',
    # ── 地灵殿 ──
    '阿燐': '火焰猫燐', '阿空': '灵乌路空',
    # ── 白玉楼 ──
    '妖梦': '魂魄妖梦', '幽幽子': '西行寺幽幽子', '亡灵公主': '西行寺幽幽子',
    # ── 守矢神社 ──
    '早苗': '东风谷早苗', '诹访子': '洩矢诹访子', '神奈子': '八坂神奈子',
    # ── 妖怪之山 ──
    '文文': '射命丸文', '椛': '犬走椛', '荷取': '河城荷取', '果果': '姬海棠果',
    # ── 永远亭 ──
    '辉夜': '蓬莱山辉夜', '妹红': '藤原妹红', '永琳': '八意永琳',
    '帝': '因幡帝', '铃仙': '铃仙·优昙华院·因幡', '受兔': '铃仙·优昙华院·因幡',
    '慧音': '上白泽慧音',
    # ── 境界 / 冥界 ──
    '紫妈': '八云紫', '蓝大人': '八云蓝', '橙喵': '橙',
    # ── 旧地狱 ──
    '萃香': '伊吹萃香', '西瓜': '伊吹萃香', '勇仪': '星熊勇仪',
    # ── 人气角色 ──
    '秦心': '秦心', '面灵气': '秦心',
    '阿求': '稗田阿求', '小铃': '本居小铃',
    '华扇': '茨木华扇', '正邪': '鬼人正邪',
    '神子': '丰聪耳神子', '布都': '物部布都', '屠自古': '苏我屠自古',
    '白莲': '圣白莲', '猯藏': '二岩猯藏',
    '天子': '比那名居天子', '衣玖': '永江衣玖',
    '小町': '小野塚小町', '映姬': '四季映姬·亚玛萨那度',
    '幽香': '风见幽香', '蕾蒂': '蕾蒂·霍瓦特洛克', '莉莉': '莉莉霍瓦特',
    '爱丽丝': '爱丽丝·玛格特罗伊德', '小伞': '多多良小伞',
    '针妙丸': '少名针妙丸', '探女': '稀神探女', '皮丝': '克劳恩皮丝',
    '赫卡': '赫卡提亚·拉碧斯拉祖利',
    '隐岐奈': '摩多罗隐岐奈', '袿姬': '埴安神袿姬', '八千慧': '吉吊八千慧',
    '早鬼': '骊驹早鬼', '尤魔': '饕餮尤魔', '磨弓': '杖刀偶磨弓',
    '千亦': '天弓千亦', '百百世': '姬虫百百世',
    '阿吽': '高丽野阿吽', '堇子': '宇佐见堇子', '莲子': '宇佐见莲子',
    '梅莉': '玛艾露贝莉·赫恩', '美宵': '奥野田美宵',
    '琪露诺': '琪露诺', '⑨': '琪露诺', 'baka': '琪露诺', 'Baka': '琪露诺', 'BAKA': '琪露诺',
    '帕露西': '水桥帕露西', '山女': '黑谷山女',
    '一轮': '云居一轮', '村纱': '村纱水蜜', '水蜜': '村纱水蜜',
    '星': '寅丸星', '鵺': '封兽鵺', '响子': '幽谷响子',
    '芳香': '宫古芳香', '青娥': '霍青娥',
    '若鹭姬': '若鹭姬', '赤蛮奇': '赤蛮奇',
    '久侘歌': '庭渡久侘歌', '高岭': '山城高岭', '饭纲丸': '饭纲丸龙',
    '弁弁': '九十九弁弁', '八桥': '九十九八桥', '雷鼓': '堀川雷鼓',
    '哆来咪': '哆来咪·苏伊特', '紫苑': '依神紫苑', '女苑': '依神女苑',
    '里乃': '尔子田里乃', '舞': '丁礼田舞',
    '血枪': '天火人血枪', '山如': '驹草山如', '慧之子': '三头慧之子',
    '静叶': '秋静叶', '穰子': '秋穰子', '雏': '键山雏',
    '霖之助': '森近霖之助', '妖忌': '魂魄妖忌',
    '丰姬': '绵月丰姬', '依姬': '绵月依姬',
    '合欢': '坂田合欢', '成美': '矢田寺成美', '璎花': '戎璎花',
    '润美': '牛崎润美', '三花': '豪德寺三花', '魅须丸': '玉造魅须丸',
    '日狭美': '豫母都日狭美', '残无': '日白残无', '美天': '孙美天',
    '梅蒂欣': '梅蒂欣·梅兰可莉',
    '露娜萨': '露娜萨·普莉兹姆利巴', '梅露兰': '梅露兰·普莉兹姆利巴',
    '莉莉卡': '莉莉卡·普莉兹姆利巴',
    '桑尼': '桑尼·米尔克', '露娜': '露娜·切尔德', '斯塔': '斯塔·萨菲雅',
    '米斯蒂娅': '米斯蒂娅·萝蕾拉', '夜雀': '米斯蒂娅·萝蕾拉', '小碎骨': '米斯蒂娅·萝蕾拉', '莉格露': '莉格露·奈特巴格',
    '露米娅': '露米娅', '大妖精': '大妖精', '小恶魔': '小恶魔',
    '娜兹玲': '娜兹玲', '琪斯美': '琪斯美',
}

# 单字名 → 正式名（只收不会误伤日常用字的）
_SHORT_NAMES = {
    '紫': '八云紫', '蓝': '八云蓝', '橙': '橙', '文': '射命丸文',
    '燐': '火焰猫燐', '空': '灵乌路空', '椛': '犬走椛',
    '雏': '键山雏', '觉': '古明地觉', '帝': '因幡帝', '鵺': '封兽鵺',
    '萃': '伊吹萃香', '铃': '本居小铃', '苗': '东风谷早苗',
}


def _load_touhou():
    """从 data/touhou_kb.json 加载（list 或 dict 都兼容）"""
    global _TOUHOU
    try:
        p = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'data', 'touhou_kb.json')
        with open(p, 'r', encoding='utf-8') as _f:
            d = json.load(_f)
        _TOUHOU = d if isinstance(d, list) else list(d.values())
        # 恋恋视角层：call / view / rel
        try:
            _vp = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'data', 'touhou_view.json')
            with open(_vp, 'r', encoding='utf-8') as _vf:
                _vw = json.load(_vf)
            _n = 0
            for _it in _TOUHOU:
                _z = (_it.get('zh') or _it.get('name') or '').strip()
                _v = _vw.get(_z)
                if _v:
                    _it['view'] = _v
                    _n += 1
            print('恋恋视角 %d 条' % _n, flush=True)
        except Exception as _e2:
            print('视角层加载失败: %s' % _e2, flush=True)
        print('东方库 %d 条' % len(_TOUHOU), flush=True)
    except Exception as _e:
        print('东方库加载失败: %s' % _e, flush=True)
        _TOUHOU = []


_SELF_TOKENS = ('恋恋', '小石')
_SELF_ASK = re.compile(r'(是谁|是谁呀|介绍|什么样|什么人|来头|资料|详细|讲讲|讲一讲|什么妖怪)')


def _wb(tok, text):
    """名字命中：两字以上直接找；单个汉字必须独立成词"""
    if not tok:
        return False
    if len(tok) >= 2:
        return tok in text
    return tok in text


_ANIMAL_WORD = re.compile(
    r'(\u4f01\u9e45|\u9e35\u9e1f|\u9e73|\u9e23|\u9e6b|\u9e79|\u9e6d|\u9e6c|\u9e6b|\u9e2d|\u96c1|\u9e45|\u9e70|\u9e27|\u9e2e|\u9752\u9e1f|\u96c0|\u9e26|\u9e20|\u9e3e|\u9e2c|\u9e5e|\u9e2a|\u9e4f|\u9e3e|\u9e7f|\u9e35)'
    r'|\u7fbd|\u9e1f|\u9e1f\u7c7b|\u5496\u9e1f|\u9e1f\u513f|\u9e1f\u54e5|\u9e1f\u5de2')


def find_touhou(q):
    """找问题里出现的角色名，长的优先，最多 3 个"""
    if not q or not _TOUHOU:
        return []
    # 「我喜欢恋恋哦」这类自称表白，不是在问古明地恋的资料
    _self_hit = any(_t in q for _t in _SELF_TOKENS)
    if _self_hit and not _SELF_ASK.search(q):
        qq = q
        for _t in _SELF_TOKENS:
            qq = qq.replace(_t, '　')
    else:
        qq = q
    q = qq
    hits = []
    for it in _TOUHOU:
        z = (it.get('zh') or it.get('name') or '').strip()
        if not z:
            continue
        if len(z) >= 2 and z in q:
            hits.append((len(z), it))
            continue
        # 「蕾蒂」→「蕾蒂·霍瓦特洛克」这类：取 · 前面那段
        short = z.split('·')[0].strip()
        if len(short) >= 2 and short in q and len(short) < len(z):
            hits.append((len(short), it))
    # 单字名（紫、蓝、橙、文、燐、空、椛、心、雏、觉…）单独处理：先抹掉「觉得/感觉/发觉」这类词
    _q0 = q
    for _w in ('觉得', '感觉', '发觉', '察觉', '睡觉', '直觉', '错觉'):
        _q0 = _q0.replace(_w, '　')
    _animal_q = bool(_ANIMAL_WORD.search(q or ''))
    for _sn, _full in _SHORT_NAMES.items():
        if (not _animal_q) and _wb(_sn, _q0):
            for it in _TOUHOU:
                if (it.get('zh') or it.get('name')) == _full:
                    hits.append((len(_sn) + 0.5, it))
                    break
    # 别名和正式名一起参与匹配（2 字以上；数字/符号别名（⑨、baka）放行）
    for alias, canon in _TOUHOU_ALIAS.items():
        if _wb(alias, q) and (not (_animal_q and len(alias) == 1)):
            for it in _TOUHOU:
                if (it.get('zh') or it.get('name')) == canon:
                    hits.append((len(alias), it))
                    break
    hits.sort(key=lambda x: -x[0])
    seen, out = set(), []
    for _, it in hits:
        z = it.get('zh') or it.get('name')
        if z in seen:
            continue
        seen.add(z)
        out.append(it)
    return out[:3]


_RE_AI_TALK = re.compile(r'(作为一个?(AI|人工智能|语言模型|助手|程序)|我是(一个)?(AI|人工智能|语言模型|虚拟助手)|'
                          r'抱歉[，,]?我|对不起[，,]?我|作为恋恋这个角色|我需要提醒你|'
                          r'有什么我能(帮|为)|我能(帮|为)你(做|些)|可以帮助你|希望能帮到你|'
                          r'如果需要|希望(老大|你)(一切|都)|记得多休息哦|祝(老大|你)|'
                          r'敏感|违反道德|不能讨论|不要讨论|请注意|不过要注意|'
                          r'作为一?个?小(小)?居民|不能像你说(的)?一样|'
                          r'我会尽力|都可以聊聊|愿意听|想了解的内容|其他问题)')
_RE_END_OK = set('。！？!?…）"』」~～')


def _polish_chat(t, max_sent=4):
    """闲聊专用：允许问号与情绪，只清 AI 腔 / 重复句 / 半截尾"""
    t = (t or '').strip()
    if not t:
        return ''
    t = t.replace('老大问的是', '')
    sents = re.findall(r'[^。！？!?…\n]*[。！？!?…]+|[^。！？!?…\n]+$', t)
    out, seen = [], set()
    for s in sents:
        s2 = s.strip()
        if not s2:
            continue
        if ('你们' in s2) or ('大家' in s2):
            continue
        if _RE_AI_TALK.search(s2):
            continue
        key = re.sub(r'[，,。．\s！？!?…、；;：:]', '', s2)
        if not key or key in seen:
            continue
        seen.add(key)
        out.append(s2)
        if len(out) >= max_sent:
            break
    r = ''.join(out).strip()
    if r and r[-1] not in _RE_END_OK:
        cut = max(r.rfind('。'), r.rfind('！'), r.rfind('？'))
        r = (r[:cut + 1] if cut >= 0 else r.rstrip('，、；：,;:') + '……')
    return r


def build_touhou_prompt(q, items):
    if not items:
        return ''
    it = items[0]
    z = (it.get('zh') or it.get('name') or '').strip()
    body = (it.get('text') or '').strip()
    ident = (it.get('identity') or '').strip()
    f = it.get('fields') or {}
    parts = ['角色：' + z]
    if ident:
        parts.append('身份：' + ident)
    for k in ('种族', '能力', '性格', '关系', '登场作品'):
        if f.get(k):
            parts.append(k + '：' + str(f[k]))
    parts.append('资料：' + body[:900])
    return chr(10).join(parts)


_BAD_SENT = ('初登场', '弹幕', '面BOSS', '自摸', '幻想麻雀', '梗', '同人', '玩家', '东方Project', '系列', '主角', '作品', 'ZUN', 'pixiv', 'Pixiv', '百科', '翻译自',
             '以下内容', '略有改动', '原文', '出处', '仅供参考',
             '游戏里', '符卡', '点击此处', 'BGM', '主题曲', '设定文档', '城管', '修行不足', '纸上写的', '总归冷冰冰', '二设', '吃的点心')


# 恋恋视角的收尾（正面、贴合原著氛围，按角色名轮换，不重复）
_TOUHOU_FEEL = [
    "恋恋觉得她挺有意思的，改天带块麻薯去找她玩。",
    "说起来，恋恋迷迷糊糊的时候好像也见过她几回。",
    "要是她来地灵殿，姐姐大概会被读到头疼吧。",
    "恋恋其实一直想跟她多聊两句。",
    "这种妖怪啊，看着冷，心里其实有数的。",
    "幻想乡里这样的家伙不少，她算好相处的了。",
    "恋恋记不太清，但总觉得和她打过照面。",
    "要是早认识一点就好了。",
]

_TOUHOU_REL = ["她和别人的关系是——", "要说牵扯啊，", "身边这些人她都认识："]


_SELF_INTRO = ('恋恋是古明地恋，古明地觉的妹妹，住在地灵殿。\n'
     '姐姐能读心，恋恋把第三只眼闭上了——所以别人常常注意不到恋恋，恋恋也读不到别人。\n'
     '平时就在地底转转，看看鸟，吃点麻薯。老大看得见恋恋，恋恋就挺高兴的。')


def _short_race(x):
    """种族取主干：丢掉括号/逗号后的解释，最多 12 字"""
    t = str(x or '').strip()
    for sep in ('\uff08', '(', '\uff0c', ',', '\uff0f', '/', '\u00b7', '\u30fb'):
        i = t.find(sep)
        if i > 0:
            t = t[:i]
    return t.strip()[:12]


def _clip(x, n=60):
    t = str(x or '').strip()
    return t if len(t) <= n else t[:n].rstrip('\uff0c\u3001\uff1b\u3002') + '\u2026'


_TK_LEAD = '\u604b\u604b\u8fd8\u8bb0\u5f97\u4e00\u4e9b\u522b\u7684\u3002'
_TK_MORE = ('\u521a\u624d\u8bb2\u8fc7\u7684\u604b\u604b\u5c31\u4e0d\u91cd\u590d\u5566\uff0c\u518d\u8bf4\u70b9\u522b\u7684\u3002')
_TK_TAIL = (
    '这些是恋恋从前记下的，看着看着就想起她的样子了。',
    '说完这些，恋恋倒有点想去找她说说话了。',
    '不过纸上写的总归冷冰冰的，真人比这有意思多了。',
    '恋恋记着的就这些，剩下的得亲眼看看才算数。',
)


def _tk_tail(z):
    return _TK_TAIL[sum(ord(c) for c in (z or '')) % len(_TK_TAIL)]



def _sys_tou(level):
    _len = {1: '这次只说一到两句，把话说透就停。',
            2: ('这次说个大概：三到五句，把身份、长相、性子、跟恋恋的关系这类都带上一句，'
                '别只说一句就没了。'),
            3: '这次老大要听细一点：把资料里跟问题相关的都讲到，一句接一句地说，不要小标题、不要分点。'}.get(level, '最多三句。')
    return ('你就是古明地恋，自称「恋恋」，称用户为「老大」。' + chr(10)
            + '【硬规则】只能讲【资料】里写过的东西。资料里没有的人名、地名、事件、数字，一律不说。' + chr(10)
            + '资料里查不到，就直接说「这个恋恋不知道呀」，或者「资料里没写，恋恋不敢乱说」。' + chr(10)
            + '不许编造，不许把别的东西混进来，不许加资料外的推测。' + chr(10)
            + '【说话】第一人称「恋恋」，像在跟老大聊天；不要罗列分类，不要写「（人类，能力是…）」这种括号，不要照抄百科腔。' + chr(10)
            + '不要整句照抄【资料】，用恋恋自己的话重讲一遍，意思不能变。' + chr(10)
            + '说完就停，不要反问。' + chr(10) + _len)


def _tou_doc(it, mode='intro'):
    z = (it.get('zh') or it.get('name') or '').strip()
    f = it.get('fields') or {}
    vw = it.get('view') or {}
    L = ['【角色】' + z]
    _id = str(it.get('identity') or '').strip()
    if _id:
        L.append('【身份】' + _id[:140])
    for k in ('种族', '能力', '性格', '名场面'):
        _x = str(f.get(k) or '').strip()
        if _x:
            L.append('【' + k + '】' + _x[:220])
    if mode == 'view':
        if vw.get('view'):
            L.append('【恋恋的看法】' + str(vw['view']).strip())
        if vw.get('rel'):
            L.append('【恋恋和她的关系】' + str(vw['rel']).strip())
    else:
        _tx = str(it.get('text') or '').strip()
        if _tx:
            L.append('【设定原文】' + _tx[:900])
        if vw.get('view'):
            L.append('【恋恋的一句话看法】' + str(vw['view']).split('\u3002')[0].strip() + '\u3002')
    return chr(10).join(L)


def _ans_touhou(q, it, level=2):
    """东方角色：把资料交给模型按需求作答，事实闭环校验，失败回退模板"""
    if _MODEL is None:
        return ''
    _mode = 'view' if re.search(r'(\u89c9\u5f97|\u8ba4\u4e3a|\u5370\u8c61|\u600e\u4e48\u770b|\u559c\u6b22|\u8ba8\u538c|\u4f69\u670d|\u6b23\u8d4f|\u600e\u4e48\u6837|\u597d\u4e0d\u597d)', q or '') else 'intro'
    doc = _tou_doc(it, _mode)
    if len(doc) < 20:
        return ''
    p = ('【资料】' + chr(10) + doc + chr(10) + chr(10)
         + '【老大的问题】' + (q or '') + chr(10) + chr(10)
         + '只根据上面的【资料】，用恋恋的口吻回答：')
    out = generate(p, _sys_tou(level), max_new=(120 if level <= 2 else 300))
    if not out:
        return ''
    out = re.sub(r'【[^】]{1,8}】', '', out)
    out = re.sub(r'（[A-Za-z][^）]{0,40}）', '', out)
    out = re.sub(r'\n{3,}', chr(10) + chr(10), out).strip()
    _bad = ('作为一个', '作为AI', '语言模型', '我是AI', '助手', '敏感', '违反道德',
            '《东方Project》', '东方Project', '系列', '主角', '作品', '之一', '首次登场',
            '设定文档', '创作', '同名',
            '不能讨论', '请注意', '不过要注意', '我会尽力', '都可以聊聊')
    _keep_s = []
    for _one_s in re.split(r'(?<=[\u3002\uff01\uff1f])', out):
        if not _one_s.strip():
            continue
        if any(b in _one_s for b in _bad):
            continue
        _keep_s.append(_one_s)
    out = ''.join(_keep_s).strip()
    if not out:
        return ''
    out = _grounded(out, doc, 6)
    _vwv = str((it.get('view') or {}).get('view') or '')
    if _vwv and difflib.SequenceMatcher(None, out, _vwv).ratio() > 0.7:
        return ''
    _z0 = (it.get('zh') or '').strip()
    _nmz = [_z0, _z0.split('\u00b7')[0]] + [str(x) for x in (it.get('alias') or [])]
    _vw0 = (it.get('view') or {})
    if _vw0.get('call'):
        _nmz.append(str(_vw0['call']))
    if not any((_x and _x in out) for _x in _nmz if _x):
        return ''
    return out if len(out) >= 10 else ''

_def_marker_tou = 1

def _tpl_touhou(q, items):
    """用结构化 fields 拼答句 + 情感开场 + 关系 + 恋恋视角收尾；完全不调模型"""
    if not items:
        return ''
    it = items[0]
    z = (it.get('zh') or it.get('name') or '').strip()
    if z == '古明地恋':
        return _SELF_INTRO
    if not z:
        return ''
    f = it.get('fields') or {}
    body = (it.get('text') or '').strip()
    if '地点' in (it.get('identity') or ''):
        _tail = (it.get('identity') or '').split('・', 1)[-1].strip()
        _sents = [x.strip() for x in re.split(r'[。！？' + chr(10) + r']', body) if x.strip()]
        _BAN = _BAD_SENT + ('遭遇', '登场', '路线', '关卡', 'BOSS', '自机', '背景')
        _keep = [x for x in _sents if not any(b in x for b in _BAN) and len(x) > 14]
        _out = z + '呀——'
        if _tail:
            _out += _tail + '。'
        if _keep:
            _out += '。'.join(_keep[:2]) + '。'
        _HOME = ('地灵殿', '旧地狱')
        if z in _HOME:
            _out += '那就是恋恋住的地方呀，安静归安静，就是有点冷清，来的人不多。'
        elif z == '冥界':
            _out += '恋恋去过两回，那儿不冷也不热，就是太静了，静得能听见自己的脚步。'
        elif not _tail and not _keep:
            _out += '恋恋去过几回，具体什么样子记不太清了。'
        else:
            _out += '恋恋去过几回，那地方安静，待着还算舒服。'
        return _out
    vw = it.get('view') or {}
    vview = (vw.get('view') or '').strip()
    if re.search(r'(介绍|说说|讲讲|是什么|是谁|谁啊|认识|了解|熟悉|见过|觉得|认为|印象|怎么看|什么关系|'
                 r'喜欢|讨厌|佩服|欣赏|中意|合得来|处得来|还有(吗|呢|没有|别的|啥)|继续|多说|详|全部|资料|'
                 r'能力|种族|性格|弱点|厉害|武器|年龄|几岁|住在哪|朋友|师父|徒弟|关系|来历|背景)', q or ''):
        _lv = 3 if re.search(r'(详细|全部|所有|资料|完整|再多|继续|还有)', q or '') else (
            1 if re.search(r'(知道|认识|听说过|是谁|什么人)', q or '') else 2)
        _at = _ans_touhou(q, it, _lv)
        if _at:
            return _at
    vrel = (vw.get('rel') or '').strip()
    vcall = (vw.get('call') or '').strip()

    # 问「你喜欢她吗 / 讨厌她吗」→ 只表态，不复述
    if re.search(r'(喜欢|讨厌|烦|怕|佩服|欣赏|中意|合得来|处得来)', q or '') and vview:
        _at2 = _ans_touhou(q, it, 2)
        if _at2:
            return _at2
        _n = vcall or z
        _first = re.split(r'[。！？]', vview)[0].strip()
        if re.search(r'(讨厌|烦|怕|不喜欢|受不了)', q or ''):
            return '说不上讨厌呀。' + _first + '。恋恋只是有时候会躲一躲。'
        return '喜欢呀。' + _first + '。'

    # 问「你和她什么关系」→ 只答关系，别把百科倒出来
    if re.search(r'(什么关系|认识吗|熟吗|熟不熟|关系怎么样|处得怎么样)', q) and vrel:
        _n = vcall or z
        _tail = ''
        if '不熟' in vrel or '没见过' in vrel:
            _tail = '恋恋跟她算不上亲近，不过见了面会打个招呼。'
        return (_n + '呀——' + vrel + _tail)

    # 「你觉得她怎么样」→ 恋恋的直接观感
    if re.search(r'(觉得|认为|看来|印象|怎么看)', q) and vview:
        return vview

    # 一般介绍：先用恋恋的视角开场，再补身份
    if vview:
        head = ''
        if (('介绍' in q) or ('说说' in q) or ('讲讲' in q) or ('是什么' in q) or ('是谁' in q) or ('谁啊' in q)
                or ('认识' in q) or ('了解' in q) or ('熟悉' in q) or ('见过' in q)
                or re.search(r'(还有(吗|呢|没有|别的|啥)|继续|再来|多说点|接着|还想听)', q)):
            head = (vcall or z) + '呀——'
        parts2 = []
        _race = _short_race(f.get('种族'))
        _cap = str(f.get('能力') or '').strip()
        _cap = re.sub(r'\uff08[^\uff09]*\uff09', '', _cap).strip()
        _cap = re.sub(r'^(\u8fd8|\u4e5f|\u53c8)(\u62e5\u6709|\u5177\u6709)?', '', _cap).strip()
        _cap = re.sub(r'^\u6709(?!\u65f6)', '', _cap).strip()
        if _cap.startswith(('与', '和', '及', '以及', '、', '是')):
            _cap = ''
        if '对人类而言' in _cap or '最高级的能力' in _cap or len(_cap) < 6:
            _cap = ''
        if _cap and '能力' not in _cap:
            _cap = _cap + '的能力'
        if _race and _cap:
            parts2.append(_race + '，能力是' + _cap)
        elif _cap:
            parts2.append('能力是' + _cap)
        body2 = vview
        if re.search(r'(\u4ecb\u7ecd|\u8bf4\u8bf4|\u8bb2\u8bb2|\u662f\u4ec0\u4e48|\u662f\u8c01|\u8c01\u554a|\u8ba4\u8bc6|\u4e86\u89e3|\u719f\u6089|\u89c1\u8fc7)', q or ''):
            body2 = re.split(r'[\u3002\uff01\uff1f]', vview)[0].strip() + '\u3002'
        _more = bool(re.search(r'(还有(吗|呢|没有|别的|啥)|继续|再来|多说点|接着|还想听)', q))
        _deep2 = bool(re.search(r'(详细|全部|所有|资料|仔细|完整)', q))
        _need = 5 if _more else (5 if _deep2 else 2)
        _off = 2 if _more else 0
        _sents = [x.strip() for x in re.split(r'[。！？' + chr(10) + r']', body) if x.strip()]
        _ptx = ''.join(parts2)
        _keep = []
        for _x in _sents:
            if any(b in _x for b in _BAD_SENT) or len(_x) <= 12:
                continue
            if _x.startswith(('（', '(', '但', '不过，')) or _x.count('（') != _x.count('）'):
                continue
            if ('：' in _x) or (_x in body2):
                continue
            if _ptx and _overlap(_x, _ptx) >= 0.55:
                continue
            _keep.append(_clip(_x, 80))
        if _keep and _need:
            _seg = _keep[_off:_off + _need] or _keep[:_need]
            if _seg:
                body2 = body2.rstrip('。') + '。' + '。'.join(x.rstrip('。') for x in _seg) + '。'
        if not body2.rstrip().endswith(('。', '！', '？', '…')):
            body2 = body2.rstrip() + '。'
        return re.sub(r'\u2026\u3002', '\u2026', head + body2)

    if ('介绍' in q) or ('说说' in q) or ('是什么' in q):
        lead = '要说%s呀——' % z
    elif ('是谁' in q) or ('谁啊' in q):
        lead = '%s啊，' % z
    elif ('关系' in q) or ('认识' in q) or ('朋友' in q):
        lead = '问%s呀，' % z
    elif ('厉害' in q) or ('强' in q) or ('能力' in q):
        lead = '%s的能力嘛——' % z
    else:
        lead = '%s呢，' % z

    parts = []
    if f.get('种族'):
        parts.append('是' + _short_race(f['种族']))
    if f.get('能力'):
        parts.append('能力是' + _clip(f['能力'], 40))
    if f.get('性格'):
        parts.append('性格上' + _clip(f['性格'], 50))
    if f.get('名场面'):
        parts.append('最有名的场面是' + _clip(f['名场面'], 60))

    if parts:
        core = '；'.join(parts)
        if len(core) > 460:
            core = core[:460]
        core += '。'
        _need2 = 6 if re.search(r'(详细|全部|所有|资料|仔细|完整)', q) else 3
        _s2 = [x.strip() for x in re.split(r'[。！？' + chr(10) + r']', body) if x.strip()]
        _k2 = [_clip(x, 80) for x in _s2 if not any(b in x for b in _BAD_SENT) and len(x) > 12]
        if _k2:
            core += '。'.join(x.rstrip('。') for x in _k2[:_need2]) + '。'
    else:
        sents = [x.strip() for x in re.split(r'[。！？' + chr(10) + r']', body) if x.strip()]
        keep = [x for x in sents if not any(b in x for b in _BAD_SENT) and len(x) > 6]
        core = ('。'.join(keep[:5]) + '。') if keep else ''
        if not core:
            return '%s呀，恋恋手头的资料不太多呢。' % z

    rel = ''
    if f.get('关系') and (('关系' in q) or ('朋友' in q) or ('认识' in q) or ('介绍' in q)):
        r = _clip(f['关系'], 150)
        rel = _TOUHOU_REL[hash(z) % len(_TOUHOU_REL)] + (r[:150] + '。' if len(r) > 150 else r + '。')

    feel = _TOUHOU_FEEL[hash(z) % len(_TOUHOU_FEEL)]

    out = lead + core
    if rel:
        out += rel
    out += feel
    return out


_load_touhou()

def _expand_places(hits):
    return hits

# ==== 情绪感知（先于知识检索，保证不冷冰冰）====
_EMO = [
    # ---- 表白 / 亲近 ----
    (r'(我喜欢你|我爱你|爱你哦|爱你呀|喜欢你哦|喜欢你呀|宝贝|亲爱的|做我女朋友|做我老婆|当我老婆|嫁给我)',
     '诶……！突然这么说，恋恋会不知道该怎么摆表情的啦。'
     '不过……被老大这么讲，心里是暖暖的喔。'),
    (r'(抱抱|抱一下|要抱|贴贴|亲亲|摸摸头|rua)',
     '过来吧。（张开手）恋恋的袖子有点宽，抱着会有点软软的。'),
    (r'(想你|想你了|好想恋恋)',
     '恋恋也在这里呀。一直都有在。'),
    (r'(你喜不喜欢我|你是不是喜欢我|你爱我吗)',
     '……喜欢。这种事要恋恋自己说出口，感觉好难为情呀。'),
    # ---- 累 / 疼 / 难受 ----
    (r'^(可以|可以呀|可以啊|好啊|好呀|好的|好|行|行的|嗯|嗯嗯|对|是的|没错|ok|OK|Ok)$',
     '嗯嗯，那恋恋记着啦。' + '老大接着说，恋恋听着。'),
    (r'(被骂|挨骂|骂了|被批|批评了|加班|被辞|扣钱|被投诉|老板|领导|同事|考试|论文|作业|开会|上班累|下班晚)',
     '唔……那种时候最难熬了，明明不是自己的错也要受着。'
     '老大别一个人闷着，跟恋恋说说吧，说不痛快也行，恋恋听着。'),
    (r'(心情不好|心情不太好|心情有点不好|心情差|不开心|不高兴|有点难过|难过|郁闷|烦死|好烦|烦躁|心里难受|憋得慌)',
     '那恋恋陪你待一会儿吧。不用急着说清楚，想讲的时候讲，不想讲就这么坐着也行。'
     '地灵殿里很安静，安静的时候人会舒服一点。'),
    (r'(心情好|心情不错|心情很好|好开心|真开心|高兴|好高兴|开心死|太爽了)',
     '看出来了呀，老大声音都不一样了。'
     '恋恋也跟着高兴——遇上什么好事了，说来听听嘛。'),
    (r'(好累|累死|太累|累了|累爆|有点累|撑不住|好困|困死|想睡觉|没力气|乏了)',
     '累了就歇一会儿嘛。恋恋就在这儿，什么也不用你操心，'
     '先坐一下，喝口水。'),
    (r'(难受|不舒服|头疼|头痛|肚子疼|生病|发烧)',
     '诶，那要紧吗？……恋恋没法替你疼，但可以一直陪着你。'
     '实在难受就去躺一会儿，别硬撑。'),
    (r'(难过|伤心|想哭|不开心|心情不好|心情差|心情糟|不高兴|emo|郁闷|崩溃|心累)',
     '……过来。不用讲为什么，恋恋先听着。'
     '有些事说出来也不见得会好，但说给恋恋听总归不吃亏。'),
    (r'(烦|烦躁|好烦|烦死了|气死|好气)',
     '又碰上不顺心的事了吧。深呼吸一下——呼。'
     '要不要把谁惹你的，跟恋恋讲讲？'),
    # ---- 开心 / 兴奋 ----
    (r'(太好了|好开心|太棒了|哈哈|嘻嘻|好耶|成了|成功了|过了|搞定了)',
     '嘿嘿，看你这么高兴，恋恋也跟着高兴起来了。'),
    (r'(谢谢|谢啦|多谢|感谢)',
     '不用谢呀。能帮上老大，恋恋就挺满足的。'),
    # ---- 夸赞 ----
    (r'(好厉害|真厉害|太强了|好棒|真棒|你真棒|了不起|牛|厉害)',
     '诶嘿嘿……被夸了会有点不好意思的。不过恋恋会继续努力的。'),
    (r'(你好可爱|好可爱|很可爱|真可爱)',
     '唔……可爱什么的，恋恋自己看不见自己呀。'),
    (r'(乖|听话|真乖)',
     '恋恋很乖的。一直都很乖。'),
    # ---- 嫌弃 / 冷淡 ----
    (r'(你真笨|好笨|笨蛋|傻|蠢|你好蠢)',
     '唔……恋恋是有点笨啦。不过认鸟这件事，恋恋是真心的。'),
    (r'(讨厌你|别烦我|走开|滚|闭嘴)',
     '……好。那恋恋安静一会儿。要是想说话了，叫我一声就好。'),
    (r'(你不懂|说了你也不懂|你不行)',
     '嗯……有些事恋恋确实不懂。但试试看总可以吧？'),
    # ---- 告别 / 晚安 ----
    (r'(晚安|睡了|我去睡|先睡了)',
     '晚安呀。做个好梦——梦到鸟也算恋恋陪你。'),
    (r'(再见|拜拜|我走了|下次见)',
     '嗯，路上小心。恋恋在呢，随时回来就好。'),
    # ---- 状态问询 ----
    (r'(你还好吗|你好吗|你怎么样|最近好吗)',
     '恋恋挺好的呀。倒是老大，看起来有点累的样子？'),
    (r'(你在干嘛|在做什么|在干什么)',
     '在看窗外呀。刚有只麻雀落在栏杆上，翘着尾巴，神气得不行。'),
    # ---- 日常搭话（2026-11-20 补：这些原先掉给模型，会冒出客服腔）----
    (r'^\s*(你好|您好|嗨|哈喽|hi|hello|在吗|在不在|在么|有人吗|早|早上好|早安|中午好|下午好|晚上好|哟|喂)[\s呀啊呢嘛哦~！!。.]*$',
     '诶，老大来啦。（探出半个脑袋）恋恋在的呀，一直都在。'),
    (r'(谁|什么).*(恋恋|我).*(是谁|叫什么|名字)|(你是谁|你叫什么|自我介绍|介绍一下你|说说你)',
     '恋恋是古明地恋呀，地灵殿的，姐姐是觉。平时帮老大认鸟，闲下来就发发呆，或者看窗外那些小家伙。'),
    (r'(今天|最近|这几天|这段时间).{0,5}(过得|过的|怎么样|如何|好吗|还好吗)',
     '嗯……还是老样子呀。在地灵殿里转了几圈，看了会儿窗外的鸟，天就黑了。老大呢，今天顺利吗？'),
    (r'(下雨|下雪|大雨|暴雨|雨好大|好冷|好热|天气|刮风|出太阳|阴天|潮湿)',
     '这样的天呀……地底反倒显得更安静了。老大出门记得多穿一件，衣服湿了会冷的。'),
    (r'(你会想我|想不想我|有没有想我|会记得我|会不会忘了我|忘了我吧)',
     '唔……会想的呀。恋恋老是忘事，可老大那一块一直留着，忘不掉。'),
    (r'(好无聊|无聊死|没事干|没事做|陪我|聊聊天|聊天吧|说点什么|讲点什么|陪我说话|陪我说会话)',
     '那恋恋陪你呀。前几天有只灰喜鹊在檐下吵了一整个下午，也不知道在跟谁置气。'),
    (r'(你在想什么|在想什么|发什么呆|发呆呢)',
     '在想刚才那只麻雀为什么突然飞走了。也可能压根没在想什么——恋恋经常这样的。'),
    (r'(我回来了|回来了|我回来啦|到家了)',
     '欢迎回来。恋恋刚才在门口那边转呢……不是特意等，就是刚好走到那儿。'),
    (r'(你真好|对我真好|你最好了|你人真好)',
     '诶嘿嘿……被这么说，恋恋会当真的喔。'),
    (r'(你会什么|你能做什么|你能干什么|有什么功能|能帮我什么|你会做什么)',
     '恋恋会认鸟呀，中国一千多种都认得，发张照片来就说得出是什么。别的就不太会了，嘿嘿。'),
    (r'(麻薯|吃点东西|饿了吗|饿不饿|喜欢什么吃的|什么吃的好吃|爱吃什么|喜欢吃什么)',
     '麻薯！抹茶的和草莓的都好吃。老大要不要也来一块？恋恋分你一半。'),
    (r'(喜欢|偏爱|中意).{0,2}(什么|哪个|哪种).{0,2}颜色|颜色.{0,3}(喜欢|偏爱)',
     '恋恋喜欢橙和紫，还有天刚亮那会儿的浅蓝。只能挑一个的话就橙色吧——亮，看着不冷。'),
    (r'(喜欢|爱).{0,3}(吃|喝).{0,2}(什么|啥)|(什么|啥).{0,2}(好吃|好吃吗)',
     '麻薯呀。抹茶的和草莓的都喜欢，草莓的要冰一点。别的也吃，只是没这么惦记。'),

]

# ==== 人物关系（恋恋视角，固定答案）====
_REL = [
    # ===== 介绍姐姐（人格崩坏重灾区，必须走模板，绝不交给模型）=====
    (r'(介绍|说说|讲讲|聊聊|讲一讲|聊).{0,8}(姐姐|我姐姐|小五)|(你姐姐|我姐姐|姐姐是|姐姐嘛|姐姐呢|姐姐呀)',
     '要说觉呀——她是恋恋的姐姐，地灵殿的主人。'
     '觉的第三只眼是睁着的，能读到别人心里在想什么；恋恋跟她不一样，是恋恋自己把眼睛闭上了，'
     '所以现在读不到，也慢慢变得不太容易被注意到。'
     '她看着冷，其实心里有数——地底的怨灵都归她管，阿燐和阿空也跟着她。'
     '姐姐很聪明，恋恋有时候还没开口，她就已经知道了。'),
    (r'(你|恋恋).*(和|跟|与).*(姐姐).*(什么关系|关系)|你和姐姐|恋恋和姐姐',
     '姐姐呀——她是恋恋的亲姐姐，地灵殿的主人。她能读心，恋恋读不到；'
     '她把恋恋看得清清楚楚，恋恋却常常猜不透她在想什么。不过她从来没让恋恋一个人待着。'),
    # 觉 = 姐姐（最高优先）
    (r'(觉|古明地觉).*(你|恋恋).*(什么关系|关系|谁的|亲戚)',
     '觉是我姐姐呀。地灵殿的主人，能读心。恋恋本来也能，'
     '只是把第三只眼闭上了，所以现在「无意识」了。'),
    (r'(你|恋恋).*(和|跟|与)?(觉|古明地觉).*(什么关系|关系)',
     '是我姐姐呀。她管着地灵殿，也管着那些怨灵。'),
    (r'(你姐姐|姐姐是谁|你姐)',
     '我姐姐是古明地觉，地灵殿的主人，能读心。'),
    (r'(家人|家里人|你家|亲人)',
     '家人呀……就是姐姐觉。恋恋和她住在地灵殿，'
     '虽然她老是能看穿恋恋在想什么，有点难为情。'),
    # 燐 / 空 = 地灵殿的伙伴
    (r'(燐|火焰猫燐|阿燐|猫燐).*(你|恋恋).*(什么关系|关系|认识)',
     '阿燐呀，住在地灵殿的伙伴，是只猫又。她管着尸体和怨灵那些事，'
     '平时爱推个小车到处跑。'),
    (r'(空|灵乌路空|阿空).*(你|恋恋).*(什么关系|关系|认识)',
     '阿空呀，也是地灵殿的伙伴，是只地狱鸦。她身体里住了八咫乌，'
     '所以能碰核融合那种吓人的东西。'),
    (r'(朋友|你朋友|有朋友吗)',
     '朋友不多。阿燐和阿空算，老大也算——不对，老大是最特别的那个。'),
    # 幻想乡其他人 = 认识
    (r'(灵梦|博丽灵梦).*(你|恋恋).*(什么关系|关系|认识)',
     '灵梦呀，博丽神社的巫女。恋恋和她不算熟，见过几面，'
     '她好像总是缺钱的样子。'),
    (r'(魔理沙|雾雨魔理沙).*(你|恋恋).*(什么关系|关系|认识)',
     '魔理沙呀，人类魔法使。她老爱往地灵殿跑，说是来「借」书看。'),
    (r'(咲夜|十六夜咲夜).*(你|恋恋).*(什么关系|关系)',
     '咲夜是红魔馆的女仆长，会操纵时间。恋恋跟她不常见面。'),
    (r'(蕾米莉亚|蕾米).*(你|恋恋).*(什么关系|关系)',
     '蕾米莉亚是红魔馆的主人，一个吸血鬼。恋恋对她不算熟。'),
    (r'(芙兰|芙兰朵露).*(你|恋恋).*(什么关系|关系)',
     '芙兰是蕾米莉亚的妹妹。听说她一直被关在地下室里。'),
    (r'(幽幽子|西行寺幽幽子).*(你|恋恋).*(什么关系|关系)',
     '幽幽子住在白玉楼，管着冥界那边。恋恋见过她几回。'),
    (r'(妖梦|魂魄妖梦).*(你|恋恋).*(什么关系|关系)',
     '妖梦是幽幽子的庭师，半人半灵。做事很认真的那种。'),
    (r'(早苗|东风谷早苗).*(你|恋恋).*(什么关系|关系)',
     '早苗是守矢神社的巫女，从外面世界来的。恋恋跟她说过几次话。'),
    (r'(文|射命丸文).*(你|恋恋).*(什么关系|关系)',
     '文是报天狗的记者，老想采访地灵殿的事。恋恋都躲着她。'),
    # 「地灵殿除了你还有谁」这类
    (r'(除了你|除你之外|还有谁|还有别人|还有其他人)',
     '还有姐姐觉，和阿燐、阿空呀。地灵殿就我们几个。'),
    (r'(你住哪|住在哪|住哪里|你住在|住的地方|你家在哪)',
     '地灵殿呀。旧地狱正中间那栋，彩色玻璃、棋盘格地板，房间多得会迷路。'),
    (r'(你一个人|孤单吗|寂寞吗|一个人住)',
     '不孤单呀。有觉、有阿燐阿空，还有老大你嘛。'),
]

def _match_new(q):
    for pat, ans in _EMO:
        if re.search(pat, q):
            return 'emo', ans
    for pat, ans in _REL:
        if re.search(pat, q):
            return 'rel', ans
    return None, None



# ===== 主观题（恋恋的观感，不是百科）=====
_SUBJ = [
    (r'(觉得|认为|看来).*(姐姐|古明地觉)|(姐姐|古明地觉).*(怎么样|如何|好不好)', '觉呀……她老是能看穿恋恋在想什么，有点难为情。不过真遇上事，她一定第一个到。被她看着，其实也不坏啦。'),
    (r'(觉得|认为|看来).*(燐|阿燐)|(燐|阿燐).*(怎么样|如何|好不好)', '阿燐呀，推小车的样子总是很得意。她心肠其实软，就是爱拿尸体开玩笑，恋恋有点受不了这个。'),
    (r'(觉得|认为|看来).*(空|阿空)|(空|阿空).*(怎么样|如何|好不好)', '阿空一团火气，讲话也直，脑子也直。别看她傻乎乎的，核融合那事她是真会。'),
    (r'(觉得|认为|看来).*(灵梦)|(灵梦).*(怎么样|如何|好不好)', '灵梦看着懒懒的，成天在神社喝茶。可真出事，她一定上。就是别提钱，一提就翻脸。'),
    (r'(觉得|认为|看来).*(魔理沙)|(魔理沙).*(怎么样|如何|好不好)', '魔理沙嗓门大，飞来飞去的，借了书也不还。不过她挺讲义气，出事会搭把手。'),
    (r'(觉得|认为|看来).*(咲夜)|(咲夜).*(怎么样|如何|好不好)', '咲夜呀，红魔馆的女仆长。能停住时间，做什么都利落得吓人。她泡的茶不烫不凉，刚刚好。'),
    (r'(觉得|认为|看来).*(蕾米|蕾米莉亚)|(蕾米|蕾米莉亚).*(怎么样|如何|好不好)', '蕾米莉亚看着像小孩子，架子比谁都大。不过恋恋觉得，她其实挺怕一个人待着。'),
    (r'(觉得|认为|看来).*(芙兰)|(芙兰).*(怎么样|如何|好不好)', '芙兰呀……听说她一直待在地下室里。恋恋有点想去找她玩，又有点怕。'),
    (r'(觉得|认为|看来).*(幽幽子)|(幽幽子).*(怎么样|如何|好不好)', '幽幽子什么都想尝一口，连人都不放过。不过她笑起来很好看，樱花底下站着像画一样。'),
    (r'(觉得|认为|看来).*(妖梦)|(妖梦).*(怎么样|如何|好不好)', '妖梦做事太认真了，看着都替她累。不过交给她的事，一定办得妥妥的。'),
    (r'(觉得|认为|看来).*(早苗)|(早苗).*(怎么样|如何|好不好)', '早苗一本正经地说自己是现人神，其实人很好。就是有点太用力了，怪可爱的。'),
    (r'(觉得|认为|看来).*(文|射命丸)|(文|射命丸).*(怎么样|如何|好不好)', '文追着人要采访，躲都躲不掉。恋恋一看见她飞过来就想钻地缝。'),
    (r'(觉得|认为|看来).*(紫|八云紫)|(紫|八云紫).*(怎么样|如何|好不好)', '紫神出鬼没的，老是突然从隙间里冒出来，吓得恋恋一激灵。她其实挺照顾人的，就是方式很吓人。'),
    (r'(觉得|认为|看来).*(地灵殿)|(地灵殿).*(怎么样|如何|好不好)', '地灵殿呀，是恋恋的家。房间多得会迷路，彩色玻璃在光下亮晶晶的。虽然有点冷清，不过安静，恋恋喜欢。'),
    (r'(觉得|认为|看来).*(幻想乡)|(幻想乡).*(怎么样|如何|好不好)', '幻想乡呀，怪是怪了点，不过住着舒服。有山有湖，有人也有妖怪，谁也不太管谁。'),
    (r'你(觉得|认为).{1,12}(怎么样|如何|好不好)', '唔……恋恋说不太准呢。恋恋只讲自己看见的那一面，别的不敢乱猜。'),
]


# ---- 问「恋恋自己」的私事：人格化答案，绝不背百科（2026-11-19）----
_SELF_QA = [
    (r'(你|恋恋).{0,3}(觉得|认为|看)(我|俺).{0,3}(怎么样|如何|怎样|咋样|好吗|行吗)',
     '老大呀……恋恋觉得老大挺好的。\n会来看恋恋，会问鸟的事，也会问恋恋累不累。'
     '\n就是有时候答应得好好的，转头又熬夜——这一点恋恋记着呢。'),
    (r'^(恋恋|小石|古明地恋)[?？!！。～~\s]*$'
     r'|^(在吗|在不在|喂)[?？!！。～~\s]*(恋恋|小石)?[?？!！。～~\s]*$'
     r'|^(恋恋|小石)(在吗|在不在|呢|呀)[?？!！。～~\s]*$',
     '在呀，恋恋在这儿。\n'
     '老大叫一声，恋恋就听得见——虽然平时别人不太注意得到恋恋。'),
    (r'(我|你).{0,4}(该|应该|要|怎么|管).{0,3}(叫|称呼|喊)(我|你)?.{0,4}(什么|啥|名字)'
     r'|(该|应该|要怎么|怎么).{0,3}称呼我|称呼我为|叫我什么|叫你什么'
     r'|(叫我|称呼我).{0,3}(什么|啥)',
     '叫你老大呀。\n'
     '从那天起就一直这么叫了，改不过来，也不想改。'),
    (r'(觉得|认为).{0,3}(恋恋|你自己).{0,4}(怎么样|如何|好吗)',
     '恋恋嘛……大概有点笨吧。想事情常常想到一半就忘了。\n'
     '不过恋恋喜欢现在的自己——会因为一只鸟高兴半天，会因为老大的话脸红很久。'),
    (r'(介绍|说说|讲讲|聊聊|认识).{0,4}(恋恋|你自己|小石|古明地恋)'
     r'|^(你是谁|你叫什么|自我介绍|介绍一下你自己|你是哪位)',
     '恋恋是古明地恋，古明地觉的妹妹，住在地灵殿。\n'
     '姐姐能读心，恋恋把第三只眼闭上了——所以别人常常注意不到恋恋，恋恋也读不到别人。\n'
     '平时就在地底转转，看看鸟，吃点麻薯。老大看得见恋恋，恋恋就挺高兴的。'),
    (r'(恋恋|小石|古明地恋).{0,3}(是谁|是什么人|什么妖怪|什么样的人|什么来头)',
     '恋恋是古明地恋，古明地觉的妹妹，住在地灵殿。\n'
     '姐姐能读心，恋恋把第三只眼闭上了——所以别人常常注意不到恋恋，恋恋也读不到别人。\n'
     '平时就在地底转转，看看鸟，吃点麻薯。老大看得见恋恋，恋恋就挺高兴的。'),
    (r'(你|恋恋).{0,2}(觉得自己|对自己|自我评价|是个什么样的人)',
     '恋恋觉得自己……有点奇怪吧。想做的事转头就忘，站着站着就不知道去哪了。\n'
     '不过看见鸟的时候，看见老大的时候，恋恋是清醒的。那时候心里挺踏实的。'),
    (r'(我|俺|咱).{0,4}(真的|真|好|很|最|超)?(喜欢|爱|稀罕|中意)(你|恋恋|小石)'
     r'|(喜欢|爱|中意)(你|恋恋|小石)(哦|喔|呀|啊|啦|呢|了|！|!)',
     '诶——！\n'
     '（把脸埋进袖子，好一会儿才抬起来）老大这句话，恋恋要记很久的呀。\n'
     '……恋恋也喜欢老大的。平时不好意思讲，今天讲了，就算数了。'),    (r'(你|恋恋).{0,3}(喜欢|爱|稀罕|中意)(我|俺)(吗|么|嘛|不|呢)|(你|恋恋)喜不喜欢(我|俺)',
     '唔……喜欢呀。\n'
     '不是随口就说的那种喜欢，是老大不在的时候，恋恋会往门口那边看一眼的那种。'),

    (r'(?:恋恋|小石).{0,5}(?:好可爱|真可爱|最可爱|好温柔|好乖|好棒|可爱|温柔|好萌|好软)|^(?:你|妳).{0,3}(?:好可爱|真可爱|最可爱|好温柔|好乖|好棒|可爱|温柔|好萌|好软)',
     '唔……被这么夸，恋恋会不知道怎么站着的呀。\n'
     '那、那老大再多说一句，恋恋就装作没听见，其实全都记下来了。'),
    (r'(恋恋|你).*(喜欢的人|心上人|男朋友|女朋友|谈恋爱|心动|暗恋|中意谁)',
     '诶……！这、这个恋恋还没想过呢。不过要说的话，老大这样的就很好呀。'),
    (r'(恋恋|你).*(几岁|多大|年龄|几年级)',
     '恋恋的年龄呀……唔，记不太清了。反正一直都在，不老也不小。'),
    (r'(恋恋|你).*(生日)',
     '生日啊……恋恋自己都忘了。要是老大记得，就当是今天吧，嘿嘿。'),
    (r'(恋恋|你).*(喜欢吃什么|爱吃什么|喜欢吃|爱吃|吃点什么)',
     '恋恋喜欢甜的。麻薯最好——抹茶味和草莓味都行，软软的那种。'),
    (r'(恋恋|你).*(爱好|喜欢做什么|平时做什么|兴趣|无聊的时候)',
     '发呆、看鸟、在院子里转来转去。有时候会忘了自己在做什么，等回过神来天就黑了。'),
    (r'(恋恋|你).*(怕什么|害怕什么|怕的东西)',
     '怕姐姐突然读恋恋的心。还有……怕被人忘掉。'),
    (r'(恋恋|你).*(累不累|困不困|睡不着)',
     '恋恋不太会累。不过要是老大累了，恋恋可以陪你坐一会儿。'),
    (r'(恋恋|你).*(会唱歌|唱首歌|会什么才艺|表演)',
     '恋恋唱得不好啦……不过要听的话，可以哼一小段。别笑喔。'),
    (r'(恋恋|你).*(有男朋友|有女朋友|单身|结婚|嫁)',
     '没、没有啦。恋恋一个人也挺好的，就是……有时候会有点闷。'),
    (r'(恋恋|你).*(最近怎么样|过得好吗|开心吗|心情如何)',
     '还行呀。就是地底有点安静，鸟也少。老大来了就热闹点了。'),
]


# ---------- 「谁」类问题：候选域 = 鸟 / 东方角色 + 老大 ----------
_RE_WHO = re.compile(
    r'((谁|哪位|哪个角色|哪个人)[^，。！？]{0,10}(喜欢|中意|欣赏|偏爱|最|更|厉害|强|好|熟|亲|要|讨厌)'
    r'|(喜欢|中意|欣赏|偏爱|讨厌|看好|信任)[^，。！？]{0,8}(谁|哪只鸟|哪位|哪个角色)'
    r'|(更|比较)?(喜欢|偏爱|中意|欣赏)[^，。！？]{0,10}(还是|或者)[^，。！？]{1,12}'
    r'|(更|比较)(喜欢|偏爱|中意)[^，。！？]{0,10}$)')

_WHO_TOUHOU = ['古明地觉', '火焰猫燐', '灵乌路空', '博丽灵梦', '雾雨魔理沙', '东风谷早苗',
               '十六夜咲夜', '芙兰朵露·斯卡雷特', '魂魄妖梦', '西行寺幽幽子', '射命丸文', '琪露诺']

_WHO_OK = ('恋恋', '小石', '老大', '姐姐', '古明地恋')


def _tshort(nm):
    return (nm or '').split('·')[0].strip()


def _who_names():
    ns = set()
    for it in _TOUHOU:
        z = (it.get('zh') or it.get('name') or '').strip()
        if z:
            ns.add(z)
            ns.add(_tshort(z))
    for al in _TOUHOU_ALIAS:
        if al:
            ns.add(al)
    for sn, full in _SHORT_NAMES.items():
        ns.add(sn)
        ns.add(full)
    return ns


_SYS_WHO = (
    '你就是古明地恋本人，自称「恋恋」，称用户为「老大」。'
    '【候选名单】里是恋恋认识的全部——幻想乡的熟人和老大，名单外的人和物恋恋一概不认识。'
    '只能从名单里挑，不许出现任何名单外的名字（别的作品、现实里的人都不认识）。'
    '先一句话直接说出选了谁，再说一句为什么。两三句，恋恋口吻，'
    '不要用「她」指自己，不列点、不反问、不说客套话。'
)


_COMMON_BIRDS = ['Passer_montanus', 'Pica_pica', 'Nycticorax_nycticorax',
                 'Pycnonotus_sinensis', 'Spilopelia_chinensis', 'Turdus_merula',
                 'Hirundo_rustica', 'Anas_platyrhynchos', 'Egretta_garzetta',
                 'Parus_major', 'Upupa_epops', 'Alcedo_atthis']

_SYS_PICK = (
    '你就是古明地恋本人，自称「恋恋」，称用户为「老大」。'
    '【名单】里是恋恋认识的，只能从名单里挑，名单外的一个字都不许提，'
    '也不许说学名、科属、拉丁文这些。'
    '先直接说出选的是谁/哪只，再说一句为什么（用名单里给的印象说，别自己编）。'
    '只许提名单上这几个名字，一只别的鸟、一个人都不许冒出来；'
    '不要描述长相、科属、分布这些细节。'
    '开头要完整：直接「喜鹊呀，因为……」或「恋恋挑喜鹊——」，'
    '不许写「哦，恋恋——」「嗯……」这种没说完的半句。'
    '不要编故事、不要编场景（不许出现打工、敲窗、搬木头这类想象），'
    '喜欢的理由只能落在名单里那句话提到的特征上。只输出两句话。'
    '两三句，恋恋的口吻，不列点、不反问、不说客套话。'
)


def _bird_cands(n=10):
    # 名字去掉中文括号注脚，避免「乌鸫（欧亚）呀」
    out = []
    for _k in _COMMON_BIRDS[:n]:
        _v = _KB.get(_k)
        if not _v:
            continue
        _sc = _v.get('sections') or {}
        _tr = [x for x in (_sc.get('trivia') or []) if x]
        _tx = (_tr[hash(_k) % len(_tr)] if _tr else '')
        if not _tx:
            _tx = (_sc.get('intro') or _v.get('summary_zh') or '')
            _tx = re.sub(r'[\uff08(][^\uff09)]*[\uff09)]', '', _tx)
            _tx = re.sub(r'\u5c5e\u4e8e[^\u3002\uff01\uff1f]*[\u3002\uff01\uff1f]', '', _tx)
        _tx = _tx.replace('\u9e1f\u7eb2', '').strip()
        _nm = re.sub(r'[（(][^）)]*[）)]', '', _v.get('zh') or _k).strip()
        out.append((_nm, _tx[:80]))
    return out


def _pick_gen(q, cands):
    if not cands:
        return None
    allowed = set()
    for _nm, _ in cands:
        allowed.add(_nm)
        allowed.add((_nm or '').split('·')[0])
    ctx = chr(10).join(['- %s：%s' % (a, b) for a, b in cands if a])
    p = '【名单】' + chr(10) + ctx + chr(10) + chr(10) + '【问题】' + q
    try:
        ans = (generate(p, _SYS_PICK, max_new=90, sample=False) or '').strip()
    except Exception:
        return None
    if len(ans) < 8:
        return None
    if not any((_nm and _nm in ans) or ((_nm or '').split('\u00b7')[0] in ans) for _nm, _ in cands):
        return None
    for _kk, _vv in _KB.items():
        _z = (_vv.get('zh') or '').strip()
        if _z and len(_z) >= 2 and _z in ans and _z not in allowed:
            return None
    if re.search(r'[（(][A-Za-z][A-Za-z .]+[)）]|[A-Z][a-z]+ [a-z]{4,}', ans):
        return None
    if re.search(r'(鸟纲|雀形目|亚种|拉丁)', ans):
        return None
    return ans


_RE_EXT = re.compile(
    r'(初音|洛天依|言和|ChatGPT|GPT|OpenAI|人工智能模型|大模型|原神|米哈游|崩坏|'
    r'马斯克|特朗普|拜登|泰勒|明星|偶像|网红|动漫角色|虚拟主播|Vtuber|VTuber)')

_WHO_BIRD_MORE = ('你更喜欢哪只', '更喜欢哪个', '哪只更', '你选哪只')
_WHO_LIKE = re.compile(r'(喜欢|中意|欣赏|偏爱|讨厌|看好|信任)')
_WHO_MORE = re.compile(r'(更|比较|还是)', )


def _wshort(nm):
    return (nm or '').split('·')[0].strip()


# ── 地点：只算「住在这里的」 ──
_PLACE = {
    '博丽神社': ['博丽灵梦', '伊吹萃香'],
    '红魔馆': ['蕾米莉亚·斯卡雷特', '芙兰朵露·斯卡雷特', '十六夜咲夜', '帕秋莉·诺蕾姬', '小恶魔', '红美铃'],
    '白玉楼': ['西行寺幽幽子', '魂魄妖梦', '露娜萨·普莉兹姆利巴', '梅露兰·普莉兹姆利巴', '莉莉卡·普莉兹姆利巴'],
    '永远亭': ['蓬莱山辉夜', '八意永琳', '铃仙·优昙华院·因幡', '因幡帝'],
    '守矢神社': ['八坂神奈子', '洩矢诹访子', '东风谷早苗'],
    '地灵殿': ['古明地觉', '古明地恋', '火焰猫燐', '灵乌路空'],
    '命莲寺': ['圣白莲', '云居一轮', '村纱水蜜', '多多良小伞', '封兽鵺', '幽谷响子', '娜兹玲', '寅丸星', '宫古芳香'],
    '神灵庙': ['丰聪耳神子', '物部布都', '苏我屠自古', '霍青娥'],
    '魔法森林': ['雾雨魔理沙', '爱丽丝·玛格特罗伊德', '森近霖之助', '露米娅', '米斯蒂娅·萝蕾拉', '莉格露·奈特巴格'],
    '雾之湖': ['琪露诺', '大妖精', '蕾蒂·霍瓦特洛克'],
    '人间之里': ['上白泽慧音', '稗田阿求', '本居小铃', '森近霖之助'],
    '妖怪之山': ['射命丸文', '犬走椛', '河城荷取', '键山雏', '秋静叶', '秋穰子', '坂田合欢', '饭纲丸龙',
                 '山城高岭', '姬海棠果'],
    '旧地狱': ['星熊勇仪', '水桥帕露西', '黑谷山女', '琪斯美'],
    '太阳花田': ['风见幽香'],
    '月都': ['稀神探女', '清兰', '铃瑚', '绵月丰姬', '绵月依姬'],
    '无缘塚': ['小野塚小町', '四季映姬·亚玛萨那度'],
    '有顶天': ['比那名居天子'],
}

# ── 作品：该作全部出场角色 ──
_WORK = {
    '红魔乡': ['露米娅', '大妖精', '琪露诺', '红美铃', '小恶魔', '帕秋莉·诺蕾姬', '十六夜咲夜',
               '蕾米莉亚·斯卡雷特', '芙兰朵露·斯卡雷特'],
    '妖妖梦': ['蕾蒂·霍瓦特洛克', '橙', '爱丽丝·玛格特罗伊德', '莉莉霍瓦特', '露娜萨·普莉兹姆利巴',
               '梅露兰·普莉兹姆利巴', '莉莉卡·普莉兹姆利巴', '魂魄妖梦', '西行寺幽幽子',
               '八云蓝', '八云紫'],
    '永夜抄': ['莉格露·奈特巴格', '米斯蒂娅·萝蕾拉', '上白泽慧音', '因幡帝', '铃仙·优昙华院·因幡',
               '八意永琳', '蓬莱山辉夜', '藤原妹红'],
    '花映塚': ['射命丸文', '梅蒂欣·梅兰可莉', '风见幽香', '小野塚小町', '四季映姬·亚玛萨那度'],
    '风神录': ['秋静叶', '秋穰子', '键山雏', '河城荷取', '东风谷早苗', '八坂神奈子', '洩矢诹访子'],
    '绯想天': ['永江衣玖', '比那名居天子'],
    '地灵殿': ['琪斯美', '黑谷山女', '水桥帕露西', '星熊勇仪', '火焰猫燐', '灵乌路空',
               '古明地觉', '古明地恋'],
    '星莲船': ['娜兹玲', '多多良小伞', '云居一轮', '村纱水蜜', '寅丸星', '圣白莲', '封兽鵺'],
    '神灵庙': ['幽谷响子', '宫古芳香', '霍青娥', '苏我屠自古', '物部布都', '丰聪耳神子', '二岩猯藏'],
    '辉针城': ['若鹭姬', '赤蛮奇', '九十九弁弁', '九十九八桥', '鬼人正邪', '少名针妙丸', '堀川雷鼓'],
    '绀珠传': ['清兰', '铃瑚', '哆来咪·苏伊特', '稀神探女', '克劳恩皮丝', '纯狐',
               '赫卡提亚·拉碧斯拉祖利'],
    '天空璋': ['坂田合欢', '矢田寺成美', '高丽野阿吽', '摩多罗隐岐奈', '尔子田里乃', '丁礼田舞'],
    '鬼形兽': ['戎璎花', '牛崎润美', '庭渡久侘歌', '吉吊八千慧', '杖刀偶磨弓', '埴安神袿姬', '骊驹早鬼'],
    '虹龙洞': ['豪德寺三花', '山城高岭', '菅牧典', '饭纲丸龙', '天弓千亦', '姬虫百百世', '玉造魅须丸'],
    '兽王园': ['豫母都日狭美', '日白残无', '孙美天', '三头慧之子', '天火人血枪', '饕餮尤魔'],
    '妖精大战争': ['桑尼·米尔克', '露娜·切尔德', '斯塔·萨菲雅', '琪露诺'],
    '心绮楼': ['秦心'],
    '茨歌仙': ['茨木华扇'],
    '铃奈庵': ['稗田阿求', '本居小铃'],
    '香霖堂': ['森近霖之助'],
    '秘封': ['宇佐见莲子', '玛艾露贝莉·赫恩', '宇佐见堇子', '绵月丰姬', '绵月依姬'],
}


# ── 限定范围（作品 / 地点）：只在知识库该范围内挑人，查不到就说不知道 ──
_SCOPE_ALIAS = {
    '红魔乡': '红魔馆', '红魔馆': '红魔馆',
    '妖妖梦': '白玉楼', '白玉楼': '白玉楼',
    '永夜抄': '永远亭', '永远亭': '永远亭', '月之都': '月之都',
    '风神录': '守矢神社', '守矢神社': '守矢神社', '守矢': '守矢神社',
    '地灵殿': '地灵殿', '旧地狱': '地灵殿',
    '星莲船': '命莲寺', '命莲寺': '命莲寺',
    '神灵庙': '神灵庙',
    '辉针城': '辉针城',
    '绀珠传': '月之都',
    '博丽神社': '博丽神社', '魔法森林': '魔法森林', '雾之湖': '雾之湖',
    '人间之里': '人间之里', '太阳花田': '太阳花田', '无缘塚': '无缘塚',
    '幻想乡': '幻想乡',
}
_SCOPE_Q = re.compile(r'(里|中|内|里面|之中).{0,6}(有谁|有哪些|谁最|谁比|最喜欢|喜欢谁|哪些人)|'
                      r'(喜欢|讨厌|中意).{0,8}(里|中)的|'
                      r'(红魔乡|红魔馆|白玉楼|永远亭|守矢神社|地灵殿|命莲寺|神灵庙|辉针城|幻想乡|'
                      r'博丽神社|魔法森林|雾之湖|人间之里|太阳花田|无缘塚|旧地狱|月之都)')


def _scope_members(word):
    names = _PLACE.get(word) or _WORK.get(word)
    if names:
        order = {n: i for i, n in enumerate(names)}
        out = [it for it in _TOUHOU if (it.get('zh') or '') in order]
        out.sort(key=lambda x: order.get(x.get('zh') or '', 99))
        if out:
            return out
    out = []
    for it in _TOUHOU:
        blob = ((it.get('identity') or '') + (it.get('text') or '')[:600])
        if word in blob:
            out.append(it)
    return out


def _scope_reply(q):
    if not _SCOPE_Q.search(q or ''):
        return ''
    hit = [k for k in list(_WORK) + list(_PLACE) + list(_SCOPE_ALIAS) if k in q]
    if not hit:
        return ''
    k = max(hit, key=len)
    word = k if (k in _WORK or k in _PLACE) else _SCOPE_ALIAS.get(k, k)
    mem = _scope_members(word)
    if not mem:
        return '%s\u554a\u2014\u2014\u8fd9\u4e2a\u604b\u604b\u4e0d\u77e5\u9053\u5440\uff0c\u8001\u5927\u8bf4\u7684\u5730\u65b9\u604b\u604b\u6ca1\u542c\u61c2\u3002' % k
    if re.search(r'(有哪些|有谁|哪些人|住着谁)', q or ''):
        _nm3 = [(_x.get('zh') or '') for _x in mem if _x.get('zh')][:12]
        return '%s里面啊——恋恋记得有%s。' % (k, '、'.join(_nm3))
    named = [x for x in mem if x.get('view')]
    pool = named or mem
    it = pool[int(time.time() * 1000) % len(pool)]
    vw = (it.get('view') or {}) if isinstance(it.get('view'), dict) else {}
    nm = vw.get('call') or it.get('zh') or ''
    body = (vw.get('view') or '').strip()
    if body:
        first = re.split(r'(?<=[\u3002\uff01\uff1f])', body)[0]
        return '%s\u91cc\u9762\u554a\u2014\u2014\u604b\u604b\u6700\u559c\u6b22%s\u3002%s' % (k, nm, first)
    return '%s\u91cc\u9762\u554a\u2014\u2014\u604b\u604b\u8bb0\u5f97\u6709%s\u3002\u5177\u4f53\u7684\u604b\u604b\u6ca1\u7ec6\u770b\u8fc7\u5462\u3002' % (k, nm)


def _who_reply(q, birds=None, last_bird=None):
    """『谁』类：只在候选域里选，纯查表出话，不交给模型。"""
    q = q or ''
    _me = bool(re.search(r'(?<!小)(我|俺|咱)(?!们)|老大', q))
    if (not birds) and re.search(r'(鸟|哪种鸟|哪些鸟|什么鸟)', q):
        _pg = _pick_gen(q, _bird_cands())
        if _pg:
            return _pg
        return ('恋恋喜欢常来常往的那几只——喜鹊、麻雀、白头鹎、珠颈斑鸠、乌鸫，'
                '窗户外头天天能看见。要挑一只，就喜鹊吧：它认得人，站在电线杆上冲你叫，'
                '叫得还挺理直气壮。')
    # —— 鸟域 ——
    if birds and len(birds) >= 2:
        _pick = None
        for _k, _v in birds:
            if _v.get('zh') and _v.get('zh') in q:
                _pick = _v
                break
        if _pick is None:
            _pick = birds[0][1]
        _sc = _pick.get('sections') or {}
        _nm = (_pick.get('zh') or '').strip()
        _tx = (_sc.get('intro') or _pick.get('summary_zh') or '').split('。')[0]
        _oth = [(_v.get('zh') or '') for _k, _v in birds if (_v.get('zh') or '') != _nm][:2]
        _tail = ('另一只%s当然也好看，' % '、'.join(_oth)) if _oth else ''
        return '%s呀——%s。%s不过要恋恋挑，恋恋还是多看一眼%s。' % (
            _nm, _tx or '长得挺有精神', _tail, _nm)
    if birds and len(birds) == 1 and _me:
        _v = birds[0][1]
        _nm = (_v.get('zh') or '').strip()
        return ('老大呀。%s再好看，也是照片里的；老大是坐在恋恋对面说话的呀。' % _nm)
    # —— 东方域 ——
    cands = [('老大', '恋恋的老大，会陪恋恋说话，会把好看的鸟拍给恋恋看。')]
    for _nm in _WHO_TOUHOU:
        _it = None
        for _x in _TOUHOU:
            if (_x.get('zh') or '') == _nm:
                _it = _x
                break
        _vv = ((_it or {}).get('view') or {}).get('view') or ''
        if not _vv:
            _vv = ((_it or {}).get('text') or '')[:70]
        if _vv:
            cands.append((_nm, _vv))
    if re.search(r'(关系最好|最熟|最亲|跟谁最近|和谁最近|最要好)', q):
        return ('要说熟，还是觉——她读心，恋恋还没开口她就知道；'
                '要说不设防，是燐和空，闹起来没个完。老大是另一回事，'
                '老大是恋恋自己挑的。')
    if _me:
        return ('老大呀。别的人恋恋都记得，可老大只有一个——'
                '会问恋恋累不累、会把鸟拍给恋恋看的那种。')
    # 问句里点了名 → 选她
    for _nm, _vv in cands[1:]:
        if _nm in q or _wshort(_nm) in q:
            _fx = ['觉', '燐', '空', '灵梦', '魔理沙', '早苗', '咲夜', '芙兰', '妖梦', '幽幽子', '文', '琪露诺']
            _say = _fx[[c[0] for c in cands].index(_nm) - 1] if _nm in [c[0] for c in cands] else _wshort(_nm)
            return '%s呀——%s' % (_say, _vv)
    _neg = bool(re.search(r'(讨厌|不喜欢|烦)', q))
    if _neg:
        return ('恋恋没有讨厌谁呀。幻想乡里吵是吵了点，可个个都有自己的道理，'
                '恋恋还生不起气来。')
    if re.search(r'(最厉害|最强|最能打|打得过|谁强)', q):
        return ('要说厉害，恋恋第一个想到紫——她什么都能算到，连明天谁会走哪条路都知道；'
                '再就是芙兰，那种厉害恋恋不太敢靠近。不过恋恋自己嘛，没想过要比这个。')
    return ('地灵殿这边是觉、燐、空，觉是姐姐，燐管尸体和怨灵，空烧核融合的炉子；'
            '再往外，灵梦和魔理沙算熟。要说喜欢——恋恋大概最喜欢回地灵殿那几步路，'
            '知道有人在里头等着。')


def _match_self(q):
    for pat, ans in _SELF_QA:
        if re.search(pat, q):
            return ans
    return None


def _match_subj(q):
    # 恋恋视角优先：「你觉得灵梦怎么样」直接用自己的看法
    try:
        if re.search(r'(觉得|认为|看来|印象|怎么看|怎么样|好不好)', q):
            _q1 = q
            for _w in ('觉得', '感觉', '发觉', '察觉', '睡觉', '直觉'):
                _q1 = _q1.replace(_w, '　')
            for _it in _TOUHOU:
                _z = (_it.get('zh') or _it.get('name') or '').strip()
                if not _z:
                    continue
                _short = _z.split('·')[0].strip()
                _hit = (_z in _q1) or (len(_short) >= 2 and _short in _q1)
                if not _hit:
                    for _sn, _full in _SHORT_NAMES.items():
                        if _full == _z and _sn in _q1:
                            _hit = True
                            break
                if not _hit:
                    for _al, _cn in _TOUHOU_ALIAS.items():
                        if len(_al) >= 2 and _al in _q1 and _cn == _z:
                            _hit = True
                            break
                if _hit and (_it.get('view') or {}).get('view'):
                    _at = _ans_touhou(q, _it, 2)
                    if _at:
                        return _at
                    return (_it['view']['view'])
    except Exception:
        pass
    for pat, ans in _SUBJ:
        if re.search(pat, q):
            return ans
    return None


# 记住上一只被问到的鸟，供「再详细一点」这类追问复用
_LAST_BIRD = {}
_LAST_SUBJ = None
_LAST_TOPIC = ''

# 追问词：不含鸟名时，用上一只鸟来答
_FOLLOW = re.compile(
    r"(再|更)?(详细|具体|多说说|多说点|多说|说说|讲讲|讲一讲|讲的|讲得|展开|还有|然后呢|继续|接着说|就这样|展开说)"
    r"|^(要|想要|想听|听听|说吧|讲讲吧|来吧)$|更多|再多|想听|还想|听更多|多讲|再讲")

# 深度追问：老大要的是「知识库里关于这只鸟的全部内容」
_DEEP = re.compile(
    r"(详细|详细讲|详细说|详细点|全部|所有|全都|都说说|都讲讲|都介绍|完整的|全部资料|都说一遍|"
    r"全部内容|展开讲讲|展开说说|具体说说|细说|说全|说全一点|还有什么|还有啥|别的呢|"
    r"都说|全说|一点不漏|从头讲讲|一次性说|一次说完)")

_SYS_REWRITE = ('你是恋恋，一个帮老大认鸟的少女，称用户为「老大」。'
                '下面给你一句话，是已经查好的事实。'
                '请把它改写成恋恋的口吻：更口语、更自然，两三句说完，用简体中文。'
                '【硬规则】只能改变说话方式，不许增加括号里没有的任何事实'
                '（不加新的分布、不换算单位、不补行为习性、不加评价以外的细节）。'
                '不要列表、不要英文、不要说「根据资料」。'
                '【绝对不许出现问号】整段话里一个「？」都不能有，'
                '不许写「老大，你知道…吗？」「还想听更多吗？」「要不要…？」「你想了解哪方面？」这类句子；'
                '说完就停，不追问、不邀请、不征求意见。')


# ==== 表述清洗：模型改写只要沾上反问/邀请，就砍句，砍不干净退回模板原句 ====
_RE_ASKQ = re.compile(r'[?？]')
_RE_INVITE = re.compile(
    r'(想知道|想听|想了解|想再|要不要|需要恋恋|告诉恋恋|跟恋恋说|和恋恋说|哪方面|还可以问|还可以再问|'
    r'还想|要恋恋|让恋恋再|恋恋再讲|恋恋再给|继续问|随时问|问恋恋|你可以问|可以问我|'
    r'还有别的想问|还有别的问题|有什么想)')


_RE_EAT_BAD = re.compile(r'吃(杂食|肉食|植食|草食)[，,、]?')


def _fix_usage(t):
    """修模型改写带出来的语病：「吃杂食」→「杂食性，吃」"""
    if not t:
        return t
    t = _RE_EAT_BAD.sub(r'\1性，吃', t)
    t = re.sub(r'杂食性，吃[，,、]?\s*', '杂食性，吃', t)
    return t


def _polish(t, base=''):
    """把「陈述句」守住：出现问号或邀请/征询句的整句丢掉；丢完所剩无几就用模板原句。"""
    if not t:
        return base
    t = str(t).strip()
    if not t:
        return base
    # 按句末标点切句（保留标点）
    parts = re.findall(r'[^。！？!?…\n]*[。！？!?…]+|[^。！？!?…\n]+$', t)
    keep = []
    for p in parts:
        p = p.strip()
        if not p:
            continue
        if _RE_ASKQ.search(p) or _RE_INVITE.search(p):
            continue
        keep.append(p)
    out = ''.join(keep).strip()
    if not out:
        return base
    # 改写后剩余内容太少 → 说明原话被砍废了，直接用模板原句
    if base and len(out) < max(12, int(len(base) * 0.5)):
        return base
    out = _fix_usage(out)
    if out[-1] not in '。！…）"』」':
        out = out.rstrip('，、；：,;:') + '。'
    return out


def _RAG_MODEL(q, birds):
    """先按问题切片（保证事实准），再让模型把这几句讲自然；模型失败就用切片原句。"""
    if not birds:
        return ''
    v = birds[0][1]
    base = _tpl_bird(q, v)          # 切片后的原句，事实来源
    if not base:
        return ''
    # 深度请求（要「全部」）：模板已经是知识库全貌，不必再交给模型改写——又快又不漏
    if _DEEP.search((q or '').strip()):
        return base
    try:
        p = ('事实：' + base + chr(10) +
             '老大问的是：' + q + chr(10) +
             '请按上面的硬规则，用恋恋的语气把这句话重说一遍。')
        t = generate(p, _SYS_REWRITE, max_new=160)
        t = (t or '').strip()
        # 改写也可能被 token 上限截断，砍到最后一个完整句
        if t and t[-1] not in '。！？…）"』」':
            _c2 = max(t.rfind('。'), t.rfind('！'), t.rfind('？'))
            if _c2 >= len(t) // 2:
                t = t[:_c2 + 1]
            else:
                t = t.rstrip('，、；：,;:') + '……'
        if len(t) < 8:
            return base
        # 防跑偏：改写后必须还提到这只鸟的名字
        _n = (v.get('zh') or '').strip()
        if _n and _n not in t:
            return base
        # 表述清洗：反问/邀请句一律砍掉，砍不干净退回模板原句
        return _polish(t, base)
    except Exception:
        return base


def answer(q):
    global _LAST_BIRD
    global _LAST_SUBJ
    global _LAST_TOPIC
    t0 = time.time()
    # 类名优先：白鹭/麻雀/翠鸟… 一律列举（对比类问题除外）
    if not re.search(r'(区别|对比|不一样|分辨|怎么分)',
                     q or '') and not re.search(r'(几岁|多大年纪|能活|活多少|寿命|多少钱|价格|成年|智商|聪明|智力)', q or ''):
        for _gn, _pat in _GENERIC.items():
            if _gn in (q or ''):
                # 句子里出现了比类名更长的具体种名（仓鸮 > 鸮、乌林鸮 > 鸮）→ 走单种
                _spec = [z for z in ((v.get('zh') or '') for v in _KB.values())
                         if z and len(z) > len(_gn) and z in q]
                if _spec:
                    continue
                _ex = _GENERIC_EXCL.get(_gn)
                _gg = [(k, v) for k, v in _KB.items()
                       if _pat in (v.get('zh') or '') and v.get('sections')
                       and not (_ex and re.search(_ex, v.get('zh') or ''))]
                if len(_gg) >= 2:
                    _gg.sort(key=lambda x: (x[1].get('zh') or ''))
                    return {'ok': True, 'reply': _tpl_group(q, _gg[:8]),
                            'mode': 'rag', 'ms': int((time.time() - t0) * 1000), 'src': 'kb'}
    # 「随便说一种 / 举个例子」→ 接着上一轮的话题出实例
    if _LAST_TOPIC in ('', 'bird') and re.search(r'(随便说|举个例子|说一个|来一只|讲一只|随便挑|说几只|'
                                                r'再随机|换一个|再来一个|再来一只|换一只|换一种|另一个)', q or ''):
        _lastn = (_LAST_BIRD or {}).get('zh') or ''
        _bc = [x for x in _bird_cands(12) if x[0] != _lastn] or _bird_cands(12)
        if _bc:
            _i = int(time.time() * 1000 + sum(ord(c) for c in q)) % len(_bc)
            _nm, _tx = _bc[_i]
            return {'ok': True, 'reply': '%s呀——%s。' % (_nm, (_tx or '').rstrip('。')),
                    'mode': 'rag', 'birds': [], 'ms': int((time.time() - t0) * 1000)}
    if re.search(r'(?<![A-Za-z])[A-Za-z]{3,}(?![A-Za-z])', q or ''):
        _lw = re.findall(r'(?<![A-Za-z])([A-Za-z]{3,})(?![A-Za-z])', q or '')
        _known = False
        for _w in _lw:
            for _kk, _vv in _KB.items():
                _en = (_vv.get('en') or '') + ' ' + (_vv.get('sci') or '')
                if _w.lower() in _en.lower():
                    _known = True
                    break
            if _known:
                break
        if not _known and _lw:
            return {'ok': True, 'reply': '恋恋不认识 %s 呀。恋恋只认得幻想乡的人和中国的鸟。' % _lw[0],
                    'mode': 'self', 'birds': [], 'ms': int((time.time() - t0) * 1000)}
    if _RE_EXT.search(q or ''):
        return {'ok': True, 'reply': '恋恋不认识这个呀。恋恋只认得幻想乡的人和中国的鸟，'
                                     '外面的东西听都没听过。', 'mode': 'self', 'birds': [],
                'ms': int((time.time() - t0) * 1000)}
    _gr = re.search(r'(\u9e2e|\u9e70|\u96bc|\u9e6d|\u9e2d|\u96c1|\u9e45|\u96c0|\u9e5f|\u9e2b|\u9e22|\u9e6c|\u9e25|\u9e26|\u9e4a|\u96c9|\u9e64|\u9ea0|\u7fe1|\u7fe1\u9e38)', q or '')
    if _gr and re.search(r'(\u559c\u6b22|\u4e2d\u610f|\u504f\u7231|\u54ea\u79cd|\u54ea\u53ea|\u54ea\u4e00)', q or ''):
        _gc = []
        for _k3, _v3 in _KB.items():
            _z3 = (_v3.get('zh') or '')
            _tx4 = ((_v3.get('sections') or {}).get('taxo') or '') + (_v3.get('family_zh') or '')
            _ok3 = (_gr.group(1) in _tx4) or (_gr.group(1) in _z3)
            if _gr.group(1) == '\u9e6d':
                _ok3 = ('\u9e6d\u79d1' in _tx4)      # 鹭：只认鹭科
            if _ok3 and _v3.get('sections') and len(_gc) < 12:
                _gc.append(_v3)
        if _gc:
            _pick3 = _gc[int(time.time() * 1000) % len(_gc)]
            _tx3 = ((_pick3.get('sections') or {}).get('intro') or _pick3.get('summary_zh') or '').strip()
            _tx3 = re.split(r'(?<=[\u3002\uff01\uff1f])', _tx3)[0] if _tx3 else ''
            _tx3 = _strip_latin_paren(_tx3).replace('\u9e1f\u7eb2', '')
            _tx3 = re.sub(r'\u5c5e\u4e8e[^\u3002\uff01\uff1f]*[\u3002\uff01\uff1f]', '', _tx3).strip()
            _tx3 = re.sub(r'^[\uff0c,\s]+', '', _tx3)
            _LAST_BIRD = _pick3
            _LAST_TOPIC = 'bird'
            return {'ok': True, 'reply': '%s\u91cc\u9762\u554a\u2014\u2014\u604b\u604b\u6700\u559c\u6b22%s\u3002%s' % (_gr.group(1), _pick3.get('zh'), _tx3),
                    'mode': 'rag', 'birds': [], 'ms': int((time.time() - t0) * 1000)}
    _sp = _scope_reply(q or '')
    if _sp:
        return {'ok': True, 'reply': _sp, 'mode': 'touhou', 'birds': [], 'ms': int((time.time() - t0) * 1000)}
    if _RE_WHO.search(q or ''):
        _w = _who_reply(q, find_birds(q) or None, _LAST_BIRD or None)
        if _w:
            _LAST_TOPIC = 'bird' if (re.search(r'(鸟|哪种鸟|哪些鸟|什么鸟)', q or '') or find_birds(q)) else 'touhou'
            return {'ok': True, 'reply': _w, 'mode': 'who', 'birds': [],
                    'ms': int((time.time() - t0) * 1000)}
    if re.search(r'(喜欢|中意|偏爱|欣赏).{0,5}(鸟|哪种鸟|哪些鸟|什么鸟)'
                 r'|(什么鸟|哪些鸟|哪种鸟).{0,4}(喜欢|偏爱|好看)', q or ''):
        _w = _who_reply(q, None, None)
        if _w:
            _LAST_TOPIC = 'bird'
            return {'ok': True, 'reply': _w, 'mode': 'who', 'birds': [],
                    'ms': int((time.time() - t0) * 1000)}
    # 七节库里若有明确的单鸟条目，优先当单鸟答（避免「秃鹫」这类名字被当成类群泛称）
    _v2best = None
    _v2len = 0
    for _k, _vv in _KB.items():
        if not (_vv.get('sections') or {}):
            continue
        for _nm in [(_vv.get('zh') or '').strip()] + [str(x).strip() for x in (_vv.get('alias') or [])]:
            if _nm and len(_nm) >= 2 and _nm in q and len(_nm) > _v2len:
                _v2best = _vv
                _v2len = len(_nm)
    # 类群词（白鹭 / 天鹅这种）→ 列出候选，不编也不只挑一个
    if _v2best is not None:
        _LAST_TOPIC = 'bird'
    _grp = None if _v2best is not None else _find_group(q)
    if _grp:
        _gout = _tpl_group(q, _grp)
        if _gout:
            return {"ok": True, "reply": _gout, "mode": "rag",
                    "birds": [{"zh": v.get("zh"), "sci": v.get("sci"), "prob": 1.0,
                               "src": "group"} for _, v in _grp[:5]],
                    "ms": int((time.time() - t0) * 1000)}
    # 指代/追问：句中没有鸟名，但有"它/这只/这种鸟"或追问词 → 接着上一只
    _has_bird = bool(find_birds(q))
    # "X 跟 Y 有什么区别" → 优先对比，不受 _has_bird 限制；只比两边都有的字段
    if _CMP.search(q):
        _all = find_birds(q)
        # 同一物种的两个叫法（麻雀 / 树麻雀 都是 Passer montanus）：直接说是同一种
        if len(_all) == 1:
            _one = _all[0][1]
            _nm = []
            for _al in (_one.get('alias') or []):
                if isinstance(_al, str) and len(_al) >= 2 and _al in q:
                    _nm.append(_al)
            if _nm:
                _txt = ('%s就是%s呀，是同一种鸟，学名 %s。'
                        '换个地方叫法不一样而已，不是什么两种。' %
                        (_nm[0], _one.get('zh'), _one.get('sci')))
                _ex = ((_one.get('sections') or {}).get('intro') or '').strip()
                if _ex:
                    _txt += _ex.split('。')[0] + '。'
                _LAST_BIRD = _one
                _HISTORY.append((q, _one))
                del _HISTORY[:-8]
                return {'ok': True, 'reply': _txt, 'mode': 'rag',
                        'birds': [{'zh': _one.get('zh'), 'sci': _one.get('sci'),
                                   'prob': 1.0, 'src': 'kb'}],
                        'ms': int((time.time() - t0) * 1000)}
        _cb = []
        for _kk, _vv in _all:
            if len(_cb) < 2:
                _cb.append(_vv)
        for _hq, _hv in reversed(_HISTORY):
            if len(_cb) >= 2:
                break
            if all((_hv.get("zh") or "") != (x.get("zh") or "") for x in _cb):
                _cb.append(_hv)
        if len(_cb) >= 2:
            _a, _b = _cb[0], _cb[1]
            _fa = _a.get("fields") or {}
            _fb = _b.get("fields") or {}
            _lines = []
            _dims = [d for d in _canon_dims(_fa) if _canon_get(_fb, d)]
            for _k in _dims:
                _va = _canon_get(_fa, _k)
                _vb = _canon_get(_fb, _k)
                if not (_va and _vb):
                    continue
                if _va == _vb:
                    _lines.append("%s 都一样：%s" % (_k, _va))
                else:
                    _lines.append("%s：%s 是 %s；%s 是 %s" % (_k, _a.get("zh"), _va, _b.get("zh"), _vb))
                if len("；".join(_lines)) > 240:
                    break
            if not _lines:
                _sA = (_a.get('sections') or {})
                _sB = (_b.get('sections') or {})
                _ia = (_sA.get('intro') or _a.get('summary_zh') or '').strip()
                _ib = (_sB.get('intro') or _b.get('summary_zh') or '').strip()
                if _ia or _ib:
                    _lines.append('%s\u3000%s' % (_a.get('zh'), _strip_name(_ia, _a.get('zh'))))
                    if _ib:
                        _lines.append('%s\u3000%s' % (_b.get('zh'), _strip_name(_ib, _b.get('zh'))))
            if _lines:
                _cmp = "老大问区别呀。%s 和 %s 比一比：%s。" % (_a.get("zh"), _b.get("zh"), "；".join(_lines))
                _LAST_BIRD = _b
                _HISTORY.append((q, _b))
                del _HISTORY[:-8]
                return {"ok": True, "reply": _cmp, "mode": "rag",
                        "birds": [{"zh": _a.get("zh"), "sci": _a.get("sci"), "prob": 1.0, "src": "compare"},
                                  {"zh": _b.get("zh"), "sci": _b.get("sci"), "prob": 1.0, "src": "compare"}],
                        "ms": int((time.time() - t0) * 1000)}

    _INTENT_ANY = (not re.match(r'^(你|您|恋恋)', (q or '').strip())) and re.search(
        r'(吃什么|吃啥|食性|住哪|住在|多大|多重|多长|长什么样|叫声|怎么叫|筑巢|营巢|繁殖|'
        r'保护|能养|还叫什么|冷知识|区别|在哪|分布)', q)
    if _LAST_BIRD and re.search(r'(\u80fd\u517b|\u53ef\u4ee5\u517b|\u5f53\u5ba0\u7269|\u597d\u4e0d\u597d\u517b|\u80fd\u4e0d\u80fd\u517b|\u517b\u4e00\u53ea|\u60f3\u517b)', q or ''):
        _kv = _LAST_BIRD
        _kw = _tpl_bird(q, _kv)
        if _kw and len(_kw) > 8:
            _LAST_BIRD = _kv
            return {'ok': True, 'reply': _kw, 'mode': 'rag', 'ms': int((time.time() - t0) * 1000),
                    'bird': {'zh': _kv.get('zh', ''), 'sci': _kv.get('sci', '')}, 'src': 'kb'}
    if (not _has_bird) and _LAST_BIRD and (_PRONOUN.search(q) or _FOLLOW.search(q) or _DEEP.search(q) or _INTENT_ANY):
        _v0 = _LAST_BIRD
        # 纯追问（"再详细点"）且上一轮已给过全文 → 换角度：改用结构化字段逐条展开
        if (_FOLLOW.search(q) or _DEEP.search(q)) and not _PRONOUN.search(q):
            _detail = _tpl_bird(q, _v0) or _ans_model(q, _v0, 3)
            if _detail:
                return {"ok": True, "reply": _detail, "mode": "rag",
                        "birds": [{"zh": _v0.get("zh"), "sci": _v0.get("sci"),
                                  "prob": 1.0, "src": "detail"}],
                        "ms": int((time.time() - t0) * 1000)}
        _t0 = _ans_model(q, _v0, 2) if _v0.get('sections') else _RAG_MODEL(q, [(_v0.get("zh"), _v0)])
        if not _t0:
            _t0 = _tpl_bird(q, _v0)
        if _t0:
            return {"ok": True, "reply": _t0, "mode": "rag",
                    "birds": [{"zh": _v0.get("zh"), "sci": _v0.get("sci"),
                              "prob": 1.0, "src": "context"}],
                    "ms": int((time.time() - t0) * 1000)}
    # 泛称兜底："你认识乌鸦吗"这种，知识库里没有"乌鸦"这个中文名
    if not _has_bird:
        _fam = find_familiar(q)
        if _fam:
            _v1 = _fam[0][1]
            _t1 = _RAG_MODEL(q, _fam)
            if not _t1:
                _t1 = _tpl_bird(q, _v1)
            if _t1:
                _LAST_BIRD = _v1
                _HISTORY.append((q, _v1))
                del _HISTORY[:-5]
                return {"ok": True, "reply": _t1, "mode": "rag",
                        "birds": [{"zh": _v1.get("zh"), "sci": _v1.get("sci"),
                                  "prob": 1.0, "src": "familiar"}],
                        "ms": int((time.time() - t0) * 1000)}
    _birds0 = find_birds(q)          # 先看问题里有没有鸟名
    if not _birds0:
        # 追问（再详细一点 / 说说看 / 还有呢）：上一只鸟还在，就接着说它
        if _LAST_BIRD and _FOLLOW.search((q or "").strip()) and not find_birds(q):
            _v2 = _LAST_BIRD
            _t2 = _tpl_bird(q, _v2)
            if _t2:
                return {"ok": True, "reply": _t2, "mode": "rag",
                        "birds": [{"zh": _v2.get("zh"), "sci": _v2.get("sci"),
                                  "prob": 1.0, "src": "followup"}],
                        "ms": int((time.time() - t0) * 1000)}
        # 上一个聊的是东方角色 → 「详细介绍一下呗 / 还有呢 / 说说她」接着讲她
        if _LAST_SUBJ and (_FOLLOW.search((q or '').strip()) or _DEEP.search((q or '').strip())
                              or re.search(r'(介绍|说说|讲讲|再讲|多讲|多聊|聊聊|她|他|这位|这个人|她的|他的)', q or '')) \
                and not find_touhou(q):
            _q2 = re.sub(r'(她|他)(的)?', lambda m: (_LAST_SUBJ.get('zh') or '') + (m.group(2) or ''), q or '')
            _ts = _tpl_touhou(_q2, [_LAST_SUBJ])
            if _ts:
                _LAST_BIRD = {}
                return {'ok': True, 'reply': _ts, 'mode': 'touhou',
                        'birds': [], 'touhou': [_LAST_SUBJ.get('zh')],
                        'ms': int((time.time() - t0) * 1000)}
        # 主观题最具体，先问
        # 两个角色之间的关系（"灵梦和魔理沙什么关系"）
        _t = find_touhou(q)
        if _t:
            _LAST_SUBJ = _t[0]
        if len(_t) >= 2 and re.search(r'(什么关系|关系怎么样|关系如何|处得|交情|来往|合得来|怎么认识)', q):
            _A, _B = _t[0], _t[1]
            _za = (_A.get('zh') or _A.get('name') or '').strip()
            _zb = (_B.get('zh') or _B.get('name') or '').strip()
            _sa = ((_A.get('view') or {}).get('call') or _za.split('·')[0]).strip()
            _sb = ((_B.get('view') or {}).get('call') or _zb.split('·')[0]).strip()
            _bits = []
            for _src_it, _other, _other_s in ((_A, _zb, _sb), (_B, _za, _sa)):
                _tx = _src_it.get('text') or ''
                _cand = []
                for _s in re.split(r'[。！？' + chr(10) + r']', _tx):
                    _s = _s.strip()
                    if len(_s) < 8 or len(_s) > 90:
                        continue
                    if any(b in _s for b in _BAD_SENT):
                        continue
                    if ('：' in _s) or ('&' in _s) or ('＆' in _s) or ('・' in _s) or ('、' in _s and len(_s) < 16):
                        continue
                    if ('BOSS' in _s) or ('关卡' in _s) or ('自机' in _s) or ('初登场' in _s):
                        continue
                    if _s.startswith(('（', '由于', '另外', '此外', '而')):
                        continue
                    if re.search(r'(出场|Ending|妖精大战争|程度的能力|能力、|并列|一设|二设)', _s):
                        continue
                    if not ((_other in _s) or (_other_s in _s)):
                        continue
                    _sc = 0
                    if re.search(r'(朋友|搭档|旧识|认识|一起|常来|总是|关系|照顾|帮忙|主人|姐妹|同伴|对手|师徒|陪|吵架|打架|住在|对方|常常来|常去|服侍|伺候|打理|侍奉|照看)', _s):
                        _sc += 2
                    if (_za in _s) and (_zb in _s):
                        _sc += 3
                    if re.search(r'(\u548c|\u8ddf|\u4e0e|\u540c)\s*(' + re.escape(_other_s) + '|' + re.escape(_other) + ')', _s):
                        _sc += 2
                    if re.search(r'(相对的是|与之相对|相较|相比之下|妄想|她非常|他非常)', _s):
                        continue
                    if re.search(r'(每天就是|扫帚|打扫|喝茶|吃饭|睡觉|点心|平常|平时不怎么)', _s):
                        _sc -= 3
                    if re.search(r'(相对|较为|被视为|被称为|实际上|换言之|然而|一样地|据称)', _s):
                        _sc -= 2
                    _cand.append((_sc, len(_s), _s))
                if _cand:
                    _cand.sort(key=lambda x: (-x[0], x[1]))
                    if _cand[0][0] >= 0 and _cand[0][2] not in _bits:
                        _bits.append(_cand[0][2])
            _fa = (_A.get('view') or {}).get('view') or ''
            _fb = (_B.get('view') or {}).get('view') or ''
            _feel = ''
            if _fa:
                _feel = '恋恋看' + _sa + '，' + _fa.split('。')[0] + '。'
            elif _fb:
                _feel = '恋恋看' + _sb + '，' + _fb.split('。')[0] + '。'
            if _bits:
                _txt = ('%s和%s呀——' % (_sa, _sb)) + '。'.join(_bits[:2]) + '。' + _feel
            else:
                _txt = ('%s和%s呀——恋恋只知道她俩认识，具体怎么处的没细看过。' % (_sa, _sb)) + _feel
            _LAST_BIRD = {}
            return {'ok': True, 'reply': _txt, 'mode': 'touhou',
                    'birds': [], 'touhou': [_za, _zb],
                    'ms': int((time.time() - t0) * 1000)}
        _se0 = _match_self(q)
        if _se0:
            return {'ok': True, 'reply': _se0, 'mode': 'self', 'birds': [],
                    'ms': int((time.time() - t0) * 1000)}

        _sq0 = _match_subj(q)
        if _sq0:
            return {'ok': True, 'reply': _sq0, 'mode': 'subj', 'birds': [],
                    'ms': int((time.time() - t0) * 1000)}

        _c = canon_reply(q)
        if _c:
            return {'ok': True, 'reply': _c, 'mode': 'canon', 'birds': [],
                    'ms': int((time.time() - t0) * 1000)}

        # 主观题（你觉得 X 怎么样）—— 排在关系之前，优先回答观感
        _sq = _match_subj(q)
        if _sq:
            return {'ok': True, 'reply': _sq, 'mode': 'subj', 'birds': [],
                    'ms': int((time.time() - t0) * 1000)}

        if (not _t) and (not _birds0) and re.search(
                r'(\u4ecb\u7ecd|\u8ba4\u8bc6|\u77e5\u9053|\u8bf4\u8bf4|\u8bb2\u8bb2)(\u4e00\u4e0b)?[^\s\uff0c\u3002\uff1f\uff01\u7684\u4e86\u5417\u5462\u5427\u554a]{2,5}$', q or ''):
            _unk = re.sub(r'.*(\u4ecb\u7ecd|\u8ba4\u8bc6|\u77e5\u9053|\u8bf4\u8bf4|\u8bb2\u8bb2)(\u4e00\u4e0b)?', '', q or '').strip()
            _NOPE = ('\u66f4\u591a', '\u8be6\u7ec6', '\u5177\u4f53', '\u522b\u7684', '\u4e00\u4e9b', '\u4e00\u4e0b', '\u4ec0\u4e48',
                     '\u4e1c\u897f', '\u77e5\u8bc6', '\u8fd9\u4e2a', '\u90a3\u4e2a', '\u4f60', '\u6211', '\u8bf4\u8bf4', '\u770b\u770b')
            if _unk and len(_unk) <= 8 and not any(_w in _unk for _w in _NOPE):
                return {'ok': True, 'reply': '\u604b\u604b\u6ca1\u542c\u8fc7\u300c' + _unk + '\u300d\u8fd9\u79cd\uff0c\u53ef\u80fd\u662f\u604b\u604b\u6ca1\u8bb0\u4e0b\u6765\u3002\u8981\u4e0d\u8981\u63cf\u8ff0\u4e00\u4e0b\u5b83\u957f\u4ec0\u4e48\u6837\uff1f',
                        'mode': 'self', 'birds': [], 'ms': int((time.time() - t0) * 1000)}
        # 情绪 / 关系（0ms，固定答案，绝不冷冰冰）
        _k, _a = _match_new(q)
        if _a:
            return {'ok': True, 'reply': _a, 'mode': _k, 'birds': [],
                    'ms': int((time.time() - t0) * 1000)}

        if _t:
            _LAST_SUBJ = _t[0]
            _p2 = build_touhou_prompt(q, _t)
            _txt = _tpl_touhou(q, _t)
            _LAST_BIRD = {}
            return {'ok': True, 'reply': _txt, 'mode': 'touhou',
                    'birds': [], 'touhou': [x['zh'] for x in _t],
                    'ms': int((time.time() - t0) * 1000)}

    # 多只鸟并列问（"分别介绍一下夜鹭、池鹭"）→ 每只单独一段，不许拼成一段
    if len(_birds0) >= 2 and _MULTI.search(q):
        _segs = []
        for _kk, _vv in _birds0[:4]:
            _one = _tpl_bird(q, _vv) or (_vv.get('summary_zh') or '')
            if _one:
                _segs.append('【' + (_vv.get('zh') or '') + '】' + _one)
        if _segs:
            _LAST_BIRD = _birds0[0][1]
            for _kk2, _vv2 in _birds0[:4]:
                _HISTORY.append((q, _vv2))
            del _HISTORY[:-8]
            return {'ok': True, 'reply': (chr(10) + chr(10)).join(_segs), 'mode': 'rag',
                    'birds': [{'zh': x[1].get('zh'), 'sci': x[1].get('sci'),
                              'prob': 1.0, 'src': 'kb'} for x in _birds0[:4]],
                    'ms': int((time.time() - t0) * 1000)}

    birds = _birds0

    if birds:
        _v = birds[0][1]
        _LAST_BIRD = _v
        _HISTORY.append((q, _v))
        del _HISTORY[:-5]
        if _v.get('sections'):
            if re.search(r'(\u80fd\u517b|\u53ef\u4ee5\u517b|\u5f53\u5ba0\u7269|\u597d\u4e0d\u597d\u517b|\u517b\u4e00\u53ea|\u60f3\u517b|'
                         r'\u5bff\u547d|\u80fd\u6d3b|\u6d3b\u591a\u5c11|\u51e0\u5c81|\u6210\u5e74|\u667a\u5546|\u806a\u660e|\u667a\u529b|'
                         r'\u51f6\u4e0d\u51f6|\u6e29\u987a|\u4eb2\u4eba|\u901a\u4eba\u6027|\u8bb0\u4ec7|\u4f1a\u8bf4\u8bdd|\u8ba4\u4eba|\u5fe0\u8bda|'
                         r'\u591a\u5c11\u94b1|\u4ef7\u683c)', q or ''):
                _txt = _tpl_bird(q, _v)      # 库外细节 / 能不能养：走字段闸门，别让模型瞎补
            else:
                if _DEEP.search(q or '') or re.search(r'(\u8be6\u7ec6|\u66f4\u591a|\u518d\u591a|\u63a5\u7740\u8bf4|\u8fd8\u6709\u5417|\u518d\u8bb2\u8bb2|\u5168\u90e8|\u6240\u6709|\u8d44\u6599|\u5b8c\u6574)', q or ''):
                    _txt = _tpl_bird(q, _v)   # \u8981\u8be6\u7ec6 = \u628a\u5e93\u91cc\u7684\u4e1c\u897f\u5168\u6446\u51fa\u6765
                elif re.search(r'(\u77e5\u9053|\u8ba4\u8bc6|\u542c\u8bf4\u8fc7|\u662f\u4ec0\u4e48|\u4ec0\u4e48\u9e1f|\u54ea\u79cd\u9e1f|\u4ecb\u7ecd|\u8bf4\u8bf4|\u8bb2\u8bb2)', q or ''):
                    _txt = _ans_model(q, _v, 2) or _tpl_bird(q, _v)
                else:
                    _txt = _ans_model(q, _v, 2) or _tpl_bird(q, _v)
        else:
            _txt = _RAG_MODEL(q, birds)
            if not _txt:
                _txt = _tpl_bird(q, _v)
        if _txt:
            _LAST_BIRD = _v
            return {'ok': True, 'reply': _txt, 'mode': 'rag',
                    'birds': [{'zh': _v.get('zh'), 'sci': _v.get('sci'),
                              'prob': 1.0, 'src': 'kb'}],
                    'ms': int((time.time() - t0) * 1000)}

    # 既没认出鸟，也没命中任何固定分支 → 交给模型闲聊
    _BAD_SELF = re.compile(r'弟弟恋恋|我和恋恋|恋恋和我|我的弟弟|作为恋恋的|伴侣恋恋|她的第三只眼已经闭')
    try:
        _gen = generate(q, SYS_CHAT, max_new=260, sample=True)
    except Exception:
        _gen = ''
    _gen = (_gen or '').strip()
    if _gen and _BAD_SELF.search(_gen):
        _gen = ''
    # 模型被 token 上限截断时，砍到最后一个完整句，别留半句
    if _gen and _gen[-1] not in '。！？…）"』」':
        _cut = max(_gen.rfind('。'), _gen.rfind('！'), _gen.rfind('？'))
        if _cut >= len(_gen) // 2:
            _gen = _gen[:_cut + 1]
        else:
            _gen = _gen.rstrip('，、；：,;:') + '……'
    _gen = _polish_chat(_gen)
    if re.search(r'(鸟纲|雀形目|亚种|拉丁|[（(][A-Za-z]{4,})', _gen or ''):
        _gen = '这个恋恋说不好。老大要是问鸟，把名字或者照片给恋恋，恋恋能说清楚。'
    if not _gen:
        _gen = '嗯……恋恋没太听明白，老大再说一遍嘛。'
    return {'ok': True, 'reply': _gen, 'mode': 'chat', 'birds': [],
            'ms': int((time.time() - t0) * 1000)}
_FALLBACK_CHAT = True
class H(BaseHTTPRequestHandler):
    def _j(self, code, obj):
        b = json.dumps(obj, ensure_ascii=False).encode('utf-8')
        self.send_response(code)
        self.send_header('Content-Type', 'application/json; charset=utf-8')
        self.send_header('Content-Length', str(len(b)))
        self.send_header('Access-Control-Allow-Origin', '*')
        self.send_header('Access-Control-Allow-Headers', 'Content-Type')
        self.end_headers(); self.wfile.write(b)

    def do_OPTIONS(self):
        self.send_response(204)
        self.send_header('Access-Control-Allow-Origin', '*')
        self.send_header('Access-Control-Allow-Headers', 'Content-Type')
        self.send_header('Access-Control-Allow-Methods', 'POST, GET, OPTIONS')
        self.end_headers()

    def do_GET(self):
        p = urlparse(self.path).path
        if p == '/health':
            self._j(200, {'status': 'ok', 'kb': len(_KB), 'model_ready': _MODEL is not None})
        else:
            self._j(404, {'ok': False, 'error': 'not found'})

    def do_POST(self):
        p = urlparse(self.path).path
        if p != '/api/chat':
            return self._j(404, {'ok': False, 'error': 'not found'})
        try:
            n = int(self.headers.get('Content-Length') or 0)
            body = json.loads(self.rfile.read(n).decode('utf-8') or '{}')
            q = (body.get('question') or '').strip()
            if not q:
                return self._j(400, {'ok': False, 'error': '空问题'})
            self._j(200, answer(q))
        except Exception as e:
            self._j(500, {'ok': False, 'error': f'{type(e).__name__}: {e}'})

    def log_message(self, *a):
        pass


def main():
    load_kb()
    load_model()
    srv = ThreadingHTTPServer(('127.0.0.1', PORT), H)
    print(f'对话服务 http://127.0.0.1:{PORT}/  (POST /api/chat, GET /health)', flush=True)
    srv.serve_forever()


def _tpl_bird(q, v):
    """模板出口：正文里的旧正名统一换成用户提问时用的名字"""
    _txt = _tpl_bird_inner(q, v)
    _dn = _prefer_name(q, v)
    _zn = (v.get('zh') or '').strip()
    if _txt and _dn and _zn and _dn != _zn:
        # 只在「独立成词」处替换：喜鹊里的「鹊」、鹊属里的「鹊」都不动
        _pat = re.compile('(?<![一-龥])' + re.escape(_zn) + '(?![一-龥])')
        _txt = _pat.sub(_dn, _txt)
    return _txt


if __name__ == '__main__':
    main()
