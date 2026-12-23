import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = (__ENV.API_BASE_URL || 'http://localhost/skillsharex_backend').replace(/\/+$/, '');
const ALLOW_NON_LOCAL = (__ENV.ALLOW_NON_LOCAL_TARGET || 'false').toLowerCase() === 'true';

if (!/^https?:\/\/(localhost|127\.0\.0\.1|\[::1\])(:|\/|$)/i.test(BASE_URL) && !ALLOW_NON_LOCAL) {
  throw new Error(`SAFETY STOP: Refusing non-local spike target "${BASE_URL}".`);
}

export const options = {
  stages: [
    { duration: '15s', target: 5 },
    { duration: '10s', target: 40 },
    { duration: '30s', target: 40 },
    { duration: '10s', target: 5 },
    { duration: '25s', target: 5 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<1500'],
  },
};

export default function () {
  const res = http.get(`${BASE_URL}/api/dashboard/online_mentors.php`);
  check(res, { 'status 200': (r) => r.status === 200 });
  sleep(0.5);
}

export function handleSummary(data) {
  return { 'testing/performance/reports/k6_spike_summary.json': JSON.stringify(data, null, 2) };
}
