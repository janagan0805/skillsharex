# SkillShare X — Detected Project Architecture Summary

**Inspection Date:** 2026-12-23  
**Repository:** `https://github.com/janagan0805/skillsharex.git`  
**Branch:** `main` (base commit: `42c4ebb Initial commit`)  
**Existing CI Workflows:** None at repository root (`.github/workflows/` did not exist; only vendored PHPMailer contains its own upstream `.github/` folder).

---

## 1. Platform Overview

| Layer | Directory | Tech Stack | Build / Run Tooling |
|---|---|---|---|
| **Mobile App** | `skillsharex/` | Native Android, Kotlin 1.9.22, Jetpack Compose (BOM 2024.06.00), Material 3 1.2.1, Navigation Compose 2.7.7, Retrofit 2.9.0, OkHttp 4.12.0, Ktor 2.3.7, Coil 2.5.0, Coroutines 1.7.3 | Gradle (AGP 8.2.0), `compileSdk=34`, `targetSdk=34`, `minSdk=24`, `applicationId=com.example.skillsharex` |
| **Web App** | `Skillsharex web/web-app/` | React 18.3.1, TypeScript 5.7.2, Vite 6.0.5, React Router DOM 6.28.0, Axios 1.7.9, Tailwind CSS 3.4.17, Lucide React 0.468.0 | npm (`npm run dev`, `npm run build`, `npm run typecheck`, `npm run preview`) |
| **Backend API** | `skillsharex_backend/skillsharex_backend/` | PHP (mysqli, prepared statements, bcrypt, GD optional, EXIF optional), Composer (`phpmailer/phpmailer: ^7.0`), `.htaccess` | Apache / XAMPP serving `/skillsharex_backend/` |
| **Database** | `skillsharex_backend/skillsharex_backend/database/` | MySQL / MariaDB (`utf8mb4`) | SQL setup & migrations (`setup.sql`, `schema_sessions.sql`, `migration_v2`–`migration_v12`, `skillsharex (5).sql`) |
| **External Integrations** | Backend + Android | Google Gemini API (AI course generation & chatbot), SMTP Mailer (PHPMailer OTP emails), Firebase Cloud Messaging HTTP v1 (RS256 OAuth2 JWT), OpenRouter (Android chatbot model definitions) | Environment variables loaded via `config/env.php` and Gradle `OPENROUTER_API_KEY` |

---

## 2. Mobile Application (`skillsharex/`)

- **Single Launcher Activity:** `com.example.skillsharex.MainActivity`
- **Declared Permissions (`AndroidManifest.xml`):** `INTERNET`, `CALL_PHONE`, `RECORD_AUDIO`, `POST_NOTIFICATIONS`
- **Navigation Graphs & Routes (`Routes.kt`):**
  - Root graph: `splash`, `onboarding`
  - Auth graph: `login`, `signup`, `forgot_password`
  - Bottom tabs: `home`, `community`, `my_learnings`, `mentors`, `profile`
  - Secondary screens: `notifications`, `settings`, `edit_profile`, `user_course`, `create_course`, `create_post`, `hidden_posts`, `recently_deleted`, `mentorship_requests`, `chatbot`, `change_password`, `help_feedback`, `about_app`, `mentor_approvals`
  - Dynamic routes: `courseDetail`, `enrolled_course`, `learning_detail`, `edit_course`, `mentorDetail`, `post_detail`
  - Additional screen files: `CallScreen.kt`, `ChatScreen.kt`, `SubscriptionScreen.kt` (legacy/unbacked)
- **Existing Tests:**
  - Unit tests: `ExampleUnitTest.kt`, `JsonUsersParserTest.kt`
  - Instrumented tests: `ExampleInstrumentedTest.kt`, `AdditionalUsersInstrumentedTest.kt`, `SplashToLoginTest.kt`

---

## 3. Web Application (`Skillsharex web/web-app/`)

- **State & Contexts:** `AuthContext.tsx` (stores `AuthUser` in `localStorage` under `skillsharex_user`), `ThemeContext.tsx`, `ToastContext.tsx`
- **Vite Dev Proxy:** Proxies `/api` and `/uploads` to `VITE_PROXY_TARGET` (default `http://localhost/skillsharex_backend`)
- **Public Routes (GuestRoute):** `/login`, `/register`, `/forgot-password`
- **Protected Routes (ProtectedRoute inside AppLayout):**
  - `/` (Dashboard), `/mentors`, `/mentors/:mentorId`, `/courses/:courseId`, `/my-courses`
  - `/learnings`, `/learnings/:enrollmentId`, `/mentor-approvals`
  - `/community`, `/community/hidden`, `/community/:postId`
  - `/recently-deleted`, `/notifications`, `/profile`, `/profile/edit`
  - `/settings`, `/settings/change-password`, `/settings/help`, `/settings/about`, `/assistant`
- **API Client Modules (`src/api/`):** `auth.ts`, `chatbot.ts`, `client.ts`, `community.ts`, `courses.ts`, `dashboard.ts`, `feedback.ts`, `learnings.ts`, `mentors.ts`, `notifications.ts`, `profile.ts`, `recentlyDeleted.ts`, `reviews.ts`
- **Existing Tests:** None configured in `package.json` (only `tsc --noEmit` typecheck).

---

## 4. Backend API Inventory (`skillsharex_backend/skillsharex_backend/api/`) — 71 Endpoints

- **auth (11):** `forgot_password.php`, `get_courses.php`, `login.php`, `logout.php`, `register.php`, `request_password_otp.php`, `resend_registration_otp.php`, `reset_password.php`, `update_password_with_otp.php`, `verify_password_otp.php`, `verify_registration_otp.php`
- **chat (1):** `messages.php`
- **chatbot (1):** `chat.php`
- **community (12):** `add_comment.php`, `create_post.php`, `delete_post.php`, `feed.php`, `get_comments.php`, `get_hidden_posts.php`, `get_post_details.php`, `get_posts.php`, `hide_post.php`, `post.php`, `toggle_like.php`, `unhide_post.php`
- **course (9):** `check_enrollment.php`, `create_course.php`, `delete_my_course.php`, `enroll_course.php`, `generate_course_ai.php`, `get_course_detail.php`, `get_enrolled_courses.php`, `get_user_course.php`, `update_course.php`
- **dashboard (3):** `available_courses.php`, `online_mentors.php`, `recommended_mentors.php`
- **feedback (1):** `submit_feedback.php`
- **learnings (8):** `get_learner_skills.php`, `get_learning_detail.php`, `get_learning_history.php`, `get_mentor_approvals.php`, `get_my_learnings.php`, `review_topic_completion.php`, `start_topic.php`, `submit_topic_completion.php`
- **mentor (1):** `get_profile.php`
- **mentors (3):** `get_mentor_detail.php`, `get_mentors_list.php`, `top_mentors.php`
- **notifications (4):** `get_notifications.php`, `mark_read.php`, `register_token.php`, `update_preference.php`
- **profile (6):** `get_my_courses.php`, `get_profile.php`, `get_user_courses.php`, `update_profile.php`, `update_skills.php`, `upload_profile_image.php`
- **recently_deleted (3):** `get_items.php`, `permanent_delete_item.php`, `restore_item.php`
- **reviews (2):** `add_review.php`, `get_reviews.php`
- **sessions (6):** `detail.php`, `get_session_detail.php`, `get_sessions.php`, `get_user_sessions.php`, `list.php`, `live.php`
- **user (1):** `get_user.php`

---

## 5. Database Tables Observed in SQL Migrations

`users`, `sessions`, `courses`, `course_topics`, `enrollments`, `learning_topic_progress`, `learner_skill_progress`, `learning_activities`, `community_posts`, `post_likes`, `post_comments`, `community_hidden_posts`, `user_deleted_courses`, `email_otps`, `reviews`, `notifications`, `feedback`, `skills`, `user_skills`.

---

## 6. Authentication & Role Model

- **Roles:** Peer-to-peer model where users act as both `learner` and `mentor` (`users.role`), with course ownership (`courses.user_id`) governing mentor approvals and course edits/deletes.
- **Login Flow:** Email + password verified via `password_verify()` against bcrypt hash, gated by `email_verified = 1`. Registration and password reset/change use 6-digit hashed email OTPs with expiry, max attempts, and resend cooldowns (`email_otps`).
- **Session Handling Gap:** The backend issues **no server-side session cookie or JWT bearer token** to clients. Both mobile and web store the user object locally and pass `user_id` / `mentor_id` directly on API requests.

---

## 7. Local Host Environment Observed During Inspection

- **Python:** 3.13 (`C:\Users\janag\AppData\Local\Programs\Python\Python313\python.exe`)
- **Git:** Installed and authenticated (`main` tracking `origin/main`)
- **Not installed locally:** `node`/`npm`/`npx`, `java`, `k6`, `bandit`, `semgrep`, `trivy`, Android SDK/emulator, Apache/XAMPP PHP runtime, MySQL.
