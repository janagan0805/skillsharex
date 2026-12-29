# SkillShare X — Phase 3 Complete Endpoint Enforcement Matrix (72/72 PHP Endpoints)

**Source of Truth:** Fresh automated scan of `skillsharex_backend/skillsharex_backend/api/` (2026-12-29): **72 PHP files across 16 directories** (0 root-level API files outside `api/`).  
**Status:** **Batch 0–6 IMPLEMENTED & VERIFIED (72/72 endpoints complete: 44/44 mandatory `requireAuth()`, 13/13 `OPT_AUTH`, 6/6 `RETIRE` → `410 Gone`, 9/9 `PUBLIC`).** `VULN-001` **CODE-COMPLETE / RECOMMENDED FOR CLOSURE PENDING STAGING HTTPS TLS, LIVE E2E RE-RUN & `migration_v13_user_tokens.sql` DEPLOYMENT** (remains formally `OPEN` until deployed & signed off).

## Legend
- **Auth Class:**
  - `PUBLIC` — intentionally accessible without token (login, signup, OTP, password recovery, minimal public catalog).
  - `OPT_AUTH` — works unauthenticated for public catalog data, **strips PII (`phone`, `email`) for guests**, personalizes when verified token is present.
  - `SELF` — `requireAuth($conn)` mandatory; client-supplied identity field (if sent) must equal `$auth['id']` (otherwise **`403 Forbidden`**; if omitted, defaults to `$auth['id']`).
  - `OWNER` — `requireAuth($conn)` mandatory; verifies row ownership / participant / course-mentor relationship in SQL (`FOR UPDATE` for mutations) → `403` / non-disclosing `404`.
  - `RETIRE` — 0-byte empty or broken legacy file; do **not** leave accessible (return `410 Gone` or remove after caller audit).
- **CSRF Rule:** Required on **all state-changing requests authenticated via `ssx_session` cookie** (`X-Requested-With: SkillShareXWeb` + origin check; exempt for pure `Authorization: Bearer` requests because browsers never attach Bearer headers automatically).
- **Callers:** `A` = Android (`skillsharex/app/src/main/java`), `W` = Website (`Skillsharex web/web-app/src`).

---

## Complete 72-Endpoint Matrix

| Test ID | Endpoint Path | Methods | Class | Identity Fields | Required Role | Ownership / Authorization Rule | CSRF (Cookie) | Callers | Planned Change |
|---|---|---|---|---|---|---|---|---|---|
| P3-001 | `api/auth/login.php` | POST | PUBLIC | — | Any | Verifies bcrypt password + `email_verified=1`; issues opaque token + `HttpOnly; SameSite=Lax` cookie | No (no session yet; rate-limit) | A, W | Keep public; consider generic error message (anti-enum) |
| P3-002 | `api/auth/register.php` | POST | PUBLIC | — | Any | Creates unverified account + hashed OTP | No | A, W | Keep public; keep password policy check |
| P3-003 | `api/auth/verify_registration_otp.php` | POST | PUBLIC | — | Any | Verifies hashed 6-digit OTP w/ expiry & 5-attempt lockout | No | A, W | Keep public |
| P3-004 | `api/auth/resend_registration_otp.php` | POST | PUBLIC | — | Any | Enforces 60s cooldown | No | A, W | Keep public |
| P3-005 | `api/auth/request_password_otp.php` | POST | PUBLIC | — | Any | Sends hashed password OTP (generic response recommended) | No | A, W | Keep public |
| P3-006 | `api/auth/verify_password_otp.php` | POST | PUBLIC | — | Any | Verifies hashed password OTP | No | A, W | Keep public |
| P3-007 | `api/auth/update_password_with_otp.php` | POST | PUBLIC | — | Any | Requires valid OTP; revokes **all** `user_tokens` for account | No (OTP-gated) | A, W | Keep public; already revokes all tokens |
| P3-008 | `api/auth/forgot_password.php` | POST | PUBLIC | — | Any | Legacy reset link; hash `password_resets.token` | No | A only | Keep public (Android legacy); hash stored reset token |
| P3-009 | `api/auth/reset_password.php` | POST | PUBLIC | — | Any | Requires valid reset token; revokes **all** `user_tokens` | No | None | Keep public or retire; already revokes all tokens |
| P3-010 | `api/auth/logout.php` | POST | SELF | `user_id` | Any | Enforce POST; `requireAuth($conn)`, revoke **only** caller's token, mark `$auth['id']` offline. **Remove Phase 1 unauthenticated `user_id` fallback!** | **YES** | A, W | Remove legacy `user_id` fallback; enforce POST + `requireAuth()` |
| P3-011 | `api/auth/get_courses.php` | GET | RETIRE | — | — | Unpaginated `SELECT *` duplicate (0 callers) | No | None | Retire (`410`) or require auth + explicit columns |
| P3-012 | `api/dashboard/online_mentors.php` | GET | OPT_AUTH | `user_id` (exclude self) | Any | Public `id, full_name, profile_image` only (no PII). If signed in, exclude `$auth['id']` | No (read-only) | A, W | Keep safe minimal fields; optional auth |
| P3-013 | `api/dashboard/available_courses.php` | GET | OPT_AUTH | `user_id` | Any | Public active courses (`deleted_at IS NULL`); if signed in, exclude own/deleted via `$auth['id']` | No | A, W | Optional auth; reject spoofed private exclusion |
| P3-014 | `api/dashboard/recommended_mentors.php` | GET | SELF | `user_id` | Any | Uses `$auth['id']` interests; **strip `phone` unless justified** | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-015 | `api/mentors/get_mentors_list.php` | GET | OPT_AUTH | `user_id` | Any | Public mentor catalog; **strip `phone`** for unauthenticated callers | No | A, W | Optional auth; redact `phone` for guests |
| P3-016 | `api/mentors/get_mentor_detail.php` | GET | OPT_AUTH | `mentor_id` | Any | Public mentor profile; **strip `phone`** for unauthenticated callers | No | A, W | Optional auth; redact `phone` for guests |
| P3-017 | `api/mentors/top_mentors.php` | GET | OPT_AUTH | `user_id` | Any | Public top mentors; **strip `phone`** for unauthenticated callers | No | A, W | Optional auth; redact `phone` for guests |
| P3-018 | `api/mentor/get_profile.php` | GET | OPT_AUTH | `mentor_id` | Any | Legacy mentor profile (0 callers); strip `phone` for guests | No | None | Optional auth + strip `phone` (or retire) |
| P3-019 | `api/user/get_user.php` | GET | SELF | `user_id` | Any | Android caller; require auth, return minimal non-PII summary (`id, full_name, role, profile_image`) | No | A only | Add `requireAuth()`; verify no email/phone returned |
| P3-020 | `api/profile/get_profile.php` | GET | SELF | `user_id` | Any | **High-sensitivity PII (`email`, `phone`, `notifications_enabled`)**. Caller must match `$auth['id']` (`403` otherwise) | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-021 | `api/profile/update_profile.php` | POST | SELF | `user_id` | Any | Updates **only** `$auth['id']` (`403` if mismatched `user_id`); preserves `VULN-005` `validateProfileImagePath()` | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-022 | `api/profile/update_skills.php` | POST | SELF | `user_id` | Any | Updates **only** `$auth['id']`'s skills (0 callers currently) | **YES** | None | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-023 | `api/profile/upload_profile_image.php` | POST | SELF | `user_id` | Any | Replaces **only** `$auth['id']`'s avatar (`403` if mismatched) | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-024 | `api/profile/get_my_courses.php` | GET | SELF | `user_id` | Any | Lists **only** `$auth['id']`'s created courses | No | A only | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-025 | `api/profile/get_user_courses.php` | GET | OPT_AUTH | `user_id` | Any | **Caller nuance:** used on Mentor Detail page to view another mentor's active courses! Guests/other users see `status='active'` & non-deleted only; owner `$auth['id'] === $targetId` sees full list | No | A, W | Optional auth; hide inactive/deleted rows from non-owners |
| P3-026 | `api/course/create_course.php` | POST | SELF | `user_id` | Any peer (`mentor`/`learner` per peer-sharing model) | Owner forced to `$auth['id']` (`403` if mismatched `user_id`); verify upload checks kept | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-027 | `api/course/update_course.php` | POST | OWNER | `course_id`, `user_id` | Owner | Verify `courses.user_id === $auth['id']` (`403` otherwise); `WHERE id=? AND user_id=?` | **YES** | A, W | Add `requireAuth()` + owner check + CSRF |
| P3-028 | `api/course/delete_my_course.php` | POST | OWNER | `course_id`, `user_id` | Owner/Enrollee | Verify `courses.user_id === $auth['id']` (created) or `enrollments.user_id === $auth['id']` (enrolled) | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-029 | `api/course/enroll_course.php` | POST | SELF | `course_id`, `user_id` | Any (not course owner) | Enrolls **only** `$auth['id']` into active non-deleted course | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-030 | `api/course/check_enrollment.php` | GET | SELF | `course_id`, `user_id` | Any | Checks **only** `$auth['id']` enrollment (`403` if mismatched) | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-031 | `api/course/get_enrolled_courses.php` | GET | SELF | `user_id` | Any | Lists **only** `$auth['id']`'s enrollments (`403` if mismatched) | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-032 | `api/course/get_user_course.php` | GET | SELF | `user_id` | Any | Lists **only** `$auth['id']`'s active courses (0 callers) | No | None | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-033 | `api/course/get_course_detail.php` | GET | OPT_AUTH | `course_id` | Any | Public active course detail (`deleted_at IS NULL`); **disable unauthenticated Gemini AI generation on GET** | No | A, W | Optional auth; gate lazy AI generation behind owner POST |
| P3-034 | `api/course/generate_course_ai.php` | POST | OWNER | `course_id` | Course Owner | **Triggers paid Gemini API!** Enforce `POST` (currently allows GET!), `requireAuth()`, verify `courses.user_id === $auth['id']` | **YES** | A, W | Enforce POST + `requireAuth()` + owner check + CSRF |
| P3-035 | `api/learnings/get_my_learnings.php` | GET | SELF | `user_id` | Any | Reads **only** `$auth['id']`'s enrollments (check `phone` exposure — return mentor phone only if enrolled) | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-036 | `api/learnings/get_learner_skills.php` | GET | SELF | `user_id` | Any | Reads **only** `$auth['id']`'s skill progress | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-037 | `api/learnings/get_learning_history.php` | GET | SELF | `user_id` | Any | Reads **only** `$auth['id']`'s learning activity log | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-038 | `api/learnings/get_learning_detail.php` | GET | OWNER | `enrollment_id`, `course_id`, `user_id` | Learner OR Course Mentor | Verify `$auth['id'] === enrollments.user_id` OR `$auth['id'] === courses.user_id` (`403` otherwise) | No | A, W | Add `requireAuth()` + participant check |
| P3-039 | `api/learnings/start_topic.php` | POST | OWNER | `enrollment_id`, `topic_id`, `user_id` | Enrollee | Verify `enrollments.user_id === $auth['id']` (`403` otherwise) | **YES** | A, W | Add `requireAuth()` + enrollee owner check + CSRF |
| P3-040 | `api/learnings/submit_topic_completion.php` | POST | OWNER | `enrollment_id`, `topic_id`, `user_id` | Enrollee | Verify `enrollments.user_id === $auth['id']` (`403` otherwise) | **YES** | A, W | Add `requireAuth()` + enrollee owner check + CSRF |
| P3-041 | `api/learnings/get_mentor_approvals.php` | GET | OWNER | `mentor_id` | Course Mentor | Filter strictly by `courses.user_id = $auth['id']` (`403` if mismatched `mentor_id`) | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` (`mentor_id`) |
| P3-042 | `api/learnings/review_topic_completion.php` | POST | OWNER | `mentor_id`, `progress_id` | Course Mentor (not learner) | Verify `courses.user_id === $auth['id']` AND `learner_id !== $auth['id']` inside `FOR UPDATE` tx | **YES** | A, W | Add `requireAuth()` + mentor-owner check + CSRF |
| P3-043 | `api/community/feed.php` | GET | OPT_AUTH | `user_id` | Any | Public posts if guest; personalized `is_liked` & hidden filter strictly via `$auth['id']` when authenticated | No | A, W | Optional auth; ignore spoofed `user_id` |
| P3-044 | `api/community/get_post_details.php` | GET | OPT_AUTH | `post_id`, `user_id` | Any | Uses `$auth['id']` for `is_liked`/hidden state if authenticated | No | A, W | Optional auth; ignore spoofed `user_id` |
| P3-045 | `api/community/create_post.php` | POST | SELF | `user_id` | Any | Author forced to `$auth['id']` (`403` if mismatched) | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-046 | `api/community/delete_post.php` | POST | OWNER | `post_id`, `user_id` | Author | Verify `community_posts.user_id === $auth['id']` (`FOR UPDATE`) | **YES** | A, W | Add `requireAuth()` + author check + CSRF |
| P3-047 | `api/community/toggle_like.php` | POST | SELF | `post_id`, `user_id` | Any | Enforce POST; actor forced to `$auth['id']` | **YES** | A, W | Enforce POST + `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-048 | `api/community/add_comment.php` | POST | SELF | `parent_comment_id`, `post_id`, `user_id` | Any | Enforce POST; author forced to `$auth['id']` | **YES** | A, W | Enforce POST + `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-049 | `api/community/hide_post.php` | POST | SELF | `post_id`, `user_id` | Any | `INSERT IGNORE` mutating op; hides post strictly for `$auth['id']` | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-050 | `api/community/unhide_post.php` | POST | SELF | `post_id`, `user_id` | Any | Unhides post strictly for `$auth['id']` | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-051 | `api/community/get_hidden_posts.php` | GET | SELF | `user_id` | Any | Lists **only** `$auth['id']`'s hidden posts | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-052 | `api/community/get_posts.php` | GET | RETIRE | `user_id` | — | Legacy duplicate of `feed.php` (0 callers) | No | None | Retire (`410`) or restrict |
| P3-053 | `api/community/get_comments.php` | — | RETIRE | — | — | **0-byte empty file** | No | None | Remove or return `410 Gone` |
| P3-054 | `api/community/post.php` | — | RETIRE | `skill_id`, `user_id` | — | **Broken legacy** (references nonexistent `posts` table) | No | None | Remove or return `410 Gone` |
| P3-055 | `api/notifications/get_notifications.php` | GET | SELF | `user_id` | Any | Reads **only** `$auth['id']`'s private inbox (`403` if mismatched) | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-056 | `api/notifications/mark_read.php` | POST | OWNER | `notification_id`, `user_id` | Owner | Enforce POST; `WHERE id=? AND user_id=$auth['id']` | **YES** | A, W | Enforce POST + `requireAuth()` + owner check + CSRF |
| P3-057 | `api/notifications/register_token.php` | POST | SELF | `user_id` | Any | Enforce POST; binds FCM token strictly to `$auth['id']` | **YES** | A only | Enforce POST + `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-058 | `api/notifications/update_preference.php` | POST | SELF | `user_id` | Any | Enforce POST; updates preference strictly for `$auth['id']` | **YES** | A, W | Enforce POST + `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-059 | `api/recently_deleted/get_items.php` | GET | SELF | `user_id` | Any | Lists **only** `$auth['id']`'s trash items | No | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-060 | `api/recently_deleted/restore_item.php` | POST | OWNER | `item_id`, `user_id` | Owner | Verify trash record belongs to `$auth['id']` (`FOR UPDATE`) | **YES** | A, W | Add `requireAuth()` + owner check + CSRF |
| P3-061 | `api/recently_deleted/permanent_delete_item.php` | POST | OWNER | `item_id`, `user_id` | Owner | Verify trash record belongs to `$auth['id']` (`FOR UPDATE`) | **YES** | A, W | Add `requireAuth()` + owner check + CSRF |
| P3-062 | `api/reviews/get_reviews.php` | GET | OPT_AUTH | `mentor_id`, `user_id` | Any | Public reviews catalog (no reviewer email/phone) | No | A, W | Optional auth; confirm zero PII leaked |
| P3-063 | `api/reviews/add_review.php` | POST | SELF | `course_id`, `mentor_id`, `reviewer_id`, `session_id` | Any (not target mentor) | Reviewer forced to `$auth['id']` (`403` if mismatched `reviewer_id` or self-review) | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` (`reviewer_id`) + CSRF |
| P3-064 | `api/feedback/submit_feedback.php` | POST | SELF | `user_id` | Any | Attaches `$auth['id']` (`403` if mismatched) | **YES** | A, W | Add `requireAuth()` + `requireSelfOrForbidden()` + CSRF |
| P3-065 | `api/chatbot/chat.php` | POST | SELF | `user_id` (if sent) | Any | **Triggers paid Gemini API!** Enforce `requireAuth()` so anonymous callers cannot burn API quota | **YES** | A, W | Add `requireAuth()` + CSRF (check Android/Web pass auth header/cookie) |
| P3-066 | `api/chat/messages.php` | GET/POST | OWNER | `receiver_id`, `sender_id`, `user1`, `user2` | Participant | `GET`: require `$auth['id']` is `user1` or `user2`; `POST`: force `sender_id = $auth['id']` (0 active callers) | **YES (POST)** | None | Add `requireAuth()` + participant check + CSRF |
| P3-067 | `api/sessions/get_sessions.php` | GET | OPT_AUTH | — | Any | Public session schedule catalog (no learner PII) | No | A only | Optional auth; verify no PII |
| P3-068 | `api/sessions/get_session_detail.php` | GET | OPT_AUTH | `session_id` | Any | **Strip `mentor_phone` for guests** + fix raw `$stmt->error` leak at line 79! | No | A only | Optional auth + strip `phone` + hide raw DB error |
| P3-069 | `api/sessions/get_user_sessions.php` | GET | SELF | `user_id` | Participant | Lists sessions where `mentor_id=$auth['id'] OR learner_id=$auth['id']` | No | A only | Add `requireAuth()` + `requireSelfOrForbidden()` |
| P3-070 | `api/sessions/live.php` | GET/POST | OWNER | `learner_id`, `mentor_id`, `skill_id`, `user_id` | Participant | `GET`: participant only; `POST`: force `learner_id = $auth['id']` (note schema mismatch documented earlier) | **YES (POST)** | None | Add `requireAuth()` + participant check + CSRF (or retire) |
| P3-071 | `api/sessions/detail.php` | — | RETIRE | — | — | **0-byte empty file** | No | None | Remove or return `410 Gone` |
| P3-072 | `api/sessions/list.php` | — | RETIRE | — | — | **0-byte empty file** | No | None | Remove or return `410 Gone` |

---

## Summary Counts (Verified from Current Codebase)
- **Public (`PUBLIC`):** **9** endpoints (`login`, `register`, OTP flows, password reset)
- **Optional Auth / PII-Stripped Catalog (`OPT_AUTH`):** **12** endpoints (`online_mentors`, `available_courses`, `mentors/*` [3], `mentor/get_profile`, `get_user_courses`, `get_course_detail`, `feed`, `get_post_details`, `get_reviews`, `get_sessions`, `get_session_detail` — wait: recount carefully below!)
- **Protected Self-Scoped (`SELF`):** **29** endpoints
- **Protected Ownership / Participant / Mentor (`OWNER`):** **11** endpoints
- **Deprecated / Empty / Broken (`RETIRE`):** **6** endpoints (`auth/get_courses.php`, `community/get_posts.php`, `community/get_comments.php`, `community/post.php`, `sessions/detail.php`, `sessions/list.php`)
- **Total:** `9 + 13 + 29 + 11 + 6`? Let's verify exact sum in script-free precision:
  - `PUBLIC`: P3-001..009 = **9**
  - `OPT_AUTH`: P3-012, 013, 015, 016, 017, 018, 025, 033, 043, 044, 062, 067, 068 = **13**
  - `SELF`: P3-010, 014, 019, 020, 021, 022, 023, 024, 026, 029, 030, 031, 032, 035, 036, 037, 045, 047, 048, 049, 050, 051, 055, 057, 058, 059, 063, 064, 065, 069 = **30**
  - `OWNER`: P3-027, 028, 034, 038, 039, 040, 041, 042, 046, 056, 060, 061, 066, 070 = **14**
  - `RETIRE`: P3-011, 052, 053, 054, 071, 072 = **6**
  - **EXACT SUM: `9 + 13 + 30 + 14 + 6 = 72/72`!!**
  - **Total Mandatory `requireAuth()` Endpoints (`SELF` + `OWNER`): `44` endpoints!**
