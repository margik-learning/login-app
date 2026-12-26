"""The login API in Python (FastAPI), for the RAM and CPU comparison only.

Same endpoints and JSON as the Java app: /api/auth/csrf, /api/auth/signup, /api/auth/login, /api/auth/logout,
/api/me and /actuator/health, the same users table and BCrypt strength 10.
FastAPI has no sessions or CSRF protection built in, so this file adds a small in-memory version of each.
That is exactly the kind of security code you write yourself: in a real app use a maintained library instead."""
import os, secrets, threading, time
from urllib.parse import parse_qs
import bcrypt
from fastapi import FastAPI, Request, Response
from fastapi.responses import JSONResponse
from psycopg_pool import ConnectionPool

DB = os.environ.get('DATABASE_URL', 'postgresql://loginapp:loginapp@127.0.0.1:5432/loginapp')
pool = ConnectionPool(DB, min_size=2, max_size=10, open=True)
app = FastAPI()
SESSIONS = {}            # session id -> {"csrf": token, "user": email or None, "seen": time}
LOCK = threading.Lock()
COOKIE = 'JSESSIONID'


def session(req: Request, res: Response, create=True):
    sid = req.cookies.get(COOKIE)
    with LOCK:
        s = SESSIONS.get(sid) if sid else None
        if s is None and create:
            sid = secrets.token_urlsafe(24)
            s = SESSIONS[sid] = {'csrf': secrets.token_urlsafe(32), 'user': None}
            res.set_cookie(COOKIE, sid, httponly=True, samesite='lax')
        if s is not None:
            s['seen'] = time.time()
    return sid, s


def csrf_ok(req: Request, s):
    sent = req.headers.get('x-csrf-token', '')
    return s is not None and secrets.compare_digest(sent, s['csrf'])


@app.get('/actuator/health')
def health():
    return {'status': 'UP'}


@app.get('/api/auth/csrf')
def csrf(req: Request, res: Response):
    _, s = session(req, res)
    return {'headerName': 'X-CSRF-TOKEN', 'token': s['csrf']}


@app.post('/api/auth/signup')
async def signup(req: Request):
    res = Response()
    _, s = session(req, res, create=False)
    if not csrf_ok(req, s):
        return JSONResponse({'error': 'csrf'}, 403)
    body = await req.json()
    email, pw = str(body.get('email', '')).lower(), str(body.get('password', ''))
    if '@' not in email or not 15 <= len(pw) <= 64:
        return JSONResponse({'error': 'validation'}, 400)
    h = '{bcrypt}' + bcrypt.hashpw(pw.encode(), bcrypt.gensalt(10)).decode()
    with pool.connection() as c:
        row = c.execute('INSERT INTO users (email, password_hash, display_name) VALUES (%s, %s, %s) '
                        'ON CONFLICT (email) DO NOTHING RETURNING id', (email, h, body.get('displayName') or email)).fetchone()
    if row is None:
        return JSONResponse({'error': 'email_taken'}, 409)
    return JSONResponse({'id': row[0], 'email': email}, 201)


def check_password(pw, stored):
    return bcrypt.checkpw(pw.encode(), stored.removeprefix('{bcrypt}').encode())


@app.post('/api/auth/login')
async def login(req: Request):
    res = JSONResponse({})
    sid, s = session(req, res, create=False)
    if not csrf_ok(req, s):
        return JSONResponse({'error': 'csrf'}, 403)
    form = parse_qs((await req.body()).decode())          # the log-in form is form-encoded, like the Java app's
    email, pw = form.get('email', [''])[0].lower(), form.get('password', [''])[0]
    with pool.connection() as c:
        row = c.execute('SELECT password_hash FROM users WHERE email = %s', (email,)).fetchone()
    # bcrypt.checkpw takes about as long as the hash: run it in a worker thread so other requests keep moving
    import anyio
    ok = row is not None and await anyio.to_thread.run_sync(check_password, pw, row[0])
    if not ok:
        return JSONResponse({'error': 'bad_credentials'}, 401)
    with LOCK:                                   # new session id after login (stops session fixation)
        SESSIONS.pop(sid, None)
        new = secrets.token_urlsafe(24)
        SESSIONS[new] = {'csrf': secrets.token_urlsafe(32), 'user': email, 'seen': time.time()}
    out = JSONResponse({'email': email})
    out.set_cookie(COOKIE, new, httponly=True, samesite='lax')
    return out


@app.post('/api/auth/logout')
def logout(req: Request, res: Response):
    sid, s = session(req, res, create=False)
    if not csrf_ok(req, s):
        return JSONResponse({'error': 'csrf'}, 403)
    with LOCK:
        SESSIONS.pop(sid, None)
    out = Response(status_code=204)
    out.delete_cookie(COOKIE)
    return out


@app.get('/api/me')
def me(req: Request, res: Response):
    _, s = session(req, res, create=False)
    if not s or not s['user']:
        return JSONResponse({'error': 'not_logged_in'}, 401)
    return {'email': s['user']}
