// Each virtual user logs in once, then asks GET /api/me again and again (a cheap, cached-session read).
import http from 'k6/http';
import { check } from 'k6';
import { BASE, PASSWORD, login } from './common.js';
export const options = { noCookiesReset: true, vus: Number(__ENV.VUS || 20), duration: __ENV.DUR || '30s' };
export default function () {
  if (__ITER === 0) login(`user${__VU}@example.com`, PASSWORD);
  const r = http.get(`${BASE}/api/me`, { tags: { name: 'me' } });
  check(r, { '200': (x) => x.status === 200 });
}
