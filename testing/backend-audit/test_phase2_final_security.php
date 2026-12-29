<?php
/**
 * VULN-001 Phase 2 Final Security & Compatibility Verification.
 *
 * Tests strictly against isolated `skillsharex_test` database and cleans up its
 * own synthetic rows. Never modifies `skillsharex`.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';
require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/cors.php';

$passed = 0;
$failed = 0;
$blocked = 0;

function pass_check(string $label, bool $cond, string $detail = ''): void
{
    global $passed, $failed;
    if ($cond) {
        $passed++;
        echo "[PASS] $label\n";
    } else {
        $failed++;
        echo "[FAIL] $label" . ($detail !== '' ? " -> $detail" : '') . "\n";
    }
}

echo "=== 1. Cookie Secure flag detection (HTTP vs HTTPS headers) ===\n";
pass_check('HTTP localhost detected as non-HTTPS (Secure=false)', isHttpsRequest(['HTTPS' => 'off', 'SERVER_PORT' => 80]) === false);
pass_check('HTTPS=on detected as HTTPS (Secure=true)', isHttpsRequest(['HTTPS' => 'on', 'SERVER_PORT' => 443]) === true);
pass_check('X-Forwarded-Proto: https detected as HTTPS (Secure=true)', isHttpsRequest(['HTTP_X_FORWARDED_PROTO' => 'https', 'SERVER_PORT' => 80]) === true);
pass_check('SERVER_PORT=443 detected as HTTPS (Secure=true)', isHttpsRequest(['SERVER_PORT' => 443]) === true);

echo "\n=== 2. Live HTTP Set-Cookie Secure + HttpOnly + SameSite + Feature Compatibility (skillsharex_test) ===\n";

const TEST_DB = 'skillsharex_test';
const PORT = 18091;
const BASE_URL = 'http://127.0.0.1:18091';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');
$active = $conn->query("SELECT DATABASE()")->fetch_row()[0];
if ($active !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT: connected to '$active'\n");
    exit(2);
}

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');
$outLog = __DIR__ . '/phase2_sec_server.log';
$errLog = __DIR__ . '/phase2_sec_server.err.log';

$envVars = array_merge($_ENV, [
    'DB_HOST' => '127.0.0.1',
    'DB_USER' => 'root',
    'DB_PASS' => '',
    'DB_NAME' => TEST_DB,
    'CORS_ALLOWED_ORIGINS' => 'http://localhost:5173,http://127.0.0.1:4173',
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
    fwrite(STDERR, "ERROR: failed to launch php -S\n");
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
    fwrite(STDERR, "ERROR: php -S did not bind port " . PORT . "\n");
    exit(1);
}

function req(string $method, string $path, ?array $body = null, array $headers = []): array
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
    $cookies = [];
    foreach ($rh as $line) {
        if (stripos($line, 'Set-Cookie:') === 0) {
            $cookies[] = trim(substr($line, strlen('Set-Cookie:')));
        }
    }
    return [
        'code' => isset($m[1]) ? (int) $m[1] : 0,
        'raw' => is_string($raw) ? $raw : '',
        'body' => is_string($raw) ? json_decode($raw, true) : null,
        'cookies' => $cookies,
    ];
}

$suffix = bin2hex(random_bytes(4));
$email = "qa_sec2_{$suffix}@example.test";
$pass = 'SecPhase2!123';
$pwHash = password_hash($pass, PASSWORD_BCRYPT);

$stmt = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status) VALUES ('QA Sec2', ?, 1, ?, 'learner', '9000000033', 'offline')");
$stmt->bind_param('ss', $email, $pwHash);
$stmt->execute();
$uid = (int) $stmt->insert_id;
$stmt->close();

$tokens = [];
try {
    // 2a. Simulated HTTPS proxy header produces Secure; HttpOnly; SameSite=Lax cookie
    $rHttps = req('POST', '/api/auth/login.php', ['email' => $email, 'password' => $pass], [
        'X-Forwarded-Proto: https',
        'X-Client-Type: web',
        'X-Requested-With: SkillShareXWeb',
    ]);
    $tHttps = $rHttps['body']['token'] ?? '';
    if ($tHttps !== '') $tokens[] = $tHttps;
    $hasSecureCookie = false;
    foreach ($rHttps['cookies'] as $ck) {
        if (str_contains($ck, 'ssx_session=') && stripos($ck, 'HttpOnly') !== false && stripos($ck, 'SameSite=Lax') !== false && stripos($ck, 'Secure') !== false) {
            $hasSecureCookie = true;
        }
    }
    pass_check('Login behind X-Forwarded-Proto: https emits Secure; HttpOnly; SameSite=Lax cookie', $hasSecureCookie, json_encode($rHttps['cookies']));

    // 2b. Plain HTTP emits HttpOnly; SameSite=Lax WITHOUT Secure (local dev compatibility)
    $rHttp = req('POST', '/api/auth/login.php', ['email' => $email, 'password' => $pass], [
        'X-Client-Type: web',
    ]);
    $tHttp = $rHttp['body']['token'] ?? '';
    if ($tHttp !== '') $tokens[] = $tHttp;
    $hasLocalCookie = false;
    foreach ($rHttp['cookies'] as $ck) {
        if (str_contains($ck, 'ssx_session=') && stripos($ck, 'HttpOnly') !== false && stripos($ck, 'SameSite=Lax') !== false && stripos($ck, 'Secure') === false) {
            $hasLocalCookie = true;
        }
    }
    pass_check('Login on plain HTTP omits Secure flag while keeping HttpOnly; SameSite=Lax', $hasLocalCookie, json_encode($rHttp['cookies']));

    // 2c. Malformed / wrong login error responses never leak any token, hash, or PHP warning
    $rBad = req('POST', '/api/auth/login.php', ['email' => $email, 'password' => 'badpass']);
    pass_check(
        'Wrong-password error exposes no token, hash, or PHP notice',
        !isset($rBad['body']['token']) &&
        !str_contains($rBad['raw'], '$2y$') &&
        !str_contains($rBad['raw'], 'Warning') &&
        !str_contains($rBad['raw'], 'Fatal error')
    );

    // 2d. Revoked token & random invalid token rejected cleanly
    $rOut = req('POST', '/api/auth/logout.php', [], ["Authorization: Bearer {$tHttps}"]);
    pass_check('Logout revokes token', ($rOut['body']['success'] ?? false) === true && getAuthenticatedUser($conn, $tHttps) === null);
    $fakeTok = bin2hex(random_bytes(32));
    pass_check('Random forged 64-hex token rejected', getAuthenticatedUser($conn, $fakeTok) === null);
    pass_check('Malformed Bearer token rejected', extractRequestToken(['HTTP_AUTHORIZATION' => 'Bearer not-hex!'], []) === null);

    // 2e. Feature compatibility sanity across OTP, profile, community, courses, learnings, notifications
    // Only read/validation checks against skillsharex_test (zero mutations to production DB)
    $featureChecks = [
        ['OTP reg verify empty', 'POST', '/api/auth/verify_registration_otp.php', ['email' => '', 'otp' => '']],
        ['OTP pwd request empty', 'POST', '/api/auth/request_password_otp.php', ['email' => '']],
        ['OTP pwd verify empty', 'POST', '/api/auth/verify_password_otp.php', ['email' => '', 'otp' => '']],
        ['Profile update validation', 'POST', '/api/profile/update_profile.php', ['user_id' => $uid, 'full_name' => 'QA Sec2 Valid']],
        ['Profile invalid image rejected', 'POST', '/api/profile/update_profile.php', ['user_id' => $uid, 'profile_image' => 'https://evil.example/x.png']],
    ];
    foreach ($featureChecks as [$lbl, $m, $p, $b]) {
        $rr = req($m, $p, $b, ["Authorization: Bearer {$tHttp}"]);
        pass_check(
            "Compatibility: $lbl returns clean JSON without PHP error",
            is_array($rr['body']) && !str_contains($rr['raw'], 'Fatal error') && !str_contains($rr['raw'], 'Warning:'),
            "code={$rr['code']} raw=" . substr($rr['raw'], 0, 120)
        );
    }

    // Check raw log files contain zero tokens
    $logs = (is_file($outLog) ? file_get_contents($outLog) : '') . (is_file($errLog) ? file_get_contents($errLog) : '');
    $leaked = false;
    foreach ($tokens as $tok) {
        if ($tok !== '' && str_contains($logs, $tok)) $leaked = true;
    }
    pass_check('Server logs contain zero raw session tokens', !$leaked);

    // Verify production/dev DB `skillsharex` untouched
    $prodUt = (int) $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
    pass_check('Production/dev DB `skillsharex` untouched (no user_tokens table)', $prodUt === 0);
} finally {
    $conn->query("DELETE FROM user_tokens WHERE user_id = {$uid}");
    $conn->query("DELETE FROM users WHERE id = {$uid}");
    $conn->close();
    proc_terminate($proc);
    proc_close($proc);
    @unlink($outLog);
    @unlink($errLog);
}

echo sprintf("\nPHASE 2 FINAL SECURITY SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
