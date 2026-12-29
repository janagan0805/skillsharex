<?php
/**
 * Phase 3 Batch 4 — Live HTTP & DB Security/Regression Suite
 * (Notifications, Reviews/add_review, Feedback, Chatbot — 7 Endpoints).
 * Strictly isolated to `skillsharex_test`. NEVER touches `skillsharex`.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

const TEST_DB = 'skillsharex_test';
const PORT = 18097;
const BASE_URL = 'http://127.0.0.1:18097';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');
$active = $conn->query('SELECT DATABASE()')->fetch_row()[0];
if ($active !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT: active DB is '$active'\n");
    exit(2);
}

// Ensure DDL-only columns/tables exist in skillsharex_test (ZERO rows copied from skillsharex!)
$fc = $conn->query("SHOW COLUMNS FROM `users` LIKE 'fcm_token'");
if ($fc->num_rows === 0) $conn->query("ALTER TABLE `users` ADD COLUMN `fcm_token` VARCHAR(255) NULL DEFAULT NULL");
$fc->free();

$conn->query("
    CREATE TABLE IF NOT EXISTS `feedback` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `user_id` int(11) NULL,
        `subject` varchar(255) NOT NULL,
        `message` text NOT NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `reviews` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `mentor_id` int(11) NOT NULL,
        `reviewer_id` int(11) NOT NULL,
        `session_id` int(11) NULL DEFAULT NULL,
        `course_id` int(11) NULL DEFAULT NULL,
        `rating` decimal(2,1) NOT NULL,
        `comment` text NOT NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');
$outLog = __DIR__ . '/p3_b4_server.log';
$errLog = __DIR__ . '/p3_b4_server.err.log';

$envVars = array_merge($_ENV, [
    'DB_HOST' => '127.0.0.1',
    'DB_USER' => 'root',
    'DB_PASS' => '',
    'DB_NAME' => TEST_DB,
    'CORS_ALLOWED_ORIGINS' => 'http://localhost:5173',
    'GEMINI_API_KEY' => '', // Never burn paid Gemini API during automated security tests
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

function call(string $method, string $path, ?array $body = null, array $headers = []): array
{
    $hdrs = array_merge(['Accept: application/json'], $headers);
    $content = '';
    if ($body !== null) {
        $hdrs[] = 'Content-Type: application/json';
        $content = json_encode($body);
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
$pwHash = password_hash('Batch4Pass!123', PASSWORD_BCRYPT);
$insU = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status, notifications_enabled, fcm_token) VALUES (?, ?, 1, ?, ?, ?, 'online', 1, ?)");
$nA = 'QA User A'; $eA = "p3b4_a_{$sfx}@example.test"; $rA = 'learner'; $pA = '9000004001'; $fA = 'fcm_orig_a';
$insU->bind_param('ssssss', $nA, $eA, $pwHash, $rA, $pA, $fA); $insU->execute(); $idA = (int) $insU->insert_id;
$nB = 'QA Mentor B'; $eB = "p3b4_b_{$sfx}@example.test"; $rB = 'mentor'; $pB = '9000004002'; $fB = 'fcm_orig_b';
$insU->bind_param('ssssss', $nB, $eB, $pwHash, $rB, $pB, $fB); $insU->execute(); $idB = (int) $insU->insert_id;
$insU->close();

// Seed 1 notification each + 1 active course owned by Mentor B (User A enrolled)
$conn->query("INSERT INTO notifications (user_id, title, message, type, event_key, is_read) VALUES ($idA, 'Notif A', 'For A only', 'general', 'p3b4_na_$sfx', 0)");
$notifA = (int) $conn->insert_id;
$conn->query("INSERT INTO notifications (user_id, title, message, type, event_key, is_read) VALUES ($idB, 'Notif B', 'For B only', 'general', 'p3b4_nb_$sfx', 0)");
$notifB = (int) $conn->insert_id;

$conn->query("INSERT INTO courses (user_id, title, category, description, status) VALUES ($idB, 'Review Target Course', 'Testing', 'Desc', 'active')");
$courseB = (int) $conn->insert_id;
$conn->query("INSERT INTO enrollments (user_id, course_id, status) VALUES ($idA, $courseB, 'enrolled')");
$enrollA = (int) $conn->insert_id;

$tokA = issueAuthToken($conn, $idA, 'android', false);
$tokACookie = issueAuthToken($conn, $idA, 'web', false);
$tokB = issueAuthToken($conn, $idB, 'android', false);
$tokRev = issueAuthToken($conn, $idA, 'android', false);
revokeCurrentToken($conn, $tokRev);

$hdrA = ["Authorization: Bearer $tokA"];
$hdrB = ["Authorization: Bearer $tokB"];
$ckA  = ["Cookie: ssx_session=$tokACookie"];
$csrf = ['X-Requested-With: SkillShareXWeb', 'Origin: http://localhost:5173'];

try {
    // 1. NEG-AUTH-01: Unauthenticated -> 401 on ALL 7 Batch 4 endpoints
    $mandatory7 = [
        ['GET', "/api/notifications/get_notifications.php?user_id=$idA", null],
        ['POST', '/api/notifications/mark_read.php', ['user_id' => $idA, 'notification_id' => $notifA]],
        ['POST', '/api/notifications/register_token.php', ['user_id' => $idA, 'fcm_token' => 'spoof']],
        ['POST', '/api/notifications/update_preference.php', ['user_id' => $idA, 'enabled' => 0]],
        ['POST', '/api/reviews/add_review.php', ['mentor_id' => $idB, 'reviewer_id' => $idA, 'rating' => 5, 'comment' => 'great']],
        ['POST', '/api/feedback/submit_feedback.php', ['user_id' => $idA, 'subject' => 'Hi', 'message' => 'Test']],
        ['POST', '/api/chatbot/chat.php', ['message' => 'hello', 'user_id' => $idA]],
    ];
    foreach ($mandatory7 as [$m, $p, $b]) {
        $r = call($m, $p, $b);
        ok('NEG-AUTH-01', "No token $m $p -> 401", $r['code'] === 401, "code={$r['code']}");
    }

    // 2. Revoked & invalid tokens -> 401
    ok('NEG-AUTH-04', 'Revoked token on chatbot/chat -> 401', call('POST', '/api/chatbot/chat.php', ['message' => 'hi'], ["Authorization: Bearer $tokRev"])['code'] === 401);
    $fake = bin2hex(random_bytes(32));
    ok('NEG-AUTH-02', 'Forged token on get_notifications -> 401', call('GET', "/api/notifications/get_notifications.php?user_id=$idA", null, ["Authorization: Bearer $fake"])['code'] === 401);

    // 3. NEG-METH-01: GET on all 6 mutating endpoints -> 405
    foreach ([
        '/api/notifications/mark_read.php', '/api/notifications/register_token.php',
        '/api/notifications/update_preference.php', '/api/reviews/add_review.php',
        '/api/feedback/submit_feedback.php', '/api/chatbot/chat.php',
    ] as $ep) {
        ok('NEG-METH-01', "GET $ep -> 405", call('GET', $ep, null, $hdrA)['code'] === 405);
    }

    // 4. NEG-CSRF: Cookie mutations missing/bad CSRF -> 403
    ok('NEG-CSRF-01', 'Cookie mark_read missing X-Requested-With -> 403', call('POST', '/api/notifications/mark_read.php', ['notification_id' => $notifA], $ckA)['code'] === 403);
    ok('NEG-CSRF-02', 'Cookie submit_feedback wrong X-Requested-With -> 403', call('POST', '/api/feedback/submit_feedback.php', ['subject' => 'S', 'message' => 'M'], array_merge($ckA, ['X-Requested-With: bad']))['code'] === 403);
    ok('NEG-CSRF-03', 'Cookie chatbot/chat missing X-Requested-With -> 403', call('POST', '/api/chatbot/chat.php', ['message' => 'hi'], $ckA)['code'] === 403);

    // 5. NEG-BOLA: Cross-user attacks -> 403 (and DB unchanged!)
    ok('NEG-BOLA-N01', 'User A reads User B notifications -> 403', call('GET', "/api/notifications/get_notifications.php?user_id=$idB", null, $hdrA)['code'] === 403);
    ok('NEG-BOLA-N02', 'User A marks User B notification read -> 403', call('POST', '/api/notifications/mark_read.php', ['notification_id' => $notifB], $hdrA)['code'] === 403);
    ok('NEG-BOLA-N02DB', 'User B notification stays unread', (int) $conn->query("SELECT is_read FROM notifications WHERE id=$notifB")->fetch_row()[0] === 0);
    ok('NEG-BOLA-N03', 'User A registers FCM token for User B -> 403', call('POST', '/api/notifications/register_token.php', ['user_id' => $idB, 'fcm_token' => 'hijack'], $hdrA)['code'] === 403);
    ok('NEG-BOLA-N03DB', 'User B fcm_token unchanged', $conn->query("SELECT fcm_token FROM users WHERE id=$idB")->fetch_row()[0] === 'fcm_orig_b');
    ok('NEG-BOLA-N04', 'User A changes User B notification pref -> 403', call('POST', '/api/notifications/update_preference.php', ['user_id' => $idB, 'enabled' => 0], $hdrA)['code'] === 403);
    ok('NEG-BOLA-N04DB', 'User B notifications_enabled stays 1', (int) $conn->query("SELECT notifications_enabled FROM users WHERE id=$idB")->fetch_row()[0] === 1);
    ok('NEG-BOLA-RV1', 'User A posts review spoofing reviewer_id=B -> 403', call('POST', '/api/reviews/add_review.php', ['mentor_id' => $idB, 'reviewer_id' => $idB, 'course_id' => $courseB, 'rating' => 5, 'comment' => 'spoof'], $hdrA)['code'] === 403);
    ok('NEG-BOLA-RV2', 'Mentor B self-reviews -> 403', call('POST', '/api/reviews/add_review.php', ['mentor_id' => $idB, 'reviewer_id' => $idB, 'rating' => 5, 'comment' => 'self'], $hdrB)['code'] === 403);
    ok('NEG-BOLA-FB1', 'User A submits feedback spoofing user_id=B -> 403', call('POST', '/api/feedback/submit_feedback.php', ['user_id' => $idB, 'subject' => 'Spoof', 'message' => 'Spoof'], $hdrA)['code'] === 403);
    ok('NEG-BOLA-AI1', 'User A calls chatbot spoofing user_id=B -> 403', call('POST', '/api/chatbot/chat.php', ['message' => 'hello', 'user_id' => $idB], $hdrA)['code'] === 403);

    // 6. Positive workflows (Bearer + Web cookie+CSRF)
    $rNotifs = call('GET', "/api/notifications/get_notifications.php?user_id=$idA", null, $hdrA);
    ok('POS-NOTIF-01', 'User A reads ONLY own notifications -> 200', $rNotifs['code'] === 200 && count($rNotifs['body']['data'] ?? []) === 1 && ($rNotifs['body']['data'][0]['id'] ?? 0) === $notifA);
    ok('POS-NOTIF-02', 'User A marks own notification read (Web cookie+CSRF) -> 200', call('POST', '/api/notifications/mark_read.php', ['notification_id' => $notifA], array_merge($ckA, $csrf))['code'] === 200 && (int) $conn->query("SELECT is_read FROM notifications WHERE id=$notifA")->fetch_row()[0] === 1);
    ok('POS-NOTIF-03', 'User A registers own FCM token (Bearer) -> 200', call('POST', '/api/notifications/register_token.php', ['user_id' => $idA, 'fcm_token' => 'fcm_new_a'], $hdrA)['code'] === 200);
    ok('POS-NOTIF-04', 'User A updates own notification pref (Web cookie+CSRF) -> 200', call('POST', '/api/notifications/update_preference.php', ['enabled' => 0], array_merge($ckA, $csrf))['code'] === 200);
    $rRev = call('POST', '/api/reviews/add_review.php', ['mentor_id' => $idB, 'reviewer_id' => $idA, 'course_id' => $courseB, 'rating' => 5, 'comment' => 'Great mentor QA!'], $hdrA);
    ok('POS-REV-01', 'User A submits valid review for Mentor B -> 200', $rRev['code'] === 200 && ($rRev['body']['success'] ?? false) === true, $rRev['raw']);
    $rFb = call('POST', '/api/feedback/submit_feedback.php', ['subject' => 'QA Feedback', 'message' => 'Looks great!'], array_merge($ckA, $csrf));
    ok('POS-FB-01', 'User A submits feedback (Web cookie+CSRF) -> 200', $rFb['code'] === 200 && ($rFb['body']['success'] ?? false) === true);

    // Chatbot input size guard & safe response (GEMINI_API_KEY empty in test env)
    $rBig = call('POST', '/api/chatbot/chat.php', ['message' => str_repeat('a', 1005)], $hdrA);
    ok('NEG-AI-LEN', 'Chatbot rejects >1000 char message -> 400', $rBig['code'] === 400);
    $rChat = call('POST', '/api/chatbot/chat.php', ['message' => 'Suggest mentors'], $hdrA);
    ok('POS-AI-01', 'Authenticated chatbot passes auth and returns clean JSON without leaking keys', is_array($rChat['body']) && !str_contains($rChat['raw'], 'AIza') && !str_contains($rChat['raw'], 'Fatal error'), "code={$rChat['code']}");

    // 7. Zero raw token leaks + production DB untouched
    $logs = (is_file($outLog) ? file_get_contents($outLog) : '') . (is_file($errLog) ? file_get_contents($errLog) : '');
    $leaked = false;
    foreach ([$tokA, $tokACookie, $tokB, $tokRev] as $t) {
        if ($t && str_contains($logs, $t)) $leaked = true;
    }
    ok('SEC-LOG-01', 'Server logs contain zero raw tokens', !$leaked);
    $prodUt = (int) $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
    ok('SEC-ISO-01', 'Production/dev DB `skillsharex` untouched (no user_tokens table)', $prodUt === 0);
} finally {
    $conn->query("DELETE FROM reviews WHERE reviewer_id IN ($idA, $idB) OR mentor_id IN ($idA, $idB)");
    $conn->query("DELETE FROM feedback WHERE user_id IN ($idA, $idB)");
    $conn->query("DELETE FROM notifications WHERE user_id IN ($idA, $idB)");
    $conn->query("DELETE FROM enrollments WHERE id = $enrollA");
    $conn->query("DELETE FROM courses WHERE id = $courseB");
    $conn->query("DELETE FROM user_tokens WHERE user_id IN ($idA, $idB)");
    $conn->query("DELETE FROM users WHERE id IN ($idA, $idB)");
    $conn->close();

    proc_terminate($proc);
    proc_close($proc);
    @unlink($outLog);
    @unlink($errLog);
}

echo sprintf("\nBATCH 4 LIVE SECURITY SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
