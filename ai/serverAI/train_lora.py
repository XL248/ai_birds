# -*- coding: utf-8 -*-
"""LoRA 微调 Qwen2.5-1.5B-Instruct（恋恋人格 + 东方/鸟类知识）。

用法：
    python train_lora.py                 # 默认跑 3 epoch
    python train_lora.py --epochs 2
"""
import argparse
import io
import json
import os
import time

import torch
from datasets import Dataset
from peft import LoraConfig, get_peft_model
from transformers import (AutoModelForCausalLM, AutoTokenizer,
                          DataCollatorForSeq2Seq, Trainer, TrainingArguments)

BASE = os.path.dirname(os.path.abspath(__file__))
MODEL_DIR = os.path.join(BASE, 'models', 'Qwen2.5-1.5B-Instruct')
DATA = os.path.join(BASE, 'data', 'lora_train.jsonl')
OUT_DIR = os.path.join(BASE, 'lora_out')
MAX_LEN = 512


def load_rows(path=None):
    rows = []
    with io.open(path or DATA, encoding='utf-8') as f:
        for line in f:
            line = line.strip()
            if line:
                rows.append(json.loads(line))
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--epochs', type=float, default=3)
    ap.add_argument('--lr', type=float, default=2e-4)
    ap.add_argument('--batch', type=int, default=2)
    ap.add_argument('--accum', type=int, default=8)
    ap.add_argument('--rank', type=int, default=16)
    ap.add_argument('--maxlen', type=int, default=MAX_LEN)
    ap.add_argument('--out', default=OUT_DIR)
    ap.add_argument('--data', default=DATA)
    ap.add_argument('--name', default='v5')
    ap.add_argument('--resume', default='', help='已有 adapter 目录，接着练')
    ap.add_argument('--eval-rows', type=int, default=300,
                    help='从数据里留出多少条做验证集（不参与训练）')
    ap.add_argument('--patience', type=int, default=1,
                    help='eval_loss 连续几轮不降就停')
    args = ap.parse_args()

    print('加载 tokenizer / 模型 ...', flush=True)
    tok = AutoTokenizer.from_pretrained(MODEL_DIR, trust_remote_code=True)
    if tok.pad_token is None:
        tok.pad_token = tok.eos_token
    model = AutoModelForCausalLM.from_pretrained(
        MODEL_DIR, dtype=torch.bfloat16, device_map={'': 0}, trust_remote_code=True)
    model.config.use_cache = False
    model.gradient_checkpointing_enable()

    lcfg = LoraConfig(
        r=args.rank, lora_alpha=args.rank * 2, lora_dropout=0.05, bias='none',
        task_type='CAUSAL_LM',
        target_modules=['q_proj', 'k_proj', 'v_proj', 'o_proj',
                        'gate_proj', 'up_proj', 'down_proj'],
    )
    if args.resume:
        from peft import PeftModel
        print('接着练：%s' % args.resume, flush=True)
        model = PeftModel.from_pretrained(model, args.resume, is_trainable=True)
    else:
        model = get_peft_model(model, lcfg)
    model.print_trainable_parameters()

    raw = load_rows(args.data)
    print('样本数:', len(raw), flush=True)

    n_ev = max(1, min(args.eval_rows, len(raw) // 10))
    step = max(1, len(raw) // n_ev)
    ev_raw = raw[::step][:n_ev]
    tr_raw = [r for i, r in enumerate(raw) if not (i % step == 0 and i // step < n_ev)]
    print('训练 %d 条 / 留出验证 %d 条' % (len(tr_raw), len(ev_raw)), flush=True)
    raw = tr_raw

    def encode(ex):
        msgs = ex['messages']
        prompt_ids = tok.apply_chat_template(
            msgs[:-1], tokenize=True, add_generation_prompt=True)
        full_ids = tok.apply_chat_template(msgs, tokenize=True)
        if len(full_ids) > args.maxlen:
            full_ids = full_ids[:args.maxlen]
        labels = [-100] * len(prompt_ids) + full_ids[len(prompt_ids):]
        labels = labels[:len(full_ids)]
        return {'input_ids': full_ids, 'labels': labels,
                'attention_mask': [1] * len(full_ids)}

    ds = Dataset.from_list(raw).map(encode, remove_columns=['messages'],
                                    desc='tokenize')
    ds_ev = Dataset.from_list(ev_raw).map(encode, remove_columns=['messages'],
                                          desc='tokenize-eval')
    print('token 长度中位:', sorted(len(x) for x in ds['input_ids'])[len(ds) // 2],
          flush=True)

    collator = DataCollatorForSeq2Seq(tok, padding=True, label_pad_token_id=-100)

    import inspect
    _sig = inspect.signature(TrainingArguments.__init__).parameters
    _ek = 'eval_strategy' if 'eval_strategy' in _sig else 'evaluation_strategy'
    _ev_kw = {_ek: 'epoch', 'load_best_model_at_end': True,
              'metric_for_best_model': 'eval_loss', 'greater_is_better': False}
    targs = TrainingArguments(
        output_dir=args.out,
        num_train_epochs=args.epochs,
        **_ev_kw,
        per_device_train_batch_size=args.batch,
        gradient_accumulation_steps=args.accum,
        learning_rate=args.lr,
        lr_scheduler_type='cosine',
        warmup_steps=20,
        logging_steps=10,
        save_strategy='epoch',
        save_total_limit=2,
        bf16=True,
        gradient_checkpointing=True,
        report_to=[],
        remove_unused_columns=False,
        dataloader_num_workers=0,
    )

    from transformers import EarlyStoppingCallback
    trainer = Trainer(model=model, args=targs, train_dataset=ds,
                      eval_dataset=ds_ev, data_collator=collator,
                      callbacks=[EarlyStoppingCallback(
                          early_stopping_patience=args.patience)])

    t0 = time.time()
    trainer.train()
    print('训练耗时 %.1f 分钟' % ((time.time() - t0) / 60), flush=True)
    try:
        _m = trainer.evaluate()
        print('留出验证 eval_loss = %.4f' % _m.get('eval_loss', -1), flush=True)
    except Exception as e:
        print('eval 失败:', e, flush=True)

    final = os.path.join(args.out, args.name)
    model.save_pretrained(final)
    tok.save_pretrained(final)
    print('适配器已保存:', final, flush=True)
    for fn in os.listdir(final):
        p = os.path.join(final, fn)
        if os.path.isfile(p):
            print('  %-28s %8.2f MB' % (fn, os.path.getsize(p) / 1e6))


if __name__ == '__main__':
    main()
