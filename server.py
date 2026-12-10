"""Run the TGP test app and its private, local Gemini endpoint."""
import argparse
import base64
import hashlib
import json
import os
import re
import sys
from collections import OrderedDict
from getpass import getpass
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Lock

from gemini import DEFAULT_MODEL, Gemini, GeminiError
from materials import Corpus

ROOT = Path(__file__).resolve().parent
AI_META = '<meta name="tgp-ai" content="off">'
BANK = re.compile(r'<script id="bank" type="application/json">(.*?)</script>', re.S)
SCRIPTS = re.compile(r'<script(?: [^>]*)?>(.*?)</script>', re.S)


class StudyApp:
    def __init__(self, path, corpus, gemini, cloud=False):
        html = path.read_text(encoding="utf-8")
        topics = json.loads(BANK.search(html).group(1))
        self.questions = {
            f"{topic_index}-{index}": {**question, "topic": topic["title"]}
            for topic_index, topic in enumerate(topics)
            for index, question in enumerate(topic["questions"])
        }
        self.corpus = corpus
        self.gemini = gemini
        self.enabled = cloud or bool(gemini.keys)
        mode = "cloud" if cloud else "on" if self.enabled else "off"
        self.page = html.replace(AI_META, AI_META.replace('"off"', f'"{mode}"')).encode("utf-8")
        hashes = " ".join(
            "'sha256-" + base64.b64encode(hashlib.sha256(code.encode("utf-8")).digest()).decode() + "'"
            for code in SCRIPTS.findall(html)
        )
        self.csp = (
            "default-src 'none'; script-src " + hashes +
            "; style-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; "
            "base-uri 'none'; form-action 'none'"
        )
        self.cache = OrderedDict()
        self.lock = Lock()

    def explain(self, request, gemini=None):
        if not isinstance(request, dict) or set(request) != {"id", "selected"}:
            raise GeminiError(400, "Неверные данные вопроса.")
        if not isinstance(request["id"], str) or request["id"] not in self.questions:
            raise GeminiError(404, "Вопрос не найден.")
        question = self.questions[request["id"]]
        selected = request["selected"]
        if selected is not None and (type(selected) is not int or not 0 <= selected < len(question["choices"])):
            raise GeminiError(400, "Вариант ответа не найден.")
        gemini = self.gemini if gemini is None else gemini
        if not gemini.keys:
            raise GeminiError(503, "Добавь ключи Gemini в настройках.")
        cache_key = (request["id"], selected)
        if not self.lock.acquire(blocking=False):
            raise GeminiError(503, "Gemini уже готовит разбор. Попробуй через несколько секунд.")
        try:
            if cache_key in self.cache:
                self.cache.move_to_end(cache_key)
                return self.cache[cache_key]
            answer = gemini.explain(question, selected, self.corpus.find(question))
            self.cache[cache_key] = answer
            if len(self.cache) > 128:
                self.cache.popitem(last=False)
            return answer
        finally:
            self.lock.release()


class LocalServer(ThreadingHTTPServer):
    def __init__(self, port, app):
        super().__init__(("127.0.0.1", port), Handler)
        self.host = f"127.0.0.1:{self.server_port}"
        self.origin = "http://" + self.host
        self.app = app


class Handler(BaseHTTPRequestHandler):
    def setup(self):
        super().setup()
        self.request.settimeout(8)

    def send_data(self, status, content, mime):
        self.send_response(status)
        self.send_header("Content-Type", mime)
        self.send_header("Content-Length", str(len(content)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Security-Policy", self.server.app.csp)
        self.end_headers()
        if self.command != "HEAD":
            try:
                self.wfile.write(content)
            except (BrokenPipeError, ConnectionResetError):
                pass

    def send_json(self, status, response):
        self.send_data(status, json.dumps(response, ensure_ascii=False).encode(), "application/json; charset=utf-8")

    def do_GET(self):
        if self.headers.get("Host") != self.server.host:
            self.send_json(403, {"error": "Открой локальный адрес, показанный в терминале."})
        elif self.path == "/":
            self.send_data(200, self.server.app.page, "text/html; charset=utf-8")
        elif self.path == "/favicon.ico":
            self.send_data(204, b"", "image/x-icon")
        else:
            self.send_json(404, {"error": "Страница не найдена."})

    do_HEAD = do_GET

    def do_POST(self):
        if self.headers.get("Host") != self.server.host or self.headers.get("Origin") != self.server.origin:
            self.send_json(403, {"error": "Открой тесты по локальному адресу из терминала."})
            return
        if self.path != "/api/explain":
            self.send_json(404, {"error": "Страница не найдена."})
            return
        if self.headers.get_content_type() != "application/json":
            self.send_json(415, {"error": "Неверный формат запроса."})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 2048:
                raise ValueError
            request = json.loads(self.rfile.read(length))
            answer = self.server.app.explain(request)
        except GeminiError as error:
            self.send_json(error.status, {"error": str(error)})
        except (ValueError, OSError):
            self.send_json(400, {"error": "Неверные данные запроса."})
        else:
            self.send_json(200, answer)

    def log_message(self, *_):
        pass


def configured_keys(interactive):
    if not interactive:
        numbered = [os.getenv(f"GEMINI_API_KEY_{index}", "") for index in range(1, 7)]
        return numbered if any(key.strip() for key in numbered) else [os.getenv("GEMINI_API_KEY", "")]
    if not sys.stdin.isatty():
        raise ValueError("Для скрытого ввода ключей запусти команду в терминале.")
    print("Ввод скрыт. Нажми Enter на пустой строке, когда ключи закончатся.")
    keys = []
    for index in range(1, 7):
        entered = getpass(f"Ключ {index}: ").strip()
        if not entered:
            break
        keys.append(entered)
    return keys


def main():
    parser = argparse.ArgumentParser(description="ТГП — локальные тесты и объяснения Gemini")
    parser.add_argument("--enter-keys", action="store_true", help="ввести от одного до шести ключей скрыто")
    parser.add_argument("--port", type=int, default=8765)
    options = parser.parse_args()
    try:
        gemini = Gemini(configured_keys(options.enter_keys), os.getenv("GEMINI_MODEL", DEFAULT_MODEL))
        corpus = Corpus(ROOT / "materials")
        app = StudyApp(ROOT / "ТГП_тесты.html", corpus, gemini)
        with LocalServer(options.port, app) as server:
            print(f"Открой {server.origin}", flush=True)
            print(f"Ключей задано: {len(gemini.keys)}. Материалов: {corpus.documents}.", flush=True)
            server.serve_forever()
    except KeyboardInterrupt:
        pass
    except (OSError, ValueError) as error:
        parser.exit(1, str(error) + "\n")


if __name__ == "__main__":
    main()
