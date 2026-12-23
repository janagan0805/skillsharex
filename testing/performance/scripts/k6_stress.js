import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = (__ENV.API_BASE_URL || 'http://localhost/skillsharex_backend').replace(/\/+$/, '');
const ALLOW_NON_LOCAL = (__ENV.ALLOW_NON_LOCAL_TARGET || 'false').toLowerCase() === 'true';
const MAX_VUS = Math.min(Number(__ENV.PERF_MAX_VUS || 75), 150);

if (!/^https?:\/\/(localhost|127\.0\.0\.1|\[::1\])(:|\/|$)/i.test(BASE_URL) && !ALLOW_NON_LOCAL) {
  throw new Error(`SAFETY STOP: Refusing non-local stress target "${BASE_URL}".`);
}

export const options = {
  stages: [
    { duration: '20s', target: 10 },
    { duration: '30s', target: 25 },
    { duration: '30s', target: 50 },
    { duration: '30s', target: MAX_VUS },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<2000'],
  },
};

export default function () {
  const res = http.get(`${BASE_URL}/api/community/feed.php?user_id=0&limit=20&offset=0`);
  check(res, { 'status < 500': (r) => r.status < 500 });
  sleep(0.5);
}

export function handleSummary(data) {
  return { 'testing/performance/reports/k6_stress_summary.json': JSON.stringify(data, null, 2) };
}
