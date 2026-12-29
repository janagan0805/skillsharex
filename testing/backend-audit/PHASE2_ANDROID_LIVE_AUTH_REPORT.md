# Phase 2 — Final Live Android Authentication Integration Evidence Report

**Date:** 2026-12-29  
**Emulator / OS:** `Pixel_6a(AVD) - 16` (Android 16 / API 36.1, WHPX hardware acceleration, `emulator-5554`)  
**Staging Backend:** Isolated PHP 8.5.12 built-in server on `127.0.0.1:18093` (router: `testing/backend-audit/phase2_android_router.php`)  
**Database:** Exclusively isolated `skillsharex_test` (production/dev `skillsharex` **untouched**, `user_tokens` table count = `0`)  
**Effective Debug URL (verified in `BuildConfig.java`):** `http://10.0.2.2:18093/skillsharex_backend/` (set temporarily via untracked `skillsharex/local.properties` and restored afterward)  
**Test Account:** Synthetic QA only (`qa_android_e2e@example.test`, cleaned up after test)  
**Phase 3 Status:** **NOT implemented / NOT enabled** (`VULN-001` remains **CRITICAL / OPEN**)

---

## Step-by-Step Test Matrix

| Test ID | Scenario | HTTP / Evidence | DB Verification (`skillsharex_test`) | Status |
|---|---|---|---|---|
| **AND-AUTH-01** | Launch app & navigate Onboarding → Login | `MainActivity` launched cleanly on `Pixel_6a`; `SKIP` opened `Login to Your Account` | N/A | **PASS** |
| **AND-AUTH-02** | Login with synthetic test account | `POST /api/auth/login.php` → **`200`** (`client=android`); notification prompt displayed after login | `USER id=10 status=online active_tokens=1 revoked_tokens=0 sha256_hash_rows=1` | **PASS** |
| **AND-AUTH-03** | Backend issues 64-hex opaque token, stores SHA-256 hash only | No raw token logged anywhere | `sha256_hash_rows=1` (64-char hash stored) | **PASS** |
| **AND-AUTH-04** | Android encrypts token with `AndroidKeyStore` AES-256-GCM | `shared_prefs/skillsharex_secure_auth.xml` contains Base64 ciphertext `enc_token_v1` only (zero plaintext token) | N/A | **PASS** |
| **AND-AUTH-05** | Authenticated API calls attach `Authorization: Bearer` | `top_mentors`, `available_courses`, `get_my_learnings`, `recommended_mentors`, `get_profile` → **`200`**, `auth=bearer_64hex_present client=android` | `active_tokens=1` | **PASS** |
| **AND-AUTH-06** | Force-stop & restart app | `am force-stop` + relaunch `MainActivity` | N/A | **PASS** |
| **AND-AUTH-07** | Session & encrypted Bearer token survive restart | `RESTART_IS_LOGIN=False`, `PREFS_HAS_BLOB=True`, `HAS_BEARER_AFTER_RESTART=True` (5 API calls returned `200` with `auth=bearer_64hex_present`) | `active_tokens=1` | **PASS** |
| **AND-AUTH-08** | Revoke token directly in `skillsharex_test` only | `UPDATE user_tokens SET revoked_at=NOW()` | `REVOKED affected=1`, `active_tokens=0 revoked_tokens=1` | **PASS** |
| **AND-AUTH-09** | Trigger authenticated API request against **unmodified Phase 2 backend** after revocation | All 11 requests returned **`200`** (NOT `401`), `REAL_BACKEND_REDIRECTED_TO_LOGIN=False` | `active_tokens=0 revoked_tokens=1` | **PASS (Expected — Phase 3 disabled; proves `VULN-001` is still OPEN)** |
| **AND-AUTH-10** | Server returns HTTP `401` on revoked token *(Phase 3 behavior)* | **NOT YET ACTIVE** on unmodified backend (Phase 3 disabled). Tested Android client handling using test-only router flag `simulate_401.flag`, which checked the revoked row in `skillsharex_test` and emitted **`401`** on 5 protected endpoints | `active_tokens=0 revoked_tokens=1` | **SIMULATED (`401` verified via test-only router; real enforcement awaits Phase 3)** |
| **AND-AUTH-11** | Android clears invalid token & redirects to Login on HTTP `401` | `SIM_401_REDIRECTED_TO_LOGIN=True`, `SIM_401_PREFS_HAS_BLOB=False`, screen = `Login to Your Account` | N/A | **PASS** |
| **AND-AUTH-12** | Re-login issues a new distinct token & loads Home | Landed on `Welcome back, QA Android E2E`; fresh `enc_token_v1` written to `skillsharex_secure_auth.xml` | `status=online active_tokens=1 revoked_tokens=1 sha256_hash_rows=2` | **PASS** |
| **AND-AUTH-13** | UI Logout sends Bearer token & revokes server-side | `POST /api/auth/logout.php` → **`200`**, `auth=bearer_64hex_present client=android` | `status=offline active_tokens=0 revoked_tokens=2 sha256_hash_rows=2` | **PASS** |
| **AND-AUTH-14** | App returns to unauthenticated state & wipes local token | `AFTER_LOGOUT_AT_LOGIN=True`, `AFTER_LOGOUT_PREFS_HAS_BLOB=False` | `active_tokens=0` | **PASS** |
| **AND-SEC-01** | Logcat zero raw token leakage across full lifecycle | **`FINAL_LOGCAT_APP_LINES=648`, `RAW_64HEX_HITS=0`** | N/A | **PASS** |
| **AND-SEC-02** | Production/dev DB `skillsharex` untouched & cleanup complete | `CLEANED skillsharex_user_tokens_table=0` | `skillsharex` untouched; synthetic user & tokens deleted | **PASS** |

---

## Remaining Limitations & Security Honesty
1. **Real backend HTTP `401` enforcement is NOT enabled yet:** Step `AND-AUTH-09` honestly proved that revoking a token in `skillsharex_test` does **not** cause the unmodified Phase 2 PHP endpoints to return `401` yet. `VULN-001` remains **CRITICAL / OPEN** until Phase 3 applies `requireAuth($conn)` unconditionally.
2. **Real HTTPS / Apache TLS (`Secure` cookie & release cert pinning)** remains **NOT RUN** pending a staging domain and SSL certificate.
3. **No secrets, raw tokens, or ciphertext blobs are included in this report.**
4. **No commit, push, deploy, or production DB change was performed.**
