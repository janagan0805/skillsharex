# SkillShare X — Backend & Integration API Test Cases

Complete machine-readable sheet: [backend_api_test_cases.csv](file:///D:/skill_share_x_full_project/testing/backend-audit/backend_api_test_cases.csv).  
Statuses strictly reflect **actual execution evidence**: `PASS` | `FAIL` | `BLOCKED` | `NOT RUN`.

---

## Summary Counts (Current Audit)

- **PHP Syntax (`php -l`, 81 files):** **81/81 PASS** (post-fix verified on PHP 8.5.12)
- **Web API Contract Existence (`src/api/*.ts`, 54 references):** **54/54 PASS**
- **Android API Contract Existence (`AuthApi.kt`, 63 declarations):** **60 PASS / 3 FAIL** (missing `api/subscription/*`)
- **Web TypeScript & Build (`tsc --noEmit` / `vite build`):** Verified locally + CI Run `51375155478`
- **Targeted Security Hardening Fixes Applied & Verified:** **PASS** (`create_post.php`, `create_course.php`, `get_posts.php`, `forgot_password.php`, `get_sessions.php`, `config.php`, `db.php`, `.htaccess`, `uploads/.htaccess`, `reset_password_form.html`)
- **Live Staging / Production DB / SMTP / Gemini / Authz Runtime Checks:** **`BLOCKED`** (requires staging DB credentials, SMTP, Gemini key, or production host)

---

## Core Test Cases

| Test ID | Module | Test Scenario | Priority | Status | Actual Result / Evidence |
|---|---|---|---|---|---|
| BA-001 | PHP Runtime | All 72 API + 9 config PHP files pass `php -l` syntax lint | Critical | **PASS** | `PHP LINT AFTER FIXES: total=81, errors=0` (PHP 8.5.12). |
| BA-002 | Android Contract | Verify all 60 non-subscription endpoints in `AuthApi.kt` exist on disk | Critical | **PASS** | `audit_contracts.py`: 60/60 PHP files exist and match method/format. |
| BA-003 | Android Contract | Verify `api/subscription/get_plans.php`, `check_status.php`, `subscribe.php` exist | Medium | **FAIL** | `MISSING_ENDPOINT`: declared in `AuthApi.kt:270-279`, absent from backend (free platform per `chat.php`). |
| BA-004 | Web Contract | Verify all 54 `/api/*.php` calls in `src/api/*.ts` exist and match encoding | Critical | **PASS** | 54/54 exist; FormData/URLSearchParams/JSON formats verified manually (`courses.ts`, `profile.ts`). |
| BA-005 | Web Build | `npm.cmd run typecheck` (`tsc --noEmit`) passes cleanly | High | **PASS** | Exited 0 with zero TypeScript errors. |
| BA-006 | Backend Security | `api/community/get_posts.php` disables `display_errors` and hides `mysqli_error` | High | **PASS** | Fixed & verified (`display_errors='0'`, `error_log()` only). |
| BA-007 | Backend Security | `api/community/create_post.php` enforces POST, magic-byte image check, 10 MB cap, `0775` | High | **PASS** | Fixed & verified via `audit_contracts.py` & `php -l`. |
| BA-008 | Backend Security | `api/course/create_course.php` validates real image MIME (`getimagesize`) & 10 MB cap | High | **PASS** | Fixed & verified via `audit_contracts.py` & `php -l`. |
| BA-009 | Backend Security | `uploads/.htaccess` blocks script execution (`php_flag engine off`, deny `*.php`) & indexes | High | **PASS** | Created `uploads/.htaccess` with `Options -Indexes`, `FilesMatch`, `nosniff`. |
| BA-010 | Backend Security | `.htaccess` sets `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy` & blocks `*.sql` | High | **PASS** | Updated root `.htaccess` wrapped in `<IfModule mod_headers.c>`. |
| BA-011 | Backend Security | `config/config.php`, `config/db.php`, `get_sessions.php` hide raw DB errors | Medium | **PASS** | Fixed & verified; raw errors logged server-side via `error_log()`. |
| BA-012 | Backend Security | `api/auth/forgot_password.php` hides raw PHPMailer SMTP error details | High | **PASS** | Fixed & verified; generic error returned, details logged server-side. |
| BA-013 | Backend Security | `reset_password_form.html` avoids `innerHTML` XSS sink | Medium | **PASS** | Replaced with safe `document.createTextNode()` DOM updates. |
| BA-014 | Auth / Authz | Server-side session cookie or signed JWT issued on `login.php` & enforced on all APIs | Critical | **FAIL** | **0/72 endpoints** verify server-side identity; all trust caller-supplied `user_id`/`mentor_id` (`CWE-287/639`). |
| BA-015 | API Hygiene | Mutating endpoints reject non-POST methods (`logout`, `add_comment`, `toggle_like`, `mark_read`, `register_token`, `update_preference`, `generate_course_ai`) | Medium | **FAIL** | 7 mutating endpoints lack `REQUEST_METHOD === 'POST'` enforcement. |
| BA-016 | API Completeness | `api/community/get_comments.php` returns comments JSON | Low | **FAIL** | File is **0 bytes (empty)**! (`database/schema_sessions.sql` is also 0 bytes.) |
| BA-017 | CORS Policy | Upload/course endpoints restrict `Access-Control-Allow-Origin` to allowlist | Medium | **FAIL** | `create_course.php`, `update_course.php`, `upload_profile_image.php` emit `*`. |
| BA-018 | Auth Enum | `login.php`, `forgot_password.php`, `request_password_otp.php` prevent user enumeration | Medium | **FAIL** | Distinct messages (`"User not found"`, `"No account found with this email address"`). |
| BA-019 | Password Policy | `register.php` enforces >= 8-char password | Medium | **FAIL** | Currently checks `strlen($password) < 6`. |
| BA-020 | Android Prod Config | Android `AuthApiClient.kt` & `RetrofitClient.kt` use HTTPS config (no LAN IP / cleartext) | Critical | **FAIL** | Both hardcode `http://192.168.63.111/skillsharex_backend/` and `network_security_config.xml` allows global cleartext. |
| BA-021 | Git Hygiene | No private SQL database dumps tracked in Git | High | **FAIL** | `skillsharex_backend/skillsharex_backend/skillsharex (5).sql` is tracked in Git. |
| BA-022 | Local Extensions | PHP `gd` extension enabled for profile image re-encoding & EXIF stripping | Medium | **FAIL** | `gd` is NOT enabled on local XAMPP PHP 8.5.12 (`upload_profile_image.php` falls back to raw move). |
| BA-023 | Runtime Perf | `k6_smoke.js` (5 VUs / 30s) passes on ephemeral CI PHP 8.2 + MySQL 8.0 | High | **PASS** | GitHub Actions Run `51399300166` passed all 15 steps (`p95 < 500ms, p99 < 1000ms, errors < 1%`). |
| BA-024 | Live DB CRUD | Full transactional CRUD, FK cascade, rollback, and race tests on dedicated QA MySQL | High | **BLOCKED** | MySQL binary/server not accessible inside sandbox; run in isolated staging DB. |
| BA-025 | Live SMTP OTP | Registration & password-reset OTP email delivery via real SMTP | High | **BLOCKED** | Production/staging SMTP credentials not provided. |
| BA-026 | Live Gemini AI | Live AI chatbot & course generation latency/fallback verification | Medium | **BLOCKED** | Live `GEMINI_API_KEY` not executed in audit. |
| BA-027 | Live Prod TLS | HTTPS certificate, HSTS, Apache headers, `uploads/` execution block on live host | Critical | **BLOCKED** | Production hosting domain not yet provided. |
| BA-028 | Android E2E | Full Appium/Espresso flow against deployed HTTPS staging backend | High | **NOT RUN** | Requires `STAGING_API_BASE_URL` + emulator/device + QA credentials. |
