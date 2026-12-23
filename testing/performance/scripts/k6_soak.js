import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = (__ENV.API_BASE_URL || 'http://localhost/skillsharex_backend').replace(/\/+$/, '');
const ALLOW_NON_LOCAL = (__ENV.ALLOW_NON_LOCAL_TARGET || 'false').toLowerCase() === 'true';

if (!/^https?:\/\/(localhost|127\.0\.0\.1|\[::1\])(:|\/|$)/i.test(BASE_URL) && !ALLOW_NON_LOCAL) {
  throw new Error(`SAFETY STOP: Refusing non-local soak target "${BASE_URL}".`);
}

export const options = {
  vus: Number(__ENV.VUS || 10),
  duration: __ENV.DURATION || '15m',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<800'],
  },
};

export default function () {
  const urls = [
    `${BASE_URL}/api/dashboard/online_mentors.php`,
    `${BASE_URL}/api/dashboard/available_courses.php`,
    `${BASE_URL}/api/community/feed.php?user_id=0&limit=20&offset=0`,
    `${BASE_URL}/api/sessions/get_sessions.php`,
  ];
  const target = urls[Math.floor(Math.random() * urls.length)];
  const res = http.get(target);
  check(res, { 'status 200': (r) => r.status === 200 });
  sleep(1.5);
}

export function handleSummary(data) {
  return { 'testing/performance/reports/k6_soak_summary.json': JSON.stringify(data, null, 2) };
}
