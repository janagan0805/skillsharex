# SkillShare X — Backend Deployment Readiness Test Plan

**Repository:** `https://github.com/janagan0805/skillsharex.git` (`main`, base commit `db37d5e`)  
**Audit Date:** 2026-12-29  
**Scope:** PHP REST backend (`skillsharex_backend/skillsharex_backend/`), MySQL schema & migrations (`database/`), Android API integration (`skillsharex/.../network/AuthApi.kt`), Website API integration (`Skillsharex web/web-app/src/api/*.ts`).

---

## 1. Objectives

Answer with verifiable evidence:
> *If the existing PHP backend is deployed and connected to the Android app and Website, will the system work reliably without runtime errors, API failures, database corruption, or serious security vulnerabilities?*

## 2. Environment Observed

| Component | Status on Local Audit Host |
|---|---|
| PHP CLI | `C:\xampp\php\php.exe` — **PHP 8.5.12** (ZTS x64, Zend OPcache enabled) |
| PHP Extensions Enabled | `mysqli`, `mysqlnd`, `pdo_mysql`, `curl`, `exif`, `fileinfo`, `json`, `mbstring`, `openssl`, `session`, `zlib` |
| PHP Extensions Missing | **`gd`** (image re-encoding/EXIF rotation falls back to raw upload move in `upload_profile_image.php`) |
| Node.js / npm | Available (`npm.cmd run typecheck` and `npm.cmd run build` executable) |
| Composer | Available (`C:\ProgramData\ComposerSetup\bin\composer.bat`) |
| MySQL Server / Client | Not accessible inside sandbox (no live destructive DB tests run; schema & migrations audited statically + verified in GitHub Actions Run `51399300166` with MySQL 8.0) |
| k6 Load Tool | Not installed locally (executed genuinely in GitHub Actions Run `51399300166`) |
| Production Hosting | Not provided (`BLOCKED` for live TLS/domain/SMTP/Gemini verification) |

## 3. Audit Phases & Acceptance Criteria

1. **Syntax & Static PHP Readiness:** `php -l` exits 0 for all 81 PHP files (72 API files + 9/10 config files).
2. **Client ↔ Backend Contract Integrity:** Every Android (`AuthApi.kt`) and Web (`src/api/*.ts`) endpoint exists, accepts the client's HTTP method and payload encoding, and parses responses consistently.
3. **Database Schema & Integrity:** All 21 tables, foreign keys (29), indexes (14+), migrations (`v2`–`v12`), and transactions inspected; zero destructive ops performed on live data.
4. **Security Assessment (OWASP Top 10 / API Top 10):** Static scan + targeted manual review of auth, authorization/IDOR, uploads, error disclosure, CORS, secrets, and Git hygiene.
5. **Load & Performance:** Gradual VU profile assumptions, k6 CI verification (`5 VUs / 30s`), query/N+1/timeout/polling review.
6. **Minimal Safe Fixes & Regression:** Fix verified zero-contract-change issues and re-run `php -l`, static audit, contract audit, and web typecheck/build.

## 4. Safety Rules Followed

- Zero tables dropped, altered, or overwritten on any live DB.
- No sample personal rows printed or used for load tests.
- No secrets (`.env`, `OPENROUTER_API_KEY`, SMTP passwords, Gemini keys, Firebase keys) exposed in reports.
- No push to `origin/main` performed without explicit user approval.
- Unexecuted runtime/production checks explicitly marked `BLOCKED` or `NOT RUN` — never fabricated as `PASS`.
