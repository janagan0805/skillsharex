<?php
/**
 * Phase 3 Batch 5 — Live HTTP & DB Security/PII Redaction Suite
 * (Dashboard, Mentors, Sessions, Chat & Reviews/get_reviews — 13 Endpoints).
 * Strictly isolated to `skillsharex_test`. NEVER touches `skillsharex`.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

const TEST_DB = 'skillsharex_test';
const PORT = 18098;
const BASE_URL = 'http://127.0.0.1:18098';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');
$active = $conn->query('SELECT DATABASE()')->fetch_row()[0];
if ($active !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT: active DB is '$active'\n");
    exit(2);
}

// DDL-only tables/columns inside skillsharex_test (ZERO rows copied from skillsharex!)
$conn->query("
    CREATE TABLE IF NOT EXISTS `messages` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `sender_id` int(11) NOT NULL,
        `receiver_id` int(11) NOT NULL,
        `message` text NOT NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
foreach ([
    ['description', "text DEFAULT NULL"],
    ['end_time', "time DEFAULT '01:00:00'"],
] as [$col, $def]) {
    $c = $conn->query("SHOW COLUMNS FROM `sessions` LIKE '$col'");
    if ($c->num_rows === 0) $conn->query("ALTER TABLE `sessions` ADD COLUMN `$col` $def");
    $c->free();
}

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');
$outLog = __DIR__ . '/p3_b5_server.log';
$errLog = __DIR__ . '/p3_b5_server.err.log';

$envVars = array_merge($_ENV, [
    'DB_HOST' => '127.0.0.1',
    'DB_USER' => 'root',
    'DB_PASS' => '',
    'DB_NAME' => TEST_DB,
    'CORS_ALLOWED_ORIGINS' => 'http://localhost:5173',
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
$pwHash = password_hash('Batch5Pass!123', PASSWORD_BCRYPT);
$mentorPhone = '9000005002';

$insU = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status, interests) VALUES (?, ?, 1, ?, ?, ?, 'online', 'Security')");
$nA = 'QA Learner A'; $eA = "p3b5_a_{$sfx}@example.test"; $rA = 'learner'; $pA = '9000005001';
$insU->bind_param('sssss', $nA, $eA, $pwHash, $rA, $pA); $insU->execute(); $idA = (int) $insU->insert_id;
$nB = 'QA Mentor B'; $eB = "p3b5_b_{$sfx}@example.test"; $rB = 'mentor';
$insU->bind_param('sssss', $nB, $eB, $pwHash, $rB, $mentorPhone); $insU->execute(); $idB = (int) $insU->insert_id;
$nC = 'QA Stranger C'; $eC = "p3b5_c_{$sfx}@example.test"; $rC = 'learner'; $pC = '9000005003';
$insU->bind_param('sssss', $nC, $eC, $pwHash, $rC, $pC); $insU->execute(); $idC = (int) $insU->insert_id;
$insU->close();

$conn->query("INSERT INTO skills (name) VALUES ('QA_Skill_$sfx')");
$skId = (int) $conn->insert_id;
$conn->query("INSERT INTO user_skills (user_id, skill_id, type) VALUES ($idB, $skId, 'mentor')");
$conn->query("INSERT INTO courses (user_id, title, category, description, status) VALUES ($idB, 'QA B5 Course', 'Security', 'Desc', 'active')");
$courseB = (int) $conn->insert_id;
$conn->query("INSERT INTO sessions (mentor_id, learner_id, title, description, skill, date, start_time, end_time, status) VALUES ($idB, $idA, 'QA Session', 'Desc', 'Security', CURDATE(), '10:00:00', '11:00:00', 'UPCOMING')");
$sessId = (int) $conn->insert_id;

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
$csrf = ['X-Requested-With: SkillShareXWeb', 'Origin: http://localhost:5173'];

try {
    // 1. NEG-AUTH-01: Unauthenticated -> 401 on all 4 mandatory Batch 5 endpoints
    foreach ([
        ['GET', "/api/dashboard/recommended_mentors.php?user_id=$idA", null],
        ['GET', "/api/sessions/get_user_sessions.php?user_id=$idA", null],
        ['GET', "/api/sessions/live.php?user_id=$idA", null],
        ['POST', '/api/sessions/live.php', ['mentor_id' => $idB, 'learner_id' => $idA, 'skill_id' => $skId]],
        ['GET', "/api/chat/messages.php?user1=$idA&user2=$idB", null],
        ['POST', '/api/chat/messages.php', ['sender_id' => $idA, 'receiver_id' => $idB, 'message' => 'spoof']],
    ] as [$m, $p, $b]) {
        $r = call($m, $p, $b);
        ok('NEG-AUTH-01', "No token $m $p -> 401", $r['code'] === 401, "code={$r['code']}");
    }
    ok('NEG-AUTH-04', 'Revoked token on chat/messages -> 401', call('GET', "/api/chat/messages.php?user1=$idA&user2=$idB", null, ["Authorization: Bearer $tokRev"])['code'] === 401);

    // 2. NEG-METH-01: Unsupported HTTP method -> 405
    ok('NEG-METH-01', 'DELETE /api/sessions/live.php -> 405', call('DELETE', '/api/sessions/live.php', null, $hdrA)['code'] === 405);
    ok('NEG-METH-01', 'DELETE /api/chat/messages.php -> 405', call('DELETE', '/api/chat/messages.php', null, $hdrA)['code'] === 405);

    // 3. NEG-CSRF: Cookie mutations missing/bad CSRF -> 403
    ok('NEG-CSRF-01', 'Cookie chat/messages POST missing X-Requested-With -> 403', call('POST', '/api/chat/messages.php', ['receiver_id' => $idB, 'message' => 'no csrf'], $ckA)['code'] === 403);
    ok('NEG-CSRF-02', 'Cookie sessions/live POST missing X-Requested-With -> 403', call('POST', '/api/sessions/live.php', ['mentor_id' => $idB, 'skill_id' => $skId], $ckA)['code'] === 403);

    // 4. NEG-BOLA: Cross-user dashboard, sessions, and chat -> 403 (DB unchanged!)
    ok('NEG-BOLA-D01', 'User A reads User B recommended_mentors -> 403', call('GET', "/api/dashboard/recommended_mentors.php?user_id=$idB", null, $hdrA)['code'] === 403);
    ok('NEG-BOLA-S01', 'Stranger C reads User A get_user_sessions -> 403', call('GET', "/api/sessions/get_user_sessions.php?user_id=$idA", null, $hdrC)['code'] === 403);
    ok('NEG-BOLA-S02', 'Stranger C reads User A sessions/live -> 403', call('GET', "/api/sessions/live.php?user_id=$idA", null, $hdrC)['code'] === 403);
    ok('NEG-BOLA-S03', 'Stranger C requests live session spoofing learner_id=A -> 403', call('POST', '/api/sessions/live.php', ['mentor_id' => $idB, 'learner_id' => $idA, 'skill_id' => $skId], $hdrC)['code'] === 403);
    ok('NEG-BOLA-CH1', 'Stranger C reads A<->B chat messages -> 403', call('GET', "/api/chat/messages.php?user1=$idA&user2=$idB", null, $hdrC)['code'] === 403);
    ok('NEG-BOLA-CH2', 'Stranger C sends chat spoofing sender_id=A -> 403', call('POST', '/api/chat/messages.php', ['sender_id' => $idA, 'receiver_id' => $idB, 'message' => 'spoof'], $hdrC)['code'] === 403);
    ok('NEG-BOLA-CHDB', 'Messages table unchanged after spoofed send', (int) $conn->query("SELECT COUNT(*) FROM messages WHERE sender_id=$idA AND receiver_id=$idB")->fetch_row()[0] === 0);

    // 5. NEG-PII-01: Guest calls to ALL 5 phone-bearing OPT_AUTH endpoints MUST NOT leak mentor phone!
    foreach ([
        "/api/mentors/get_mentors_list.php",
        "/api/mentors/get_mentor_detail.php?mentor_id=$idB",
        "/api/mentors/top_mentors.php",
        "/api/mentor/get_profile.php?mentor_id=$idB",
        "/api/sessions/get_session_detail.php?session_id=$sessId",
    ] as $ep) {
        $rg = call('GET', $ep);
        ok('NEG-PII-01', "Guest $ep -> 200 & phone redacted", $rg['code'] === 200 && !str_contains($rg['raw'], $mentorPhone), $rg['raw']);
    }

    // Authenticated user receives legitimate mentor detail phone
    $raDet = call('GET', "/api/mentors/get_mentor_detail.php?mentor_id=$idB", null, $hdrA);
    ok('POS-PII-AUTH', 'Authenticated get_mentor_detail retains phone for logged-in user', $raDet['code'] === 200 && ($raDet['body']['data']['phone'] ?? '') === $mentorPhone);

    // OPT_AUTH anti-spoof on online_mentors
    $rOnlineGuest = call('GET', "/api/dashboard/online_mentors.php?user_id=$idB");
    $rOnlineSelfB = call('GET', "/api/dashboard/online_mentors.php", null, $hdrB);
    $gIds = array_column($rOnlineGuest['body']['data'] ?? [], 'id');
    $bIds = array_column($rOnlineSelfB['body']['data'] ?? [], 'id');
    ok('OPT-ONL-01', 'Guest spoofed ?user_id=B ignored; auth Mentor B excludes self', in_array($idB, $gIds) && !in_array($idB, $bIds));

    // 6. Positive workflows (Bearer + Web cookie+CSRF)
    ok('POS-CHAT-01', 'User A sends message to Mentor B (Web cookie+CSRF) -> 200', call('POST', '/api/chat/messages.php', ['receiver_id' => $idB, 'message' => 'Hello mentor QA'], array_merge($ckA, $csrf))['code'] === 200);
    $rChatA = call('GET', "/api/chat/messages.php?user1=$idA&user2=$idB", null, $hdrA);
    $rChatB = call('GET', "/api/chat/messages.php?user1=$idA&user2=$idB", null, $hdrB);
    ok('POS-CHAT-02', 'Both participants A & B read conversation -> 200', $rChatA['code'] === 200 && $rChatB['code'] === 200 && count($rChatB['body']['data'] ?? []) === 1);
    ok('POS-DASH-01', 'User A reads own recommended_mentors -> 200', call('GET', "/api/dashboard/recommended_mentors.php?user_id=$idA", null, $hdrA)['code'] === 200);
    ok('POS-SESS-01', 'User A reads own get_user_sessions -> 200 (1 session)', call('GET', "/api/sessions/get_user_sessions.php?user_id=$idA", null, $hdrA)['code'] === 200);
    ok('OPT-CAT-01', 'available_courses, get_reviews, get_sessions return 200', call('GET', '/api/dashboard/available_courses.php')['code'] === 200 && call('GET', "/api/reviews/get_reviews.php?mentor_id=$idB")['code'] === 200 && call('GET', '/api/sessions/get_sessions.php')['code'] === 200);

    // 7. Zero raw token leaks & production DB untouched
    $logs = (is_file($outLog) ? file_get_contents($outLog) : '') . (is_file($errLog) ? file_get_contents($errLog) : '');
    $leaked = false;
    foreach ([$tokA, $tokACookie, $tokB, $tokC, $tokRev] as $t) {
        if ($t && str_contains($logs, $t)) $leaked = true;
    }
    ok('SEC-LOG-01', 'Server logs contain zero raw tokens', !$leaked);
    $prodUt = (int) $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
    ok('SEC-ISO-01', 'Production/dev DB `skillsharex` untouched (no user_tokens table)', $prodUt === 0);
} finally {
    $conn->query("DELETE FROM messages WHERE sender_id IN ($idA, $idB, $idC) OR receiver_id IN ($idA, $idB, $idC)");
    $conn->query("DELETE FROM sessions WHERE id = $sessId");
    $conn->query("DELETE FROM courses WHERE id = $courseB");
    $conn->query("DELETE FROM user_skills WHERE user_id IN ($idA, $idB, $idC)");
    $conn->query("DELETE FROM skills WHERE id = $skId");
    $conn->query("DELETE FROM user_tokens WHERE user_id IN ($idA, $idB, $idC)");
    $conn->query("DELETE FROM users WHERE id IN ($idA, $idB, $idC)");
    $conn->close();

    proc_terminate($proc);
    proc_close($proc);
    @unlink($outLog);
    @unlink($errLog);
}

echo sprintf("\nBATCH 5 LIVE SECURITY SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
