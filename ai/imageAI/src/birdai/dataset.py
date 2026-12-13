"""数据集加载与图像增广。

自动识别两种摆放方式：
  A) data/raw/<class>/*.jpg                   -> 按类分层切分（默认）
  B) data/raw/{train,valid,test}/<class>/*.jpg -> 直接使用（Kaggle 100-bird-species）

约定：类目录名就是数据集里的原始类名（英文/学名均可），
训练结束会按 classes 顺序写进 deliverables/classes.json —— 顺序一旦产出就不能重排。
"""

from __future__ import annotations

import random
from pathlib import Path
from typing import Iterable

from PIL import Image
from torch.utils.data import Dataset
from torchvision import transforms
from torchvision.transforms import InterpolationMode

from . import config as C


# ---------------------------------------------------------------- transforms
class _LoadRGB:
    """统一转 RGB：灰度图、RGBA 图也会被正确处理（防止 3 通道假设出错）。"""

    def __call__(self, img: Image.Image) -> Image.Image:
        return img if img.mode == "RGB" else img.convert("RGB")


def train_transform(img_size: int = 0) -> transforms.Compose:
    size = img_size or C.IMG_SIZE
    return transforms.Compose([
        _LoadRGB(),
        transforms.RandomResizedCrop(
            size, scale=C.RRC_SCALE, ratio=C.RRC_RATIO,
            interpolation=InterpolationMode.BILINEAR,
        ),
        transforms.RandomHorizontalFlip(),
        transforms.RandAugment(num_ops=C.RANDAUG_N, magnitude=C.RANDAUG_M),
        transforms.ToTensor(),
        transforms.Normalize(C.IMAGENET_MEAN, C.IMAGENET_STD),
        transforms.RandomErasing(p=C.RANDOM_ERASING_P, scale=(0.05, 0.30), ratio=(0.3, 3.3)),
    ])


def eval_transform(img_size: int = 0, resize_size: int = 0, whole: bool = False) -> transforms.Compose:
    """推理预处理。

    whole=False：短边缩放到 1.14×size 再中心裁剪 —— 训练/验证口径，构图中远景最匹配。
    whole=True ：整图直接缩放到 size×size —— 真实随手拍（特写/怼脸/家养）更稳，
                 不会把脖子、头冠这类关键特征裁出画面。
    """
    size = img_size or C.IMG_SIZE
    if whole:
        return transforms.Compose([
            _LoadRGB(),
            transforms.Resize((size, size), interpolation=InterpolationMode.BILINEAR),
            transforms.ToTensor(),
            transforms.Normalize(C.IMAGENET_MEAN, C.IMAGENET_STD),
        ])
    resize = resize_size or max(int(round(size * 1.14)), size)
    return transforms.Compose([
        _LoadRGB(),
        transforms.Resize(resize, interpolation=InterpolationMode.BILINEAR),
        transforms.CenterCrop(size),
        transforms.ToTensor(),
        transforms.Normalize(C.IMAGENET_MEAN, C.IMAGENET_STD),
    ])


# ---------------------------------------------------------------- 数据集
class BirdFolder(Dataset):
    """(路径, 标签) 列表的极简封装，校验时同时返回路径方便排查错图。"""

    def __init__(self, items: Iterable[tuple[Path, int]], transform=None):
        self.items = list(items)
        self.transform = transform
        if not self.items:
            raise ValueError("数据集为空：检查 data/raw 下的目录结构")

    def __len__(self) -> int:
        return len(self.items)

    def __getitem__(self, i: int):
        path, label = self.items[i]
        with Image.open(path) as im:
            im = im.convert("RGB")
            x = self.transform(im) if self.transform else im
        return x, label


# ---------------------------------------------------------------- 扫描 / 切分
def _list_images(d: Path) -> list[Path]:
    out: list[Path] = []
    for p in sorted(d.rglob("*")):
        if p.is_file() and p.suffix.lower() in C.IMAGE_EXTS:
            out.append(p)
    return out


def discover(data_root: str | Path | None = None) -> tuple[Path, str]:
    """返回 (数据根, 布局) —— 布局为 'split' 或 'flat'。"""
    raw = Path(data_root) if data_root else C.RAW
    if not raw.is_dir():
        raise FileNotFoundError(
            f"找不到 {raw}。请把数据集解压到该目录，例如：\n"
            f"  {raw}\\<类别名>\\*.jpg            （扁平）\n"
            f"  {raw}\\{{train,valid,test}}\\<类别名>\\*.jpg （已划分）"
        )
    # 下划线开头的目录是流水线自己的中间产物（_rejected / _dupes 等），不算类别
    subs = {p.name.lower() for p in raw.iterdir()
            if p.is_dir() and not p.name.startswith("_")}
    # 只有「train 存在且至少有一个验证集目录」才按已划分布局处理；
    # 否则（例如只导了 train、或只有 valid）退回扁平，避免 train_dir 不存在时崩。
    is_split = "train" in subs
    return raw, ("split" if is_split else "flat")


def load_splits(img_size: int = 0, resize_size: int = 0, data_root: str | Path | None = None) -> tuple[BirdFolder, BirdFolder, list[str], str]:
    """构建 (训练集, 验证集, 类名列表, 布局)。"""
    raw, layout = discover(data_root)
    rng = random.Random(C.SPLIT_SEED)

    if layout == "split" and not (raw / "train").is_dir():
        layout = "flat"

    if layout == "split":
        train_dir = raw / "train"
        for cand in ("valid", "test"):
            val_dir = raw / cand
            if val_dir.is_dir():
                break
        else:
            val_dir = None
        classes = sorted(d.name for d in train_dir.iterdir() if d.is_dir())
        idx = {c: i for i, c in enumerate(classes)}
        train_items = [(p, idx[d.name]) for d in train_dir.iterdir() if d.is_dir()
                       for p in _list_images(d)]
        val_items = []
        if val_dir is not None:
            val_items = [(p, idx[d.name]) for d in val_dir.iterdir() if d.is_dir()
                         and d.name in idx for p in _list_images(d)]
        if not val_items:                            # 极端情况：没有验证集，从训练集切
            rng.shuffle(train_items)
            cut = max(1, int(len(train_items) * C.VAL_RATIO))
            val_items, train_items = train_items[:cut], train_items[cut:]
    else:
        classes = sorted(d.name for d in raw.iterdir()
                         if d.is_dir() and not d.name.startswith("_"))
        idx = {c: i for i, c in enumerate(classes)}
        train_items, val_items = [], []
        for d in raw.iterdir():
            if not d.is_dir() or d.name.startswith("_"):
                continue
            files = _list_images(d)
            rng.shuffle(files)
            n_val = max(1, int(len(files) * C.VAL_RATIO)) if len(files) > 1 else 0
            val_items += [(p, idx[d.name]) for p in files[:n_val]]
            train_items += [(p, idx[d.name]) for p in files[n_val:]]

    rng.shuffle(train_items)
    return (BirdFolder(train_items, train_transform(img_size)),
            BirdFolder(val_items, eval_transform(img_size, resize_size)),
            classes, layout)


def preprocess_spec(img_size: int = 0, resize_size: int = 0) -> dict:
    """推理端必须复刻的预处理参数（写进 preprocess.json）。"""
    size = img_size or C.IMG_SIZE
    resize = resize_size or max(int(round(size * 1.14)), size)
    return {
        "input_size": [size, size],
        "resize_size": resize,
        "resize_mode": "short_side_then_center_crop",
        "interpolation": "bilinear",
        "mean": list(C.IMAGENET_MEAN),
        "std": list(C.IMAGENET_STD),
        "color_order": C.COLOR_ORDER,
        "layout": "NCHW",
        "dtype": "float32",
        "range": "[0,1] then (x-mean)/std",
    }
