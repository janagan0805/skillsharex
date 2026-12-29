<?php
/**
 * Phase 3 Batch 2 — Live HTTP & DB Security/Regression Suite (17 Courses & Learnings Endpoints).
 * Strictly isolated to `skillsharex_test`. NEVER touches `skillsharex`.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

const TEST_DB = 'skillsharex_test';
const PORT = 18095;
const BASE_URL = 'http://127.0.0.1:18095';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');
$active = $conn->query('SELECT DATABASE()')->fetch_row()[0];
if ($active !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT: active DB is '$active'\n");
    exit(2);
}

// Ensure DDL-only columns/tables exist in skillsharex_test (ZERO rows copied from skillsharex!)
function ensureCol(mysqli $c, string $table, string $col, string $def): void
{
    $r = $c->query("SHOW COLUMNS FROM `$table` LIKE '$col'");
    if ($r->num_rows === 0) {
        $c->query("ALTER TABLE `$table` ADD COLUMN `$col` $def");
    }
    $r->free();
}

ensureCol($conn, 'courses', 'deleted_at', 'DATETIME NULL DEFAULT NULL');
ensureCol($conn, 'courses', 'ai_overview', 'TEXT NULL');
ensureCol($conn, 'courses', 'ai_description', 'TEXT NULL');
ensureCol($conn, 'courses', 'ai_what_you_learn', 'TEXT NULL');
ensureCol($conn, 'courses', 'ai_skills_covered', 'TEXT NULL');
ensureCol($conn, 'courses', 'ai_level', 'VARCHAR(64) NULL');
ensureCol($conn, 'courses', 'ai_duration', 'VARCHAR(64) NULL');
ensureCol($conn, 'courses', 'ai_language', 'VARCHAR(64) NULL');
ensureCol($conn, 'courses', 'ai_prerequisites', 'TEXT NULL');
ensureCol($conn, 'courses', 'ai_learning_topics', 'TEXT NULL');
ensureCol($conn, 'courses', 'ai_expected_outcomes', 'TEXT NULL');
ensureCol($conn, 'courses', 'ai_learning_objectives', 'TEXT NULL');
ensureCol($conn, 'courses', 'ai_practical_applications', 'TEXT NULL');
ensureCol($conn, 'courses', 'ai_status', "VARCHAR(32) NOT NULL DEFAULT 'pending'");
ensureCol($conn, 'courses', 'ai_generated_at', 'DATETIME NULL');

ensureCol($conn, 'user_deleted_courses', 'permanently_deleted_at', 'DATETIME NULL DEFAULT NULL');

$conn->query("
    CREATE TABLE IF NOT EXISTS `enrollments` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `user_id` int(11) NOT NULL,
        `course_id` int(11) NOT NULL,
        `status` varchar(32) NOT NULL DEFAULT 'enrolled',
        `progress_percentage` decimal(5,2) DEFAULT 0.00,
        `enrolled_at` timestamp NOT NULL DEFAULT current_timestamp(),
        `completed_at` datetime NULL DEFAULT NULL,
        `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
        PRIMARY KEY (`id`),
        UNIQUE KEY `uq_user_course` (`user_id`, `course_id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `course_topics` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `course_id` int(11) NOT NULL,
        `topic_order` int(11) NOT NULL DEFAULT 1,
        `topic_title` varchar(255) NOT NULL,
        `topic_description` text NULL,
        `is_required` tinyint(1) NOT NULL DEFAULT 1,
        `prerequisite_topic_id` int(11) NULL DEFAULT NULL,
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `learning_topic_progress` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `enrollment_id` int(11) NOT NULL,
        `topic_id` int(11) NOT NULL,
        `learner_id` int(11) NOT NULL,
        `mentor_id` int(11) NOT NULL,
        `status` varchar(32) NOT NULL DEFAULT 'not_started',
        `submission_note` text NULL,
        `submitted_at` datetime NULL,
        `approved_by` int(11) NULL,
        `approved_at` datetime NULL,
        `rejection_reason` text NULL,
        `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
        PRIMARY KEY (`id`),
        UNIQUE KEY `uq_enroll_topic` (`enrollment_id`, `topic_id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `learner_skill_progress` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `learner_id` int(11) NOT NULL,
        `course_id` int(11) NOT NULL,
        `skill_id` int(11) NULL,
        `skill_name` varchar(150) NOT NULL,
        `completed_topics` int(11) NOT NULL DEFAULT 0,
        `total_topics` int(11) NOT NULL DEFAULT 0,
        `progress_percentage` decimal(5,2) NOT NULL DEFAULT 0.00,
        `updated_at` timestamp NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
        PRIMARY KEY (`id`),
        UNIQUE KEY `uq_lsp` (`learner_id`, `course_id`, `skill_name`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `learning_activities` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `learner_id` int(11) NOT NULL,
        `enrollment_id` int(11) NULL,
        `course_id` int(11) NULL,
        `topic_id` int(11) NULL,
        `activity_type` varchar(64) NOT NULL,
        `activity_title` varchar(255) NOT NULL,
        `activity_description` text NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("DROP TABLE IF EXISTS `notifications`");
$conn->query("
    CREATE TABLE IF NOT EXISTS `notifications` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `user_id` int(11) NOT NULL,
        `title` varchar(255) NOT NULL,
        `message` text NOT NULL,
        `type` varchar(64) DEFAULT 'general',
        `target_type` varchar(64) NULL,
        `target_id` int(11) NULL,
        `event_key` varchar(191) NULL,
        `is_read` tinyint(1) NOT NULL DEFAULT 0,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`),
        UNIQUE KEY `uq_user_event` (`user_id`, `event_key`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');
$outLog = __DIR__ . '/p3_b2_server.log';
$errLog = __DIR__ . '/p3_b2_server.err.log';

$envVars = array_merge($_ENV, [
    'DB_HOST' => '127.0.0.1',
    'DB_USER' => 'root',
    'DB_PASS' => '',
    'DB_NAME' => TEST_DB,
    'CORS_ALLOWED_ORIGINS' => 'http://localhost:5173',
    'GEMINI_API_KEY' => '', // Never call external Gemini in tests
    'SystemRoot' => getenv('SystemRoot') ?: 'C:\\Windows',
    'PATH' => getenv('PATH') ?: '',
]);

$proc = proc_open(
    '"' . PHP_BINARY . '" -S 127.0.0.1:' . PORT . ' -t "' . $backendRoot . '"',
    [0 => ['pipe', 'r'], 1 => ['file', $outLog, 'w'], 2 => ['file', $errLog, 'w']],
    $pipes,
    $backendRoot,
    $envVars
);
if (!is_resource($proc)) {
    fwrite(STDERR, "ERROR: Failed to launch php -S\n");
    exit(1);
}

$ready = false;
for ($i = 0; $i < 25; $i++) {
    $fp = @fsockopen('127.0.0.1', PORT, $en, $es, 1);
    if ($fp) {
        fclose($fp);
        $ready = true;
        break;
    }
    usleep(200000);
}
if (!$ready) {
    proc_terminate($proc);
    proc_close($proc);
    fwrite(STDERR, "ERROR: server did not bind port " . PORT . "\n");
    exit(1);
}

function call(string $method, string $path, ?array $body = null, array $headers = [], bool $asForm = false): array
{
    $hdrs = array_merge(['Accept: application/json'], $headers);
    $content = '';
    if ($body !== null) {
        if ($asForm) {
            $hdrs[] = 'Content-Type: application/x-www-form-urlencoded';
            $content = http_build_query($body);
        } else {
            $hdrs[] = 'Content-Type: application/json';
            $content = json_encode($body);
        }
    }
    $ctx = stream_context_create([
        'http' => [
            'method' => $method,
            'header' => implode("\r\n", $hdrs) . "\r\n",
            'content' => $content,
            'ignore_errors' => true,
            'timeout' => 8,
        ],
    ]);
    $raw = @file_get_contents(BASE_URL . $path, false, $ctx);
    $rh = $http_response_header ?? [];
    preg_match('/\s(\d{3})\s?/', $rh[0] ?? 'HTTP/1.1 0', $m);
    return [
        'code' => isset($m[1]) ? (int) $m[1] : 0,
        'raw' => is_string($raw) ? $raw : '',
        'body' => is_string($raw) ? json_decode($raw, true) : null,
    ];
}

$passed = 0;
$failed = 0;
function ok(string $id, string $label, bool $cond, string $detail = ''): void
{
    global $passed, $failed;
    if ($cond) {
        $passed++;
        echo "[PASS] [$id] $label\n";
    } else {
        $failed++;
        echo "[FAIL] [$id] $label" . ($detail !== '' ? " -> $detail" : '') . "\n";
    }
}

$sfx = bin2hex(random_bytes(4));
$pwHash = password_hash('Batch2Pass!123', PASSWORD_BCRYPT);

$insU = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status) VALUES (?, ?, 1, ?, ?, ?, 'online')");
$uaN = 'Learner A'; $uaE = "p3b2_a_{$sfx}@example.test"; $uaR = 'learner'; $uaP = '9000001001';
$insU->bind_param('sssss', $uaN, $uaE, $pwHash, $uaR, $uaP); $insU->execute(); $idA = (int) $insU->insert_id;
$ubN = 'Mentor B'; $ubE = "p3b2_b_{$sfx}@example.test"; $ubR = 'mentor'; $ubP = '9000001002';
$insU->bind_param('sssss', $ubN, $ubE, $pwHash, $ubR, $ubP); $insU->execute(); $idB = (int) $insU->insert_id;
$ucN = 'Stranger C'; $ucE = "p3b2_c_{$sfx}@example.test"; $ucR = 'learner'; $ucP = '9000001003';
$insU->bind_param('sssss', $ucN, $ucE, $pwHash, $ucR, $ucP); $insU->execute(); $idC = (int) $insU->insert_id;
$insU->close();

// Course owned by Mentor B (ai_status='pending' to prove guest GET doesn't trigger AI)
$conn->query("INSERT INTO courses (user_id, title, category, description, status, ai_status) VALUES ($idB, 'QA Mentor Course', 'Security', 'Original Desc', 'active', 'pending')");
$courseB = (int) $conn->insert_id;

// Topic 1 for Course B
$conn->query("INSERT INTO course_topics (course_id, topic_order, topic_title, topic_description) VALUES ($courseB, 1, 'Topic 1 Security', 'Intro topic')");
$topic1 = (int) $conn->insert_id;

// Enrollment of Learner A in Course B
$conn->query("INSERT INTO enrollments (user_id, course_id, status) VALUES ($idA, $courseB, 'enrolled')");
$enrollA = (int) $conn->insert_id;

// Self-approval test row where Mentor B is erroneously both learner & mentor
$conn->query("INSERT INTO enrollments (user_id, course_id, status) VALUES ($idB, $courseB, 'enrolled')");
$enrollSelf = (int) $conn->insert_id;
$conn->query("INSERT INTO learning_topic_progress (enrollment_id, topic_id, learner_id, mentor_id, status) VALUES ($enrollSelf, $topic1, $idB, $idB, 'awaiting_approval')");
$progSelf = (int) $conn->insert_id;

$tokA = issueAuthToken($conn, $idA, 'android', false);
$tokACookie = issueAuthToken($conn, $idA, 'web', false);
$tokB = issueAuthToken($conn, $idB, 'android', false);
$tokC = issueAuthToken($conn, $idC, 'android', false);
$tokRev = issueAuthToken($conn, $idA, 'android', false);
revokeCurrentToken($conn, $tokRev);

$hdrA = ["Authorization: Bearer $tokA"];
$hdrB = ["Authorization: Bearer $tokB"];
$hdrC = ["Authorization: Bearer $tokC"];
$ckA  = ["Cookie: ssx_session=$tokACookie"];

try {
    // 1. NEG-AUTH-01: No token -> 401 on ALL 16 mandatory Batch 2 endpoints
    $mandatory16 = [
        ['GET', "/api/course/check_enrollment.php?user_id=$idA&course_id=$courseB", null, false],
        ['POST', '/api/course/create_course.php', ['user_id' => $idB, 'title' => 'X', 'status' => 'active'], true],
        ['POST', '/api/course/delete_my_course.php', ['user_id' => $idB, 'course_id' => $courseB, 'course_type' => 'created'], false],
        ['POST', '/api/course/enroll_course.php', ['user_id' => $idC, 'course_id' => $courseB], false],
        ['POST', '/api/course/generate_course_ai.php', ['course_id' => $courseB], false],
        ['GET', "/api/course/get_enrolled_courses.php?user_id=$idA", null, false],
        ['GET', "/api/course/get_user_course.php?user_id=$idB", null, false],
        ['POST', '/api/course/update_course.php', ['user_id' => $idB, 'course_id' => $courseB, 'title' => 'X', 'status' => 'active'], true],
        ['GET', "/api/learnings/get_learner_skills.php?user_id=$idA", null, false],
        ['GET', "/api/learnings/get_learning_detail.php?enrollment_id=$enrollA", null, false],
        ['GET', "/api/learnings/get_learning_history.php?user_id=$idA", null, false],
        ['GET', "/api/learnings/get_mentor_approvals.php?mentor_id=$idB", null, false],
        ['GET', "/api/learnings/get_my_learnings.php?user_id=$idA", null, false],
        ['POST', '/api/learnings/review_topic_completion.php', ['mentor_id' => $idB, 'progress_id' => $progSelf, 'action' => 'approve'], false],
        ['POST', '/api/learnings/start_topic.php', ['user_id' => $idA, 'enrollment_id' => $enrollA, 'topic_id' => $topic1], false],
        ['POST', '/api/learnings/submit_topic_completion.php', ['user_id' => $idA, 'enrollment_id' => $enrollA, 'topic_id' => $topic1], false],
    ];
    foreach ($mandatory16 as [$m, $p, $b, $f]) {
        $r = call($m, $p, $b, [], $f);
        ok('NEG-AUTH-01', "No token $m $p -> 401", $r['code'] === 401, "code={$r['code']}");
    }

    // 2. Revoked token -> 401
    ok('NEG-AUTH-04', 'Revoked token on get_my_learnings -> 401', call('GET', "/api/learnings/get_my_learnings.php?user_id=$idA", null, ["Authorization: Bearer $tokRev"])['code'] === 401);

    // 3. NEG-METH-01: GET on all 8 mutating Batch 2 endpoints -> 405
    foreach ([
        '/api/course/create_course.php', '/api/course/delete_my_course.php', '/api/course/enroll_course.php',
        '/api/course/generate_course_ai.php', '/api/course/update_course.php',
        '/api/learnings/review_topic_completion.php', '/api/learnings/start_topic.php', '/api/learnings/submit_topic_completion.php'
    ] as $ep) {
        ok('NEG-METH-01', "GET $ep -> 405", call('GET', $ep, null, $hdrA)['code'] === 405);
    }

    // 4. NEG-CSRF: Cookie mutations without X-Requested-With -> 403
    ok('NEG-CSRF-01', 'Cookie start_topic missing X-Requested-With -> 403', call('POST', '/api/learnings/start_topic.php', ['enrollment_id' => $enrollA, 'topic_id' => $topic1], $ckA)['code'] === 403);
    ok('NEG-CSRF-02', 'Cookie submit_topic_completion wrong X-Requested-With -> 403', call('POST', '/api/learnings/submit_topic_completion.php', ['enrollment_id' => $enrollA, 'topic_id' => $topic1], array_merge($ckA, ['X-Requested-With: bad']))['code'] === 403);

    // 5. NEG-BOLA: Cross-user reads, edits, deletes, AI gen, learning progress & mentor approvals -> 403
    ok('NEG-BOLA-C01', 'Stranger C updates Mentor B course -> 403', call('POST', '/api/course/update_course.php', ['course_id' => $courseB, 'title' => 'Hacked', 'status' => 'active'], $hdrC, true)['code'] === 403);
    ok('NEG-BOLA-C01DB', 'Mentor B course title unchanged after attack', $conn->query("SELECT title FROM courses WHERE id=$courseB")->fetch_row()[0] === 'QA Mentor Course');
    ok('NEG-BOLA-C02', 'Stranger C deletes Mentor B course -> 403', call('POST', '/api/course/delete_my_course.php', ['course_id' => $courseB, 'course_type' => 'created'], $hdrC)['code'] === 403);
    ok('NEG-BOLA-C03', 'Stranger C triggers AI gen on Mentor B course -> 403', call('POST', '/api/course/generate_course_ai.php', ['course_id' => $courseB], $hdrC)['code'] === 403);
    ok('NEG-BOLA-C04', 'Stranger C checks Learner A enrollment -> 403', call('GET', "/api/course/check_enrollment.php?user_id=$idA&course_id=$courseB", null, $hdrC)['code'] === 403);
    ok('NEG-BOLA-C05', 'Stranger C reads Learner A enrolled courses -> 403', call('GET', "/api/course/get_enrolled_courses.php?user_id=$idA", null, $hdrC)['code'] === 403);
    ok('NEG-BOLA-C06', 'Stranger C reads Mentor B get_user_course -> 403', call('GET', "/api/course/get_user_course.php?user_id=$idB", null, $hdrC)['code'] === 403);
    ok('NEG-BOLA-L01', 'Stranger C reads Learner A get_learning_detail -> 403', call('GET', "/api/learnings/get_learning_detail.php?enrollment_id=$enrollA", null, $hdrC)['code'] === 403);
    ok('NEG-BOLA-L02', 'Stranger C starts topic on Learner A enrollment -> 403', call('POST', '/api/learnings/start_topic.php', ['enrollment_id' => $enrollA, 'topic_id' => $topic1], $hdrC)['code'] === 403);
    ok('NEG-BOLA-L03', 'Stranger C submits topic on Learner A enrollment -> 403', call('POST', '/api/learnings/submit_topic_completion.php', ['enrollment_id' => $enrollA, 'topic_id' => $topic1], $hdrC)['code'] === 403);
    ok('NEG-BOLA-L04', 'Stranger C reads Mentor B get_mentor_approvals -> 403', call('GET', "/api/learnings/get_mentor_approvals.php?mentor_id=$idB", null, $hdrC)['code'] === 403);
    ok('NEG-BOLA-L05', 'Learner A reads Learner B skills -> 403', call('GET', "/api/learnings/get_learner_skills.php?user_id=$idB", null, $hdrA)['code'] === 403);
    ok('NEG-BOLA-L06', 'Learner A reads Mentor B history -> 403', call('GET', "/api/learnings/get_learning_history.php?user_id=$idB", null, $hdrA)['code'] === 403);
    ok('NEG-BOLA-L07', 'Mentor B self-approves own submission -> 403', call('POST', '/api/learnings/review_topic_completion.php', ['mentor_id' => $idB, 'progress_id' => $progSelf, 'action' => 'approve'], $hdrB)['code'] === 403);

    // 6. OPT_AUTH get_course_detail.php (guest read OK, NO unauth Gemini call!)
    $rDet = call('GET', "/api/course/get_course_detail.php?course_id=$courseB");
    ok('OPT-COURSE-01', 'Guest reads public get_course_detail -> 200 without triggering AI', $rDet['code'] === 200 && ($rDet['body']['success'] ?? false) === true && ($rDet['body']['data']['ai_details']['ai_status'] ?? '') === 'pending');

    // 7. Positive flows: Mentor B & Learner A (Bearer + Web Cookie)
    ok('POS-MNT-01', 'Mentor B reads own get_user_course -> 200', call('GET', "/api/course/get_user_course.php?user_id=$idB", null, $hdrB)['code'] === 200);
    $rUpdB = call('POST', '/api/course/update_course.php', ['course_id' => $courseB, 'user_id' => $idB, 'title' => 'QA Mentor Course v2', 'status' => 'active'], $hdrB, true);
    ok('POS-MNT-02', 'Mentor B updates own course -> 200', $rUpdB['code'] === 200 && ($rUpdB['body']['status'] ?? false) === true);
    ok('POS-LRN-01', 'Learner A checks own enrollment -> 200 enrolled=true', call('GET', "/api/course/check_enrollment.php?user_id=$idA&course_id=$courseB", null, $hdrA)['body']['enrolled'] === true);
    ok('POS-LRN-02', 'Learner A reads get_learning_detail -> 200', call('GET', "/api/learnings/get_learning_detail.php?enrollment_id=$enrollA", null, $hdrA)['code'] === 200);
    ok('POS-MNT-03', 'Course Mentor B reads Learner A get_learning_detail -> 200', call('GET', "/api/learnings/get_learning_detail.php?enrollment_id=$enrollA", null, $hdrB)['code'] === 200);

    // Full legitimate learning lifecycle: start -> submit (Web cookie + CSRF) -> mentor approve
    $rStart = call('POST', '/api/learnings/start_topic.php', ['user_id' => $idA, 'enrollment_id' => $enrollA, 'topic_id' => $topic1], $hdrA);
    ok('POS-LRN-03', 'Learner A starts topic (Bearer) -> 200 in_progress', $rStart['code'] === 200 && ($rStart['body']['data']['status'] ?? '') === 'in_progress');
    $rSub = call('POST', '/api/learnings/submit_topic_completion.php', ['enrollment_id' => $enrollA, 'topic_id' => $topic1, 'note' => 'Done QA'], array_merge($ckA, ['X-Requested-With: SkillShareXWeb', 'Origin: http://localhost:5173']));
    ok('POS-WEB-01', 'Learner A submits topic (Web cookie + CSRF) -> 200 awaiting_approval', $rSub['code'] === 200 && ($rSub['body']['data']['status'] ?? '') === 'awaiting_approval', $rSub['raw']);
    $progA = (int) ($rSub['body']['data']['progress_id'] ?? 0);

    // Unauthorized Stranger C tries to approve Learner A's submission -> 403 (status unchanged!)
    ok('NEG-BOLA-L08', 'Stranger C cannot approve Learner A submission -> 403', call('POST', '/api/learnings/review_topic_completion.php', ['progress_id' => $progA, 'action' => 'approve'], $hdrC)['code'] === 403);
    ok('NEG-BOLA-L08DB', 'Submission remains awaiting_approval after attack', $conn->query("SELECT status FROM learning_topic_progress WHERE id=$progA")->fetch_row()[0] === 'awaiting_approval');

    // Authorized Mentor B approves Learner A's submission -> 200 completed
    $rApp = call('POST', '/api/learnings/review_topic_completion.php', ['mentor_id' => $idB, 'progress_id' => $progA, 'action' => 'approve'], $hdrB);
    ok('POS-MNT-04', 'Mentor B approves Learner A submission -> 200 completed', $rApp['code'] === 200 && ($rApp['body']['data']['status'] ?? '') === 'completed', $rApp['raw']);

    // Production DB untouched & zero raw token leaks
    $logs = (is_file($outLog) ? file_get_contents($outLog) : '') . (is_file($errLog) ? file_get_contents($errLog) : '');
    $leaked = false;
    foreach ([$tokA, $tokACookie, $tokB, $tokC, $tokRev] as $t) {
        if ($t && str_contains($logs, $t)) $leaked = true;
    }
    ok('SEC-LOG-01', 'Server logs contain zero raw tokens', !$leaked);
    $prodUt = (int) $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
    ok('SEC-ISO-01', 'Production/dev DB `skillsharex` untouched (no user_tokens table)', $prodUt === 0);
} finally {
    $conn->query("DELETE FROM notifications WHERE user_id IN ($idA, $idB, $idC) OR target_id = $courseB");
    $conn->query("DELETE FROM learning_activities WHERE learner_id IN ($idA, $idB, $idC)");
    $conn->query("DELETE FROM learner_skill_progress WHERE learner_id IN ($idA, $idB, $idC)");
    $conn->query("DELETE FROM learning_topic_progress WHERE enrollment_id IN ($enrollA, $enrollSelf)");
    $conn->query("DELETE FROM enrollments WHERE id IN ($enrollA, $enrollSelf)");
    $conn->query("DELETE FROM course_topics WHERE course_id = $courseB");
    $conn->query("DELETE FROM courses WHERE id = $courseB");
    $conn->query("DELETE FROM user_tokens WHERE user_id IN ($idA, $idB, $idC)");
    $conn->query("DELETE FROM users WHERE id IN ($idA, $idB, $idC)");
    $conn->close();

    proc_terminate($proc);
    proc_close($proc);
    @unlink($outLog);
    @unlink($errLog);
}

echo sprintf("\nBATCH 2 LIVE SECURITY SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
