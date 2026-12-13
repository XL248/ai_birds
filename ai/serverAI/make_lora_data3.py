# -*- coding: utf-8 -*-
"""补数据：泛化问法（env/hunt/rhythm/社交/能不能养）+ 名字由来 + 东方关系
原则：只写库里有的，字段空就跳过，绝不编造。
产出 data/lora_train3.jsonl（在 lora_train2 基础上追加，不覆盖旧的）
"""
import glob
import io
import json
import os
import random
import sys

BASE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(BASE, 'data')
SYS = io.open(os.path.join(BASE, 'data', 'lora_eval.jsonl'), encoding='utf-8').readline() \
    if os.path.exists(os.path.join(BASE, 'data', 'lora_eval.jsonl')) else ''

random.seed(20261120)

TAILS = [
    '恋恋记这些记得挺牢的。',
    '要是想看活的，得挑对地方去等。',
    '这些恋恋都是从资料里一点点攒起来的。',
    '',
    '',
]


def row(q, a):
    return {'messages': [{'role': 'user', 'content': q},
                         {'role': 'assistant', 'content': a}]}


def load_v2():
    seen, out = set(), []
    for f in sorted(glob.glob(os.path.join(DATA, 'knowledge_v2*.json'))):
        try:
            d = json.load(io.open(f, encoding='utf-8'))
        except Exception:
            continue
        if not isinstance(d, dict):
            continue
        for k, v in d.items():
            if k == '_meta' or not isinstance(v, dict):
                continue
            z = (v.get('zh') or '').strip()
            if not z or z in seen:
                continue
            seen.add(z)
            out.append(v)
    return out


def clean(x, n=120):
    x = (x or '').strip().rstrip('。')
    if len(x) > n:
        x = x[:n] + '…'
    return x


def body_generic(v, key):
    b = v.get('behavior') or {}
    h = v.get('habitat') or {}
    return {'env': h.get('env'), 'hunt': b.get('hunt'), 'rhythm': b.get('rhythm'),
            'social': b.get('social')}.get(key) or ''


RE_ENV = ['%s一般待在什么地方呀', '%s喜欢什么环境', '想找%s该去哪儿',
          '%s住的地方是什么样']
RE_HUNT = ['%s怎么找吃的', '%s捕食有什么讲究', '%s觅食的时候什么样',
           '%s是怎么抓到食物的']
RE_RHY = ['%s一天里什么时候活动', '%s是白天出来还是晚上出来', '%s什么时候最活跃',
          '%s的作息是什么样的']
RE_SOC = ['%s是群居的吗', '%s喜欢扎堆吗', '%s平时都自己待着吗',
          '%s会不会凑成一大群']
RE_KEEP = ['%s能养吗', '%s可以当宠物养吗', '我想养一只%s行不行',
           '%s好不好养']

HEAD = ['%s呀，', '哦，%s——', '%s嘛，', '问%s这个呀，']


def gen_bird(rows):
    out = []
    for v in rows:
        z = (v.get('zh') or '').strip()
        if not z or len(z) > 12:
            continue
        for key, pool in (('env', RE_ENV), ('hunt', RE_HUNT),
                          ('rhythm', RE_RHY), ('social', RE_SOC)):
            txt = clean(body_generic(v, key))
            if len(txt) < 8:
                continue
            q = random.choice(pool) % z
            a = random.choice(HEAD) % z + txt + '。'
            if random.random() < 0.3:
                t = random.choice(TAILS)
                if t:
                    a += t
            out.append(row(q, a))
        # 能不能养：明确拒绝，不编
        prot = v.get('protection') or {}
        law = clean(prot.get('law'), 60)
        a = random.choice(HEAD) % z + '不行呀，野生鸟类不能抓、也不能养。'
        if law:
            a += '它在中国是%s。' % law
        out.append(row(random.choice(RE_KEEP) % z, a))
    return out


RE_NAME = ['%s为什么叫这个名字', '%s的名字是怎么来的', '%s这名字有什么讲究',
           '%s还有什么别的叫法']
RE_NAME_ALT = ['%s还叫什么', '%s有别的名字吗', '%s俗称是什么']


def gen_name(rows):
    out = []
    for v in rows:
        z = (v.get('zh') or '').strip()
        if not z or len(z) > 12:
            continue
        intro = (v.get('intro') or '').strip()
        al = [a for a in (v.get('alias') or []) if a and a != z]
        text = ''
        for sent in intro.replace('！', '。').replace('？', '。').split('。'):
            s = sent.strip()
            if len(s) < 10:
                continue
            if any(w in s for w in ('得名', '又叫', '俗称', '别名', '名字', '称它为',
                                    '叫它', '因其', '因为')):
                text = s
                break
        say = ('它也叫%s。' % '、'.join(al[:3])) if al else ''
        why = text if any(w in (text or '') for w in
                          ('得名', '因其', '因为', '叫它', '称它为')) else ''
        if why:
            ans = why.rstrip('。') + '。'
            if say and say.rstrip('。') not in ans:
                ans = say + ans
            q = random.choice(RE_NAME) % z
        elif say:
            ans = say
            q = random.choice(RE_NAME_ALT) % z
        else:
            continue
        out.append(row(q, random.choice(HEAD) % z + ans))
    return out


def gen_touhou():
    p = os.path.join(DATA, 'touhou_view.json')
    kb = os.path.join(DATA, 'touhou_kb.json')
    if not (os.path.exists(p) and os.path.exists(kb)):
        return []
    view = json.load(io.open(p, encoding='utf-8'))
    items = json.load(io.open(kb, encoding='utf-8'))
    if isinstance(items, dict):
        items = list(items.values())
    byname = {}
    for it in items:
        nm = (it.get('name') or '').strip()
        if nm:
            byname[nm] = it
    out = []
    for nm, vw in view.items():
        call = (vw.get('call') or nm).strip()
        rel = (vw.get('rel') or '').strip()
        viewt = (vw.get('view') or '').strip()
        if rel:
            for q in ('你和%s是什么关系' % call, '你跟%s熟吗' % call,
                      '你怎么看%s' % call):
                out.append(row(q, rel))
        if viewt:
            for q in ('%s是个什么样的存在' % call, '你觉得%s怎么样' % call):
                out.append(row(q, viewt))
    return out


def main():
    rows = load_v2()
    bird = gen_bird(rows)
    nm = gen_name(rows)
    th = gen_touhou()
    print('鸟类条目 %d ｜ 泛化 %d ｜ 名字 %d ｜ 东方 %d' % (len(rows), len(bird), len(nm), len(th)))

    base = os.path.join(DATA, 'lora_train2.jsonl')
    out_p = os.path.join(DATA, 'lora_train3.jsonl')
    n = 0
    with io.open(out_p, 'w', encoding='utf-8') as f:
        for line in io.open(base, encoding='utf-8'):
            line = line.strip()
            if line:
                f.write(line + '\n')
                n += 1
        for r in bird + nm + th:
            f.write(json.dumps(r, ensure_ascii=False) + '\n')
            n += 1
    print('写出 %s：%d 条（原 %d + 新 %d）' % (out_p, n, 0, len(bird + nm + th)))
    for r in (bird[:2] + nm[:2] + th[:2]):
        print('  ', r['messages'][0]['content'], '→', r['messages'][1]['content'][:60])


if __name__ == '__main__':
    main()
