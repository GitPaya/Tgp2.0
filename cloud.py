"""WSGI entry point for the private hosted study app."""
import base64
import hashlib
import hmac
import json
import os
from collections import OrderedDict
from datetime import timedelta
from threading import Lock
from zipfile import ZipFile

from cryptography.fernet import Fernet, InvalidToken
from flask import Flask, Response, jsonify, redirect, render_template_string, request, session
from werkzeug.exceptions import BadRequest, HTTPException

from gemini import DEFAULT_MODEL, Gemini, GeminiError, normalize_keys
from materials import Corpus
from server import ROOT, StudyApp

COOKIE = "__Secure-tgp-gemini"
SETTINGS = "/api/gemini-keys"
MAX_AGE = 365 * 24 * 60 * 60
LOGIN_CSP = "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'"
LOGIN_PAGE = """<!doctype html>
<html lang="ru">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Вход · Тесты по ТГП</title>
  <style>
    :root { color-scheme: light dark; font: 16px system-ui, sans-serif; }
    body { margin: 0; padding: 24px; min-height: 100svh; box-sizing: border-box;
           display: grid; place-items: center; background: Canvas; color: CanvasText; }
    main { box-sizing: border-box; width: min(100%, 420px); padding: clamp(20px, 6vw, 32px);
           border: 1px solid color-mix(in srgb, CanvasText 20%, Canvas); border-radius: 20px; }
    h1 { margin: 0; font-size: 1.5rem; }
    form, label { display: grid; gap: 8px; }
    form { margin-top: 20px; gap: 16px; }
    input, button { box-sizing: border-box; min-width: 0; min-height: 46px;
                    padding: 10px 12px; border-radius: 8px; font: inherit; }
    input { border: 1px solid color-mix(in srgb, CanvasText 40%, Canvas); background: Field; color: FieldText; }
    button { border: 0; background: #5744c8; color: white; cursor: pointer; font-weight: 650; }
    [role=alert] { margin: 0; }
  </style>
</head>
<body>
<main>
  <h1>Тесты по ТГП</h1>
  <form method="post" action="/login">
    <label>Логин <input name="username" value="tgp" autocomplete="username" autocapitalize="none" required></label>
    <label>Пароль <input name="password" type="password" autocomplete="current-password" required></label>
    {% if error %}<p role="alert">{{ error }}</p>{% endif %}
    <button type="submit">Войти</button>
  </form>
</main>
</body>
</html>"""


def create_app():
    app = Flask(__name__)
    app.config["MAX_CONTENT_LENGTH"] = 8192
    host = os.environ.get("TGP_HOST") or os.environ["RENDER_EXTERNAL_HOSTNAME"]
    password = os.environ["TGP_ACCESS_PASSWORD"]
    if len(password) < 16 or not password.isascii():
        raise RuntimeError("Set a random ASCII TGP_ACCESS_PASSWORD of at least 16 characters.")
    expected_password = hashlib.sha256(password.encode()).digest()
    secret = os.environ["TGP_KEY_ENCRYPTION_SECRET"]
    if len(secret) < 32:
        raise RuntimeError("Set a random TGP_KEY_ENCRYPTION_SECRET of at least 32 characters.")
    token_cipher = Fernet(base64.urlsafe_b64encode(hashlib.sha256(secret.encode()).digest()))
    app.config.update(
        SECRET_KEY=hmac.digest(secret.encode(), b"tgp session " + expected_password, "sha256"),
        SESSION_COOKIE_NAME="__Host-tgp-session",
        SESSION_COOKIE_SECURE=True,
        SESSION_COOKIE_HTTPONLY=True,
        SESSION_COOKIE_SAMESITE="Lax",
        PERMANENT_SESSION_LIFETIME=timedelta(days=30),
    )
    model = os.environ.get("GEMINI_MODEL", DEFAULT_MODEL)
    material_path = ROOT / "materials"
    if not material_path.exists():
        with ZipFile(ROOT / "materials.zip") as archive:
            for name in ("book.json", "naumov.json", "tickets.json"):
                archive.extract(f"materials/{name}", ROOT)
    study = StudyApp(ROOT / "ТГП_тесты.html", Corpus(material_path), Gemini([], model), cloud=True)
    sessions = OrderedDict()
    session_lock = Lock()

    def read_keys():
        token = request.cookies.get(COOKIE)
        if not token:
            return ()
        try:
            value = json.loads(token_cipher.decrypt(token.encode(), ttl=MAX_AGE))
            return normalize_keys(value)
        except (InvalidToken, ValueError):
            return ()

    @app.before_request
    def authorize():
        if request.path == "/health":
            return None
        if request.host != host:
            return jsonify(error="Открой приложение по основному адресу."), 403
        if request.method == "POST":
            if request.headers.get("Origin") != f"https://{host}":
                return jsonify(error="Открой приложение по основному адресу."), 403
        if request.path == "/login":
            return None
        if not session.get("signed_in"):
            if request.path.startswith("/api/"):
                return jsonify(error="Сеанс закончился. Обнови страницу и войди снова."), 401
            return redirect("/login")
        if request.method == "POST" and request.mimetype != "application/json":
            return jsonify(error="Неверный формат запроса."), 415

    @app.after_request
    def protect(response):
        response.headers.update({
            "Cache-Control": "no-store",
            "Content-Security-Policy": LOGIN_CSP if request.path == "/login" else study.csp,
            # A native login form needs a non-null Origin for authorize().
            "Referrer-Policy": "same-origin" if request.path == "/login" else "no-referrer",
            "Strict-Transport-Security": "max-age=31536000",
            "X-Content-Type-Options": "nosniff",
            "X-Robots-Tag": "noindex, nofollow",
        })
        return response

    @app.errorhandler(HTTPException)
    def request_error(error):
        if request.path.startswith("/api/"):
            return jsonify(error="Запрос не удалось обработать."), error.code
        return error

    @app.get("/health")
    def health():
        return "ok"

    @app.route("/login", methods=["GET", "POST"])
    def login():
        if session.get("signed_in"):
            return redirect("/", code=303)
        if request.method == "GET":
            return render_template_string(LOGIN_PAGE, error=None)
        username = request.form.get("username", "")
        candidate = hashlib.sha256(request.form.get("password", "").encode()).digest()
        if username != "tgp" or not hmac.compare_digest(candidate, expected_password):
            return render_template_string(LOGIN_PAGE, error="Проверь логин и пароль."), 401
        session.clear()
        session.permanent = True
        session["signed_in"] = True
        return redirect("/", code=303)

    @app.get("/")
    def index():
        return Response(study.page, mimetype="text/html")

    @app.route(SETTINGS, methods=["GET", "POST"])
    def settings():
        if request.method == "GET":
            return jsonify(count=len(read_keys()))
        data = request.get_json()
        entries = data.get("keys") if isinstance(data, dict) else None
        if not isinstance(entries, list) or len(entries) > 6 or any(
            not isinstance(key, str) or len(key) > 256 for key in entries
        ):
            raise BadRequest()
        entries = tuple(dict.fromkeys(key.strip() for key in entries if key.strip()))
        keys = normalize_keys(entries)
        if len(keys) != len(entries):
            return jsonify(error="Один из ключей введён в неверном формате. Проверь поля."), 400
        response = jsonify(count=len(keys))
        if keys:
            fingerprint = hashlib.sha256(json.dumps(keys).encode()).digest()
            with session_lock:
                sessions.pop(fingerprint, None)
            token = token_cipher.encrypt(json.dumps(keys).encode()).decode()
            response.set_cookie(COOKIE, token, max_age=MAX_AGE, secure=True, httponly=True,
                                samesite="Strict", path="/api")
        else:
            response.delete_cookie(COOKIE, secure=True, httponly=True, samesite="Strict", path="/api")
        return response

    @app.post("/api/explain")
    def explain():
        keys = read_keys()
        fingerprint = hashlib.sha256(json.dumps(keys).encode()).digest()
        with session_lock:
            session = sessions.get(fingerprint)
            if session is None:
                session = Gemini(keys, model)
                sessions[fingerprint] = session
            sessions.move_to_end(fingerprint)
            if len(sessions) > 16:
                sessions.popitem(last=False)
        try:
            return jsonify(study.explain(request.get_json(), session))
        except GeminiError as error:
            return jsonify(error=str(error)), error.status

    return app
