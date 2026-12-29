# SkillShare X — VULN-001 Complete Authentication & Authorization Migration Plan

> **CRITICAL HONESTY NOTICE:** `VULN-001` remains **CRITICAL / OPEN** until **Phase 3 (Hard Enforcement)** is deployed and verified with legacy unauthenticated access completely disabled. **A dual-mode phase where unauthenticated `user_id`/`mentor_id` requests are still accepted does NOT fix `VULN-001`.**

---

## 1. Selected Authentication Mechanism

Use **cryptographically random opaque bearer tokens** stored hashed (`SHA-256`) in MySQL — zero external JWT libraries required, instant revocation on logout/password reset, works identically on Android OkHttp and React/Axios:

- **Token Generation:** `bin2hex(random_bytes(32))` (256 bits of entropy).
- **Storage (`user_tokens` table):** Only `token_hash = hash('sha256', $rawToken)` is stored in DB (never plaintext tokens!).
- **Dual Transport:**
  - **Android (OkHttp):** `Authorization: Bearer <rawToken>` stored in `EncryptedSharedPreferences` (AndroidX Security Crypto / Keystore).
  - **Website (Axios):** `HttpOnly; Secure; SameSite=Lax` cookie (`ssx_session=<rawToken>`) + custom header `X-Requested-With: SkillShareXWeb` (CSRF defense alongside `SameSite=Lax`).
- **Token Lifecycle:**
  - Access lifetime: **7 days** (configurable via `AUTH_TOKEN_TTL_SECONDS`).
  - Rolling/idle expiry: `last_used_at` tracked; expire inactive tokens after 3 days.
  - **Logout (`logout.php`):** Revokes current token (`revoked_at = NOW()`).
  - **Password change / reset (`update_password_with_otp.php`, `reset_password.php`):** Revokes **ALL** active tokens for that user (invalidates stolen sessions immediately!).
  - **Cleanup job:** Daily delete of rows where `expires_at < NOW()` OR `revoked_at IS NOT NULL`.

### Proposed New Table (`database/migration_v13_user_tokens.sql`)
```sql
CREATE TABLE IF NOT EXISTS user_tokens (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    client_type ENUM('android', 'web', 'other') NOT NULL DEFAULT 'other',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at DATETIME NULL,
    expires_at DATETIME NOT NULL,
    revoked_at DATETIME NULL,
    INDEX idx_user_tokens_user (user_id),
    INDEX idx_user_tokens_expires (expires_at),
    CONSTRAINT fk_user_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```
*(No existing table altered or dropped; additive migration only.)*

### Proposed Shared Middleware (`config/auth.php`)
- `issueAuthToken(mysqli $conn, int $userId, string $clientType): string`
- `getAuthenticatedUser(mysqli $conn): ?array` (checks `Authorization: Bearer` header first, then `$_COOKIE['ssx_session']`; verifies `revoked_at IS NULL AND expires_at > NOW()`, updates `last_used_at`, fetches live `id, role, email_verified`)
- `requireAuth(mysqli $conn): array` (returns HTTP `401` JSON immediately if missing/invalid/expired/unverified — **ignores** any client-supplied `user_id`/`mentor_id`!)
- `requireRole(array $authUser, array $allowedRoles): void` (HTTP `403` when role invalid)
- `revokeCurrentToken(mysqli $conn): void` & `revokeAllUserTokens(mysqli $conn, int $userId): void`
- **No legacy fallback in final code:** Once Phase 3 ships, `AUTH_ENFORCE_TOKEN` is removed completely (or permanently hard-on), so unauthenticated ID-spoofing is impossible.

---

## 2. Complete 72-Endpoint Classification Matrix

### A. Public Endpoints — No Auth Required (11 endpoints)
*Preserves full registration, login, OTP, and password recovery flows (protected by rate limiting + generic anti-enumeration messages).*

| # | Endpoint | Reason / Guard |
|---|---|---|
| 1 | `api/auth/login.php` | Issues token + cookie on valid verified credentials |
| 2 | `api/auth/register.php` | Creates unverified user + sends registration OTP |
| 3 | `api/auth/verify_registration_otp.php` | Verifies hashed 6-digit registration OTP |
| 4 | `api/auth/resend_registration_otp.php` | Resends registration OTP (enforces 60s cooldown) |
| 5 | `api/auth/request_password_otp.php` | Sends password-reset/change OTP (generic message) |
| 6 | `api/auth/verify_password_otp.php` | Verifies hashed 6-digit password OTP |
| 7 | `api/auth/update_password_with_otp.php` | Updates password + revokes all `user_tokens` |
| 8 | `api/auth/forgot_password.php` | Legacy reset link (hash `token` before storing) |
| 9 | `api/auth/reset_password.php` | Legacy reset confirm + revokes all `user_tokens` |
| 10 | `api/dashboard/online_mentors.php` | Public catalog (returns only `id, full_name, profile_image`) |
| 11 | `api/sessions/get_sessions.php` | Public upcoming schedule catalog (no PII) |

### B. Public Catalog — Optional Auth, Strip PII for Guests (10 endpoints)

| # | Endpoint | Auth / PII Rule |
|---|---|---|
| 12 | `api/dashboard/available_courses.php` | Public active courses (`deleted_at IS NULL`); exclude own via token if signed in |
| 13 | `api/mentors/get_mentors_list.php` | Public mentor directory — **STRIP `phone`** for unauthenticated callers |
| 14 | `api/mentors/get_mentor_detail.php` | Public mentor profile — **STRIP `phone`** unless authenticated/enrolled |
| 15 | `api/mentors/top_mentors.php` | Public mentor highlights — strip PII |
| 16 | `api/mentor/get_profile.php` | Legacy mentor profile — **STRIP `phone`** unless authenticated |
| 17 | `api/course/get_course_detail.php` | Public active course detail (`deleted_at IS NULL`); **disable** lazy Gemini generation on `GET` |
| 18 | `api/reviews/get_reviews.php` | Public reviews list (no reviewer email/phone) |
| 19 | `api/sessions/get_session_detail.php` | Public session metadata (no learner PII) |
| 20 | `api/user/get_user.php` | Public minimal summary (`id, full_name, role, profile_image` only) |
| 21 | `api/community/feed.php` | Public feed if guest; personalized `is_liked` & hidden filter via `$auth['id']` if signed in |

### C. Protected — Self-Scoped (`$userId = requireAuth($conn)['id']`) (28 endpoints)
*Client-supplied `user_id` is **ignored**; server reads identity strictly from verified token.*

| # | Endpoint | Authorization Rule |
|---|---|---|
| 22 | `api/auth/logout.php` | `POST` only; revokes current token & marks user offline |
| 23 | `api/dashboard/recommended_mentors.php` | Uses `$auth['id']` interests |
| 24 | `api/profile/get_profile.php` | Reads **only** `$auth['id']`'s private email/phone |
| 25 | `api/profile/update_profile.php` | Updates **only** `$auth['id']` (plus `VULN-005` validation!) |
| 26 | `api/profile/update_skills.php` | Updates **only** `$auth['id']`'s skills |
| 27 | `api/profile/upload_profile_image.php` | Replaces **only** `$auth['id']`'s avatar |
| 28 | `api/profile/get_my_courses.php` | Lists **only** `$auth['id']`'s courses |
| 29 | `api/profile/get_user_courses.php` | Public active courses if viewing another mentor; full list only for `$auth['id']` |
| 30 | `api/course/get_enrolled_courses.php` | Lists **only** `$auth['id']`'s enrollments |
| 31 | `api/course/get_user_course.php` | Lists **only** `$auth['id']`'s active owned courses |
| 32 | `api/course/check_enrollment.php` | Checks **only** `$auth['id']` enrollment |
| 33 | `api/course/enroll_course.php` | Enrolls **only** `$auth['id']` into active non-deleted course |
| 34 | `api/learnings/get_my_learnings.php` | Lists **only** `$auth['id']`'s enrollments |
| 35 | `api/learnings/get_learner_skills.php` | Reads **only** `$auth['id']`'s skill progress |
| 36 | `api/learnings/get_learning_history.php` | Reads **only** `$auth['id']`'s learning activities |
| 37 | `api/community/create_post.php` | `POST`; author forced to `$auth['id']` |
| 38 | `api/community/toggle_like.php` | `POST`; actor forced to `$auth['id']` |
| 39 | `api/community/add_comment.php` | `POST`; author forced to `$auth['id']` |
| 40 | `api/community/hide_post.php` | `POST`; hides post for `$auth['id']` only |
| 41 | `api/community/unhide_post.php` | `POST`; unhides post for `$auth['id']` only |
| 42 | `api/community/get_hidden_posts.php` | Lists **only** `$auth['id']`'s hidden posts |
| 43 | `api/community/get_post_details.php` | Uses `$auth['id']` for `is_liked` & hidden state |
| 44 | `api/notifications/get_notifications.php` | Reads **only** `$auth['id']`'s inbox |
| 45 | `api/notifications/mark_read.php` | `POST`; updates `WHERE id=? AND user_id=$auth['id']` |
| 46 | `api/notifications/register_token.php` | `POST`; binds FCM token strictly to `$auth['id']` |
| 47 | `api/notifications/update_preference.php` | `POST`; updates preference strictly for `$auth['id']` |
| 48 | `api/recently_deleted/get_items.php` | Lists **only** `$auth['id']`'s deleted items |
| 49 | `api/sessions/get_user_sessions.php` | Lists sessions where `mentor_id=$auth['id'] OR learner_id=$auth['id']` |
| 50 | `api/reviews/add_review.php` | `POST`; reviewer forced to `$auth['id']` (block self-review!) |
| 51 | `api/feedback/submit_feedback.php` | `POST`; attaches `$auth['id']` (rate-limited) |
| 52 | `api/chatbot/chat.php` | `POST`; context user forced to `$auth['id']` (rate-limited) |

### D. Protected — Ownership / Participant / Mentor Verification (14 endpoints)
*Server checks row ownership in SQL / transaction after `requireAuth($conn)`.*

| # | Endpoint | Ownership / Role Check |
|---|---|---|
| 53 | `api/course/create_course.php` | `POST`; owner forced to `$auth['id']` (mentor role check optional per peer model) |
| 54 | `api/course/update_course.php` | `POST`; `WHERE id=? AND user_id=$auth['id']` (403 if not owner) |
| 55 | `api/course/delete_my_course.php` | `POST`; verify `courses.user_id === $auth['id']` (created) or `enrollments.user_id === $auth['id']` (enrolled) |
| 56 | `api/course/generate_course_ai.php` | `POST`; verify course owner `$auth['id']` + rate limit |
| 57 | `api/community/delete_post.php` | `POST`; `community_posts.user_id === $auth['id']` (`FOR UPDATE`) |
| 58 | `api/recently_deleted/restore_item.php` | `POST`; verify ownership of trash item === `$auth['id']` |
| 59 | `api/recently_deleted/permanent_delete_item.php` | `POST`; verify ownership of trash item === `$auth['id']` |
| 60 | `api/learnings/get_learning_detail.php` | Verify caller is `enrollments.user_id` OR course owner mentor |
| 61 | `api/learnings/start_topic.php` | `POST`; verify enrollment belongs to `$auth['id']` |
| 62 | `api/learnings/submit_topic_completion.php` | `POST`; verify enrollment belongs to `$auth['id']` |
| 63 | `api/learnings/get_mentor_approvals.php` | Filter strictly by `courses.user_id = $auth['id']` |
| 64 | `api/learnings/review_topic_completion.php` | `POST`; verify `courses.user_id === $auth['id']` AND `learner_id !== $auth['id']` (`FOR UPDATE`) |
| 65 | `api/chat/messages.php` | `GET`: verify `$auth['id']` is `user1` or `user2`; `POST`: force `sender_id = $auth['id']` |
| 66 | `api/sessions/live.php` | `GET`: `$auth['id']` participant only; `POST`: force `learner_id = $auth['id']` (fix schema mismatch first!) |

### E. Deprecated / Empty / Legacy — Retire After Usage Audit (6 endpoints)

| # | Endpoint | Status / Action |
|---|---|---|
| 67 | `api/auth/get_courses.php` | Unpaginated `SELECT *` duplicate — retire or restrict |
| 68 | `api/community/get_posts.php` | Legacy duplicate (replaced by `feed.php`) — retire |
| 69 | `api/community/get_comments.php` | **0-byte empty file** — implement or remove |
| 70 | `api/community/post.php` | Broken legacy (references nonexistent `posts` table) — remove |
| 71 | `api/sessions/detail.php` | **0-byte empty file** — remove |
| 72 | `api/sessions/list.php` | **0-byte empty file** — remove |

*(Total accounted for: **72/72 PHP endpoints**!)*

---

## 3. Phased Implementation Plan (Zero Big-Bang Outages)

1. **Phase 1 — Database & Backend Infrastructure (`VULN-001` NOT yet closed):**
   - Apply additive `migration_v13_user_tokens.sql` on staging first.
   - Add `config/auth.php` (`issueAuthToken`, `requireAuth`, `revokeCurrentToken`, `revokeAllUserTokens`).
   - Update `login.php` to return `"token"` AND set `HttpOnly; Secure; SameSite=Lax` cookie alongside existing `"user"` object.
   - Update `logout.php`, `update_password_with_otp.php`, `reset_password.php` to revoke tokens.
2. **Phase 2 — Client Adoption (`VULN-001` NOT yet closed):**
   - **Android:** Store token in `EncryptedSharedPreferences`; add OkHttp `AuthInterceptor` attaching `Authorization: Bearer <token>`; handle HTTP `401` globally by clearing session & routing to `LoginScreen`.
   - **Website:** Configure `apiClient` with `withCredentials: true` + `X-Requested-With: SkillShareXWeb`; tighten CORS from `*` to explicit env allowlist with `Access-Control-Allow-Credentials: true`; handle `401` in Axios response interceptor to call `logout()`.
   - Verify full login → OTP → profile → course → learning → mentor approval → community → logout E2E on staging.
3. **Phase 3 — Hard Enforcement & Verification (`VULN-001` CLOSED ONLY HERE):**
   - Enable `requireAuth($conn)` unconditionally on all **42 Protected endpoints** (Groups C & D) — **zero legacy unauthenticated fallback retained**.
   - Strip `phone` PII from public catalog endpoints (Group B).
   - Run `testing/backend-audit/test_authz_security_matrix.py` against staging — **100% must return `401` / `403`**.
   - Retire/delete Group E dead/empty files.
   - Re-test Android + Website full regression suite and deploy.

## 5. Phase 1 Implementation Status (2026-12-29 — Uncommitted, Pending Approval)

> **STATUS: `VULN-001` REMAINS CRITICAL / OPEN.** Mandatory token enforcement is **NOT** enabled yet. Legacy unauthenticated requests to the 42 protected endpoints are still accepted until Phase 3 ships.

### Implemented in Phase 1 (Local Only — Not Deployed, Not Pushed)
- [migration_v13_user_tokens.sql](file:///D:/skill_share_x_full_project/skillsharex_backend/skillsharex_backend/database/migration_v13_user_tokens.sql) — additive `user_tokens` table (exact `INT(11)` FK to `users.id`, `CHAR(64)` unique `token_hash`, rollback note included). **NOT executed against production.**
- [auth.php](file:///D:/skill_share_x_full_project/skillsharex_backend/skillsharex_backend/config/auth.php) — CSPRNG 256-bit opaque token generator (`bin2hex(random_bytes(32))`), SHA-256 hash-only storage, strict 64-hex validation, Bearer + `HttpOnly; SameSite=Lax` (dynamic `Secure`) cookie extraction, MySQL `NOW()` expiry & idle timeout, `requireAuth()`, `requireRole()`, `revokeCurrentToken()`, `revokeAllUserTokens()`, `purgeExpiredAuthTokens()`.
- [login.php](file:///D:/skill_share_x_full_project/skillsharex_backend/skillsharex_backend/api/auth/login.php) — issues opaque token + cookie alongside unchanged `status`/`message`/`user` fields.
- [logout.php](file:///D:/skill_share_x_full_project/skillsharex_backend/skillsharex_backend/api/auth/logout.php) — revokes presented verified token, marks verified user offline, clears cookie (retains temporary Phase 1 offline-only fallback when no token sent; documented as NOT closing `VULN-001`).
- [update_password_with_otp.php](file:///D:/skill_share_x_full_project/skillsharex_backend/skillsharex_backend/api/auth/update_password_with_otp.php) & [reset_password.php](file:///D:/skill_share_x_full_project/skillsharex_backend/skillsharex_backend/api/auth/reset_password.php) — revoke all active tokens for that user on password change/reset + clear cookie.
- [test_auth_tokens.php](file:///D:/skill_share_x_full_project/testing/backend-audit/test_auth_tokens.php) — **29/29 PASS** (crypto, format, Bearer/cookie extraction, malformed-Bearer non-fallback, HTTPS/client detection).
- [setup_phase1_test_db.php](file:///D:/skill_share_x_full_project/testing/backend-audit/setup_phase1_test_db.php) — created isolated `skillsharex_test` on MariaDB `10.11.16`, applied `migration_v13_user_tokens.sql`, verified `skillsharex` untouched (`user_tokens count = 0`).
- [test_auth_tokens_db.php](file:///D:/skill_share_x_full_project/testing/backend-audit/test_auth_tokens_db.php) — **12/12 PASS** against live `skillsharex_test` (issuance, hash-only storage, valid/invalid lookup, logout revocation, expiry, idle timeout, revoke-all, purge).
- [run_phase1_e2e_http.php](file:///D:/skill_share_x_full_project/testing/backend-audit/run_phase1_e2e_http.php) — **19/19 PASS** over real HTTP (`php -S 127.0.0.1:18089` targeting `skillsharex_test`): `login.php` contract + token + `HttpOnly; SameSite=Lax` cookie, wrong-password/unverified rejection, `logout.php` Bearer revocation, `update_password_with_otp.php` revoke-all, `reset_password.php` revoke-all, live `VULN-005` HTTP `400` rejections, and `skillsharex` untouched check.

### Pending (Phase 3)
- **Phase 3:** Apply `requireAuth($conn)` unconditionally on all 42 protected endpoints (zero legacy fallback), enforce `X-Requested-With` CSRF check on cookie-authenticated state-changing requests, strip `phone` PII from public catalog endpoints, wire `applySkillShareXCors()` (or Apache-level CORS) onto remaining Web-called endpoints if hosted on separate origins, run `test_authz_security_matrix.py` on staging, and retire 6 empty/broken legacy endpoints.

## 6. Phase 2 Client Adoption Status (2026-12-29 — Uncommitted, Pending Approval)

> **STATUS: `VULN-001` REMAINS CRITICAL / OPEN.** Phase 3 mandatory token enforcement is **NOT** enabled yet. Legacy unauthenticated requests to the 42 protected endpoints are still accepted until Phase 3 ships.

### Implemented in Phase 2 (Local Only — Not Committed, Not Pushed, Not Deployed)
- **Android (Kotlin / Jetpack Compose — native `AndroidKeyStore` AES-256-GCM, zero new Gradle deps):**
  - `skillsharex/app/src/main/java/com/example/skillsharex/utils/SecureTokenStore.kt` *(new)* — stores opaque 64-hex tokens encrypted with hardware-backed `AndroidKeyStore` (`AES/GCM/NoPadding`, 256-bit key, randomized IV) in `MODE_PRIVATE` prefs; volatile memory mirror; fail-closed clear; **never** logs token values. *(Replaces deprecated `androidx.security:security-crypto`.)*
  - `skillsharex/app/src/main/java/com/example/skillsharex/network/AuthEvents.kt` *(new)* — `MutableSharedFlow<Unit>(extraBufferCapacity = 1)` for global HTTP `401` handling.
  - `skillsharex/app/src/main/java/com/example/skillsharex/model/LoginResponse.kt` — added nullable `token`, `token_type`, `expires_in` (existing `UserData.profil_image` field preserved).
  - `skillsharex/app/src/main/java/com/example/skillsharex/network/AuthApiClient.kt` — attaches `X-Client-Type: android` + `Authorization: Bearer <token>` on non-public endpoints; clears token & emits `AuthEvents.notifyUnauthorized()` on HTTP `401`; redacts `Authorization`, `Cookie`, and `Set-Cookie` on `HttpLoggingInterceptor` (`Level.BASIC` in debug, `Level.NONE` in release).
  - `skillsharex/app/src/main/java/com/example/skillsharex/data/api/RetrofitClient.kt` — unused legacy client also hardened with header redaction + `Level.NONE` in release (eliminates `Level.BODY` leak risk if ever referenced).
  - `skillsharex/app/src/main/java/com/example/skillsharex/MainActivity.kt` — initializes `SecureTokenStore.init(applicationContext)` on startup.
  - `skillsharex/app/src/main/java/com/example/skillsharex/utils/SessionManager.kt` — calls `SecureTokenStore.clearToken()` inside `logout()`.
  - `skillsharex/app/src/main/java/com/example/skillsharex/ui/login/LoginScreen.kt` — saves `response.token` via `SecureTokenStore.saveToken()` on successful login.
  - `skillsharex/app/src/main/java/com/example/skillsharex/navigation/RootNavHost.kt` — collects `AuthEvents.unauthorized` to log out and navigate to `Routes.AUTH_GRAPH`.
  - `ProfileScreen.kt` & `SettingsScreen.kt` already call `AuthApiClient.api.logout(userId)` *before* `session.logout()`, so the Bearer token is sent for server-side revocation before local cleanup.
- **Website (React / TypeScript / Axios):**
  - `Skillsharex web/web-app/src/api/client.ts` — enabled `withCredentials: true`, sends `X-Requested-With: SkillShareXWeb` and `X-Client-Type: web`, adds `setUnauthorizedHandler()`, and handles HTTP `401` on non-public endpoints by clearing client auth state.
  - `Skillsharex web/web-app/src/context/AuthContext.tsx` — registers `clearLocalSession` with `setUnauthorizedHandler()` so `ProtectedRoute` redirects to `/login` on `401`. **No auth tokens are ever stored in `localStorage` or `sessionStorage`** (only `skillsharex_user` UI metadata and theme preference).
- **Backend CORS (Zero Wildcard Origins):**
  - `skillsharex_backend/skillsharex_backend/config/cors.php` *(new)* — explicit `CORS_ALLOWED_ORIGINS` allowlist (dev defaults: `localhost`/`127.0.0.1` on ports `5173`/`4173`), strips `*`, rejects `null`/disallowed origins (`403` on `OPTIONS`), emits `Vary: Origin`, `Access-Control-Allow-Credentials: true`, and `Access-Control-Allow-Headers: Content-Type, Authorization, X-Requested-With, X-Client-Type`.
  - Wired `applySkillShareXCors(['POST', 'OPTIONS'])` into: `api/auth/login.php`, `api/auth/logout.php`, `api/auth/update_password_with_otp.php`, `api/course/create_course.php`, `api/course/update_course.php`, and `api/profile/upload_profile_image.php` (`cors_wildcard` dropped **3 → 0**).

### Phase 2 Final Verification Results (2026-12-29)
| Check | Status | Evidence |
|---|---|---|
| `VULN-003` Android BuildConfig & Cleartext Remediation | **PASS (FIXED)** | `BuildConfig.API_BASE_URL` HTTPS-only in release (`https://invalid.example/skillsharex_backend/`), `OPENROUTER_API_KEY=""` in release, `src/main` `cleartextTrafficPermitted="false"`, debug-only domain config (`10.0.2.2`, `127.0.0.1`, `localhost`). Release APK forbidden-string scan: **0 hits** |
| Android Debug & Release Builds (`assembleDebug`, `assembleRelease`) | **PASS** | `BUILD SUCCESSFUL` (`app-debug.apk` = 20,430,820 B; `app-release-unsigned.apk` = 14,139,409 B) |
| Android JVM Unit Tests (`:app:testDebugUnitTest`) | **PASS (12/12)** | Post-`VULN-003`: `ExampleUnitTest` 5/5, `JsonUsersParserTest` 2/2, `SecureTokenStoreUnitTest` 5/5 — 0 failures, 0 skipped |
| Android Keystore Instrumentation Tests (`SecureTokenStoreInstrumentedTest`) | **PASS (3/3)** | Real `Pixel_6a(AVD) - 16` (`connectedDebugAndroidTest`, 7.632s): AES-256-GCM encryption + plaintext absent + restart persistence + corrupted-blob fail-closed clear + `clearToken()` |
| Live Android UI Login → Restart → 401 → Logout against `skillsharex_test` | **PASS (14/14 Lifecycle Verified; 401 Simulated)** | [PHASE2_ANDROID_LIVE_AUTH_REPORT.md](file:///d:/skill_share_x_full_project/testing/backend-audit/PHASE2_ANDROID_LIVE_AUTH_REPORT.md): `Pixel_6a` API 36.1 + port `18093` (`skillsharex_test`): login `200`, `enc_token_v1` ciphertext-only, Bearer attached across 5 APIs, force-stop/restart survived, Logcat **0** 64-hex leaks (`648` lines); after DB revocation unmodified backend still returned `200` (expected — Phase 3 disabled); test-only router `401` cleared `enc_token_v1` & redirected to Login; re-login (`sha256_hash_rows=2`) & UI logout revoked (`active_tokens=0 revoked_tokens=2`, `status=offline`); synthetic user cleaned up |
| Isolated Playwright Chrome Website E2E | **PASS (18/18)** | Fresh incognito Chrome (`playwright-core` in scratch dir; zero personal profile used): login, `X-Requested-With: SkillShareXWeb`, `HttpOnly; SameSite=Lax` enforced by `document.cookie`, zero tokens in storage/console/DOM, refresh persistence, cross-origin CORS `OPTIONS` `204`, UI logout, re-login, HTTP `401` redirect; DB confirmed `status=offline active_tokens=0 revoked_tokens=4` |
| Backend CORS unit + live HTTP + Cookie/Bearer transport + logout + re-login | **PASS (32/32)** | `testing/backend-audit/test_cors_and_phase2.php` against `skillsharex_test` |
| Phase 2 Security & Compatibility (`Secure` cookie, forged/malformed tokens, OTP/profile, log check) | **PASS (17/17)** | `testing/backend-audit/test_phase2_final_security.php` (`X-Forwarded-Proto: https` → `Secure; HttpOnly; SameSite=Lax`; plain HTTP omits `Secure`; `skillsharex` untouched) |
| Same-Origin Reverse Proxy Hosting Config | **PASS (Documented)** | [HOSTING_REVERSE_PROXY_CONFIG.md](file:///d:/skill_share_x_full_project/testing/backend-audit/HOSTING_REVERSE_PROXY_CONFIG.md) (`/api` & `/uploads` Nginx + Apache templates; no domain assumed, not deployed) |
| Real Apache HTTPS Staging TLS (`Secure` cookie on live cert) | **NOT RUN** | Requires live staging domain + SSL cert |
| Server-side `X-Requested-With` CSRF enforcement & Phase 3 hard `requireAuth()` | **NOT RUN (Deferred)** | Intentionally disabled until Phase 3 cutover (`VULN-001` remains **CRITICAL / OPEN**) |

- **Phase 3 Planning Deliverables (2026-12-29 — awaiting approval before modifying endpoints):**
  - [PHASE3_ENDPOINT_ENFORCEMENT_MATRIX.md](file:///d:/skill_share_x_full_project/testing/backend-audit/PHASE3_ENDPOINT_ENFORCEMENT_MATRIX.md) — fresh **72/72** endpoint audit (`9 PUBLIC`, `13 OPT_AUTH`, `30 SELF`, `14 OWNER`, `6 RETIRE` = `44` mandatory `requireAuth()` endpoints).
  - [PHASE3_IMPLEMENTATION_PLAN.md](file:///d:/skill_share_x_full_project/testing/backend-audit/PHASE3_IMPLEMENTATION_PLAN.md) — `requireSelfOrForbidden()` (returns `403` on spoofed ID instead of silent rewrite), `requireCsrfForCookieAuth()`, 6 controlled batches, rollback plan.
  - [PHASE3_SECURITY_TEST_PLAN.md](file:///d:/skill_share_x_full_project/testing/backend-audit/PHASE3_SECURITY_TEST_PLAN.md) — complete `NEG-AUTH-*`, `NEG-BOLA-*`, `NEG-CSRF-*`, `NEG-METH-*`, `NEG-PII-*`, `NEG-RET-*`, and `POS-*` verification suite.
- **Phase 3 Batch 0 + Batch 1 Implemented & Verified (2026-12-29 — Batches 2–6 pending approval):**
  - Batch 0 (`config/auth.php`): `isCookieAuthenticatedRequest()`, `checkCsrfForCookieAuth()`, `requireCsrfForCookieAuth()`, `checkSelfOrForbidden()`, `requireSelfOrForbidden()`, plus tightened malformed `Bearer` regex (fixes hyphenated fallback bug caught in live testing).
  - Batch 1 (8 endpoints): `api/auth/logout.php`, `api/user/get_user.php`, `api/profile/{get_profile,update_profile,update_skills,upload_profile_image,get_my_courses}.php` enforce `requireAuth()` + `requireSelfOrForbidden()` (+ CSRF/`405`); `api/profile/get_user_courses.php` enforces `OPT_AUTH` active-only filtering for non-owners.
  - Verified on isolated `skillsharex_test`: `test_auth_tokens.php` **30/30**, `test_phase3_batch0_helpers.php` **24/24**, `test_auth_tokens_db.php` **12/12**, `test_phase3_batch1.php` **41/41**, `test_cors_and_phase2.php` **33/33**, `test_phase2_final_security.php` **17/17**, `test_profile_image_validation.php` **27/27**. **`skillsharex` untouched.**
- **Phase 3 Batch 2 Implemented & Verified (2026-12-29 — Batches 3–6 pending approval):**
  - Enforced all 17 Courses & Learnings endpoints (`api/course/*` [9] + `api/learnings/*` [8]): 16 mandatory `requireAuth()` + 1 `OPT_AUTH` (`get_course_detail.php`, gating lazy Gemini generation to authenticated owner). `generate_course_ai.php` locked to `POST` + owner + CSRF. `review_topic_completion.php` preserves `FOR UPDATE` course-owner & self-approval protection.
  - Verified on isolated `skillsharex_test`: `test_phase3_batch2.php` **54/54** + full regression (`test_auth_tokens` **30/30**, `batch0_helpers` **24/24**, `batch1` **41/41**, `cors_and_phase2` **33/33**, `phase2_final_security` **17/17**). **`skillsharex` untouched.**
- **Phase 3 Batch 3 Implemented & Verified (2026-12-29 — Batches 4–6 pending approval):**
  - Enforced all 12 active Community & Recently Deleted endpoints (`api/community/*` [9] + `api/recently_deleted/*` [3]): 10 mandatory `requireAuth()` + 2 `OPT_AUTH` (`feed.php`, `get_post_details.php` ignore spoofed `?user_id=`). Community notifications verified (never self-notify).
  - Verified on isolated `skillsharex_test`: `test_phase3_batch3.php` **52/52** + regressions (**251/251** total PASS). **`skillsharex` untouched.**
- **Phase 3 Batch 4 Implemented & Verified (2026-12-29 — Batch 5–6 pending approval):**
  - Enforced all 7 Notifications, Reviews, Feedback & Chatbot endpoints (`notifications/*` [4], `reviews/add_review.php`, `feedback/submit_feedback.php`, `chatbot/chat.php`): all 7 mandatory `requireAuth()` + CSRF + `405` + `requireSelfOrForbidden()`. `mark_read.php` adds explicit `404`/`403` ownership check. `chatbot/chat.php` gates Gemini behind auth & CSRF.
  - Verified on isolated `skillsharex_test`: `test_phase3_batch4.php` **39/39** + regressions (**290/290** total PASS). **`skillsharex` untouched.**
- **Phase 3 Batch 5 Implemented & Verified (2026-12-29):**
  - Enforced all 13 Dashboard, Mentors, Sessions, Chat & PII Redaction endpoints: 4 mandatory `requireAuth()` (`dashboard/recommended_mentors.php`, `sessions/get_user_sessions.php`, `sessions/live.php` [`405`/CSRF/`learner_id`], `chat/messages.php` [`405`/participant/CSRF/`sender_id`]) + 9 `OPT_AUTH` (`dashboard/{online_mentors,available_courses}.php`, `mentors/{get_mentors_list,get_mentor_detail,top_mentors}.php`, `mentor/get_profile.php`, `reviews/get_reviews.php`, `sessions/{get_sessions,get_session_detail}.php`).
  - Redacted mentor `phone` for guests across all 5 phone-bearing `OPT_AUTH` endpoints and fixed the raw `$stmt->error` leak in `api/sessions/get_session_detail.php:79`.
  - Verified on isolated `skillsharex_test`: `test_phase3_batch5.php` **32/32** + full regressions (**322/322** total PASS). **`skillsharex` untouched.**
- **Phase 3 Batch 6 Implemented & Verified (2026-12-29):**
  - Confirmed **0 active callers** in Android, Website, and PHP backend for all 6 legacy/empty/broken endpoints.
  - Retired all 6 files (`api/auth/get_courses.php`, `api/community/{get_posts,get_comments,post}.php`, `api/sessions/{detail,list}.php`) to deterministic HTTP `410 Gone` JSON with `Cache-Control: no-store`, zero `require`/DB logic, and verified replacement references.
  - Final Phase 3 verification gate: **12/12 backend suites = 380/380 PASS**, `72/72` `api/` + `12/12` `config/` `php -l` clean, automated `api/` scan = `44 requireAuth`, `13 optAuth`, `6 retired410`, `9 public`, Website `typecheck`+`build` PASS, Android `:app:testDebugUnitTest :app:assembleDebug` BUILD SUCCESSFUL, `skillsharex` untouched (`0` `user_tokens` table, `8` untouched users).
- **Progress: 44 / 44 mandatory `requireAuth()` (100%) + 13 / 13 `OPT_AUTH` (100%) + 6 / 6 `RETIRE` → `410` (100%) + 9 / 9 `PUBLIC` = `72 / 72` (100%).**
- **`VULN-001` Closure Assessment:** Code-level enforcement and isolated API security verification are **100% complete**; `VULN-001` remains formally **`OPEN` (Mitigated Locally / Pending Deployment)** until reviewed, committed, `migration_v13_user_tokens.sql` applied on staging/prod with backup, real Apache HTTPS TLS verified, and post-Batch-6 live Android/Playwright E2E re-run on staging.

### Remaining Blockers (For Phase 3 / Production)
- Android Gradle build + emulator verification of `SecureTokenStore` and `AuthEvents` 401 redirect.
- Real Apache `AllowOverride All` / `mod_headers` / HTTPS `Secure` cookie flag verification on production/staging host (local test ran on `php -S` HTTP).
- Live SMTP email delivery & full browser E2E testing against staging.
- Phase 3 hard `requireAuth($conn)` enforcement on all 42 protected endpoints (plus server-side `X-Requested-With` CSRF check on cookie-authenticated mutations).

## 4. Compatibility Risks & Mitigations

- **Old Android APKs in the wild:** Once Phase 3 ships, old APKs without Bearer tokens will get `401` and prompt login. Mitigate with a minimum-version banner / Play Store staged rollout before Phase 3 cutover.
- **Cross-origin cookies on Website:** When Web (`app.example.com`) and PHP API (`api.example.com`) are on separate origins, `SameSite=None; Secure` + explicit CORS origin + `Access-Control-Allow-Credentials: true` is required (never `*`!). Using the same parent domain or reverse proxy (`/api`) keeps `SameSite=Lax` working cleanly.
- **Local HTTP dev testing:** Set cookie `Secure` flag dynamically from `HTTPS` detection (`!empty($_SERVER['HTTPS'])`) so local `http://localhost` still works while prod HTTPS enforces `Secure`.
