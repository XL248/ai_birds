"""birdai —— 可嵌入鸟类识别与科普问答模型仓。

对外只暴露一个稳定入口：

    from birdai.classify import BirdClassifier
    clf = BirdClassifier()
    result = clf.predict("bird.jpg")

result 的 schema 见 classify.py 顶部注释，一旦定稿不要再改。
"""

__version__ = "0.1.0"
