# SkillShare X — Performance & Scalability Report

**Audit Date:** 2026-12-29  
**Method:** Code/query/timeout/bundle inspection + local production Vite build measurement + CI `k6_smoke.js` threshold verification.

---

## 1. Measured Build & Asset Performance (Actual Local Measurement)

- **Web App Production Build (`Skillsharex web/web-app`, `npm.cmd run build`):**
  - Build duration: **18.39s** (`vite v6.4.6`, 1,689 modules transformed)
  - `dist/index.html`: **1.08 kB** (gzip: **0.58 kB**)
  - `dist/assets/index-Dz8MD415.css`: **38.27 kB** (gzip: **6.93 kB**)
  - `dist/assets/index-yL-vbi_9.js`: **430.66 kB** (gzip: **119.95 kB**) — healthy for a 20+ route SPA; route-level `React.lazy()` code-splitting can further cut initial JS if needed.

---

## 2. Backend Performance Bottlenecks Identified (Evidence-Backed)

| ID | Impact | Location | Issue | Recommended Fix |
|---|---|---|---|---|
| **PERF-B01** | **High** | `api/course/get_course_detail.php:70` | **Synchronous Gemini AI call (up to 30s cURL timeout!) inside a `GET` request** whenever `ai_status === 'pending'`. Multiple users opening a new course concurrently can stall PHP workers and spike API costs. | Move AI course generation strictly behind an explicit `POST` action or async background queue; return `ai_status: 'pending'` immediately on `GET`. |
| **PERF-B02** | **High** | `api/auth/get_courses.php:4` | Unpaginated `SELECT * FROM courses` with no `LIMIT` or `deleted_at IS NULL` filter. Memory and payload grow linearly forever. | Retire unused legacy endpoint or add column projection + `LIMIT`/`OFFSET` + `deleted_at IS NULL`. |
| **PERF-B03** | **Medium** | `api/course/create_course.php:100`, `api/community/create_post.php:77` | Synchronous `notifyAllUsers()` loops over all users on every new active course or community post (could also trigger slow FCM HTTP calls inline!). | Queue broadcast notifications asynchronously or batch FCM multicast instead of blocking HTTP responses. |
| **PERF-B04** | **Medium** | `api/mentors/get_mentors_list.php:22` | Leading-wildcard `LIKE '%search%'` + correlated `EXISTS` subquery causes full scans as `users`/`skills` grow past thousands of rows. | Monitor with `EXPLAIN ANALYZE` on staging; add `FULLTEXT` index if mentor count exceeds ~5k. |
| **PERF-B05** | **Medium** | `api/community/feed.php:37-62` | Uses correlated scalar subqueries (correctly avoids Cartesian join multiplication!), good for page size 20–50. Deep `OFFSET` pagination degrades at high offsets. | Add composite index `(deleted_at, created_at)` and migrate to cursor pagination (`WHERE created_at < ?`) at high post volume. |
| **PERF-B06** | **Medium** | Local PHP `gd` missing | `upload_profile_image.php` skips resize/re-encode when `gd` is disabled, serving full multi-MB camera photos directly to mobile clients. | Enable PHP `gd` in production hosting (and verify `memory_limit >= 128M`). |
| **PERF-B07** | **Low** | `api/auth/login.php`, `config/config.php` | bcrypt `password_verify()` is intentionally CPU-bound (~50–100 ms/login); each request opens a fresh MySQL connection (standard for PHP-FPM/Apache). | Size PHP-FPM workers appropriately for expected peak concurrent logins. |

---

## 3. Positive Performance Controls Observed

- **Zend OPcache** enabled on PHP 8.5.12.
- **Explicit timeouts** configured: Gemini cURL (`CONNECTTIMEOUT=10s, TIMEOUT=30s`), Android OkHttp (`15s/35s/15s`, `ConnectionPool(5, 5min)`), Web Axios (`35s`).
- **`feed.php` clamps pagination** (`limit` in `1..50`, `offset >= 0`).
- **Additive DB indexes** already defined in `database/migration_v6_indexes.sql`.

## 4. Database Query Timing (`EXPLAIN ANALYZE` / Slow Query Log)

- **Status:** **`BLOCKED`** — requires a representative staging MySQL DB (1k–10k synthetic rows) with `slow_query_log = ON`.
