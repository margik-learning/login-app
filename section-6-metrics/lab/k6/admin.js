// The admin page: newest 50 users and when each last logged in.
import http from 'k6/http';
import { check } from 'k6';
import { BASE, PASSWORD, login } from './common.js';
export const options = { noCookiesReset: true, vus: Number(__ENV.VUS || 5), duration: __ENV.DUR || '30s' };
export default function () {
  if (__ITER === 0) login(`user${__VU}@example.com`, PASSWORD);
  const r = http.get(`${BASE}/api/admin/recent-users`, { tags: { name: 'admin' }, timeout: '120s' });
  check(r, { '200': (x) => x.status === 200 });
}
