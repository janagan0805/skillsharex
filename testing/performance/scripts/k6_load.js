import http from 'k6/http';
import { check, group, sleep } from 'k6';

const BASE_URL = (__ENV.API_BASE_URL || 'http://localhost/skillsharex_backend').replace(/\/+$/, '');
const ALLOW_NON_LOCAL = (__ENV.ALLOW_NON_LOCAL_TARGET || 'false').toLowerCase() === 'true';
const MAX_VUS = Math.min(Number(__ENV.PERF_MAX_VUS || 50), 100);

if (!/^https?:\/\/(localhost|127\.0\.0\.1|\[::1\])(:|\/|$)/i.test(BASE_URL) && !ALLOW_NON_LOCAL) {
  throw new Error(`SAFETY STOP: Refusing non-local target "${BASE_URL}".`);
}

export const options = {
  stages: [
    { duration: '20s', target: Math.min(10, MAX_VUS) },
    { duration: '45s', target: Math.min(25, MAX_VUS) },
    { duration: '60s', target: MAX_VUS },
    { duration: '20s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.02'],
    http_req_duration: ['p(95)<1200'],
  },
};

export default function () {
  group('Dashboard Discovery', () => {
    check(http.get(`${BASE_URL}/api/dashboard/online_mentors.php`), { 'online_mentors 200': (r) => r.status === 200 });
    check(http.get(`${BASE_URL}/api/dashboard/available_courses.php`), { 'available_courses 200': (r) => r.status === 200 });
  });
  group('Mentors Search', () => {
    check(http.get(`${BASE_URL}/api/mentors/get_mentors_list.php?sort=rating`), { 'mentors 200': (r) => r.status === 200 });
  });
  group('Community Feed', () => {
    check(http.get(`${BASE_URL}/api/community/feed.php?user_id=0&limit=20&offset=0`), { 'feed 200': (r) => r.status === 200 });
  });
  sleep(1);
}

export function handleSummary(data) {
  return { 'testing/performance/reports/k6_load_summary.json': JSON.stringify(data, null, 2) };
}
