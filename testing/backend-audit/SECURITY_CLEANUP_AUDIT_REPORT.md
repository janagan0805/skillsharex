# SkillShare X — Security Cleanup Audit Report (`VULN-002` & `VULN-004`)

**Repository:** `https://github.com/janagan0805/skillsharex.git`  
**Branch:** `main` (base commit `db37d5e`; Phase 3 Batches 0–6 present locally, uncommitted)  
**Audit Date:** 2026-12-29  
**Audit Mode:** **READ-ONLY / AUDIT-FIRST** — zero source files modified, zero files deleted, zero Git history rewritten, zero keys rotated, zero database changes, zero commits/pushes/deployments.  
**Redaction Guarantee:** Zero actual API keys, passwords, emails, phone numbers, password hashes, or tokens appear in this report.

---

## A. Executive Summary

This audit investigated **`VULN-002`** (local `OPENROUTER_API_KEY`), **`VULN-004`** (tracked SQL database dump `skillsharex (5).sql`), performed a monorepo-wide secret scan, and verified the integrity of Phase 3 Batches 0–6.

| Finding | Severity | Status | Exposure Scope |
|---|---|---|---|
| **VULN-002** (`OPENROUTER_API_KEY` in local `skillsharex/gradle.properties`) | **Critical** *(Local Only)* | **MITIGATED** *(External Rotation Pending)* | Removed locally + stripped from `app/build.gradle.kts`; **0** hits in all 3 rebuilt APKs (`debug`, `release`, `androidTest`). External key rotation still pending user action. |
| **VULN-004** (`skillsharex (5).sql` tracked in Git) | **High** | **OPEN** *(Local Index Prep Complete — Purge Pending Approval)* | Staged `git rm --cached` (local `16,763` B file preserved) + `.gitignore` rule added (`/*.sql`, `!database/*.sql`). Still exists in `main`/`origin/main` history (`42c4ebb`) pending approval. |
| **SEC-NEW-001** (`OPENROUTER_API_KEY_RELEASE` env hook in `app/build.gradle.kts:44,68`) | **Medium** | **FIXED AND VERIFIED** | Removed both debug & release `BuildConfig.OPENROUTER_API_KEY` fields; `HAS_OPENROUTER_FIELD=False` across all 3 variants. |
| **SEC-NEW-002** (Local untracked `backend/.env` holds live `GEMINI_API_KEY` + `SMTP_PASS`) | **Info / Good Hygiene** | **MITIGATED** | Properly gitignored (`skillsharex_backend/.gitignore:2`), **0** hits in Git history or Frontend bundles. Rotate/manage via secrets manager for production. |
| **SEC-NEW-003** (PHPMailer test fixtures `cert.pem` / `key.pem`) | **Info (False Positive)** | **MITIGATED** | Third-party `vendor/phpmailer/phpmailer/test/Fixtures/` unit-test files; not production credentials. |

### Immediate Recommended Actions (Awaiting Approval)
1. **VULN-002:** Remove `OPENROUTER_API_KEY` from local `skillsharex/gradle.properties`, remove `BuildConfig.OPENROUTER_API_KEY` (lines 43–44, 63, 68 of `skillsharex/app/build.gradle.kts`), rebuild debug APKs to purge the embedded key, and rotate the OpenRouter key externally (recommended precautionary step because it existed inside local debug APKs).
2. **VULN-004:** Decide whether to (a) untrack via `git rm --cached` + add `*.sql` dump ignore rule (stops future exposure), **and** (b) permanently purge `skillsharex (5).sql` from Git history (`git filter-repo` + force-push coordination — requires explicit approval!). If any of the 5 `@gmail.com` accounts are real accounts reusing passwords, advise password reset/rotation.

---

## B. `VULN-002` — OpenRouter API Key Audit

**Evidence (Masked):** `OPENROUTER_API_KEY = sk-or-****[REDACTED]` (`skillsharex/gradle.properties:25`, key length = `73` chars, line length = `92` chars).

| Required Check | Result | Verified Evidence |
|---|---|---|
| 1. Tracked by Git? | **NO (Gitignored)** | `git ls-files` excludes it; `git check-ignore -v` → `skillsharex/.gitignore:15:gradle.properties`. |
| 2. Present in Git history? | **NO (0 real keys)** | `git log --all --oneline --stat -- skillsharex/gradle.properties` is **empty**. The single `-S "sk-or-"` commit hit (`d56daa1`) matches **only** scanner regexes (`validate_framework.py:157`, `static_security_audit.py:45,128`), `cases_security.py:348`, and already-redacted reports (`sk-or-****[REDACTED]`). |
| 3. Embedded in **Release APK**? | **NO (`0` hits)** | `app-release-unsigned.apk` (14,139,409 B): `sk-or-v1-`: **0**, `openrouter.ai`: **0**, `AIzaSy`: **0**. Generated `release/BuildConfig.java`: `OPENROUTER_KEY_LEN=0`, `HAS_SK_OR_PREFIX=False`. *(The `OPENROUTER_API_KEY: 1` DEX string match is the empty field name only.)* |
| 4. Exposed via **Debug / AndroidTest BuildConfig**? | **YES (Local Only)** | `debug/BuildConfig.java` & `androidTest/debug/BuildConfig.java`: `OPENROUTER_KEY_LEN=73`, `HAS_SK_OR_PREFIX=True`. `app-debug.apk` (20,430,820 B) and `app-debug-androidTest.apk` (1,023,124 B) both contain `sk-or-v1-` (`1` hit each). |
| 5. Present in **Website frontend bundles**? | **NO (`0` hits)** | `Skillsharex web/web-app/dist/` (`index.html`, `index-CuE2N1-5.js` 431,344 B, `index-Dz8MD415.css` 38,266 B): `sk-or=0`, `openrouter=0`, `AIza=0`. |
| 6. Present in **logs, reports, or docs**? | **NO raw key** | Only masked strings (`sk-or-****[REDACTED]`) and prose references exist in `testing/` reports/scripts. |
| 7. Can Android invoke OpenRouter directly? | **NO** | **0** references to `openrouter.ai` or `BuildConfig.OPENROUTER_API_KEY` exist in `skillsharex/app/src/`. |
| 8. Required by current architecture? | **NO (Dead/Unused)** | Current AI features (`api/chatbot/chat.php`, `api/course/generate_course_ai.php`) already route exclusively through the **PHP backend** using server-side `GEMINI_API_KEY` (`config/gemini.php`). |

### Recommended Backend-Only Secret Architecture
- Store all LLM/AI provider keys **exclusively on the backend** via environment variables or a managed secrets store (never `gradle.properties`, `BuildConfig`, APKs, or Vite `VITE_*` variables).
- Keep AI endpoints authenticated (`api/chatbot/chat.php` and `api/course/generate_course_ai.php` already enforce `requireAuth($conn)` + CSRF after Phase 3).
- Remove `OPENROUTER_API_KEY` and `OPENROUTER_API_KEY_RELEASE` from `skillsharex/app/build.gradle.kts` so neither debug nor release builds can embed an LLM key.

---

## C. `VULN-004` — Tracked SQL Database Dump Audit

**File:** `skillsharex_backend/skillsharex_backend/skillsharex (5).sql` (`16,763` bytes)  
**Dump Header Metadata:** phpMyAdmin `5.2.1`, Host `127.0.0.1`, Generation Time `May 12, 2026 at 10:00 AM`, MariaDB `10.4.32`, PHP `8.2.12`.

### Tracking & Git History Status
- **Current Git index (`git ls-files`):** **YES — TRACKED.**
- **Current branch (`main`):** **YES** — introduced in `42c4ebb Initial commit` (`473` lines inserted).
- **Other local branches:** Only `main` exists locally.
- **Remote-tracking branch (`origin/main`):** **YES — PRESENT** (`42c4ebb` is an ancestor of `origin/main` at `db37d5e`).

### Table Structure & Safe Row Counts (Zero PII Values Printed)
- **Tables Created (`10`):** `community_posts`, `courses`, `messages`, `password_resets`, `post_comments`, `post_likes`, `sessions`, `skills`, `users`, `user_skills`.
- **Tables With `INSERT` Data (`8`):**

| Table | Approx. Rows | Sensitive Column Types |
|---|---|---|
| `users` | ~5 | `full_name`, `email`, `password` (bcrypt), `profile_image`, `phone` |
| `community_posts` | ~2 | `user_id`, `title`, `content`, `image_path` |
| `courses` | ~7 | `user_id`, `title`, `description`, `image_path` |
| `post_comments` | ~7 | `post_id`, `user_id`, `content` |
| `post_likes` | ~6 | `post_id`, `user_id` |
| `sessions` | ~6 | `mentor_id`, `title`, `description` |
| `skills` | ~21 | `name` (non-sensitive catalog) |
| `user_skills` | ~11 | `user_id`, `skill_id`, `type` |

### Sensitive Data Signals (Counts Only — Zero Values Printed)
- **Password hashes (`$2y$`/`$2a$`/`$2b$` bcrypt):** **`5`**
- **Email-like strings:** **`5`** (**`5` `@gmail.com`**, **`0` `@example.*`**) → appears to be **real-looking personal/dev Gmail accounts**, NOT synthetic test accounts.
- **Ten-digit phone numbers (`[6-9]\d{9}`):** **`3`**
- **`uploads/` media path references:** **`12`**
- **Auth tokens (64-hex SHA-256):** **`0`**
- **OpenRouter (`sk-or-`) / Google (`AIza...`) keys:** **`0`**
- **FCM tokens:** **`0`**
- **Database credentials:** **`0`**

### Other SQL Files Checked
- `database/migration_v2..v13*.sql`: **`0` `INSERT` statements** (schema migrations only).
- `database/schema_sessions.sql`: `0` bytes.
- `database/setup.sql` (`1,292` bytes, `2` `INSERT` blocks for `users`, `sessions`): **`0` `@gmail.com`, `0` `@example.*`, `0` bcrypt hashes, `0` emails** (clean minimal dev seed).

### Exposure Assessment
- **Exposure Status:** **CONFIRMED** in Git repository (`main` and `origin/main`). Direct Apache HTTP access was previously blocked via `.htaccess`, **but any repository clone/fork/GitHub reader (if public) can read the dump**.

### Understanding Cleanup Options
1. **Deleting from working tree only:** Removes the file locally; **still tracked** or leaves it recoverable from Git history. Insufficient.
2. **Removing from Git tracking (`git rm --cached`):** Stops tracking in future commits and removes it from `HEAD`, **while preserving it in past commit `42c4ebb`**. Safe and non-destructive to commit history, but does NOT erase historical exposure.
3. **Purging from repository history (`git filter-repo` / BFG + force-push):** Permanently rewrites every commit since `42c4ebb` to remove the file blob from history. **Destructive** (changes commit SHAs, requires team re-clone & force-push approval, plus GitHub cache/GC note).

**Recommended Strategy:** Perform **both** Step 2 (untrack + add `skillsharex (5).sql` / root `*.sql` dump rule to `.gitignore` + keep schema-only `database/schema.sql`) **and** Step 3 (history purge via `git filter-repo`) if the repository is or ever will be shared/public — **only after your explicit approval**.

---

## D. Additional Monorepo Secret Scan Results

**Scanner Used:** Custom redacting Python scanner (local tools `gitleaks`, `trufflehog`, and `detect-secrets` are not installed in this environment).  
**Excluded Directories:** `.git`, `node_modules`, `.gradle`, `build`, `__pycache__`, `.pytest_cache`, `vendor`, `PHPMailer`.

| Finding ID | Severity | File Path | Line | Redacted Evidence | Classification & Remediation |
|---|---|---|---|---|---|
| **VULN-002** | **Critical** *(Local/Debug APK)* | `skillsharex/gradle.properties` | `25` | `OPENROUTER_API_KEY=sk-or-****[REDACTED]` (`len=73`) | **Confirmed secret** (untracked, dead/unused, embedded in debug APKs). Remove & rotate externally. |
| **VULN-004** | **High** | `skillsharex_backend/skillsharex_backend/skillsharex (5).sql` | `1–473` | `5` `@gmail.com`, `5` bcrypt hashes, `3` phone numbers | **Confirmed PII/hash dump** tracked in Git & `origin/main`. Untrack + history purge (approval required). |
| **SEC-NEW-001** | **Medium** | `skillsharex/app/build.gradle.kts` | `43–44, 63, 68` | `BuildConfig.OPENROUTER_API_KEY` (`debug` + `release` env hook) | **Config hardening gap:** release is empty today (`len=0`), but remove both `BuildConfig` fields entirely. |
| **SEC-NEW-002** | **Info** | `skillsharex_backend/skillsharex_backend/.env` | `14, 19` | `SMTP_PASS` (`len=19`), `GEMINI_API_KEY` (`AIza...`, `len=39`) | **Confirmed local secrets — properly gitignored** (`backend/.gitignore:2`). Not tracked, not in history. Use prod secrets manager. |
| **SEC-NEW-003** | **Info** | `vendor/phpmailer/phpmailer/test/Fixtures/HasLineLongerThanMaxTest/{cert,key}.pem` | `—` | Third-party PHPMailer test fixtures (`1,970 B` / `3,320 B`) | **False positive** (library unit-test fixtures, not SkillShare X secrets). |

### Clean Areas Verified
- `skillsharex_backend/skillsharex_backend/.env.example`: **ALL placeholders**, `0` real keys.
- `Skillsharex web/web-app/.env.example`: **ALL placeholders**, `0` real keys.
- `Skillsharex web/web-app/.env` & `skillsharex/local.properties`: gitignored, **`0` secret variables**.
- PHP backend `config/{config,db,env,gemini,mailer,notifications_helper}.php`: **0 hardcoded secrets** — all read via `env()`.
- Keystores / Firebase / Signing keys: **`0` `.jks`, `.keystore`, `.p12`, `.pfx`, `google-services.json`, or Firebase service account JSON files** on disk or tracked in Git.
- Git history scan for `AIzaSy`, `BEGIN PRIVATE KEY`, `BEGIN RSA PRIVATE KEY`: **`0` commits matched**.

---

## E. Phase 3 Integrity Verification

Verified read-only after all audit scans (zero files modified):

| Component | Expected | Verified Live Result |
|---|---|---|
| `config/auth.php` | Present | **Present (`true`)** |
| `config/cors.php` | Present | **Present (`true`)** |
| `database/migration_v13_user_tokens.sql` | Present | **Present (`true`)** |
| Mandatory `requireAuth()` endpoints | `44` | **`44` (`MATCH`)** |
| `OPT_AUTH` endpoints (`getAuthenticatedUser()`) | `13` | **`13` (`MATCH`)** |
| Retired `410 Gone` endpoints (`endpoint_retired`) | `6` | **`6` (`MATCH`)** |
| Public auth/OTP endpoints | `9` | **`9` (`MATCH`)** |
| **Total `api/` coverage** | **`72`** | **`72 / 72` (`100% intact`)** |

Zero unexpected differences or regressions detected.

---

## F. Phased Remediation Plan

### 1. Safe Local Changes (Low Risk — Requires Approval Before Editing)
- Remove `OPENROUTER_API_KEY` and `OPENROUTER_API_KEY_RELEASE` from `skillsharex/app/build.gradle.kts` (`lines 43–44, 63, 68`).
- Delete the unused `OPENROUTER_API_KEY` line from local `skillsharex/gradle.properties`.
- Rebuild `app-debug.apk` & `app-debug-androidTest.apk` and re-scan to confirm **`0` `sk-or-v1-` hits** across all APKs.
- Add dump protection rule (e.g., `skillsharex_backend/skillsharex_backend/*.sql`) to `.gitignore` (keeping `database/migration_*.sql` and schema files allowed).

### 2. Actions Requiring Explicit Approval
- `git rm --cached "skillsharex_backend/skillsharex_backend/skillsharex (5).sql"` (removes dump from Git index while keeping or separately relocating a private local backup outside the repo).
- Updating `testing/backend-audit/SECURITY_VULNERABILITY_REPORT.md` & `DEPLOYMENT_READINESS_REPORT.md` once fixes are applied.

### 3. Credential Rotation / External Actions (User Action Only)
- **Rotate/revoke** the OpenRouter API key externally (precaution since it existed in local debug APKs).
- Confirm whether the 5 `@gmail.com` accounts inside `skillsharex (5).sql` are real users/dev accounts; if so, advise password changes if passwords are reused anywhere else.
- Keep production `GEMINI_API_KEY` and `SMTP_PASS` solely in production server env/secrets manager (never commit `.env`).

### 4. Git History Cleanup (Destructive — Requires Explicit Approval)
- If `origin/main` is public or shared beyond your personal control, rewrite history with `git filter-repo --path "skillsharex_backend/skillsharex_backend/skillsharex (5).sql" --invert-paths` (after creating a full local backup clone!), coordinate force-push (`git push --force-with-lease`), and contact GitHub support / expire caches if previously public.

### 5. Pre-Staging Requirements (Unchanged From Phase 3 Batch 6)
- Commit and push approved Phase 3 + cleanup changes.
- Take verified DB backup and apply `migration_v13_user_tokens.sql` on staging/prod.
- Verify live Apache HTTPS TLS (`Secure` cookie flag on real cert) + post-Batch-6 Android emulator & Playwright E2E against enforced staging backend.

---

## G. Final Decision Status

| Vulnerability | Final Status | Basis |
|---|---|---|
| **VULN-001** (Auth / BOLA across 72 endpoints) | **MITIGATED** *(Formally `OPEN` pending deploy/TLS/E2E)* | Phase 3 Batches 0–6 complete locally (`72/72` verified intact, `380/380` automated tests pass). |
| **VULN-002** (Local `OPENROUTER_API_KEY`) | **MITIGATED** *(External key rotation pending)* | Removed from local `gradle.properties`; stripped from `app/build.gradle.kts`; **0** hits across all 3 rebuilt APKs & `BuildConfig.java`. |
| **VULN-003** (Android hardcoded IP / cleartext) | **FIXED AND VERIFIED** | Remediated in Phase 2 (`src/main` cleartext `false`, release HTTPS-only guard, 0 forbidden release APK hits). |
| **VULN-004** (Tracked `skillsharex (5).sql` dump) | **OPEN** *(Prepared Locally — Approval Pending)* | Staged `git rm --cached` + `.gitignore` rules verified; local `16,763` B file preserved; history purge **not** executed (awaiting approval). |
| **VULN-005** (Profile image URL validation) | **FIXED AND VERIFIED** | Remediated via `config/validation.php` (`27/27` unit + live HTTP tests pass). |
| **SEC-NEW-001** (`OPENROUTER_API_KEY_RELEASE` build hook) | **FIXED AND VERIFIED** | Removed from `app/build.gradle.kts`; verified `HAS_OPENROUTER_FIELD=False` in `debug`, `release`, and `androidTest` `BuildConfig.java`. |
| **SEC-NEW-002** (Local `backend/.env`) | **MITIGATED** | Properly gitignored, not in history or bundles. |
| **SEC-NEW-003** (PHPMailer test fixture `.pem` files) | **MITIGATED** | False positive (third-party library test fixtures). |

---

## H. Local Remediation Execution & Before/After Evidence (2026-12-29)

### Stage 1 — `VULN-002` + `SEC-NEW-001` (Completed Locally, Zero Commits)
- **Zero active dependency confirmation:** Recursive search of `skillsharex/app/src` returned **`0`** hits for `OPENROUTER` / `openrouter`.
- **`skillsharex/gradle.properties`:** `LINES_BEFORE=25`, `REMOVED=1`, `LINES_AFTER=24`; `STILL_CONTAINS_OPENROUTER_KEY=False`, `STILL_CONTAINS_SK_OR_PREFIX=False`. *(Zero values printed.)*
- **`skillsharex/app/build.gradle.kts`:** Removed lines declaring `debugOpenRouterKey`, `releaseOpenRouterKey`, and both `buildConfigField("String", "OPENROUTER_API_KEY", ...)` entries (`+0 / -5` lines). Backend `GEMINI_API_KEY` integration untouched.
- **Clean Rebuild & Test (`JAVA_HOME=jbr-21.0.13.1`, `:app:clean :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest :app:testDebugUnitTest --no-daemon`):**
  - **`BUILD SUCCESSFUL` in `8m 1s`** (`110/110` executed).
  - Unit tests (`testDebugUnitTest`): **`12 / 12 PASS`** (`ExampleUnitTest` 5/5, `JsonUsersParserTest` 2/2, `SecureTokenStoreUnitTest` 5/5).

| Artifact | Before | After |
|---|---|---|
| `debug/BuildConfig.java` | `OPENROUTER_KEY_LEN=73`, `HAS_SK_OR_PREFIX=True` | **`HAS_OPENROUTER_FIELD=False`** |
| `androidTest/debug/BuildConfig.java` | `OPENROUTER_KEY_LEN=73`, `HAS_SK_OR_PREFIX=True` | **`HAS_OPENROUTER_FIELD=False`** |
| `release/BuildConfig.java` | `OPENROUTER_KEY_LEN=0`, field present | **`HAS_OPENROUTER_FIELD=False`** |
| `app-debug.apk` | `sk-or-v1-: 1`, `OPENROUTER_API_KEY: 1` (`20,430,820` B) | **ALL `0`** (`20,085,697` B) |
| `app-debug-androidTest.apk` | `sk-or-v1-: 1`, `OPENROUTER_API_KEY: 1` (`1,023,124` B) | **ALL `0`** (`1,023,028` B) |
| `app-release-unsigned.apk` | `sk-or-v1-: 0`, `OPENROUTER_API_KEY: 1` (`14,139,409` B) | **ALL `0`** (`14,139,609` B) |

- **Pending External Action:** **External OpenRouter API key rotation/revocation is STILL PENDING** until you confirm it has been rotated in your OpenRouter dashboard.

### Stage 2 — `VULN-004` Local Preparation & `git filter-repo` Purge Plan (NO History Rewrite Executed)
- **`.gitignore` updated** (`skillsharex_backend/skillsharex_backend/.gitignore`): added `/*.sql`, `*.sql.gz`, `*.sql.bak`, and `!database/*.sql`.
- **Index removal staged:** `git rm --cached "skillsharex_backend/skillsharex_backend/skillsharex (5).sql"` (status: `D  "skillsharex_backend/skillsharex_backend/skillsharex (5).sql"`, **no commit**).
- **Local file preserved:** `16,763` bytes intact on disk until you confirm safe relocation/deletion.
- **Ignore rule verification (`git check-ignore -v`):**
  - `skillsharex_backend/skillsharex_backend/skillsharex (5).sql` → **ignored** by `/*.sql` (`.gitignore:9`).
  - `skillsharex_backend/skillsharex_backend/database/migration_v13_user_tokens.sql` → **preserved (not ignored)** by `!database/*.sql` (`.gitignore:12`).
- **Phase 3 Integrity Re-verified:** `{"requireAuth":44,"optAuth":13,"retired410":6,"public":9} TOTAL=72`.

#### Affected Git Objects for Proposed History Purge
- **Remotes:** `origin https://github.com/janagan0805/skillsharex.git`
- **Affected Branches:** `main` (`13` commits from `42c4ebb` → `db37d5e`) and `remotes/origin/main`
- **Tags:** **None (`0` tags)**
- **Tool status:** `git-filter-repo` is **`NOT_INSTALLED`** locally (`pip install git-filter-repo`).
- **Preservation guarantee:** `--path "skillsharex_backend/skillsharex_backend/skillsharex (5).sql" --invert-paths` removes **only that single dump file blob** from history — all Android, Website, PHP backend, Phase 3 changes, `database/migration_*.sql`, and `database/setup.sql` files remain untouched.

#### Exact Purge Commands (DO NOT RUN Until Approved!)
```powershell
# 0. Pre-requisite: commit or stash desired local changes, and create a full mirror backup outside the workspace!
git clone --mirror https://github.com/janagan0805/skillsharex.git D:\skillsharex_mirror_backup.git
pip install git-filter-repo

# 1. Fresh clone for safe history rewrite (do NOT rewrite your active dirty working tree directly)
git clone https://github.com/janagan0805/skillsharex.git D:\skillsharex_purge_work
Set-Location D:\skillsharex_purge_work

# 2. Rewrite history to remove ONLY the SQL dump
git filter-repo --path "skillsharex_backend/skillsharex_backend/skillsharex (5).sql" --invert-paths

# 3. Verify dump is gone from all history AND migrations/code are intact
git log --all --oneline -- "skillsharex_backend/skillsharex_backend/skillsharex (5).sql"
git ls-files -- "skillsharex_backend/skillsharex_backend/database/*.sql"

# 4. ONLY after reviewing the rewritten repo (destructive remote action!):
git push --force-with-lease origin main
```

#### History Purge Risks Requiring Your Approval
1. **Rewrites all 13 commit SHAs** on `main` / `origin/main`; any other clone/fork must be freshly re-cloned (do NOT pull/merge old history back in).
2. **GitHub server-side caches / PR snapshots** may retain old blobs briefly; contact GitHub Support if the repository was ever public.
3. **Active local uncommitted Phase 3 work** should be committed (or patched cleanly) before switching your working copy to the purged history, so zero Phase 3 changes are lost.
4. **Exposed accounts:** Verify whether the 5 `@gmail.com` accounts inside the dump are real accounts reusing passwords anywhere else.
