# Login app: deploy contract

Everything you need to know to run this app somewhere else than your laptop: its folders, its settings, its API and
its behaviour. The Complete development pathway relies on these facts, so they stay stable.

## Layout
- `backend/` Spring Boot app. Maven with wrapper (`./mvnw`, `mvnw.cmd`). Java 21. Spring Boot 4.2.0.
  - groupId `com.example`, artifactId `login-app`, base package `com.example.loginapp`.
  - Jar: `backend/target/login-app.jar` (finalName set).
  - `backend/Dockerfile` (multi-stage: eclipse-temurin:21-jdk builds, eclipse-temurin:21-jre runs as user `app` uid 10001, `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75`, `SPRING_PROFILES_ACTIVE=prod`). Build context is `backend/`. `ARG MAVEN_PROFILES` (e.g. `--build-arg MAVEN_PROFILES=gcp`). The image is about 571 MB uncompressed, and the app used about 280 MiB of a 512 MiB limit after the smoke test.
  - Maven profile `gcp` (off by default) adds com.google.cloud.sql:postgres-socket-factory:1.31.3 for Google Cloud Run (pathway section 5).
- `frontend/` plain HTML, CSS, JavaScript. No build step. `frontend/config.js` sets `window.API_BASE` ("" = same origin).
- `scripts/smoke-test.sh [base-url]` runs the whole flow with curl (needs bash and curl; Git Bash on Windows).
- `.env.example`, `.gitignore`, `README.md` at the root.
- `docker-compose.yml` at the root: Postgres 17 for local work (db `loginapp`, user `loginapp`, password `loginapp`, port 5432).
- No background worker and no scheduled job (pathway section 4 adds those in its own copy).

## Environment variables the backend reads
| Variable | Meaning | Default |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` locally, `prod` when deployed | `dev` (via spring.profiles.default) |
| `SPRING_DATASOURCE_URL` | JDBC URL, e.g. `jdbc:postgresql://host:5432/db?sslmode=require` | dev: `jdbc:postgresql://localhost:5432/loginapp`; prod: none, app fails to start without it |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | DB credentials | dev: loginapp / loginapp; prod: none |
| `PORT` | HTTP port | 8080 |
| `APP_FRONTEND_ORIGIN` | Exact origin allowed by CORS with credentials, e.g. `https://my-site.netlify.app`. Empty = CORS off (same origin, the recommended set-up with a proxy) | empty |
| `APP_COOKIE_SAME_SITE` | Session cookie SameSite: `Lax` or `None` (None only with HTTPS, for split domains without a proxy) | `Lax` |
| `APP_COOKIE_SECURE` | Session cookie Secure flag | dev false, prod true |
| `APP_RESET_LINK_BASE` | Base URL put in password-reset links | `http://localhost:8080` |

Note: Neon/Render/Railway give `postgresql://user:pass@host/db` URLs. JDBC needs `jdbc:postgresql://host/db?sslmode=require` with user and password separate.

## Behaviour
- Flyway runs on start-up (`backend/src/main/resources/db/migration`). Tables: `users`, `password_reset_tokens` (+ `flyway_schema_history`).
- `server.shutdown=graceful` set explicitly. `server.forward-headers-strategy=framework` (behind platform proxies).
- Health: `GET /actuator/health` (public; liveness `/actuator/health/liveness`, readiness `/actuator/health/readiness`). Exposed endpoints: `health`, `info` only (override with `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE`).
- Sessions: default in-memory HttpSession, cookie `JSESSIONID`, HttpOnly, SameSite Lax, Secure in prod, 30 min timeout. A restart logs everyone out.
- Passwords: Spring Security `PasswordEncoderFactories.createDelegatingPasswordEncoder()` = BCrypt strength 10, stored as `{bcrypt}$2a$10$...`.
- CSRF: ON (Spring Security default: token kept in the session). Frontend calls `GET /api/auth/csrf` -> `{"headerName":"X-CSRF-TOKEN","token":"..."}` and sends that header on every POST/PUT/DELETE (frontend/app.js fetches a fresh one before each). Token changes after login. Same-origin or proxied deploys need nothing else; split domains need CORS (`APP_FRONTEND_ORIGIN`) and `APP_COOKIE_SAME_SITE=None` (Secure, https only).
- Log in is Spring Security's own form login: body is FORM-ENCODED (`application/x-www-form-urlencoded`: `email=...&password=...`), not JSON. Success and failure answers are JSON. Session id changes on login (session fixation protection, checked by the smoke test).
- Security headers: Spring Security defaults plus `Content-Security-Policy: default-src 'self'; frame-ancestors 'none'; form-action 'self'; base-uri 'self'` (so the frontend has no inline scripts).

## API (JSON)
| Method, path | Body | Success | Errors |
|---|---|---|---|
| GET `/api/auth/csrf` | - | 200 `{headerName, token}` | - |
| POST `/api/auth/signup` | `{email, password, displayName}` | 201 `{id, email, displayName, createdAt}` | 400 `{error:"validation", fields:{...}}`, 409 `{error:"email_taken"}` |
| POST `/api/auth/login` | form: `email`, `password` | 200 user JSON, sets session cookie | 401 `{error:"bad_credentials"}` (same for unknown email), 500 `{error:"server_error"}` (database down), 429 `{error:"too_many_attempts", retryAfterSeconds}` |
| POST `/api/auth/logout` | - | 204 | - |
| GET `/api/me` | - | 200 user JSON | 401 `{error:"not_logged_in"}` |
| PUT `/api/me` | `{displayName}` | 200 user JSON | 400, 401 |
| POST `/api/auth/forgot-password` | `{email}` | 202 always (no hint whether the email exists) | 400 |
| POST `/api/auth/reset-password` | `{token, newPassword}` | 204 | 400 `{error:"invalid_or_expired_token"}` |

Password rules: 15 to 64 characters and at most 72 bytes (BCrypt limit). Email normalised to lower case.
Login limit: 5 failures per email in 15 minutes -> 429 with `Retry-After`, even with the right password and for unknown emails (in memory, per instance; a restart clears it). For load tests use many users or only successful logins.
Log lines: `login ok|failed|blocked|error user=a***@example.com ip=...` from LoginHandlers (email masked, never the password).
Memory: 512 MB is the smallest plan that worked in our tests. At 256 MB the app was killed right after start.
Instances: run ONE. Sessions and CSRF tokens live in memory, so with two instances many logins fail with 403.

Not built in on purpose (good next steps): email verification, MFA, Spring Session JDBC (sessions are in memory, so run ONE instance or move sessions to the database), a real email provider, account deletion.
Password reset: token 32 random bytes (URL-safe Base64), only its SHA-256 hash is stored, valid 30 minutes, single use. "Email" is written to the log by `LogMailer`: with the link in dev (`app.mail.log-links=true`), without it in prod.
