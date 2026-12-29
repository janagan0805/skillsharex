# SkillShare X — Database Security & Integrity Report

**Audit Method:** Read-only inspection of all 14 SQL files (`database/*.sql` + `skillsharex (5).sql`) and PHP query usage across 72 endpoints. Zero live databases were altered, dropped, or overwritten.

---

## 1. Schema Inventory (21 Tables Identified)

`users`, `skills`, `user_skills`, `courses`, `enrollments`, `course_topics`, `learning_topic_progress`, `learner_skill_progress`, `learning_activities`, `community_posts`, `community_hidden_posts`, `post_likes`, `post_comments`, `user_deleted_courses`, `messages`, `reviews`, `notifications`, `feedback`, `email_otps`, `password_resets`, `sessions`.

- **Foreign Keys Declared:** **29** (across base dump and migrations).
- **Additive Indexes Added (`migration_v6_indexes.sql` + others):** **14** (`idx_courses_status_created`, `idx_courses_category`, `idx_courses_user_id`, `idx_sessions_mentor`, `idx_sessions_learner`, `idx_sessions_status_date`, `idx_users_role_status_rating`, `idx_posts_user`, `idx_posts_created`, etc.).
- **Transactions Used (6 endpoints):** `verify_registration_otp.php`, `delete_post.php` (`FOR UPDATE`), `review_topic_completion.php` (`FOR UPDATE`), `submit_topic_completion.php`, `permanent_delete_item.php`, `restore_item.php`.

---

## 2. Database Security Findings

| ID | Severity | Finding | Evidence | Recommendation |
|---|---|---|---|---|
| **DB-001** | **High** | Database dump tracked in Git repository | `skillsharex_backend/skillsharex_backend/skillsharex (5).sql` (contains `INSERT INTO users ...`, `courses`, `sessions`, `community_posts`) | Remove dump from Git tracking (`git rm --cached`), keep schema-only `database/schema.sql`, and scrub history if any real personal data was included. |
| **DB-002** | **High** | Default DB config falls back to `root` with empty password | `config/config.php:7-8`, `config/db.php:6-7` (`env('DB_USER', 'root')`, `env('DB_PASS', '')`) | In production, always supply a dedicated least-privilege MySQL user (`SELECT, INSERT, UPDATE, DELETE` only — no `DROP`, `FILE`, `SUPER`) and bind MySQL to `127.0.0.1`/private VPC. |
| **DB-003** | **Medium** | Plaintext password reset tokens in legacy `password_resets` table | `api/auth/forgot_password.php:42`, `reset_password.php:21` | Store `hash('sha256', $token)` (not raw token), or retire legacy reset-link flow in favor of hashed `email_otps`. |
| **DB-004** | **Medium** | PHP `date()` vs MySQL `NOW()` timezone skew risk | `forgot_password.php:34`, `reset_password.php:20` | Use MySQL `DATE_ADD(NOW(), INTERVAL 1 HOUR)` / `expiry > NOW()` consistently (matching `config/mailer.php`). |
| **DB-005** | **Medium** | Missing `deleted_at IS NULL` check in `get_course_detail.php` | `api/course/get_course_detail.php:53` | Add `AND c.deleted_at IS NULL` so soft-deleted courses aren't fetched publicly or triggering Gemini generation. |
| **DB-006** | **Low** | Empty placeholder file `database/schema_sessions.sql` | `database/schema_sessions.sql` (0 bytes) | Remove or populate to avoid migration confusion. |
| **DB-007** | **Low** | Raw `mysqli_query()` / `$conn->query()` in 4 files | `get_courses.php:5`, `chat.php:110,137`, `get_posts.php:25`, `get_sessions.php:27` | All 4 use static SQL (or `intval()` in `get_posts.php`) — not directly SQL-injectable, but standardizing on prepared statements eliminates drift. |
| **DB-008** | **Info (Fixed)** | Raw DB error output in `config.php`, `db.php`, `get_sessions.php`, `get_posts.php` | Fixed in this audit | Now logged server-side via `error_log()`; generic JSON error returned with HTTP 500 where appropriate. |

---

## 3. Migration & Compatibility Notes (MySQL 8.0 vs MariaDB)

- `skillsharex (5).sql` uses MariaDB `utf8mb4_general_ci` and `AUTO_INCREMENT=<N>` offsets (which caused FK failures in clean seed tests until explicit IDs were used in CI Run `51399300166`).
- **Deployment rule:** Do **NOT** import `skillsharex (5).sql` onto a live DB with existing users. Always apply migrations forward-only in order (`v2` → `v12`) after taking a verified `mysqldump` backup.
- **Rollback plan:** Export full pre-migration dump (`mysqldump --single-transaction --routines --triggers skillsharex > backup_pre_deploy.sql`). Keep `CREATE INDEX` / additive `ALTER TABLE` reversible via `DROP INDEX` / `DROP COLUMN` only on a staging clone first.

---

## 4. Runtime Integrity Tests Status

- **Ephemeral CI MySQL 8.0 schema + seed + read queries:** **PASS** (GitHub Actions Run `51399300166`).
- **Local destructive FK / rollback / concurrent lock contention tests:** **BLOCKED** (local MySQL binary not accessible in sandbox; must run against dedicated QA database, never live DB).
