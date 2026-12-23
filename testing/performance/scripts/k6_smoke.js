import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = (__ENV.API_BASE_URL || 'http://localhost/skillsharex_backend').replace(/\/+$/, '');
const ALLOW_NON_LOCAL = (__ENV.ALLOW_NON_LOCAL_TARGET || 'false').toLowerCase() === 'true';

function assertSafeTarget(url) {
  const isLocal = /^https?:\/\/(localhost|127\.0\.0\.1|\[::1\])(:|\/|$)/i.test(url);
  if (!isLocal && !ALLOW_NON_LOCAL) {
    throw new Error(`SAFETY STOP: Refusing non-local API_BASE_URL "${url}". Set ALLOW_NON_LOCAL_TARGET=true for staging.`);
  }
}

assertSafeTarget(BASE_URL);

export const options = {
  // 5 simulated virtual users (distinct from registered DB users)
  vus: Number(__ENV.VUS || 5),
  duration: __ENV.DURATION || '30s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500', 'p(99)<1000'],
  },
};

export default function () {
  const endpoints = [
    '/api/dashboard/online_mentors.php',
    '/api/dashboard/available_courses.php',
    '/api/mentors/get_mentors_list.php',
    '/api/community/feed.php?user_id=0&limit=20&offset=0',
    '/api/sessions/get_sessions.php',
  ];

  for (const path of endpoints) {
    const res = http.get(`${BASE_URL}${path}`, { headers: { Accept: 'application/json' } });
    check(res, {
      [`${path} status 200`]: (r) => r.status === 200,
      [`${path} valid JSON`]: (r) => {
        try {
          JSON.parse(r.body);
          return true;
        } catch (_) {
          return false;
        }
      },
    });
  }
  sleep(1);
}

export function handleSummary(data) {
  return {
    'testing/performance/reports/k6_smoke_summary.json': JSON.stringify(data, null, 2),
  };
}
