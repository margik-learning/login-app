// Credential stuffing: a different, made-up email on every try, always the wrong password.
import http from 'k6/http';
import { BASE } from './common.js';
export const options = { vus: Number(__ENV.VUS || 8), duration: __ENV.DUR || '10m' };
export default function () {
  http.cookieJar().clear(BASE);
  const email = `victim-${__VU}-${__ITER}-${Math.random().toString(36).slice(2, 10)}@example.org`;
  const c = http.get(`${BASE}/api/auth/csrf`).json();
  http.post(`${BASE}/api/auth/login`, { email, password: 'Summer2026!Summer2026!' },
    { headers: { [c.headerName]: c.token, 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36' } });
}
