// The login API in Rust (axum), for the RAM and CPU comparison only.
// Same endpoints, JSON, users table and BCrypt strength 10 as the Java app.
// axum has no sessions or CSRF protection built in: both are written here by hand, in memory.
use axum::{extract::{Form, State}, http::{HeaderMap, StatusCode, header}, response::{IntoResponse, Response},
           routing::{get, post}, Json, Router};
use base64::Engine;
use deadpool_postgres::{Config, Pool, Runtime};
use serde::Deserialize;
use serde_json::json;
use std::{collections::HashMap, io::Read, sync::{Arc, Mutex}};
use subtle::ConstantTimeEq;

#[derive(Clone)]
struct App { db: Pool, sessions: Arc<Mutex<HashMap<String, Sess>>> }
#[derive(Clone)]
struct Sess { csrf: String, user: Option<String> }
#[derive(Deserialize)]
struct LoginForm { email: String, password: String }

fn token() -> String {
    let mut b = [0u8; 32];
    std::fs::File::open("/dev/urandom").unwrap().read_exact(&mut b).unwrap();
    base64::engine::general_purpose::URL_SAFE_NO_PAD.encode(b)
}

fn sid(h: &HeaderMap) -> Option<String> {
    let c = h.get(header::COOKIE)?.to_str().ok()?;
    c.split(';').find_map(|p| p.trim().strip_prefix("JSESSIONID=").map(|s| s.to_string()))
}

fn cookie(id: &str) -> String { format!("JSESSIONID={id}; Path=/; HttpOnly; SameSite=Lax") }

fn csrf_ok(app: &App, h: &HeaderMap) -> Option<String> {
    let id = sid(h)?;
    let sent = h.get("x-csrf-token")?.as_bytes().to_vec();
    let s = app.sessions.lock().unwrap();
    let want = s.get(&id)?.csrf.as_bytes().to_vec();
    if sent.ct_eq(&want).into() { Some(id) } else { None }
}

async fn csrf(State(app): State<App>, h: HeaderMap) -> Response {
    let mut s = app.sessions.lock().unwrap();
    if let Some(id) = sid(&h) {
        if let Some(x) = s.get(&id) {
            return Json(json!({"headerName": "X-CSRF-TOKEN", "token": x.csrf})).into_response();
        }
    }
    let (id, t) = (token(), token());
    s.insert(id.clone(), Sess { csrf: t.clone(), user: None });
    ([(header::SET_COOKIE, cookie(&id))], Json(json!({"headerName": "X-CSRF-TOKEN", "token": t}))).into_response()
}

async fn login(State(app): State<App>, h: HeaderMap, Form(f): Form<LoginForm>) -> Response {
    let Some(old) = csrf_ok(&app, &h) else { return (StatusCode::FORBIDDEN, Json(json!({"error": "csrf"}))).into_response() };
    let email = f.email.to_lowercase();
    let c = app.db.get().await.unwrap();
    let row = c.query_opt("SELECT password_hash FROM users WHERE email = $1", &[&email]).await.unwrap();
    drop(c);
    let ok = match row {
        Some(r) => {
            let stored: String = r.get(0);
            let pw = f.password.clone();
            // bcrypt is slow on purpose: run it off the async threads so other requests keep moving
            tokio::task::spawn_blocking(move || bcrypt::verify(pw, stored.trim_start_matches("{bcrypt}")).unwrap_or(false)).await.unwrap()
        }
        None => false,
    };
    if !ok { return (StatusCode::UNAUTHORIZED, Json(json!({"error": "bad_credentials"}))).into_response(); }
    let id = token();
    {
        let mut s = app.sessions.lock().unwrap();
        s.remove(&old); // new session id after login (stops session fixation)
        s.insert(id.clone(), Sess { csrf: token(), user: Some(email.clone()) });
    }
    ([(header::SET_COOKIE, cookie(&id))], Json(json!({"email": email}))).into_response()
}

async fn logout(State(app): State<App>, h: HeaderMap) -> Response {
    let Some(id) = csrf_ok(&app, &h) else { return (StatusCode::FORBIDDEN, Json(json!({"error": "csrf"}))).into_response() };
    app.sessions.lock().unwrap().remove(&id);
    StatusCode::NO_CONTENT.into_response()
}

async fn me(State(app): State<App>, h: HeaderMap) -> Response {
    let user = sid(&h).and_then(|id| app.sessions.lock().unwrap().get(&id).and_then(|s| s.user.clone()));
    match user {
        Some(u) => Json(json!({"email": u})).into_response(),
        None => (StatusCode::UNAUTHORIZED, Json(json!({"error": "not_logged_in"}))).into_response(),
    }
}

#[tokio::main]
async fn main() {
    let mut cfg = Config::new();
    cfg.url = Some(std::env::var("DATABASE_URL").unwrap_or("postgresql://loginapp:loginapp@127.0.0.1:5432/loginapp".into()));
    cfg.pool = Some(deadpool_postgres::PoolConfig::new(10));
    let db = cfg.create_pool(Some(Runtime::Tokio1), tokio_postgres::NoTls).unwrap();
    let app = App { db, sessions: Arc::new(Mutex::new(HashMap::new())) };
    let r = Router::new()
        .route("/actuator/health", get(|| async { Json(json!({"status": "UP"})) }))
        .route("/api/auth/csrf", get(csrf))
        .route("/api/auth/login", post(login))
        .route("/api/auth/logout", post(logout))
        .route("/api/me", get(me))
        .with_state(app);
    let port = std::env::var("PORT").unwrap_or("8080".into());
    let l = tokio::net::TcpListener::bind(format!("0.0.0.0:{port}")).await.unwrap();
    axum::serve(l, r).await.unwrap();
}
