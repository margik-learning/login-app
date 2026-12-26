// Capacity test: a fixed arrival rate of logged-in profile reads plus logins, raised step by step.
import http from 'k6/http';
import { BASE, PASSWORD, login } from './common.js';
const RATE = Number(__ENV.RATE || 50);
export const options = { noCookiesReset: true,
  scenarios: { s: { executor: 'constant-arrival-rate', rate: RATE, timeUnit: '1s', duration: __ENV.DUR || '30s',
                    preAllocatedVUs: 50, maxVUs: 400 } },
};
export default function () {
  // 1 in 10 requests is a login; the rest read the profile of an already logged-in user
  if (__ITER % 10 === 0 || __ITER < 1) {
    http.cookieJar().clear(BASE);
    login(`user${1 + Math.floor(Math.random() * 2000)}@example.com`, PASSWORD);
  } else {
    const r = http.get(`${BASE}/api/me`, { tags: { name: 'me' } });
    if (r.status === 401) login(`user${__VU}@example.com`, PASSWORD);
  }
}
