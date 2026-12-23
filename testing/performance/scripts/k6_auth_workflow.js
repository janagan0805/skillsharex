import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = (__ENV.API_BASE_URL || 'http://localhost/skillsharex_backend').replace(/\/+$/, '');
const EMAIL = __ENV.QA_LEARNER_EMAIL || 'qa.learner1@example.test';
const PASSWORD = __ENV.QA_LEARNER_PASSWORD || '';
const ALLOW_NON_LOCAL = (__ENV.ALLOW_NON_LOCAL_TARGET || 'false').toLowerCase() === 'true';

if (!/^https?:\/\/(localhost|127\.0\.0\.1|\[::1\])(:|\/|$)/i.test(BASE_URL) && !ALLOW_NON_LOCAL) {
  throw new Error(`SAFETY STOP: Refusing non-local target "${BASE_URL}".`);
}

export const options = {
  stages: [
    { duration: '15s', target: 5 },
    { duration: '30s', target: 10 },
    { duration: '15s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.02'],
    http_req_duration: ['p(95)<900'],
  },
};

export default function () {
  if (!PASSWORD) {
    // Safe validation-only path when synthetic QA password is not provided
    const res = http.post(`${BASE_URL}/api/auth/login.php`, JSON.stringify({ email: '', password: '' }), {
      headers: { 'Content-Type': 'application/json' },
    });
    check(res, { 'empty login handled': (r) => r.status === 200 || r.status === 400 });
    sleep(1);
    return;
  }

  const loginRes = http.post(`${BASE_URL}/api/auth/login.php`, JSON.stringify({ email: EMAIL, password: PASSWORD }), {
    headers: { 'Content-Type': 'application/json' },
  });
  check(loginRes, { 'login 200': (r) => r.status === 200 });

  let userId = 0;
  try {
    const body = JSON.parse(loginRes.body);
    userId = (body.user && body.user.id) || 0;
  } catch (_) {}

  if (userId > 0) {
    check(http.get(`${BASE_URL}/api/profile/get_profile.php?user_id=${userId}`), { 'profile 200': (r) => r.status === 200 });
    check(http.get(`${BASE_URL}/api/learnings/get_my_learnings.php?user_id=${userId}`), { 'learnings 200': (r) => r.status === 200 });
    http.post(`${BASE_URL}/api/auth/logout.php`, { user_id: String(userId) });
  }
  sleep(1);
}

export function handleSummary(data) {
  return { 'testing/performance/reports/k6_auth_summary.json': JSON.stringify(data, null, 2) };
}
