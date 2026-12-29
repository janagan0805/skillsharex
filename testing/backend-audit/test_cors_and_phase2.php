<?php
/**
 * VULN-001 Phase 2 — Backend CORS, Token Transport (Cookie + Bearer),
 * Logout Revocation, Re-login, Contract Compatibility & Log-Leak Test.
 *
 * Strictly uses isolated database `skillsharex_test` and cleans up its own
 * synthetic rows. Never modifies `skillsharex`.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/cors.php';
require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

$passed = 0;
$failed = 0;

function check(string $label, bool $cond, string $detail = ''): void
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

echo "=== Part A: Unit tests for config/cors.php ===\n";

$defaults = getAllowedCorsOrigins();
check('Default dev allowlist includes localhost:5173', in_array('http://localhost:5173', $defaults, true));
check('Default dev allowlist never contains wildcard *', !in_array('*', $defaults, true));

$custom = ['http://localhost:5173', 'https://app.skillsharex.test'];
check('resolveCorsOrigin matches exact allowed origin', resolveCorsOrigin('http://localhost:5173', $custom) === 'http://localhost:5173');
check('resolveCorsOrigin strips trailing slash and matches case-insensitively', resolveCorsOrigin('HTTPS://APP.SKILLSHAREX.TEST/', $custom) === 'https://app.skillsharex.test' || strcasecmp((string) resolveCorsOrigin('HTTPS://APP.SKILLSHAREX.TEST/', $custom), 'https://app.skillsharex.test') === 0);
check('resolveCorsOrigin rejects wildcard *', resolveCorsOrigin('*', $custom) === null);
check('resolveCorsOrigin rejects null origin string', resolveCorsOrigin('null', $custom) === null);
check('resolveCorsOrigin rejects empty origin', resolveCorsOrigin('', $custom) === null);
check('resolveCorsOrigin rejects evil origin', resolveCorsOrigin('https://evil.example', $custom) === null);
check('resolveCorsOrigin rejects subdomain-spoofed origin', resolveCorsOrigin('http://localhost:5173.evil.example', $custom) === null);

echo "\n=== Part B: Live HTTP CORS + Phase 2 Token Transport (skillsharex_test) ===\n";

const TEST_DB = 'skillsharex_test';
const PORT = 18090;
const BASE_URL = 'http://127.0.0.1:18090';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');

$active = $conn->query("SELECT DATABASE()")->fetch_row()[0];
if ($active !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT: connected to '$active'\n");
    exit(2);
}

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');
$outLog = __DIR__ . '/phase2_http_server.log';
$errLog = __DIR__ . '/phase2_http_server.err.log';

$envVars = array_merge($_ENV, [
    'DB_HOST' => '127.0.0.1',
    'DB_USER' => 'root',
    'DB_PASS' => '',
    'DB_NAME' => TEST_DB,
    'CORS_ALLOWED_ORIGINS' => 'http://localhost:5173,https://app.skillsharex.test,*',
    'SystemRoot' => getenv('SystemRoot') ?: 'C:\\Windows',
    'PATH' => getenv('PATH') ?: '',
]);

$descriptors = [
    0 => ['pipe', 'r'],
    1 => ['file', $outLog, 'w'],
    2 => ['file', $errLog, 'w'],
];

$cmd = '"' . PHP_BINARY . '" -S 127.0.0.1:' . PORT . ' -t "' . $backendRoot . '"';
$proc = proc_open($cmd, $descriptors, $pipes, $backendRoot, $envVars);
if (!is_resource($proc)) {
    fwrite(STDERR, "ERROR: Failed to launch ephemeral php -S server\n");
    exit(1);
}

function httpReq(string $method, string $path, ?array $body = null, array $extraHeaders = []): array
{
    $url = BASE_URL . $path;
    $headers = array_merge(['Accept: application/json'], $extraHeaders);
    $content = '';
    if ($body !== null) {
        $headers[] = 'Content-Type: application/json';
        $content = json_encode($body);
    }
    $ctx = stream_context_create([
        'http' => [
            'method' => $method,
            'header' => implode("\r\n", $headers) . "\r\n",
            'content' => $content,
            'ignore_errors' => true,
            'timeout' => 8,
        ],
    ]);
    $raw = @file_get_contents($url, false, $ctx);
    $respHeaders = $http_response_header ?? [];
    $statusLine = $respHeaders[0] ?? 'HTTP/1.1 0';
    preg_match('/\s(\d{3})\s?/', $statusLine, $m);
    $code = isset($m[1]) ? (int) $m[1] : 0;

    $hdrMap = [];
    $cookies = [];
    foreach ($respHeaders as $h) {
        if (str_contains($h, ':')) {
            [$k, $v] = explode(':', $h, 2);
            $lk = strtolower(trim($k));
            $tv = trim($v);
            if ($lk === 'set-cookie') {
                $cookies[] = $tv;
            }
            $hdrMap[$lk] = $tv;
        }
    }

    return [
        'code' => $code,
        'headers' => $hdrMap,
        'cookies' => $cookies,
        'raw' => is_string($raw) ? $raw : '',
        'body' => is_string($raw) ? json_decode($raw, true) : null,
    ];
}

// Wait for socket ready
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
    fwrite(STDERR, "ERROR: Ephemeral PHP server did not bind port " . PORT . "\n");
    exit(1);
}

$suffix = bin2hex(random_bytes(4));
$email = "qa_p2_{$suffix}@example.test";
$pass = 'Phase2Pass!123';
$pwHash = password_hash($pass, PASSWORD_BCRYPT);

$stmt = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status) VALUES ('QA Phase2', ?, 1, ?, 'learner', '9000000022', 'offline')");
$stmt->bind_param('ss', $email, $pwHash);
$stmt->execute();
$uid = (int) $stmt->insert_id;
$stmt->close();

$issuedTokens = [];

try {
    $corsEndpoints = [
        '/api/auth/login.php',
        '/api/auth/logout.php',
        '/api/auth/update_password_with_otp.php',
        '/api/course/create_course.php',
        '/api/course/update_course.php',
        '/api/profile/upload_profile_image.php',
    ];

    foreach ($corsEndpoints as $ep) {
        $rAllow = httpReq('OPTIONS', $ep, null, [
            'Origin: http://localhost:5173',
            'Access-Control-Request-Method: POST',
            'Access-Control-Request-Headers: Content-Type, Authorization, X-Requested-With, X-Client-Type',
        ]);
        $acao = $rAllow['headers']['access-control-allow-origin'] ?? '';
        $acac = $rAllow['headers']['access-control-allow-credentials'] ?? '';
        $acah = strtolower($rAllow['headers']['access-control-allow-headers'] ?? '');
        $vary = $rAllow['headers']['vary'] ?? '';
        check(
            "OPTIONS allowed origin on $ep -> 204 + creds + Vary",
            $rAllow['code'] === 204 &&
            $acao === 'http://localhost:5173' &&
            $acac === 'true' &&
            str_contains($acah, 'authorization') &&
            str_contains($acah, 'x-requested-with') &&
            str_contains($acah, 'x-client-type') &&
            stripos($vary, 'Origin') !== false,
            "code={$rAllow['code']} acao='$acao' acac='$acac' vary='$vary'"
        );

        $rEvil = httpReq('OPTIONS', $ep, null, [
            'Origin: https://evil.example',
            'Access-Control-Request-Method: POST',
        ]);
        check(
            "OPTIONS evil origin on $ep -> 403 + no ACAO/ACAC",
            $rEvil['code'] === 403 &&
            !isset($rEvil['headers']['access-control-allow-origin']) &&
            !isset($rEvil['headers']['access-control-allow-credentials']),
            "code={$rEvil['code']} acao='" . ($rEvil['headers']['access-control-allow-origin'] ?? '') . "'"
        );
    }

    // Check null origin rejected & wildcard entry stripped even when configured as '*'
    $rNull = httpReq('OPTIONS', '/api/auth/login.php', null, ['Origin: null']);
    check('OPTIONS null origin rejected (403, no ACAO)', $rNull['code'] === 403 && !isset($rNull['headers']['access-control-allow-origin']));

    // Web login from allowed origin with CSRF/client headers
    $rWebLogin = httpReq('POST', '/api/auth/login.php', ['email' => $email, 'password' => $pass], [
        'Origin: http://localhost:5173',
        'X-Requested-With: SkillShareXWeb',
        'X-Client-Type: web',
    ]);
    $webTok = $rWebLogin['body']['token'] ?? '';
    if ($webTok !== '') {
        $issuedTokens[] = $webTok;
    }
    $webAcao = $rWebLogin['headers']['access-control-allow-origin'] ?? '';
    $webAcac = $rWebLogin['headers']['access-control-allow-credentials'] ?? '';
    $hasCookie = false;
    foreach ($rWebLogin['cookies'] as $ck) {
        if (str_contains($ck, "ssx_session={$webTok}") && stripos($ck, 'HttpOnly') !== false && stripos($ck, 'SameSite=Lax') !== false) {
            $hasCookie = true;
        }
    }
    check(
        'Web POST login returns 200, exact ACAO, creds, HttpOnly SameSite=Lax cookie',
        $rWebLogin['code'] === 200 &&
        ($rWebLogin['body']['status'] ?? '') === 'success' &&
        $webAcao === 'http://localhost:5173' &&
        $webAcac === 'true' &&
        isValidTokenFormat($webTok) &&
        $hasCookie,
        "code={$rWebLogin['code']} acao='$webAcao' acac='$webAcac' cookies=" . json_encode($rWebLogin['cookies'])
    );

    // Web logout via HttpOnly cookie ONLY (no Bearer header, no user_id in body)
    $rCookieLogout = httpReq('POST', '/api/auth/logout.php', [], [
        'Origin: http://localhost:5173',
        'X-Requested-With: SkillShareXWeb',
        'X-Client-Type: web',
        "Cookie: ssx_session={$webTok}",
    ]);
    $afterCookieLogout = getAuthenticatedUser($conn, $webTok);
    $statusAfterWebLogout = $conn->query("SELECT status FROM users WHERE id = {$uid}")->fetch_row()[0];
    check(
        'Web logout via Cookie revokes token & marks offline',
        $rCookieLogout['code'] === 200 &&
        ($rCookieLogout['body']['success'] ?? false) === true &&
        $afterCookieLogout === null &&
        $statusAfterWebLogout === 'offline',
        "code={$rCookieLogout['code']} status=$statusAfterWebLogout raw={$rCookieLogout['raw']}"
    );

    // Login from disallowed origin gets NO ACAO header
    $rEvilLogin = httpReq('POST', '/api/auth/login.php', ['email' => $email, 'password' => $pass], [
        'Origin: https://evil.example',
    ]);
    $evilTok = $rEvilLogin['body']['token'] ?? '';
    if ($evilTok !== '') {
        $issuedTokens[] = $evilTok;
    }
    check(
        'Disallowed origin login emits NO ACAO/ACAC headers',
        !isset($rEvilLogin['headers']['access-control-allow-origin']) &&
        !isset($rEvilLogin['headers']['access-control-allow-credentials'])
    );

    // Android re-login issues distinct fresh token & Bearer logout revokes it
    $rAndLogin = httpReq('POST', '/api/auth/login.php', ['email' => $email, 'password' => $pass], [
        'X-Client-Type: android',
    ]);
    $andTok = $rAndLogin['body']['token'] ?? '';
    if ($andTok !== '') {
        $issuedTokens[] = $andTok;
    }
    check('Android re-login issues new distinct 64-hex token', isValidTokenFormat($andTok) && $andTok !== $webTok);

    $rAndLogout = httpReq('POST', '/api/auth/logout.php', [], [
        'X-Client-Type: android',
        "Authorization: Bearer {$andTok}",
    ]);
    check(
        'Android Bearer logout revokes token & returns success',
        $rAndLogout['code'] === 200 &&
        ($rAndLogout['body']['success'] ?? false) === true &&
        getAuthenticatedUser($conn, $andTok) === null
    );

    // Registration & Forgot-password OTP contracts still return JSON cleanly
    $rReg = httpReq('POST', '/api/auth/register.php', ['full_name' => '', 'email' => '', 'password' => '123']);
    check('register.php contract intact (returns JSON error on invalid input)', is_array($rReg['body']) && isset($rReg['body']['message']) && !str_contains($rReg['raw'], 'Fatal error'));

    $rOtpReq = httpReq('POST', '/api/auth/request_password_otp.php', ['email' => '']);
    check('request_password_otp.php contract intact (returns JSON error on empty email)', is_array($rOtpReq['body']) && !str_contains($rOtpReq['raw'], 'Fatal error'));

    // VULN-005 + Phase 3 Batch 1 check on update_profile.php (unauth -> 401; auth -> 400)
    $rUnauthProf = httpReq('POST', '/api/profile/update_profile.php', ['user_id' => $uid, 'profile_image' => 'javascript:alert(1)']);
    check('Phase 3 Batch 1: unauthenticated update_profile returns 401', $rUnauthProf['code'] === 401);
    $rAuthCheckLogin = httpReq('POST', '/api/auth/login.php', ['email' => $email, 'password' => $pass], ['X-Client-Type: android']);
    $chkTok = $rAuthCheckLogin['body']['token'] ?? '';
    if ($chkTok !== '') $issuedTokens[] = $chkTok;
    $rBadProf = httpReq('POST', '/api/profile/update_profile.php', ['user_id' => $uid, 'profile_image' => 'javascript:alert(1)'], ["Authorization: Bearer {$chkTok}"]);
    check('VULN-005 authenticated update_profile rejects javascript: URL with 400', $rBadProf['code'] === 400 && ($rBadProf['body']['status'] ?? '') === 'error');

    // Production/dev DB `skillsharex` untouched
    $prodUt = (int) $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
    check('Production/dev DB `skillsharex` untouched (no user_tokens table)', $prodUt === 0);

    // Verify server logs do not leak any raw issued token
    $logText = (is_file($outLog) ? file_get_contents($outLog) : '') . (is_file($errLog) ? file_get_contents($errLog) : '');
    $leaked = false;
    foreach ($issuedTokens as $t) {
        if ($t !== '' && str_contains($logText, $t)) {
            $leaked = true;
        }
    }
    check('Server stdout/stderr logs contain zero raw session tokens', !$leaked);
} finally {
    $conn->query("DELETE FROM user_tokens WHERE user_id = {$uid}");
    $conn->query("DELETE FROM users WHERE id = {$uid}");
    $conn->close();

    proc_terminate($proc);
    proc_close($proc);
    @unlink($outLog);
    @unlink($errLog);
}

echo sprintf("\nPHASE 2 CORS & TOKEN SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
