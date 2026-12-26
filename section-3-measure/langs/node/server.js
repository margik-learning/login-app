// The login API in Node.js (Express), for the RAM and CPU comparison only.
// Same endpoints, JSON, users table and BCrypt strength 10 as the Java app.
// Express has no CSRF protection built in, so this file adds a small one; express-session's default
// MemoryStore is fine for a test but its own docs say not to use it in production.
const express = require('express');
const session = require('express-session');
const bcrypt = require('bcrypt');
const crypto = require('crypto');
const { Pool } = require('pg');

const pool = new Pool({ connectionString: process.env.DATABASE_URL || 'postgresql://loginapp:loginapp@127.0.0.1:5432/loginapp', max: 10 });
const app = express();
app.use(express.json());
app.use(express.urlencoded({ extended: false }));   // the log-in form is form-encoded
app.use(session({
  name: 'JSESSIONID', secret: process.env.SESSION_SECRET || crypto.randomBytes(32).toString('hex'),
  resave: false, saveUninitialized: false, cookie: { httpOnly: true, sameSite: 'lax' },
}));

function csrfOk(req) {
  const sent = Buffer.from(req.get('x-csrf-token') || '');
  const want = Buffer.from(req.session.csrf || '');
  return want.length > 0 && sent.length === want.length && crypto.timingSafeEqual(sent, want);
}

app.get('/actuator/health', (req, res) => res.json({ status: 'UP' }));

app.get('/api/auth/csrf', (req, res) => {
  if (!req.session.csrf) req.session.csrf = crypto.randomBytes(32).toString('base64url');
  res.json({ headerName: 'X-CSRF-TOKEN', token: req.session.csrf });
});

app.post('/api/auth/signup', async (req, res) => {
  if (!csrfOk(req)) return res.status(403).json({ error: 'csrf' });
  const email = String(req.body.email || '').toLowerCase();
  const pw = String(req.body.password || '');
  if (!email.includes('@') || pw.length < 15 || pw.length > 64) return res.status(400).json({ error: 'validation' });
  const hash = '{bcrypt}' + await bcrypt.hash(pw, 10);
  const r = await pool.query('INSERT INTO users (email, password_hash, display_name) VALUES ($1, $2, $3) ON CONFLICT (email) DO NOTHING RETURNING id',
    [email, hash, req.body.displayName || email]);
  if (r.rowCount === 0) return res.status(409).json({ error: 'email_taken' });
  res.status(201).json({ id: r.rows[0].id, email });
});

app.post('/api/auth/login', async (req, res) => {
  if (!csrfOk(req)) return res.status(403).json({ error: 'csrf' });
  const email = String(req.body.email || '').toLowerCase();
  const r = await pool.query('SELECT password_hash FROM users WHERE email = $1', [email]);
  // bcrypt.compare runs in libuv's thread pool, so the main thread keeps serving other requests
  const ok = r.rowCount === 1 && await bcrypt.compare(String(req.body.password || ''), r.rows[0].password_hash.replace('{bcrypt}', ''));
  if (!ok) return res.status(401).json({ error: 'bad_credentials' });
  req.session.regenerate((err) => {          // new session id after login (stops session fixation)
    if (err) return res.status(500).end();
    req.session.user = email;
    req.session.csrf = crypto.randomBytes(32).toString('base64url');
    res.json({ email });
  });
});

app.post('/api/auth/logout', (req, res) => {
  if (!csrfOk(req)) return res.status(403).json({ error: 'csrf' });
  req.session.destroy(() => { res.clearCookie('JSESSIONID'); res.status(204).end(); });
});

app.get('/api/me', (req, res) => {
  if (!req.session.user) return res.status(401).json({ error: 'not_logged_in' });
  res.json({ email: req.session.user });
});

app.listen(Number(process.env.PORT || 8080), () => console.log('listening'));
