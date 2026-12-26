// k6 load test for the login app. Run: k6 run -e BASE=http://localhost:8080 -e MODE=me login-test.js
// MODE=me     each virtual user logs in once, then keeps asking GET /api/me (a cheap, logged-in request)
// MODE=login  each iteration fetches a CSRF token, logs in, reads /api/me once and logs out (BCrypt-heavy)
// MODE=rate   like "login", but at a fixed arrival RATE per second instead of "as fast as possible"
import http from 'k6/http';
import { check } from 'k6';

const BASE = __ENV.BASE || 'http://localhost:8080';
const MODE = __ENV.MODE || 'me';
const VUS = Number(__ENV.VUS || 16);
const DURATION = __ENV.DURATION || '30s';
const USERS = Number(__ENV.USERS || 5000);
const PASSWORD = 'correct horse battery staple';

export const options = MODE === 'rate'
  ? { scenarios: { rate: { executor: 'constant-arrival-rate', rate: Number(__ENV.RATE || 5), timeUnit: '1s',
                           duration: DURATION, preAllocatedVUs: 50, maxVUs: 400 } },
      summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'] }
  : { vus: VUS, duration: DURATION, summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
      // k6 empties each virtual user's cookies after every iteration; in MODE=me we keep them, so we stay logged in
      noCookiesReset: MODE === 'me' };

function csrf() {
  const r = http.get(`${BASE}/api/auth/csrf`, { tags: { name: 'csrf' } });
  const t = r.json();
  return { 'Content-Type': 'application/json', [t.headerName]: t.token };
}

function login(n) {
  // The app's log-in form is form-encoded (email=...&password=...), like an HTML form, not JSON.
  const headers = csrf();
  headers['Content-Type'] = 'application/x-www-form-urlencoded';
  const body = { email: `user${n}@example.com`, password: PASSWORD };
  const r = http.post(`${BASE}/api/auth/login`, body, { headers, tags: { name: 'login' } });
  check(r, { 'login 200': (x) => x.status === 200 });
  return r;
}

let loggedIn = false;
export default function () {
  const n = ((__VU - 1) * 997 + __ITER) % USERS + 1;
  if (MODE === 'me') {
    if (!loggedIn) {
      // SESSIONS (optional): session cookies made before the test, so the test itself spends no time logging in
      const ids = (__ENV.SESSIONS || '').split(',').filter((x) => x);
      if (ids.length) http.cookieJar().set(BASE, 'JSESSIONID', ids[(__VU - 1) % ids.length]);
      else login(__VU);
      loggedIn = true;
    }
    const r = http.get(`${BASE}/api/me`, { tags: { name: 'me' } });
    check(r, { 'me 200': (x) => x.status === 200 });
    return;
  }
  login(n);
  const r = http.get(`${BASE}/api/me`, { tags: { name: 'me' } });
  check(r, { 'me 200': (x) => x.status === 200 });
  http.post(`${BASE}/api/auth/logout`, null, { headers: csrf(), tags: { name: 'logout' } });
}
