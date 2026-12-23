# SkillShare X — Inspection Findings & Potential Defects

All findings below were identified via **read-only static inspection** of the repository. No application source code was modified. Confirm exploitability in an authorized local staging environment before triage.

> Run `python testing/security/scanners/static_security_audit.py` to regenerate machine-readable evidence reports (`HTML`, `JSON`, `CSV`, `JUnit XML`).

---

## Critical Security Findings

| ID | Category / CWE | Location | Evidence | Recommended Remediation |
|---|---|---|---|---|
| **FIND-000** | Hardcoded API Secret Committed to Git (OWASP A02/M1, CWE-798) | `skillsharex/gradle.properties:25` | `OPENROUTER_API_KEY=sk-or-v1-43d5***REDACTED***` (present in commit `42c4ebb`, already pushed to `origin/main`) | **Rotate/revoke this OpenRouter API key immediately.** Remove it from `gradle.properties`, move LLM calls to a server-side proxy (like the PHP backend), or load from untracked `local.properties`/CI secret. Purge from Git history if repository is public. |

---

## High-Priority Security Findings

| ID | Category / CWE | Location | Evidence | Recommended Remediation |
|---|---|---|---|---|
| **FIND-001** | Missing Server-Side Authentication / Trust of Client-Supplied IDs (OWASP A01/A07, CWE-287 / CWE-639) | `api/auth/login.php` & all protected endpoints (e.g., `api/profile/get_profile.php`, `api/course/delete_my_course.php`, `api/learnings/review_topic_completion.php`, `api/profile/upload_profile_image.php`) | `login.php` returns user JSON with no `session_start()` cookie or signed JWT/opaque bearer token. Endpoints authorize actions solely by caller-supplied `user_id` / `mentor_id`, enabling horizontal/vertical IDOR and impersonation. | Issue cryptographically signed short-lived tokens (or secure `HttpOnly; SameSite=Lax` PHP sessions) on login, and derive authenticated actor ID exclusively from server-side session/token. |
| **FIND-002** | Cleartext HTTP Transport Allowed Globally (OWASP M5, CWE-319) | `skillsharex/app/src/main/res/xml/network_security_config.xml:3` and `network/AuthApiClient.kt:15-18` | `<base-config cleartextTrafficPermitted="true">` and `http://192.168.63.111/skillsharex_backend/`. Credentials, OTPs, and user data travel unencrypted over HTTP. | Restrict cleartext strictly to `debug` build variants / `localhost`/`10.0.2.2` via `src/debug/res/xml/network_security_config.xml`; enforce HTTPS in release. |
| **FIND-003** | Extension-Only File Upload Validation & Missing Size Limit (OWASP A04/A05, CWE-434) | `api/course/create_course.php:57-76` | Validates only `pathinfo(..., PATHINFO_EXTENSION)` against `['jpg','jpeg','png','webp']` with no `getimagesize()` / magic-byte check, no re-encoding, and no max file size guard (unlike `upload_profile_image.php`). | Apply real MIME/image-byte validation (`getimagesize()` / `finfo_file()`), enforce size cap (e.g. 5–10 MB), re-encode via GD where available, and store uploads with `php_flag engine off` or outside webroot. |
| **FIND-004** | Debug Error Display Enabled in API Endpoint (CWE-209) | `api/community/get_posts.php:2-4, 28` | Sets `ini_set('display_errors', 1); ini_set('display_startup_errors', 1); error_reporting(E_ALL);` and returns raw `mysqli_error($conn)` in JSON. | Set `display_errors = '0'`, log errors via `error_log()`, and return generic error messages. |
| **FIND-005** | Wildcard CORS Policy (CWE-942) | `api/course/create_course.php:5`, `api/course/update_course.php:5`, `api/profile/upload_profile_image.php:3` | Sends `Access-Control-Allow-Origin: *`. | Restrict CORS origins to an allowlist loaded from environment config. |

---

## Medium-Priority Security & Privacy Findings

| ID | Category / CWE | Location | Evidence | Recommended Remediation |
|---|---|---|---|---|
| **FIND-006** | Database Error Disclosure (CWE-209) | `config/config.php:22`, `config/db.php:15`, `api/sessions/get_sessions.php:59` | Echoes raw `$conn->connect_error` / `$conn->error` in JSON responses. | Log raw DB errors server-side and return generic failure messages. |
| **FIND-007** | Account Enumeration via Distinct Auth Messages (CWE-204) | `api/auth/login.php:61-87`, `api/auth/request_password_otp.php:37-39` | Returns `"User not found"` vs `"Invalid password"` vs `"Please verify your email..."`, and `"No account found with this email address"`. | Return generic responses (`"Invalid email or password"`, `"If an account exists, an OTP has been sent"`) with consistent timing. |
| **FIND-008** | PII Exposure (`phone`) in Public Mentors Endpoint (CWE-200) | `api/mentors/get_mentors_list.php:46, 79` | Unauthenticated `GET` returns mentors' raw `phone` numbers. | Return contact phone numbers only to authorized/enrolled learners or behind authenticated session + consent flags. |
| **FIND-009** | Android `allowBackup="true"` (MASVS-STORAGE, CWE-530) | `skillsharex/app/src/main/AndroidManifest.xml:13` | Allows backup/extraction of app data (including SharedPreferences). | Set `android:allowBackup="false"` or exclude sensitive files in `backup_rules.xml` and `data_extraction_rules.xml`. |
| **FIND-010** | Missing HTTP Security Headers (CWE-693) | `skillsharex_backend/skillsharex_backend/.htaccess` | Contains only `<FilesMatch>` deny rules; missing `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, `Strict-Transport-Security`, and `Content-Security-Policy`. | Add hardened Apache `Header always set ...` directives (environment-appropriate HSTS for HTTPS). |
| **FIND-011** | Client-Side Session Storage in `localStorage` (CWE-922) | `Skillsharex web/web-app/src/context/AuthContext.tsx:14-42` | Persists full `AuthUser` object in `localStorage` (`skillsharex_user`), accessible to any XSS script, and drives `ProtectedRoute` solely on client state. | Move auth state to server-issued `HttpOnly; Secure; SameSite` cookies and verify session server-side on every request. |
| **FIND-012** | Weak Password Policy (CWE-521) | `api/auth/register.php:38-40` | Enforces only `strlen($password) < 6` with no complexity or breached-password check. | Require minimum 8–12 characters (aligned with NIST SP 800-63B guidance) and consider zxcvbn/breached-password checks. |
| **FIND-013** | Unpaginated `SELECT *` on Courses Table (CWE-400/CWE-200) | `api/auth/get_courses.php:4-16` | Executes `SELECT * FROM courses` without authentication, pagination, or `deleted_at IS NULL` filter. | Add explicit column projection, soft-delete filtering, pagination (`LIMIT`/`OFFSET`), or retire unused legacy endpoint. |
| **FIND-014** | Hardcoded LAN Server IP in Mobile Client | `skillsharex/app/src/main/java/com/example/skillsharex/network/AuthApiClient.kt:15` | `SERVER_IP = "192.168.63.111"` hardcoded in source. | Inject `BASE_URL` via Gradle `BuildConfig` per build flavor (`debug` / `staging` / `release`). |

---

## Functional & Architectural Observations

| ID | Location | Observation |
|---|---|---|
| **OBS-001** | `skillsharex/app/src/main/java/com/example/skillsharex/network/AuthApi.kt:238-252` | Declares `api/subscription/get_plans.php`, `check_status.php`, `subscribe.php`, and mobile has `SubscriptionScreen.kt`, but no `api/subscription/` directory exists in the backend (`chat.php` explicitly states SkillShareX is free with no subscriptions/payments). Dead/unbacked client code should be verified with product owner. |
| **OBS-002** | `api/response envelopes` | Backend returns three inconsistent JSON envelope formats (`{success, message, data}`, `{status: "success"|"error", ...}`, `{status: boolean, message}`), requiring `normalizeResponse()` in the web app. |
| **OBS-003** | `skillsharex/app/src/main/java/com/example/skillsharex/model/GenericResponse.kt.kt` | Double `.kt.kt` file extension typo in Android model package. |
| **OBS-004** | `api/community/get_posts.php:18` | Interpolates `$user_id` directly inside SQL string (mitigated by `intval()`, but should use prepared statement for consistency). |

---

## Positive Security Controls Observed

- Consistent use of `mysqli` prepared statements (`bind_param`) across core endpoints (`login.php`, `register.php`, `get_profile.php`, `delete_my_course.php`, `review_topic_completion.php`, `feed.php`, `get_mentors_list.php`).
- Passwords hashed with `PASSWORD_BCRYPT` and verified with `password_verify()`.
- Hashed 6-digit OTPs in `email_otps` with expiration (`expires_at <= NOW()`), max attempt lockouts, and resend cooldowns.
- Robust image validation (`getimagesize()`, GD re-encoding, EXIF orientation handling, 10 MB limit, path-traversal guard on old file deletion) in `api/profile/upload_profile_image.php`.
- `.htaccess` denies web access to `.env*`, `.git*`, `firebase-service-account.json`, and `*.local.php`.
- Ownership authorization checks present in `delete_my_course.php`, `delete_post.php`, and `review_topic_completion.php` (including self-approval prevention).
- FCM push helper uses RS256 OAuth2 JWT HTTP v1 instead of deprecated legacy keys.
- `.env` and `local.properties` files are properly excluded from Git tracking.
