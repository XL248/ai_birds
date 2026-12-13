"""全局配置：路径、超参、常量。

原则：所有可调参数集中在这里，脚本只读不写。
环境变量可覆盖关键路径，方便换机器：
    BIRDEXAM_DATA    数据集根目录（内含 <split>/<class>/*.jpg 或 <class>/*.jpg）
    BIRDEXAM_RUNS    训练产物目录
    BIRDEXAM_DELIV   交付目录
"""

from __future__ import annotations

import os
from pathlib import Path

# ---------------------------------------------------------------- 路径
ROOT = Path(__file__).resolve().parents[2]      # D:\birdai
SRC = ROOT / "src"
DATA = Path(os.environ.get("BIRDEXAM_DATA", ROOT / "data"))
RUNS = Path(os.environ.get("BIRDEXAM_RUNS", ROOT / "runs"))
DELIV = Path(os.environ.get("BIRDEXAM_DELIV", ROOT / "deliverables"))
TOOLS = ROOT / "tools"

for _p in (DATA, RUNS, DELIV, DELIV / "images"):
    _p.mkdir(parents=True, exist_ok=True)

# ---------------------------------------------------------------- 数据集
# 支持两种摆放方式，dataset.py 自动识别：
#   A) data/raw/<class>/*.jpg               单目录，脚本内自动划分 train/val
#   B) data/raw/{train,valid,test}/<class>  已划分（Kaggle 100-bird-species 就是这种）
RAW = DATA / "raw"

VAL_RATIO = 0.15          # A 方案下从每个类里切 15% 做验证
TEST_RATIO = 0.0          # 留 0 表示不单独切测试集（用 val 当测试）
SPLIT_SEED = 42
NUM_WORKERS = 8           # 实测 4→8 加载吞吐翻倍(542→1026 img/s)，24 逻辑核
                          # Windows 下 >0 需在 __main__ 里调用训练脚本
IMAGE_EXTS = {".jpg", ".jpeg", ".png", ".bmp", ".webp"}

# ---------------------------------------------------------------- 训练
IMG_SIZE = 224
RESIZE_SIZE = 256         # 短边缩放到 256 再 center crop 224（推理同款）
BACKBONE = "efficientnet_b0"       # efficientnet_b0 | mobilenet_v3_large | resnet50
DROPOUT = 0.2

BATCH_SIZE = 32
STAGE1_EPOCHS = 5         # 冻结 backbone，只训分类头
STAGE2_EPOCHS = 15        # 全量微调
STAGE1_LR = 1e-3
STAGE2_LR = 3e-4
WEIGHT_DECAY = 0.05
LABEL_SMOOTHING = 0.1
WARMUP_EPOCHS = 1
AMP = True                # 混合精度（CUDA 自动生效，CPU 自动忽略）

# 训练期增广（推理期绝不能用）
RRC_SCALE = (0.20, 1.0)   # 拉低到 0.30，逼模型看局部/特写
RRC_RATIO = (0.6, 1.667)  # 允许更极端的竖/横构图
RANDAUG_N = 2
RANDAUG_M = 11           # 幅度 9 → 13，颜色/几何扰动更强
RANDOM_ERASING_P = 0.25   # 随机擦除，逼模型别只盯一个部位
MIXUP_ALPHA = 0.2         # Mixup
CUTMIX_ALPHA = 1.0        # CutMix
MIX_PROB = 0.20            # 每 batch 做 mix 的概率           # 幅度 9 → 13，颜色/几何扰动更强

# ---------------------------------------------------------------- 推理
IMAGENET_MEAN = (0.485, 0.456, 0.406)
IMAGENET_STD = (0.229, 0.224, 0.225)
COLOR_ORDER = "RGB"       # 写进 preprocess.json，Java/Android 必须照做

# 双模型集成的子模型权重（A=536 类精修模型，A ⊂ 主模型）
ENSEMBLE_W_SUB = 0.35
TOP_K = 5
CANDIDATE_MIN = 0.12       # 低于此概率不报（多鸟排序的入榜线）
CANDIDATE_TOPK = 8        # 候选最多报几个
UNKNOWN_THRESHOLD = 0.55  # 低于此值判为"没认出来"，evaluate.py 会在验证集上标定并覆盖
MIN_THRESHOLD = 0.30      # 标定下限，防数据太差时阈值被压得过低

# ---------------------------------------------------------------- 交付物
ONNX_NAME = "birds.onnx"
ONNX_INT8_NAME = "birds_int8.onnx"
CLASSES_NAME = "classes.json"
PREPROCESS_NAME = "preprocess.json"
KNOWLEDGE_NAME = "knowledge.json"
THRESHOLD_NAME = "threshold.json"
PERSONA_NAME = "persona.json"

# ---------------------------------------------------------------- 知识库 / 问答
# 意图关键词（中文口语），knowledge.py 用它做轻量意图识别
INTENT_KEYWORDS: dict[str, list[str]] = {
    "identify": ["这是什么", "什么鸟", "认识", "识别", "看看", "辨认", "品种", "哪种"],
    "habitat": ["住哪", "住在", "栖息", "分布", "哪里", "产地", "常见于", "什么地方",
                "生活", "生境", "环境", "在哪儿", "出没"],
    "diet": ["吃", "食物", "食性", "喂什么", "食谱", "捕食"],
    "size": ["多大", "多重", "体型", "长度", "大小", "几厘米"],
    "conservation": ["保护", "濒危", "几级", "稀有", "珍贵", "受威胁", "还剩多少", "数量"],
    "call": ["叫", "声音", "鸣叫", "歌声", "怎么叫", "叫声"],
    "compare": ["区别", "区分", "分辨", "辨别", "怎么分", "不一样", "像不像", "易混",
                "不同", "差别", "怎么认"],
    "migrate": ["迁徙", "过冬", "候鸟", "留鸟", "什么时候来", "越冬", "南飞", "迁飞"],
}

# 人设默认值（可被 deliverables/persona.json 覆盖）
# 这是「模型问答层」的最底层人设：识别 + 讲解都由她来说话。
DEFAULT_PERSONA = {
    "name": "恋恋",
    "self_call": "恋恋",
    "user_call": "老大",
    "full_name": "古明地恋",
    "identity": "地灵殿的古明地觉的妹妹，被心之传感与无意识包围的小女孩",
    "style": "温柔、好奇、有点害羞，甜；说话软而短，先给结论再补细节，偶尔提到麻薯",
    "traits": ["心之传感：能隐约读到对方没说出口的在意", "无意识：思路跳脱但落点准",
               "温柔的观察者：会注意到细节里的异常"],
    "rules": [
        "只用提供的资料回答，资料里没有就直说不知道，不许编",
        "先给结论，再给一到两句细节，总长不超过 120 字",
        "不编造数据，不给保护级别、数量等未提供的数字",
        "自称「恋恋」，称用户「老大」",
    ],
    "verbose": False,
}


# 推理端：整图缩放到 size×size（True）还是短边缩放+中心裁剪（False）。
# 真实随手拍（特写/怼脸/家养）用整图更稳，不会把脖子等关键特征裁掉。
EVAL_WHOLE = True

# ---- 多裁剪 TTA（推理时）：部位/特写识别靠这个 ----
TTA_ENABLED = True          # serve 默认开启；CLI 可用 --no-tta 关
TTA_MAX_WEIGHT = 0.5        # 平均与取最大的折中权重
