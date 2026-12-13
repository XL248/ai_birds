"""零依赖 HTTP 服务（标准库 http.server），给「本地 sidecar」方案用。

启动：
    python -m birdai.serve --port 8000
前端/Java 侧：
    POST /api/ai/identify   multipart/form-data 字段名 file
    POST /api/ai/ask        {"question": "...", "sci": "可选"}
    GET  /api/ai/classes    类别列表（供搜索/下拉）

注意：生产用请换成 FastAPI/Spring Boot；这里的目的是让嵌入前就能联调。
"""

from __future__ import annotations

import argparse
import io
import base64
import json
import time
import re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

from . import config as C
from .classify import BirdClassifier
from .knowledge import Knowledge

_CLF: BirdClassifier | None = None
_KB: Knowledge | None = None
_RUN: Path | None = None           # 训练产物目录，--run 可覆盖
_HTML = Path(__file__).with_name("train.html")
CHAT_URL = "http://127.0.0.1:8001/api/chat"   # 对话统一走 8001 的恋恋


def _run_dir() -> Path:
    if _RUN:
        return _RUN
    # 优先用带 history.json 的最近一次训练；没有就退回默认 backbone 目录
    best, best_mt = None, -1.0
    root = C.RUNS
    try:
        for d in root.iterdir():
            if not d.is_dir():
                continue
            h = d / "history.json"
            if h.is_file() and h.stat().st_mtime > best_mt:
                best, best_mt = d, h.stat().st_mtime
    except OSError:
        best = None
    return best or (C.RUNS / C.BACKBONE)


# 训练日志的位置与每轮汇总行格式：
#   [stage1] ep01/5 224px loss=4.243 acc=0.410 | val loss=1.146 acc=0.840 | 224s
_LOG = C.ROOT / "train.log"        # --log 可覆盖
_DATA: Path | None = None          # --data 可覆盖（训练用的数据集根）
_RE_NCLS = re.compile(r"类别数=(\d+)")
_RE_EP = re.compile(
    r"\[(stage[12])\]\s+ep\s*(\d+)/(\d+)\s+(\d+)px\s+loss=([\d.]+)\s+acc=([\d.]+)\s*\|"
    r"\s*val loss=([\d.]+)\s+acc=([\d.]+)\s*\|\s*(\d+)s"
)


def _classes_from_data() -> list[str]:
    base = _DATA or C.RAW
    d = base / "train"
    if not d.is_dir():
        d = base
    if not d.is_dir():
        return []
    return sorted(p.name for p in d.iterdir() if p.is_dir())


def _status_from_log(run: Path) -> dict | None:
    """history.json 还没落盘时，直接解析 train.log 的每轮汇总行，保证看板实时。"""
    if not _LOG.is_file():
        return None
    text = _LOG.read_text(encoding="utf-8", errors="replace")
    hist: list[dict] = []
    per_stage: dict[str, int] = {}
    for m in _RE_EP.finditer(text):
        stage, ep, of, px, tl, ta, vl, va, sec = m.groups()
        per_stage[stage] = max(per_stage.get(stage, 0), int(of))
        hist.append({"stage": stage, "epoch": int(ep), "img_size": int(px),
                     "train_loss": float(tl), "train_acc": float(ta),
                     "val_loss": float(vl), "val_acc": float(va), "sec": int(sec)})
    if not hist:
        return None
    best_e = max(hist, key=lambda e: e["val_acc"])
    m_cls = _RE_NCLS.search(text)
    classes = _classes_from_data()
    n_cls = int(m_cls.group(1)) if m_cls else len(classes)
    return {
        "success": True,
        "run_dir": str(run),
        "backbone": run.name,
        "layout": "split",
        "num_classes": n_cls,
        "classes": classes,
        "best": {"val_acc": best_e["val_acc"], "stage": best_e["stage"],
                 "epoch": best_e["epoch"], "img_size": best_e["img_size"]},
        "epochs": hist,
        "total_sec": round(sum(e["sec"] for e in hist), 1),
        "n_epochs": len(hist),
        # 计划总轮数：取「日志已出现阶段之和」与「config 两阶段默认之和」的较大值，
        # 否则 stage2 还没开跑时 planned 会显示成 5，进度条一直是 100%。
        "total_planned": max(sum(per_stage.values()), C.STAGE1_EPOCHS + C.STAGE2_EPOCHS),
        "source": "train.log",
        "mtime": _LOG.stat().st_mtime,
    }


_LOAD_ERR: str | None = None
_KB_ERR: str | None = None


def _get_clf():
    """惰性加载识别器；模型未导出时不阻塞服务启动（看板与问答仍可用）。"""
    global _CLF, _LOAD_ERR
    if _CLF is None and _LOAD_ERR is None:
        try:
            _CLF = BirdClassifier()
        except Exception as e:                        # noqa: BLE001
            _LOAD_ERR = f"{type(e).__name__}: {e}"
    return _CLF


def _get_kb():
    """知识库与识别器解耦：ONNX 缺失也能问答（训练前就能测对话）。"""
    global _KB, _KB_ERR
    if _KB is None and _KB_ERR is None:
        try:
            _KB = Knowledge()
        except Exception as e:                        # noqa: BLE001
            _KB_ERR = f"{type(e).__name__}: {e}"
    return _KB


def _get():
    """兼容旧调用点：返回 (识别器, 知识库)。"""
    return _get_clf(), _get_kb()


# ---------- 头像存储（写文件，跟项目走）----------
_AVDIR = Path(__file__).resolve().parents[2] / "data" / "avatars"
_AVJSON = _AVDIR / "avatar.json"
_AV_FILES = {"ai": "ai.jpg", "me": "me.jpg"}
_AV_DEFAULT = {
    "ai": {"kind": "emoji", "ch": "\U0001F99C", "x": 50, "y": 50, "s": 100, "v": 0},
    "me": {"kind": "emoji", "ch": "\u6211", "x": 50, "y": 50, "s": 100, "v": 0},
}


def _av_load() -> dict:
    d = {k: dict(v) for k, v in _AV_DEFAULT.items()}
    if _AVJSON.is_file():
        try:
            got = json.loads(_AVJSON.read_text(encoding="utf-8"))
            for k in ("ai", "me"):
                if isinstance(got.get(k), dict):
                    d[k].update(got[k])
        except Exception:
            pass
    for k, fn in _AV_FILES.items():
        p = _AVDIR / fn
        if p.is_file():
            d[k]["url"] = "/api/avatar/img?side=%s&v=%s" % (k, d[k].get("v", 0))
        else:
            d[k].pop("url", None)
    return d


def _av_save(d: dict) -> None:
    _AVDIR.mkdir(parents=True, exist_ok=True)
    clean = {}
    for k in ("ai", "me"):
        c = d.get(k) or {}
        clean[k] = {kk: c.get(kk) for kk in ("kind", "ch", "x", "y", "s", "v")}
    _AVJSON.write_text(json.dumps(clean, ensure_ascii=False, indent=1), encoding="utf-8")


def _not_ready() -> dict:
    return {"success": False, "message": f"识别模型未就绪（先训练并跑 export.py）：{_LOAD_ERR}"}


_BOUNDARY = re.compile(rb"boundary=([^\r\n;]+)", re.I)


def _parse_multipart(body: bytes, content_type: str) -> dict[str, bytes]:
    m = _BOUNDARY.search(content_type.encode())
    if not m:
        return {}
    b = b"--" + m.group(1)
    parts: dict[str, bytes] = {}
    for chunk in body.split(b):
        if b"\r\n\r\n" not in chunk:
            continue
        head, data = chunk.split(b"\r\n\r\n", 1)
        nm = re.search(rb'name="([^"]+)"', head)
        if not nm:
            continue
        parts[nm.group(1).decode()] = data.rstrip(b"\r\n-")
    return parts


class Handler(BaseHTTPRequestHandler):
    server_version = "birdai/0.1"

    def _json(self, code: int, payload: dict) -> None:
        raw = json.dumps(payload, ensure_ascii=False).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(raw)

    def log_message(self, fmt, *a):              # 静音默认日志
        return

    def _html(self, path: Path) -> None:
        if not path.is_file():
            self._json(404, {"success": False, "message": f"{path.name} 不存在"})
            return
        raw = path.read_bytes()
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self) -> None:                    # noqa: N802
        _p = self.path.split("?", 1)[0]
        if _p in ("/", "/train", "/train/", "/train.html", "/index.html"):
            self._html(_HTML)
            return
        if _p.startswith("/api/train/status"):
            self._json(200, self._train_status())
            return
        if _p.startswith("/api/train/metrics"):
            self._json(200, self._train_metrics())
            return
        if _p.startswith("/api/ai/classes"):
            clf, _ = _get()
            if clf is not None:
                self._json(200, {"success": True, "data": clf.classes})
                return
            f = _run_dir() / "history.json"
            if f.is_file():
                d = json.loads(f.read_text(encoding="utf-8"))
                self._json(200, {"success": True, "data": d.get("classes", [])})
            else:
                self._json(503, _not_ready())
        elif _p.startswith("/api/avatar/img"):
            from urllib.parse import parse_qs
            qs = parse_qs(self.path.split("?", 1)[1]) if "?" in self.path else {}
            side = (qs.get("side") or ["ai"])[0]
            fp = _AVDIR / _AV_FILES.get(side, "ai.jpg")
            if not fp.is_file():
                self._json(404, {"success": False, "message": "no avatar"})
                return
            raw = fp.read_bytes()
            self.send_response(200)
            self.send_header("Content-Type", "image/jpeg")
            self.send_header("Content-Length", str(len(raw)))
            self.send_header("Cache-Control", "public, max-age=31536000")
            self.end_headers()
            self.wfile.write(raw)
            return
        elif _p.startswith("/api/avatar"):
            self._json(200, {"success": True, "data": _av_load()})
            return
        elif _p.startswith("/health"):
            clf, _ = _get()
            self._json(200, {"status": "ok", "run_dir": str(_run_dir()),
                             "model_ready": clf is not None, "model_error": _LOAD_ERR})
        else:
            self._json(404, {"success": False, "message": "not found"})

    # ---------- 训练看板数据 ----------
    @staticmethod
    def _train_status() -> dict:
        run = _run_dir()
        f = run / "history.json"
        if f.is_file():
            d = json.loads(f.read_text(encoding="utf-8"))
            hist = d.get("history", [])
            return {
                "success": True,
                "run_dir": str(run),
                "backbone": d.get("backbone"),
                "layout": d.get("layout"),
                "num_classes": len(d.get("classes", [])),
                "classes": d.get("classes", []),
                "best": d.get("best", {}),
                "epochs": hist,
                "total_sec": round(sum(e.get("sec", 0) for e in hist), 1),
                "n_epochs": len(hist),
                "source": "history.json",
                "mtime": f.stat().st_mtime,
            }
        # 训练还没写 history.json（它只在阶段结束/中断时落盘）→ 实时解析 train.log
        live = _status_from_log(run)
        if live:
            return live
        return {"success": False, "message": f"还没有训练产物：{f}"}

    @staticmethod
    def _train_metrics() -> dict:
        run = _run_dir()
        f = run / "metrics.json"
        if not f.is_file():
            return {"success": False, "message": "还没有评估结果（先跑 evaluate.py）"}
        d = json.loads(f.read_text(encoding="utf-8"))
        # 给 per_class / top_confusions 补中文名，类别表直接显示中文
        try:
            from .taxonomy import BUILTIN_ZH
        except Exception:                        # noqa: BLE001
            BUILTIN_ZH = {}                      # type: ignore[assignment]
        # 优先用 deliverables/classes.json 里的中文名（覆盖 1000+ 种，比内置词典全）
        _CLS_ZH: dict[str, str] = {}
        try:
            import json as _json
            _cp = C.DELIV / C.CLASSES_NAME
            if _cp.is_file():
                for _c in _json.loads(_cp.read_text(encoding="utf-8")).get("classes", []):
                    _k = _c.get("class_name") or _c.get("name") or _c.get("sci") or ""
                    if _k and _c.get("zh"):
                        _CLS_ZH[_k] = _c["zh"]
        except Exception:                        # noqa: BLE001
            pass

        def _zh(slug: str) -> str:
            return (_CLS_ZH.get(slug) or BUILTIN_ZH.get(slug)
                    or (slug or "").replace("_", " ").title())

        for row in d.get("per_class") or []:
            row["zh"] = _zh(row.get("class", ""))
        for row in d.get("top_confusions") or []:
            row["zh_true"] = _zh(row.get("true", ""))
            row["zh_pred"] = _zh(row.get("pred", ""))
        d["success"] = True
        d["run_dir"] = str(run)
        return d

    def do_POST(self) -> None:                   # noqa: N802
        _p = self.path.split("?", 1)[0]
        length = int(self.headers.get("Content-Length", "0"))
        body = self.rfile.read(length)

        if _p.startswith("/api/avatar"):
            try:
                req = json.loads(body.decode("utf-8") or "{}")
            except Exception:
                self._json(400, {"success": False, "message": "bad json"})
                return
            side = req.get("side")
            if side not in ("ai", "me"):
                self._json(400, {"success": False, "message": "side must be ai/me"})
                return
            d = _av_load()
            cur = d.setdefault(side, dict(_AV_DEFAULT[side]))
            cur["kind"] = "img" if req.get("kind") == "img" else "emoji"
            cur["ch"] = str(req.get("ch") or "")[:8]
            try:
                cur["x"] = max(0, min(100, int(req.get("x", 50))))
                cur["y"] = max(0, min(100, int(req.get("y", 50))))
                cur["s"] = max(100, min(300, int(req.get("s", 100))))
            except Exception:
                cur["x"], cur["y"], cur["s"] = 50, 50, 100
            img = str(req.get("img") or "")
            fp = _AVDIR / _AV_FILES[side]
            if img.startswith("data:image/") and "," in img:
                _ok = False
                try:
                    raw = base64.b64decode(img.split(",", 1)[1])
                    if raw[:3] == b"\xff\xd8\xff" or raw[:8] == b"\x89PNG\r\n\x1a\n":
                        _AVDIR.mkdir(parents=True, exist_ok=True)
                        fp.write_bytes(raw)
                        _ok = True
                except Exception:
                    _ok = False
                if _ok:
                    cur["v"] = int(time.time())
                    cur["kind"] = "img"
            elif req.get("clear"):
                if fp.is_file():
                    fp.unlink()
                cur["v"] = int(time.time())
                cur["kind"] = "emoji"
            _av_save(d)
            self._json(200, {"success": True, "data": _av_load()})
            return

        if _p.startswith("/api/ai/identify"):
            clf = _get_clf()
            if clf is None:
                self._json(503, _not_ready())
                return
            parts = _parse_multipart(body, self.headers.get("Content-Type", ""))
            data = parts.get("file") or body
            try:
                # 先整图快判；若不确定（unknown 或置信度偏低），再走分块多鸟分析
                r = clf.predict(io.BytesIO(data))
                if r.get("status") != "ok" or float(r["top1"]["prob"]) < 0.50:
                    try:
                        r = clf.predict_multi(io.BytesIO(data), grid=2)
                    except Exception:            # noqa: BLE001
                        pass
            except Exception as e:               # noqa: BLE001
                self._json(400, {"success": False, "message": f"{type(e).__name__}: {e}"})
                return
            kb = _get_kb()
            if kb is not None:
                k = kb.facts_for(kb.tax.get(r["top1"]["sci"]), "identify")
                r["knowledge_facts"] = k.get("facts", [])
                r["images"] = k.get("images", [])
            else:
                r["knowledge_facts"], r["images"] = [], []
            self._json(200, {"success": True, "data": r})
            return

        if _p.startswith("/api/ai/ask"):
            try:
                text = body.decode("utf-8")
            except UnicodeDecodeError:
                text = body.decode("gb18030", "replace")
            try:
                req = json.loads(text or "{}")
            except json.JSONDecodeError:
                self._json(400, {"success": False, "message": "invalid json"})
                return
            # 统一交给 8001 的恋恋（brief / 类群 / 东方 / 上下文都在那边）
            try:
                import urllib.request as _ur
                _payload = json.dumps({"question": req.get("question", "")}).encode()
                _rq = _ur.Request(CHAT_URL, data=_payload,
                                  headers={"Content-Type": "application/json"})
                _rs = json.loads(_ur.urlopen(_rq, timeout=150).read().decode("utf-8"))
                _birds = _rs.get("birds") or []
                _d = {
                    "intent": _rs.get("mode") or "chat",
                    "intent_label": "",
                    "bird": (_birds[0] if _birds else None),
                    "text": _rs.get("reply") or "",
                    "facts": {"intent_label": "", "images": []},
                    "images": [],
                    "mode": _rs.get("mode"),
                    "ms": _rs.get("ms"),
                    "birds": _birds,
                }
                self._json(200, {"success": True, "data": _d})
                return
            except Exception as _e:
                self._json(502, {"success": False,
                                 "message": "对话服务不可用（%s）：%s" % (CHAT_URL, _e)})
                return

        self._json(404, {"success": False, "message": "not found"})


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--port", type=int, default=8000)
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--run", default="", help="训练产物目录（默认 runs/<backbone>）")
    ap.add_argument("--log", default="", help="训练日志路径（默认 train.log）")
    ap.add_argument("--data", default="", help="数据集根目录（默认 data/raw），用于列表页类别名")
    args = ap.parse_args()

    global _RUN, _LOG, _DATA
    if args.run:
        _RUN = Path(args.run)
    if args.log:
        _LOG = Path(args.log)
    if args.data:
        _DATA = Path(args.data)

    clf, _ = _get()
    if clf is None:
        print(f"[提示] 识别模型未就绪：{_LOAD_ERR}")
        print("       训练看板仍可正常使用；导出 ONNX 后自动生效。")
    print(f"birdai 服务已启动：http://{args.host}:{args.port}")
    print("  POST /api/ai/identify  (multipart, file)")
    print("  POST /api/ai/ask       ({question, sci})")
    print("  GET  /api/ai/classes")
    print("  GET/POST /api/avatar  (\u5934\u50cf\u5b58\u53d6)")
    print("  GET  /api/train/status  (训练曲线/进度)")
    print("  GET  /api/train/metrics (评估结果)")
    print(f"  看板   http://{args.host}:{args.port}/  -> {_HTML.name}")
    ThreadingHTTPServer((args.host, args.port), Handler).serve_forever()


if __name__ == "__main__":
    main()
