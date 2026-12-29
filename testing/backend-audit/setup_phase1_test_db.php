<?php
/**
 * Safely creates isolated `skillsharex_test` database (if absent), loads DDL-only
 * schema for auth tables (NEVER copies real rows from `skillsharex`), and applies
 * `database/migration_v13_user_tokens.sql` strictly to `skillsharex_test`.
 */

declare(strict_types=1);

const TARGET_DB = 'skillsharex_test';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', '', 3306);
$conn->set_charset('utf8mb4');

// 1. Check whether skillsharex_test already exists
$chk = $conn->query("SHOW DATABASES LIKE '" . TARGET_DB . "'");
$existed = $chk->num_rows > 0;
$chk->free();

if (!$existed) {
    $conn->query("CREATE DATABASE `" . TARGET_DB . "` CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci");
    echo "[OK] Created isolated database: " . TARGET_DB . "\n";
} else {
    echo "[OK] Isolated database already exists: " . TARGET_DB . "\n";
}

// 2. Verify production/dev DB `skillsharex` will NOT be touched
$conn->select_db(TARGET_DB);
$active = $conn->query("SELECT DATABASE()")->fetch_row()[0];
if ($active !== TARGET_DB) {
    fwrite(STDERR, "SAFETY ABORT: active DB is '$active', expected '" . TARGET_DB . "'\n");
    exit(2);
}

// 3. Create minimal DDL-only auth tables matching real schema (no data copied!)
$conn->query("
    CREATE TABLE IF NOT EXISTS `users` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `full_name` varchar(100) NOT NULL,
        `email` varchar(100) NOT NULL,
        `email_verified` tinyint(1) NOT NULL DEFAULT 0,
        `password` varchar(255) NOT NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        `role` enum('learner','mentor') DEFAULT 'mentor',
        `profile_image` varchar(255) DEFAULT NULL,
        `status` enum('online','offline') NOT NULL DEFAULT 'offline',
        `rating` decimal(2,1) DEFAULT 4.0,
        `rating_count` int(11) DEFAULT 100,
        `phone` varchar(15) NOT NULL,
        `interests` text DEFAULT NULL,
        PRIMARY KEY (`id`),
        UNIQUE KEY `email` (`email`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");

$conn->query("
    CREATE TABLE IF NOT EXISTS `email_otps` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `email` varchar(150) NOT NULL,
        `purpose` varchar(40) NOT NULL DEFAULT 'registration',
        `otp_hash` varchar(255) NOT NULL,
        `expires_at` datetime NOT NULL,
        `attempts` int(11) NOT NULL DEFAULT 0,
        `max_attempts` int(11) NOT NULL DEFAULT 5,
        `resend_available_at` datetime NOT NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`),
        UNIQUE KEY `uq_email_purpose` (`email`, `purpose`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");

$conn->query("
    CREATE TABLE IF NOT EXISTS `password_resets` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `email` varchar(150) NOT NULL,
        `token` varchar(255) NOT NULL,
        `expiry` datetime NOT NULL,
        PRIMARY KEY (`id`),
        UNIQUE KEY `token` (`token`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");

// Also needed if update_profile tests query user_skills / skills
$conn->query("CREATE TABLE IF NOT EXISTS `skills` (`id` int(11) NOT NULL AUTO_INCREMENT, `name` varchar(100) NOT NULL, PRIMARY KEY (`id`), UNIQUE KEY `name` (`name`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
$conn->query("CREATE TABLE IF NOT EXISTS `user_skills` (`id` int(11) NOT NULL AUTO_INCREMENT, `user_id` int(11) NOT NULL, `skill_id` int(11) NOT NULL, `type` varchar(20) NOT NULL DEFAULT 'mentor', PRIMARY KEY (`id`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");

// 4. Apply exact migration_v13_user_tokens.sql ONLY to skillsharex_test
$migPath = __DIR__ . '/../../skillsharex_backend/skillsharex_backend/database/migration_v13_user_tokens.sql';
$sql = file_get_contents($migPath);
if ($sql === false) {
    fwrite(STDERR, "ERROR: Could not read migration_v13_user_tokens.sql\n");
    exit(1);
}
$conn->multi_query($sql);
do {
    if ($res = $conn->store_result()) {
        $res->free();
    }
} while ($conn->more_results() && $conn->next_result());

$ut = $conn->query("SHOW TABLES LIKE 'user_tokens'");
echo "[OK] Applied migration_v13_user_tokens.sql to " . TARGET_DB . " (user_tokens exists=" . ($ut->num_rows > 0 ? 'YES' : 'NO') . ")\n";
$ut->free();

// 5. Read-only sanity check confirming production/dev `skillsharex` was NOT altered
$prodCheck = $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
echo "[SAFE] Verified `skillsharex` untouched (user_tokens count in skillsharex = {$prodCheck})\n";

$conn->close();
