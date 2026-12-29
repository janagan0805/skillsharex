# SkillShare X — Phase 3 Mandatory Authorization & Enforcement Implementation Plan

**Status:** **Batch 0–6 IMPLEMENTED & VERIFIED (72/72 endpoints complete: 44/44 mandatory `requireAuth()`, 13/13 `OPT_AUTH`, 6/6 `RETIRE` → `410 Gone`, 9/9 `PUBLIC`).** `VULN-001` **remains formally `OPEN` pending staging HTTPS TLS, live post-Batch-6 client E2E re-run, and production deployment.**  
**Goal:** Close **`VULN-001` (Broken Object Level Authorization / IDOR / BOLA)** across all **72 PHP API endpoints** with zero silent unauthenticated fallback and zero breakage to Android or Website legitimate workflows. (`VULN-001` remains **CRITICAL / OPEN** until all 44 mandatory endpoints are enforced.)

---

## 1. Shared Enforcement Helpers (`config/auth.php` additions)

Add **three small, strict helpers** (preserving existing `getAuthenticatedUser`, `requireAuth`, `requireRole`, `revokeCurrentToken`, `revokeAllUserTokens`):

1. **`isCookieAuthenticatedRequest(?array $server = null, ?array $cookies = null): bool`**
   - Returns `true` when the request authenticated via `ssx_session` cookie (and **not** via an `Authorization: Bearer` header).
2. **`requireCsrfForCookieAuth(): void`**
   - Called on **all state-changing endpoints** (`POST`, `PUT`, `PATCH`, `DELETE`) after `requireAuth($conn)`.
   - If authenticated via **Bearer token** (`Authorization: Bearer <64-hex>`): passes (browsers never attach Bearer headers cross-site).
   - If authenticated via **cookie (`ssx_session`)**:
     - Requires `$_SERVER['HTTP_X_REQUESTED_WITH'] === 'SkillShareXWeb'` (exact match, already sent by Web `api/client.ts`!).
     - If `Origin` header is present, verifies it matches `resolveCorsOrigin()` (same-origin or explicit `CORS_ALLOWED_ORIGINS`).
     - Otherwise responds **`403 Forbidden`** JSON and exits immediately.
3. **`requireSelfOrForbidden(array $authUser, mixed $suppliedId, string $fieldLabel = 'user_id'): int`**
   - Returns `(int) $authUser['id']` if `$suppliedId` is omitted / null / empty string.
   - If `$suppliedId` is explicitly supplied:
     - Validates numeric positive int (else `400`).
     - If `(int) $suppliedId !== (int) $authUser['id']`, responds **`403 Forbidden`** JSON (`"Forbidden: cannot act on behalf of another user."`) and exits!
     - Never silently rewrites another user's ID to avoid masking authorization probes or client bugs.

*(All existing client calls from Android & Web pass their own `user_id === $auth['id']` and `X-Requested-With: SkillShareXWeb`, so legitimate calls pass cleanly while cross-user spoofing returns `403`!)*

---

## 2. Hard Rules (Zero Bypasses)

- **NO** dual-mode fallback (`if (!$authUser) $uid = $_POST['user_id']` is strictly forbidden!).
- **NO** `AUTH_ENFORCE_TOKEN=false` escape hatch left in production code.
- **NO** trusting client-supplied `user_id`, `mentor_id`, `reviewer_id`, `learner_id`, or `sender_id` as proof of identity.
- **NO** weakening CORS (`*`), `HttpOnly`, `SameSite=Lax`, `Secure`, or token SHA-256 hashing.
- **HTTP status conventions:**
  - `401 Unauthorized` — missing, malformed, unknown, expired, idle-timed-out, or revoked token.
  - `403 Forbidden` — valid token, but caller lacks ownership, participant status, role, or CSRF header.
  - `404 Not Found` — non-disclosing when appropriate (never expose whether another user's private resource exists).
  - `405 Method Not Allowed` — wrong HTTP verb on enforced endpoints.

---

## 3. Controlled Implementation Batches (Small Groups + Regression After Each)

All testing runs strictly against isolated **`skillsharex_test`** (never `skillsharex`).

| Batch | Endpoints | Key Changes | Verification Gate |
|---|---|---|---|
| **Batch 0 — Helpers** | `config/auth.php` | Add `isCookieAuthenticatedRequest`, `requireCsrfForCookieAuth`, `requireSelfOrForbidden` | Unit test new helpers (`test_auth_tokens.php`) |
| **Batch 1 — Auth, Profile & User (8 endpoints)** | `auth/logout.php`, `user/get_user.php`, `profile/get_profile.php`, `profile/update_profile.php`, `profile/update_skills.php`, `profile/upload_profile_image.php`, `profile/get_my_courses.php`, `profile/get_user_courses.php` | Remove Phase 1 unauthenticated `logout.php` fallback; enforce POST/CSRF; `get_user_courses.php` optional-auth (active only for non-owners); preserve `VULN-005` | PHP lint + Batch 1 security & happy-path tests |
| **Batch 2 — Courses & Learnings (17 endpoints)** | `course/*` (9) + `learnings/*` (8) | Enforce `requireAuth()` on 16 protected; `get_course_detail.php` optional-auth (**disable** unauthenticated Gemini call); `generate_course_ai.php` enforce POST + owner + CSRF; `review_topic_completion.php` mentor-owner & no self-approval | PHP lint + cross-user/mentor/enrollee matrix |
| **Batch 3 — Community & Recently Deleted (12 active)** | `community/feed`, `get_post_details`, `create_post`, `delete_post`, `toggle_like`, `add_comment`, `hide_post`, `unhide_post`, `get_hidden_posts` + `recently_deleted/*` (3) | Optional-auth on `feed`/`get_post_details`; enforce POST + `requireAuth()` + CSRF on mutations; author/owner checks on delete/restore/permanent-delete | PHP lint + cross-user hide/delete/restore matrix |
| **Batch 4 — Notifications, Reviews, Feedback, Chatbot (7)** | `notifications/*` (4), `reviews/add_review`, `feedback/submit_feedback`, `chatbot/chat` | Enforce POST + `requireAuth()` + CSRF on all mutations; `add_review` uses `requireSelfOrForbidden(..., 'reviewer_id')`; protect paid Gemini endpoint `chatbot/chat.php` | PHP lint + cross-user notification/review/quota tests |
| **Batch 5 — Dashboard, Mentors, Sessions, Chat & PII Redaction (13)** | `dashboard/*` (3), `mentors/*` (3), `mentor/get_profile`, `sessions/{get_sessions,get_session_detail,get_user_sessions,live}`, `chat/messages`, `reviews/get_reviews` | Strip `phone` from public catalog endpoints (`OPT_AUTH`) for guests; fix raw `$stmt->error` leak in `get_session_detail.php:79`; enforce participant checks on `chat/messages.php` & `sessions/live.php` | PHP lint + PII redaction & participant matrix |
| **Batch 6 — Retire Dead / Empty / Broken Files (6)** | `auth/get_courses.php`, `community/get_posts.php`, `community/get_comments.php`, `community/post.php`, `sessions/detail.php`, `sessions/list.php` | Return `410 Gone` JSON cleanly (zero broken SQL or unauthenticated `SELECT *`) | Verify all 6 return `410` JSON |

---

## 4. Client Compatibility Checks
- **Android (`AuthApiClient.kt`):** Already attaches `Authorization: Bearer <token>` on every endpoint except public auth entry points (`login`, `register`, OTP, `forgot_password`) and handles `401` globally via `AuthEvents.unauthorized`.
- **Website (`src/api/client.ts`):** Already sets `withCredentials: true`, `X-Requested-With: SkillShareXWeb`, `X-Client-Type: web`, and handles `401` globally via `AuthContext.clearLocalSession()`.
- **Watch items:**
  1. `api/auth/logout.php` — both Android & Web already send auth *before* clearing local state.
  2. `api/profile/get_user_courses.php` — stays `OPT_AUTH` so Mentor Detail continues showing public active courses.
  3. `api/course/get_course_detail.php` — disabling lazy Gemini generation on GET avoids unauthenticated quota drain while still serving cached AI overview.
  4. Older Android APKs in the wild without Bearer tokens will receive `401` and prompt login after Phase 3 deployment (document in release notes).

---

## 5. Rollback Plan
- All Phase 3 changes are applied locally on `main` (uncommitted) in isolated batches — zero schema changes are required in Phase 3 (`user_tokens` already exists from Phase 1!).
- If a batch breaks an existing contract test:
  1. Revert only that batch's edited PHP files (`git checkout -- <batch_files>` once approved/committed per batch, or restore backup patch).
  2. Re-run `php -l` and regression suite.
  3. Never re-introduce silent unauthenticated fallbacks permanently — fix the root caller mismatch instead.
- Production DB remains untouched; Phase 1 `migration_v13_user_tokens.sql` rollback remains `DROP TABLE IF EXISTS user_tokens;` (only on staging/test, never blindly on prod).

---

## 12. Execution Progress — Batch 6 (2026-12-29 — Legacy Endpoint Retirement, 6 Endpoints)
- **Dependency Audit:** Repo-wide scan across Android (`skillsharex/app/src`), Website (`Skillsharex web/web-app/src`), and PHP backend (`skillsharex_backend/skillsharex_backend`) confirmed **0 active callers** for all 6 retired files (only non-code test definitions in `testing/scripts/cases_security.py` reference 3 of them).
- **Retired to HTTP `410 Gone` JSON (zero `require`/`include`, zero DB queries, zero method/auth bypasses, `Cache-Control: no-store`):**
  1. `api/auth/get_courses.php` → replacement: `api/dashboard/available_courses.php` (also `profile/get_my_courses.php`, `course/get_enrolled_courses.php`)
  2. `api/community/get_posts.php` → replacement: `api/community/feed.php`
  3. `api/community/get_comments.php` *(was 0 B)* → replacement: `api/community/get_post_details.php`
  4. `api/community/post.php` *(broken `posts` table)* → replacement: `api/community/create_post.php`
  5. `api/sessions/detail.php` *(was 0 B)* → replacement: `api/sessions/get_session_detail.php`
  6. `api/sessions/list.php` *(was 0 B)* → replacement: `api/sessions/get_sessions.php` (also `sessions/get_user_sessions.php`)
- **Final Verification Gate (`skillsharex_test` only):**
  - `test_phase3_batch6.php`: **19/19 PASS** (6 static checks, 6×8=48 method/auth `410` matrix cases, 5 replacement smoke checks, `SEC-LOG-01`, `SEC-ISO-01`).
  - Full backend regression gate (**12/12 suites**): **380/380 PASS, 0 FAIL** (`batch6` **19/19**, `auth_tokens` **30/30**, `auth_tokens_db` **12/12**, `batch0_helpers` **24/24**, `batch1` **41/41**, `batch2` **54/54**, `batch3` **52/52**, `batch4` **39/39**, `batch5` **32/32**, `cors_and_phase2` **33/33**, `phase2_final_security` **17/17**, `profile_image_validation` **27/27**).
  - PHP lint: **`72/72` `api/` files (0 errors)** + **`12/12` `config/` files (0 errors)**.
  - Automated `api/` coverage scan: **`44 requireAuth`, `13 optAuth`, `6 retired410`, `9 public` (`72/72`)**.
  - Website: `npm.cmd run typecheck` + `npm.cmd run build` **PASS** (`index-CuE2N1-5.js` 431.34 kB / gzip 120.12 kB).
  - Android: `:app:testDebugUnitTest :app:assembleDebug` **BUILD SUCCESSFUL** (JDK 21, 56s).
  - DB isolation: `skillsharex_test` cleaned (`0` users, `0` tokens); `skillsharex` untouched (`0` `user_tokens` table, `8` untouched users).

## 11. Execution Progress — Batch 5 (2026-12-29 — Dashboard, Mentors, Sessions, Chat & PII Redaction, 13 Endpoints)
- **Mandatory `requireAuth()` (4 endpoints):**
  - `api/dashboard/recommended_mentors.php` — `requireAuth($conn)` + `requireSelfOrForbidden()`.
  - `api/sessions/get_user_sessions.php` — `requireAuth($conn)` + `requireSelfOrForbidden()`.
  - `api/sessions/live.php` — `GET`/`POST` only (`405`), `requireAuth($conn)`, `GET`: `requireSelfOrForbidden(..., 'user_id')`, `POST`: `requireCsrfForCookieAuth()` + `requireSelfOrForbidden(..., 'learner_id')`.
  - `api/chat/messages.php` — `GET`/`POST` only (`405`), `requireAuth($conn)`, `GET`: participant check (`$authId === $u1 || $authId === $u2`, else `403`), `POST`: `requireCsrfForCookieAuth()` + `requireSelfOrForbidden(..., 'sender_id')`.
- **`OPT_AUTH` & PII Redaction (9 endpoints):**
  - `api/dashboard/online_mentors.php` & `api/dashboard/available_courses.php` — `getAuthenticatedUser($conn)` excludes caller from verified token (ignores spoofed `?user_id=`).
  - `api/mentors/{get_mentors_list,get_mentor_detail,top_mentors}.php` & `api/mentor/get_profile.php` — `getAuthenticatedUser($conn)`, `phone` redacted (`null` / `""`) for unauthenticated callers, ignores spoofed `?user_id=`.
  - `api/reviews/get_reviews.php` & `api/sessions/get_sessions.php` — `getAuthenticatedUser($conn)` (zero email/phone exposed).
  - `api/sessions/get_session_detail.php` — `getAuthenticatedUser($conn)`, `mentor.phone` → `null` for guests, **fixed raw `$stmt->error` leak** (logged via `error_log()`, returns generic HTTP `500`).
- **Progress:** **44 / 44** mandatory `requireAuth()` endpoints enforced (**100%**) + **13 / 13** `OPT_AUTH` (**100%**) = **57 / 72** hardened (+ **9 `PUBLIC`** = **66 / 72** active endpoints complete). **Remaining:** Batch 6 (**0 / 6 `RETIRE`** files awaiting approval).
- **Verification (`skillsharex_test` only):** `test_phase3_batch5.php` **32/32 PASS** + full regressions (`auth_tokens` **30/30**, `batch0_helpers` **24/24**, `batch1` **41/41**, `batch2` **54/54**, `batch3` **52/52**, `batch4` **39/39**, `cors_and_phase2` **33/33**, `phase2_final_security` **17/17** = **322/322 PASS**). `php -l` **14/14** clean. `skillsharex` untouched. **`VULN-001` remains CRITICAL / OPEN until Batch 6 + final approval.**

## 10. Execution Progress — Batch 4 (2026-12-29 — Notifications, Reviews, Feedback & Chatbot, 7 Endpoints)
- **Notifications (4 endpoints):** `get_notifications.php` (`SELF`), `mark_read.php` (`OWNER`, locked `POST`/`405`, explicit `404`/`403` ownership check), `register_token.php` (`SELF`, locked `POST`/`405`), `update_preference.php` (`SELF`, locked `POST`/`405`).
- **Reviews, Feedback & Chatbot (3 endpoints):** `api/reviews/add_review.php` (`SELF` via `reviewer_id`, preserves self-review `403` & course-mentor checks), `api/feedback/submit_feedback.php` (`SELF`, `POST`/`405` + CSRF), `api/chatbot/chat.php` (`SELF`, `requireAuth()` + CSRF enforced **before** message/Gemini handling, >1000 char guard `400`). *(Note: edit/delete-review and persisted chatbot-history endpoints do not exist; live external Gemini call was NOT RUN in automated tests with `GEMINI_API_KEY=''`.)*
- **Progress:** **40 / 44** mandatory `requireAuth()` endpoints enforced (+ **4 / 13** `OPT_AUTH` = **44 / 72** hardened). **Remaining:** Batches 5–6 (**4** mandatory, **9** `OPT_AUTH`, **6** `RETIRE`).
- **Verification (`skillsharex_test` only):** `test_phase3_batch4.php` **39/39** + full regressions (`batch3` **52/52**, `batch2` **54/54**, `batch1` **41/41**, `batch0_helpers` **24/24**, `auth_tokens` **30/30**, `cors_and_phase2` **33/33**, `phase2_final_security` **17/17** = **290/290**). `skillsharex` untouched.

## 9. Execution Progress — Batch 3 (2026-12-29 — Community & Recently Deleted, 12 Active Endpoints)
- **`api/community/*` (9 active endpoints):** Enforced `requireAuth()` + `requireSelfOrForbidden()` / SQL owner check + `requireCsrfForCookieAuth()` + `POST`/`405` on all 7 protected endpoints (`create_post`, `delete_post` [preserves `FOR UPDATE` author check], `toggle_like` [locked POST], `add_comment` [locked POST], `hide_post`, `unhide_post`, `get_hidden_posts`). Converted `feed.php` and `get_post_details.php` to `OPT_AUTH` (ignores spoofed `?user_id=` for `is_liked` / hidden-post filtering). *(Note: edit-post, edit/delete-comment, and report/moderation endpoints do not exist in this repository.)*
- **`api/recently_deleted/*` (3 endpoints):** Enforced `requireAuth()` + `requireSelfOrForbidden()` + CSRF + `POST`/`405` on `get_items`, `restore_item`, and `permanent_delete_item` (preserving `FOR UPDATE` post-owner & user-scoped `user_deleted_courses` checks).
- **Progress:** **33 / 44** mandatory `requireAuth()` endpoints enforced (+ **4 / 13** `OPT_AUTH` = **37 / 72** hardened). **Remaining:** Batches 4–6 (**11** mandatory, **9** `OPT_AUTH`, **6** `RETIRE`).
- **Verification (`skillsharex_test` only):** `test_phase3_batch3.php` **52/52** + full regressions (`batch2` **54/54**, `batch1` **41/41**, `batch0_helpers` **24/24**, `auth_tokens` **30/30**, `cors_and_phase2` **33/33**, `phase2_final_security` **17/17** = **251/251**). `skillsharex` untouched.

## 8. Execution Progress — Batch 2 (2026-12-29 — Courses & Learnings, 17 Endpoints)
- **`api/course/*` (9 endpoints):** Enforced `requireAuth()` + `requireSelfOrForbidden()` / SQL owner check + `requireCsrfForCookieAuth()` + `POST`/`405` on all 8 protected endpoints (`check_enrollment`, `create_course`, `delete_my_course`, `enroll_course`, `generate_course_ai` [also locked GET→POST + owner check!], `get_enrolled_courses`, `get_user_course`, `update_course` [explicit `404`/`403`]), and converted `get_course_detail.php` to `OPT_AUTH` (lazy Gemini generation gated strictly to authenticated course owner!).
- **`api/learnings/*` (8 endpoints):** Enforced `requireAuth()` + `requireSelfOrForbidden()` (`mentor_id` on approvals/review!) + participant/owner checks + CSRF + `POST`/`405` on `get_learner_skills`, `get_learning_detail` (learner OR course mentor; `403` for unrelated callers), `get_learning_history`, `get_mentor_approvals`, `get_my_learnings`, `review_topic_completion` (preserves `FOR UPDATE` course-owner & self-approval prevention!), `start_topic` (`403` on non-owner enrollment), and `submit_topic_completion` (`403` on non-owner enrollment).
- **Progress:** **23 / 44** mandatory `requireAuth()` endpoints enforced (+ **2 / 13** `OPT_AUTH`). **Remaining:** Batches 3–6 (**21** mandatory, **11** `OPT_AUTH`, **6** `RETIRE`).
- **Verification (`skillsharex_test` only):** `test_phase3_batch2.php` **54/54**, `test_auth_tokens.php` **30/30**, `test_phase3_batch0_helpers.php` **24/24**, `test_phase3_batch1.php` **41/41**, `test_cors_and_phase2.php` **33/33**, `test_phase2_final_security.php` **17/17**. `skillsharex` untouched.

## 7. Execution Progress — Batch 0 + Batch 1 (2026-12-29)
- **Batch 0 (`config/auth.php`):** Implemented `isCookieAuthenticatedRequest()`, `checkCsrfForCookieAuth()`, `requireCsrfForCookieAuth()`, `checkSelfOrForbidden()`, and `requireSelfOrForbidden()`. **Fixed real bug discovered during Batch 1 testing:** `extractRequestToken()` previously only matched `[A-Za-z0-9]+` after `Bearer`, allowing hyphenated/punctuated malformed Bearer headers (e.g. `Bearer not-valid`) to fall through to cookies; tightened to `/^\s*Bearer\s+(.*)$/i`.
- **Batch 1 (8 endpoints):** Enforced mandatory `requireAuth($conn)` + `requireSelfOrForbidden()` (+ `requireCsrfForCookieAuth()` + `POST`/`405` on mutations) on `api/auth/logout.php`, `api/user/get_user.php`, `api/profile/{get_profile,update_profile,update_skills,upload_profile_image,get_my_courses}.php`, and `OPT_AUTH` active-only filtering on `api/profile/get_user_courses.php`.
- **Verification:** `test_auth_tokens.php` **30/30**, `test_phase3_batch0_helpers.php` **24/24**, `test_auth_tokens_db.php` **12/12**, `test_phase3_batch1.php` **41/41**, `test_cors_and_phase2.php` **33/33**, `test_phase2_final_security.php` **17/17**, `test_profile_image_validation.php` **27/27**.
- **Remaining:** Batches 2–6 (**37** mandatory `requireAuth()` endpoints, **12** `OPT_AUTH`, **6** `RETIRE`) awaiting explicit user approval. `skillsharex` production/dev DB untouched.

## 6. Definition of Done for Closing `VULN-001`
`VULN-001` may be marked **FIXED** **only** when ALL of the following pass with real execution evidence:
1. All **44** protected endpoints (`SELF` + `OWNER`) enforce `requireAuth($conn)` with zero fallback.
2. All **6** dead/empty/broken files are retired (`410 Gone`).
3. All **13** `OPT_AUTH` endpoints strip PII (`phone`/`email`) for unauthenticated callers.
4. All cookie-authenticated mutations enforce `requireCsrfForCookieAuth()`.
5. Full negative & positive test suite (`PHASE3_SECURITY_TEST_PLAN.md`) passes **100%** against `skillsharex_test`.
6. Android & Website regression suites pass without breaking legitimate flows.
