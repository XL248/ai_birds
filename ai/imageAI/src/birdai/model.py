"""模型工厂：统一用 torchvision 预训练骨干（不依赖 timm，少一个变数）。

支持 efficientnet_b0 / mobilenet_v3_large / resnet50，
替换分类头后再做两阶段微调（train.py）。
"""

from __future__ import annotations

import torch
import torch.nn as nn
from torchvision import models

from . import config as C

SUPPORTED = ("efficientnet_b0", "mobilenet_v3_large", "resnet50")


def build_model(num_classes: int, backbone: str = C.BACKBONE, pretrained: bool = True) -> nn.Module:
    """返回可训练模型；分类头按骨干类型分别替换。"""
    if backbone not in SUPPORTED:
        raise ValueError(f"不支持的骨干 {backbone}，可选 {SUPPORTED}")

    weights = "DEFAULT" if pretrained else None
    if backbone == "efficientnet_b0":
        m = models.efficientnet_b0(weights=weights)
        in_f = m.classifier[1].in_features
        m.classifier = nn.Sequential(
            nn.Dropout(C.DROPOUT), nn.Linear(in_f, num_classes)
        )
    elif backbone == "mobilenet_v3_large":
        m = models.mobilenet_v3_large(weights=weights)
        in_f = m.classifier[3].in_features
        m.classifier[3] = nn.Linear(in_f, num_classes)
    else:  # resnet50
        m = models.resnet50(weights=weights)
        in_f = m.fc.in_features
        m.fc = nn.Linear(in_f, num_classes)
    return m


def head_parameters(model: nn.Module, backbone: str) -> list[nn.Parameter]:
    """取分类头参数（阶段一用：只训这些）。"""
    if backbone == "efficientnet_b0":
        return list(model.classifier.parameters())
    if backbone == "mobilenet_v3_large":
        return list(model.classifier.parameters())
    return list(model.fc.parameters())


def freeze_backbone(model: nn.Module, backbone: str) -> None:
    for p in model.parameters():
        p.requires_grad = False
    for p in head_parameters(model, backbone):
        p.requires_grad = True


def unfreeze_all(model: nn.Module) -> None:
    for p in model.parameters():
        p.requires_grad = True


def count_parameters(model: nn.Module) -> tuple[int, int]:
    total = sum(p.numel() for p in model.parameters())
    trainable = sum(p.numel() for p in model.parameters() if p.requires_grad)
    return total, trainable


@torch.no_grad()
def smoke_forward(backbone: str = C.BACKBONE, num_classes: int = 5) -> tuple[int, int]:
    """不依赖数据集的自检：造一张假图跑一次前向。"""
    m = build_model(num_classes, backbone, pretrained=False).eval()
    x = torch.randn(2, 3, C.IMG_SIZE, C.IMG_SIZE)
    y = m(x)
    return tuple(y.shape)  # (2, num_classes)
