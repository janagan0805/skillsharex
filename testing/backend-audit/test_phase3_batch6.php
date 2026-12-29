<?php
/**
 * Phase 3 Batch 6 — Legacy Endpoint Retirement Verification Suite (6 Endpoints).
 * Confirms all 6 retired files ALWAYS return HTTP 410 Gone JSON with zero DB queries,
 * zero auth/method bypasses, zero leaks, and verified replacements continue working.
 * Strictly isolated to `skillsharex_test`. NEVER touches `skillsharex`.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

const TEST_DB = 'skillsharex_test';
const PORT = 18099;
const BASE_URL = 'http://127.0.0.1:18099';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');
$active = $conn->query('SELECT DATABASE()')->fetch_row()[0];
if ($active !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT: active DB is '$active'\n");
    exit(2);
}

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');
$outLog = __DIR__ . '/p3_b6_server.log';
$errLog = __DIR__ . '/p3_b6_server.err.log';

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
    $ct = '';
    foreach ($rh as $line) {
        if (stripos($line, 'Content-Type:') === 0) {
            $ct = trim(substr($line, strlen('Content-Type:')));
            break;
        }
    }
    return [
        'code' => isset($m[1]) ? (int) $m[1] : 0,
        'content_type' => $ct,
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
$pwHash = password_hash('Batch6Pass!123', PASSWORD_BCRYPT);
$insU = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status) VALUES (?, ?, 1, ?, 'learner', '9000006001', 'online')");
$nA = 'QA Retire A'; $eA = "p3b6_a_{$sfx}@example.test";
$insU->bind_param('sss', $nA, $eA, $pwHash); $insU->execute(); $idA = (int) $insU->insert_id;
$insU->close();

$tokValid = issueAuthToken($conn, $idA, 'android', false);
$tokCookie = issueAuthToken($conn, $idA, 'web', false);
$tokRev = issueAuthToken($conn, $idA, 'android', false);
revokeCurrentToken($conn, $tokRev);

$retiredEndpoints = [
    '/api/auth/get_courses.php' => 'api/dashboard/available_courses.php',
    '/api/community/get_posts.php' => 'api/community/feed.php',
    '/api/community/get_comments.php' => 'api/community/get_post_details.php',
    '/api/community/post.php' => 'api/community/create_post.php',
    '/api/sessions/detail.php' => 'api/sessions/get_session_detail.php',
    '/api/sessions/list.php' => 'api/sessions/get_sessions.php',
];

$forbiddenSubstrings = ['SELECT ', 'INSERT ', 'mysqli', 'SQLSTATE', 'D:\\', '/var/', 'C:\\', 'Stack trace', 'Fatal error', 'Warning:', 'Notice:', $tokValid, $tokCookie, $tokRev];

try {
    // 1. Static check: zero DB/config includes or queries in all 6 retired files
    foreach (array_keys($retiredEndpoints) as $rel) {
        $src = file_get_contents($backendRoot . str_replace('/', DIRECTORY_SEPARATOR, $rel));
        $noDb = is_string($src)
            && stripos($src, 'require') === false
            && stripos($src, 'include') === false
            && stripos($src, '$conn') === false
            && stripos($src, 'mysqli') === false
            && stripos($src, 'SELECT ') === false
            && stripos($src, 'INSERT ') === false;
        ok('RET-STATIC', "No DB/require/query logic in $rel", $noDb);
    }

    // 2. Runtime checks across all 6 retired endpoints (6 auth/method scenarios each = 36 checks + shape checks)
    foreach ($retiredEndpoints as $ep => $expectedReplacement) {
        $scenarios = [
            ['GET unauth', 'GET', null, []],
            ['POST unauth', 'POST', ['user_id' => $idA, 'description' => 'legacy'], []],
            ['GET invalid Bearer', 'GET', null, ['Authorization: Bearer ' . str_repeat('a', 64)]],
            ['GET revoked Bearer', 'GET', null, ["Authorization: Bearer $tokRev"]],
            ['POST valid Bearer', 'POST', ['user_id' => $idA], ["Authorization: Bearer $tokValid"]],
            ['GET cookie auth', 'GET', null, ["Cookie: ssx_session=$tokCookie"]],
            ['DELETE unsupported method', 'DELETE', null, []],
            ['PUT unsupported method', 'PUT', ['x' => 1], []],
        ];
        $allValid = true;
        $detail = '';
        foreach ($scenarios as [$label, $method, $body, $hdrs]) {
            $r = call($method, $ep, $body, $hdrs);
            $leak = false;
            foreach ($forbiddenSubstrings as $bad) {
                if (stripos($r['raw'], $bad) !== false) {
                    $leak = true;
                    break;
                }
            }
            $goodShape = $r['code'] === 410
                && stripos($r['content_type'], 'application/json') !== false
                && is_array($r['body'])
                && ($r['body']['status'] ?? null) === false
                && ($r['body']['error'] ?? null) === 'endpoint_retired'
                && ($r['body']['replacement'] ?? null) === $expectedReplacement
                && !$leak;
            if (!$goodShape) {
                $allValid = false;
                $detail = "$label -> code={$r['code']} ct={$r['content_type']} raw={$r['raw']}";
                break;
            }
        }
        ok('NEG-RET-410', "$ep -> always 410 JSON (8 method/auth matrix cases, zero leaks)", $allValid, $detail);
    }

    // 3. Supported replacement endpoints stay reachable (smoke check)
    ok('POS-REP-01', 'api/dashboard/available_courses.php -> 200', call('GET', '/api/dashboard/available_courses.php')['code'] === 200);
    ok('POS-REP-02', 'api/community/feed.php -> 200', call('GET', '/api/community/feed.php')['code'] === 200);
    ok('POS-REP-03', 'api/sessions/get_sessions.php -> 200', call('GET', '/api/sessions/get_sessions.php')['code'] === 200);
    ok('POS-REP-04', 'api/community/create_post.php unauth -> 401 (enforced replacement)', call('POST', '/api/community/create_post.php', ['content' => 'x'])['code'] === 401);
    ok('POS-REP-05', 'api/sessions/get_user_sessions.php unauth -> 401 (enforced replacement)', call('GET', "/api/sessions/get_user_sessions.php?user_id=$idA")['code'] === 401);

    // 4. Zero raw token leaks & production DB untouched
    $logs = (is_file($outLog) ? file_get_contents($outLog) : '') . (is_file($errLog) ? file_get_contents($errLog) : '');
    $leaked = false;
    foreach ([$tokValid, $tokCookie, $tokRev] as $t) {
        if ($t && str_contains($logs, $t)) $leaked = true;
    }
    ok('SEC-LOG-01', 'Server logs contain zero raw tokens', !$leaked);
    $prodUt = (int) $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
    ok('SEC-ISO-01', 'Production/dev DB `skillsharex` untouched (no user_tokens table)', $prodUt === 0);
} finally {
    $conn->query("DELETE FROM user_tokens WHERE user_id = $idA");
    $conn->query("DELETE FROM users WHERE id = $idA");
    $conn->close();

    proc_terminate($proc);
    proc_close($proc);
    @unlink($outLog);
    @unlink($errLog);
}

echo sprintf("\nBATCH 6 RETIREMENT SECURITY SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);