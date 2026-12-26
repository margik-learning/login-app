// "My last 10 logins" on the profile page, for one logged-in user.
import http from 'k6/http';
import { BASE, PASSWORD, login } from './common.js';
export const options = { noCookiesReset: true, vus: Number(__ENV.VUS || 1), duration: __ENV.DUR || '10s' };
export default function () {
  if (__ITER === 0) login(`user${100 + __VU}@example.com`, PASSWORD);
  http.get(`${BASE}/api/me/logins`, { tags: { name: 'mylogins' }, timeout: '60s' });
}
