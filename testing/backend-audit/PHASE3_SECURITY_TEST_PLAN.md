# SkillShare X — Phase 3 Security & Regression Test Plan

**Target Environment:** Isolated `skillsharex_test` database + ephemeral PHP server (never `skillsharex` production/dev).  
**Test Actors (synthetic only, cleaned up after run):**
- **User A (`learner`):** Verified email, holds valid Bearer token `T_A` and cookie `C_A`. Owns Course `C1`, Post `P1`, Notification `N1`, Enrollment `E1`, Trash item `D1`.
- **User B (`mentor`):** Verified email, holds valid Bearer token `T_B` and cookie `C_B`. Owns Course `C2`, Post `P2`, Notification `N2`, Enrollment `E2`, Trash item `D2`.
- **Guest (unauthenticated):** No token, no cookie.

---

## 1. Negative Authentication Tests (Expected: HTTP `401`)

Run against **all 44 mandatory `requireAuth()` endpoints** (`SELF` + `OWNER` from `PHASE3_ENDPOINT_ENFORCEMENT_MATRIX.md`):

| Suite ID | Condition | Expected Status | Expected Body |
|---|---|---|---|
| **NEG-AUTH-01** | No `Authorization` header and no `ssx_session` cookie | `401` | `success: false`, no data leaked |
| **NEG-AUTH-02** | Forged random 64-hex Bearer token | `401` | `success: false` |
| **NEG-AUTH-03** | Malformed Bearer token (`Bearer abc`, `Bearer <63-hex>`, `Basic ...`) | `401` | `success: false` (no fallback to cookie!) |
| **NEG-AUTH-04** | Revoked token (after `logout.php` or DB `revoked_at=NOW()`) | `401` | `success: false` |
| **NEG-AUTH-05** | Expired token (`expires_at < NOW()`) | `401` | `success: false` |
| **NEG-AUTH-06** | Idle-expired token (`last_used_at < NOW() - idle_ttl`) | `401` | `success: false` |
| **NEG-AUTH-07** | Client sends `user_id=<UserA>` with NO token (legacy spoofing attempt) | `401` | `success: false` |

---

## 2. Negative Authorization / IDOR / BOLA Tests (Expected: HTTP `403` / non-disclosing `404`)

| Suite ID | Scenario (User A acting on User B's resource) | Target Endpoint | Expected |
|---|---|---|---|
| **NEG-BOLA-01** | User A reads User B's private profile (`email`, `phone`) | `GET api/profile/get_profile.php?user_id=<B>` | `403` |
| **NEG-BOLA-02** | User A updates User B's profile | `POST api/profile/update_profile.php` (`user_id=<B>`) | `403` (DB unchanged) |
| **NEG-BOLA-03** | User A uploads avatar for User B | `POST api/profile/upload_profile_image.php` (`user_id=<B>`) | `403` (no file replaced) |
| **NEG-BOLA-04** | User A updates User B's course | `POST api/course/update_course.php` (`course_id=<C2>`) | `403` (DB unchanged) |
| **NEG-BOLA-05** | User A triggers AI generation on User B's course | `POST api/course/generate_course_ai.php` (`course_id=<C2>`) | `403` (no Gemini call) |
| **NEG-BOLA-06** | User A deletes User B's course | `POST api/course/delete_my_course.php` (`course_id=<C2>, user_id=<B>`) | `403` (DB unchanged) |
| **NEG-BOLA-07** | User A deletes User B's community post | `POST api/community/delete_post.php` (`post_id=<P2>`) | `403` (DB unchanged) |
| **NEG-BOLA-08** | User A reads User B's hidden posts | `GET api/community/get_hidden_posts.php?user_id=<B>` | `403` |
| **NEG-BOLA-09** | User A reads User B's private notifications | `GET api/notifications/get_notifications.php?user_id=<B>` | `403` |
| **NEG-BOLA-10** | User A marks User B's notification read | `POST api/notifications/mark_read.php` (`notification_id=<N2>`) | `403` / `404` (DB unchanged) |
| **NEG-BOLA-11** | User A reads User B's learning detail (neither learner nor course mentor) | `GET api/learnings/get_learning_detail.php?enrollment_id=<E2>` | `403` |
| **NEG-BOLA-12** | User A submits topic completion on User B's enrollment | `POST api/learnings/submit_topic_completion.php` (`enrollment_id=<E2>`) | `403` |
| **NEG-BOLA-13** | User A (non-mentor-owner) approves topic completion | `POST api/learnings/review_topic_completion.php` | `403` (role/ownership) |
| **NEG-BOLA-14** | User B tries to approve **their own** learning submission (self-approval) | `POST api/learnings/review_topic_completion.php` | `403` |
| **NEG-BOLA-15** | User A restores or permanently deletes User B's trash item | `POST api/recently_deleted/{restore,permanent_delete}_item.php` | `403` / `404` |
| **NEG-BOLA-16** | User A posts review spoofing `reviewer_id=<B>` or self-reviewing | `POST api/reviews/add_review.php` | `403` |
| **NEG-BOLA-17** | User A reads/sends messages in conversation not involving User A | `GET/POST api/chat/messages.php` | `403` |
| **NEG-BOLA-18** | User A calls `logout.php` passing `user_id=<B>` | `POST api/auth/logout.php` (`user_id=<B>`) | Only A's token handled / `403` on mismatch; B stays online |

---

## 3. Negative CSRF & Method Enforcement Tests

| Suite ID | Scenario | Expected |
|---|---|---|
| **NEG-CSRF-01** | Cookie-authenticated `POST` mutation **missing** `X-Requested-With` header | `403` |
| **NEG-CSRF-02** | Cookie-authenticated `POST` mutation with **wrong** `X-Requested-With: evil` | `403` |
| **NEG-CSRF-03** | Cookie-authenticated `POST` mutation with **disallowed** `Origin: https://evil.example` | `403` |
| **NEG-METH-01** | `GET` against `generate_course_ai.php`, `toggle_like.php`, `add_comment.php`, `mark_read.php`, `register_token.php`, `update_preference.php`, `logout.php` | `405` |
| **NEG-PII-01** | Guest calls `mentors/get_mentors_list.php`, `mentors/get_mentor_detail.php`, `mentors/top_mentors.php`, `mentor/get_profile.php`, `sessions/get_session_detail.php` | `200`, **`phone` absent / null** |
| **NEG-RET-01** | Request all 6 retired endpoints (`auth/get_courses`, `community/{get_posts,get_comments,post}`, `sessions/{detail,list}`) | `410 Gone` JSON |

---

## 4. Positive Functional & Compatibility Tests

| Suite ID | Scenario | Expected |
|---|---|---|
| **POS-AND-01** | Valid Android Bearer (`T_A`) reads own profile, courses, learnings, notifications, feed | `200` |
| **POS-WEB-01** | Valid Website Cookie (`C_A`) + `X-Requested-With: SkillShareXWeb` performs read + mutation (e.g. update own profile, hide/unhide post, mark own notification read) | `200` |
| **POS-OWN-01** | Owner User B updates own Course `C2`, reads own mentor approvals, approves User A's submitted topic on `C2` | `200` |
| **POS-OPT-01** | Guest / User A views Mentor B's public active courses via `get_user_courses.php?user_id=<B>` | `200` (active only; inactive/deleted hidden) |
| **POS-PUB-01** | Public login, registration, OTP verify/resend, forgot/reset password flows | `200` (unchanged contracts) |
| **POS-REG-01** | `VULN-005` `update_profile.php` still rejects `javascript:` / external URLs with `400` | `400` |
| **POS-REG-02** | Website `typecheck` + `build` + isolated Playwright E2E | PASS |
| **POS-REG-03** | Android `assembleDebug` + `testDebugUnitTest` + `SecureTokenStoreInstrumentedTest` | PASS |

---

## 6. Batch 0–6 Execution Results (2026-12-29 — Isolated `skillsharex_test`)
| Test Script | Scope | Result |
|---|---|---|
| `test_auth_tokens.php` | Token crypto, format, Bearer/cookie extraction, malformed-Bearer non-fallback | **30/30 PASS** |
| `test_phase3_batch0_helpers.php` | `isCookieAuthenticatedRequest`, `checkCsrfForCookieAuth`, `checkSelfOrForbidden` | **24/24 PASS** |
| `test_auth_tokens_db.php` | MySQL `user_tokens` lifecycle on `skillsharex_test` | **12/12 PASS** |
| `test_phase3_batch1.php` | All 8 Batch 1 endpoints (`NEG-AUTH-*`, `NEG-METH-01`, `NEG-BOLA-01/02/03/18/USR/SKL/MYC`, `NEG-CSRF-01/02/03/LO`, `POS-AND-*`, `POS-WEB-01`, `POS-OPT-*`, `POS-OUT-*`, `POS-REG-01`, `SEC-LOG-01`, `SEC-ISO-01`) | **41/41 PASS** |
| `test_cors_and_phase2.php` | CORS preflight + transport + unauth `update_profile` `401` + `VULN-005` `400` | **33/33 PASS** |
| `test_phase2_final_security.php` | Cookie `Secure` header + OTP/profile compatibility + log leak check | **17/17 PASS** |
| `test_profile_image_validation.php` | `VULN-005` unit validation | **27/27 PASS** |
| `test_phase3_batch2.php` | All 17 Batch 2 endpoints (`NEG-AUTH-01/04`, `NEG-METH-01`, `NEG-CSRF-01/02`, `NEG-BOLA-C01..06`, `NEG-BOLA-L01..08` incl. self-approval & DB unchanged, `OPT-COURSE-01`, `POS-MNT-01..04`, `POS-LRN-01..03`, `POS-WEB-01`, `SEC-LOG-01`, `SEC-ISO-01`) | **54/54 PASS** |
| `test_phase3_batch3.php` | All 12 Batch 3 active endpoints (`NEG-AUTH-01/04`, `NEG-METH-01`, `NEG-CSRF-01/02`, `NEG-BOLA-P01..06`, `NEG-BOLA-R01..03` incl. DB unchanged, `OPT-FEED-01/02`, `OPT-DET-01`, `POS-COM-01..06`, `POS-NOTIF-01..03`, `POS-DEL-01..05`, `SEC-LOG-01`, `SEC-ISO-01`) | **52/52 PASS** |
| `test_phase3_batch4.php` | All 7 Batch 4 endpoints (`NEG-AUTH-01/02/04`, `NEG-METH-01`, `NEG-CSRF-01..03`, `NEG-BOLA-N01..04`, `RV1/RV2`, `FB1`, `AI1` incl. DB unchanged, `POS-NOTIF-01..04`, `POS-REV-01`, `POS-FB-01`, `NEG-AI-LEN`, `POS-AI-01`, `SEC-LOG-01`, `SEC-ISO-01`) | **39/39 PASS** |
| `test_phase3_batch5.php` | All 13 Batch 5 endpoints (`NEG-AUTH-01/04`, `NEG-METH-01`, `NEG-CSRF-01/02`, `NEG-BOLA-D01/S01..03/CH1/CH2/CHDB`, `NEG-PII-01` across all 5 phone-bearing `OPT_AUTH` endpoints, `POS-PII-AUTH`, `OPT-ONL-01`, `POS-CHAT-01/02`, `POS-DASH-01`, `POS-SESS-01`, `OPT-CAT-01`, `SEC-LOG-01`, `SEC-ISO-01`) | **32/32 PASS** |
| `test_phase3_batch6.php` | All 6 `RETIRE` endpoints (`RET-STATIC` 6/6, `NEG-RET-410` 6×8=48 method/auth/cookie/invalid/revoked/unsupported-verb cases, `POS-REP-01..05` replacement smoke checks, `SEC-LOG-01`, `SEC-ISO-01`) | **19/19 PASS** |
| **Combined Backend Regression Gate (12 suites)** | `batch0..6` + `auth_tokens` + `auth_tokens_db` + `cors_and_phase2` + `phase2_final_security` + `profile_image_validation` | **380/380 PASS (0 FAIL)** |
| **PHP Syntax Lint** | `72/72` `api/*.php` + `12/12` `config/*.php` | **84/84 PASS (0 errors)** |
| **Website Build** | `npm.cmd run typecheck` + `npm.cmd run build` | **PASS** (12.40s) |
| **Android Unit + Debug Build** | `:app:testDebugUnitTest :app:assembleDebug` (JDK 21) | **BUILD SUCCESSFUL** (56s) |
| **Staging HTTPS TLS / Live Post-Batch-6 Client E2E** | Real Apache TLS cert + live Android/Playwright re-run against enforced backend | **NOT RUN (Pre-deployment gate)** |

## 5. Evidence & Gate Criteria
- Automated script (`testing/backend-audit/test_phase3_authz_matrix.php` — created during Phase 3E execution) outputs exact per-case `PASS/FAIL` counts + HTTP codes.
- Zero raw tokens printed in logs or reports.
- `skillsharex` production/dev DB verified untouched after every batch.
- **`VULN-001` may NOT be marked fixed until 100% of NEG-* and POS-* tests PASS with recorded execution evidence.**
