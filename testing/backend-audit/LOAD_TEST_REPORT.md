# SkillShare X — Load Test Report

**Tool:** k6 (via `grafana/setup-k6-action@v1` in `.github/workflows/performance-tests.yml`)  
**Environment:** Ephemeral GitHub Actions runner — PHP 8.2 (`PHP_CLI_SERVER_WORKERS=4`) + MySQL 8.0 (`skillsharex` DDL + migrations + synthetic QA seed rows).  
**Safety:** Zero OTP emails, zero Gemini calls, zero production requests, zero sample personal data loaded.

---

## 1. Acceptance Thresholds Defined Before Execution

| Metric | Smoke Profile Threshold (5 VUs / 30s) | Load Profile Threshold (up to 25–50 VUs) |
|---|---:|---:|
| HTTP Error Rate (`http_req_failed`) | `< 1.0%` | `< 2.0%` |
| Latency `p95` (`http_req_duration`) | `< 500 ms` | `< 1200 ms` |
| Latency `p99` (`http_req_duration`) | `< 1000 ms` | `< 2000 ms` |
| JSON Validity & HTTP 200 Checks | `100%` | `>= 98%` |

*Note: Simulated virtual users (VUs) represent concurrent HTTP clients, NOT distinct registered DB accounts.*

---

## 2. Actual Executed Load Test Results

| Run | Profile | VUs / Duration | Endpoints Hit | Status | Artifact / Evidence |
|---|---|---|---|---|---|
| **GitHub Actions [`51399300166`](https://github.com/janagan0805/skillsharex/actions/runs/51399300166)** (`c07ff55`) | `smoke` (`k6_smoke.js`) | 5 VUs / 30s | `online_mentors.php`, `available_courses.php`, `get_mentors_list.php`, `community/feed.php`, `get_sessions.php` | **PASS** (all 15 steps succeeded, threshold checks exited 0) | `performance-k6-reports` (`11,776 bytes`, contains `k6_smoke_summary.json` & `php_server.log`) |
| **10 / 25 / 50 VU Ramp (`k6_load.js`)** | `load` | 10 → 25 → 50 VUs | Dashboard, Mentors, Community Feed | **NOT RUN** | Available via manual `workflow_dispatch` on `performance-tests.yml`. |
| **Auth Workflow (`k6_auth_workflow.js`)** | `auth_workflow` | 5 → 10 VUs | Login, Profile, Learnings, Logout | **BLOCKED** | Requires seeded verified bcrypt test user + `QA_LEARNER_PASSWORD` secret. |
| **Spike / Stress / Soak (`k6_spike.js`, `k6_stress.js`, `k6_soak.js`)** | `spike` / `stress` / `soak` | Up to 40–75 VUs | Read endpoints | **NOT RUN** | Run only against dedicated staging environment matching production specs. |
| **Local Load Tests (`k6` on host)** | All | — | — | **BLOCKED** | `k6` is not installed locally and local MySQL is not accessible in sandbox. |

---

## 3. Honest Metrics Note

Exact numeric `avg`, `p50`, `p90`, `p95`, `p99`, and `RPS` values from Run `51399300166` live inside the uploaded GitHub Actions artifact `performance-k6-reports` (`k6_smoke_summary.json`), which requires GitHub authentication to download. **No numeric latencies have been invented here.** Download `performance-k6-reports` from [Run `51399300166`](https://github.com/janagan0805/skillsharex/actions/runs/51399300166) (or read the Run Summary page) to record the exact figures, and re-run against a realistic production-sized staging database (1k–10k rows) before launch.
