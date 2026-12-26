import http from 'k6/http';
export const BASE = __ENV.BASE || 'http://lab-app:8080';
export const PASSWORD = 'correct horse battery staple';
// Logs one user in (form-encoded, with the CSRF header the app asks for). The cookie jar keeps the session.
export function login(email, password) {
  // X-Client lets the lab's load balancer keep one virtual user on one copy ("sticky"); the app ignores it.
  const who = { 'X-Client': `${__VU}` };
  const c = http.get(`${BASE}/api/auth/csrf`, { headers: who, tags: { name: 'csrf' } }).json();
  return http.post(`${BASE}/api/auth/login`, { email, password },
    { headers: { [c.headerName]: c.token, ...who }, tags: { name: 'login' } });
}
