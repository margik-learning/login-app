// Every iteration is a full login: fetch a CSRF token, then POST the email and password.
import http from 'k6/http';
import { check } from 'k6';
import { BASE, PASSWORD, login } from './common.js';
export const options = { vus: Number(__ENV.VUS || 10), duration: __ENV.DUR || '30s' };
export default function () {
  http.cookieJar().clear(BASE);
  const n = 1 + Math.floor(Math.random() * 2000);
  const r = login(`user${n}@example.com`, PASSWORD);
  check(r, { '200': (x) => x.status === 200 });
}
