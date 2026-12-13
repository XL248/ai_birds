# ai/ —— 项目内置的 AI 运行时（模型 + 知识库 + 服务代码）

> 本目录是从开发仓库搬进来的**运行所需最小集**，不含训练数据（49 GB 训练图不进仓库）。
> 目标：`aibirds` 单独拷走就能跑起来，不再依赖外部 `birdAI` 目录。

## 目录

```
ai/
├─ imageAI/                     识图服务（端口 8000）
│  ├─ src/birdai/               代码：config/model/dataset/train/evaluate/export/serve …
│  ├─ deliverables/             训练产物（真正要用的模型，共 41 MB）
│  │  ├─ birds.onnx             主模型 1362 类，22.99 MB
│  │  ├─ classes.json           1362 类词表
│  │  ├─ preprocess.json        预处理契约（224 / mean / std / RGB / NCHW）
│  │  ├─ threshold.json         拒识阈值与覆盖率表
│  │  ├─ knowledge.json         早期 23 条知识（保留，线上对话不走它）
│  │  ├─ persona.json
│  │  └─ sub/birds_sub.onnx     536 类子模型 + classes_sub.json
│  ├─ data/avatars/             运行期头像槽位（自动创建）
│  ├─ runs/                     训练历史（现在为空）
│  ├─ serve.cmd  train.cmd      双击启动脚本
│  └─ requirements.txt
└─ serverAI/                    对话服务（端口 8001）
   ├─ chat_service.py           RAG + Qwen2.5-1.5B
   ├─ train_lora.py              LoRA 微调脚本
   ├─ make_lora_data3.py        指令数据构造
   ├─ data/                     知识库 155 个 json
   │  ├─ knowledge_chat.json    1109 条物种摘要（中/英/观察数）
   │  ├─ knowledge_v2*.json     150 个分片 ≈ 1506 条七节知识
   │  ├─ kb_raw.json            1362 条原始抓取
   │  └─ cn_flags.json
   ├─ lora_out/v7/              LoRA 适配器（73.9 MB + tokenizer）
   └─ models/Qwen2.5-1.5B-Instruct/   基座模型（2.9 GB）
```

## 路径怎么来的（不需要改代码）

- `imageAI/src/birdai/config.py` 里 `ROOT = Path(__file__).parents[2]` → 解析到 `ai/imageAI`，所以 `DATA/RUNS/DELIV` 自动指向本目录下的 `data/ runs/ deliverables/`。
- `serverAI/chat_service.py` 用 `_HERE` 拼接 `data/ models/`，同样自洽。
- `scripts/start-ai.ps1` 的探测顺序：`$env:BIRDAI_ROOT` → **`ai`** → `..\birdAI` → `birdAI` → `..\..\birdAI`，本目录存在就优先用它。

## 启动

```powershell
cd aibirds
.\scripts\start-all.ps1        # 前端 5173 + 后端 8081 + AI 8000/8001
# 或只起 AI
.\scripts\start-ai.ps1
```

单独验证：

```powershell
curl http://127.0.0.1:8000/api/ai/classes                       # 应返回 1362 类
curl http://127.0.0.1:8001/health                               # {"status":"ok","kb":1320,"model_ready":true}
curl -F "file=@样张.jpg" http://127.0.0.1:8000/api/ai/identify   # top-5
curl -H "Content-Type: application/json" -d "{\"question\":\"蓝喉太阳鸟吃什么？\",\"sci\":\"Aethopyga_gouldiae\"}" http://127.0.0.1:8001/api/chat
```

### 解释器（本机实测）

`start-ai.ps1` 会自动探测：识图服务需要 `onnxruntime`，对话服务需要 `torch + transformers + peft`。

| 服务 | 本机实际使用的解释器 |
|---|---|
| 识图 8000 | `D:\jiqixuexi\conda\python.exe`（py 3.14，onnxruntime 1.31.0） |
| 对话 8001 | `D:\jiqixuexi\conda\envs\dl-env\python.exe`（py 3.10，torch 2.14+cu130 / transformers 4.57.6 / peft 0.21.3 / accelerate 1.15.0） |

换机器时按 `serverAI/requirements.txt` 装依赖即可，脚本会用 `BIRDAI_CHAT_PYTHON` / `BIRDAI_IMAGE_PYTHON` 覆盖。

## 训练相关（不随本目录走）

训练需要数据（`imageAI/data/raw/`，约 49 GB），不在本仓库。要重训时用环境变量把数据指回开发目录：

```powershell
$env:BIRDEXAM_DATA = "<训练数据目录>"
$env:BIRDEXAM_RUNS = "<曲线输出目录>"
cd ai\imageAI
.\train.cmd
```

## 版本说明

- 模型（`birds.onnx`）时间戳 2026-11-18，对应**早期数据版本**；之后数据集扩充到 1362 类 / 96,751 张（2026-12-13），两者尚未重新对齐。
- 知识库与 LoRA 为 2026-11-21 版本。
- 大文件（基座模型、适配器、模型产物）按项目要求**不加入 `.gitignore`**；`.gitignore` 只排除 `.env`、`*.key/*.pem`、`*secret*` 等敏感项与运行期临时文件。
