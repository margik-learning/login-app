// k6 test for the 100 ms wait demo: VUS users ask GET /wait as fast as they get answers.
import http from 'k6/http';
import { check } from 'k6';
export const options = { vus: Number(__ENV.VUS || 100), duration: __ENV.DURATION || '30s',
                         summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'] };
export default function () {
  const r = http.get(`${__ENV.BASE || 'http://localhost:8080'}/wait`);
  check(r, { 'wait 200': (x) => x.status === 200 });
}
