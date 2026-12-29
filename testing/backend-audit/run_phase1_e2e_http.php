<?php
/**
 * Real end-to-end HTTP integration test for VULN-001 Phase 1 + VULN-005
 * strictly against isolated `skillsharex_test` database!
 * Starts & stops its own temporary `php -S 127.0.0.1:18089` process.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

const TEST_DB = 'skillsharex_test';
const PORT = 18089;
const BASE_URL = 'http://127.0.0.1:18089';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');

$active = $conn->query("SELECT DATABASE()")->fetch_row()[0];
if ($active !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT: connected to '$active'\n");
    exit(2);
}

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');

// Force DB_NAME=skillsharex_test inside the child PHP built-in server environment
$envVars = array_merge($_ENV, [
    'DB_HOST' => '127.0.0.1',
    'DB_USER' => 'root',
    'DB_PASS' => '',
    'DB_NAME' => TEST_DB,
    'SystemRoot' => getenv('SystemRoot') ?: 'C:\\Windows',
    'PATH' => getenv('PATH') ?: '',
]);
$descriptors = [
    0 => ['pipe', 'r'],
    1 => ['file', __DIR__ . '/phase1_http_server.log', 'w'],
    2 => ['file', __DIR__ . '/phase1_http_server.err.log', 'w'],
];
$cmd = '"' . PHP_BINARY . '" -S 127.0.0.1:' . PORT . ' -t "' . $backendRoot . '"';
$proc = proc_open($cmd, $descriptors, $pipes, $backendRoot, $envVars);
if (!is_resource($proc)) {
    fwrite(STDERR, "ERROR: Failed to launch ephemeral php -S server\n");
    exit(1);
}

function httpCall(string $path, array $body, array $extraHeaders = []): array
{
    $url = BASE_URL . $path;
    $json = json_encode($body);
    $headers = array_merge(['Content-Type: application/json', 'Accept: application/json'], $extraHeaders);
    $ctx = stream_context_create([
        'http' => [
            'method' => 'POST',
            'header' => implode("\r\n", $headers) . "\r\n",
            'content' => $json,
            'ignore_errors' => true,
            'timeout' => 8,
        ],
    ]);
    $raw = @file_get_contents($url, false, $ctx);
    $statusLine = $http_response_header[0] ?? 'HTTP/1.1 0';
    preg_match('/\s(\d{3})\s/', $statusLine, $m);
    $code = isset($m[1]) ? (int) $m[1] : 0;
    $cookies = [];
    foreach ($http_response_header ?? [] as $hdr) {
        if (stripos($hdr, 'Set-Cookie:') === 0) {
            $cookies[] = trim(substr($hdr, strlen('Set-Cookie:')));
        }
    }
    return [
        'code' => $code,
        'body' => is_string($raw) ? json_decode($raw, true) : null,
        'raw' => $raw,
        'cookies' => $cookies,
    ];
}

$passed = 0;
$failed = 0;
function ok(string $label, bool $cond, string $detail = ''): void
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

// Wait for server socket ready
$ready = false;
for ($i = 0; $i < 20; $i++) {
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
$verifiedEmail = "qa_e2e_v_{$suffix}@example.test";
$unverifiedEmail = "qa_e2e_u_{$suffix}@example.test";
$initPass = 'Phase1Pass!123';
$pwHash = password_hash($initPass, PASSWORD_BCRYPT);

$stmt = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status) VALUES (?, ?, ?, ?, 'learner', '9000000011', 'offline')");
$n1 = 'QA E2E Verified'; $v1 = 1;
$stmt->bind_param('ssis', $n1, $verifiedEmail, $v1, $pwHash);
$stmt->execute();
$uid = (int) $stmt->insert_id;

$n2 = 'QA E2E Unverified'; $v2 = 0;
$stmt->bind_param('ssis', $n2, $unverifiedEmail, $v2, $pwHash);
$stmt->execute();
$unvId = (int) $stmt->insert_id;
$stmt->close();

try {
    // 1. Valid login preserves existing contract AND issues opaque token + HttpOnly cookie
    $rLogin = httpCall('/api/auth/login.php', ['email' => $verifiedEmail, 'password' => $initPass], ['X-Client-Type: android']);
    $tok1 = $rLogin['body']['token'] ?? '';
    ok('HTTP login valid user returns 200 & status=success', $rLogin['code'] === 200 && ($rLogin['body']['status'] ?? '') === 'success', (string) $rLogin['raw']);
    $uObj = $rLogin['body']['user'] ?? [];
    ok('HTTP login preserves existing user contract fields', is_array($uObj) && array_key_exists('id', $uObj) && array_key_exists('full_name', $uObj) && array_key_exists('email', $uObj) && array_key_exists('role', $uObj) && array_key_exists('profile_image', $uObj), json_encode($uObj));
    ok('HTTP login issues 64-hex opaque token + Bearer metadata', isValidTokenFormat($tok1) && ($rLogin['body']['token_type'] ?? '') === 'Bearer' && ($rLogin['body']['expires_in'] ?? 0) === 604800);
    $hasHttpOnlyCookie = false;
    foreach ($rLogin['cookies'] as $ck) {
        if (str_contains($ck, 'ssx_session=') && stripos($ck, 'HttpOnly') !== false && stripos($ck, 'SameSite=Lax') !== false) {
            $hasHttpOnlyCookie = true;
        }
    }
    ok('HTTP login sets HttpOnly; SameSite=Lax cookie', $hasHttpOnlyCookie, json_encode($rLogin['cookies']));

    // Verify DB holds ONLY SHA-256 hash, never raw token
    $sRaw = $conn->prepare("SELECT COUNT(*) FROM user_tokens WHERE token_hash = ?");
    $sRaw->bind_param('s', $tok1);
    $sRaw->execute();
    $rawCount = (int) $sRaw->get_result()->fetch_row()[0];
    $sRaw->close();

    $tok1Hash = hashAuthToken($tok1);
    $sHash = $conn->prepare("SELECT COUNT(*) FROM user_tokens WHERE token_hash = ? AND user_id = ? AND revoked_at IS NULL");
    $sHash->bind_param('si', $tok1Hash, $uid);
    $sHash->execute();
    $hashCount = (int) $sHash->get_result()->fetch_row()[0];
    $sHash->close();
    ok('DB stores SHA-256 hash only (raw=0, hash=1)', $rawCount === 0 && $hashCount === 1, "raw=$rawCount hash=$hashCount");

    // 2. Wrong password rejected with NO token issued
    $rBad = httpCall('/api/auth/login.php', ['email' => $verifiedEmail, 'password' => 'WrongPassword!']);
    ok('HTTP login wrong password returns error & no token', ($rBad['body']['status'] ?? '') === 'error' && !isset($rBad['body']['token']));

    // 3. Unverified account rejected with NO token issued
    $rUnv = httpCall('/api/auth/login.php', ['email' => $unverifiedEmail, 'password' => $initPass]);
    ok('HTTP login unverified user blocked & no token', ($rUnv['body']['status'] ?? '') === 'error' && ($rUnv['body']['email_verified'] ?? true) === false && !isset($rUnv['body']['token']));

    // 4. Logout via Bearer token revokes THAT token and marks user offline
    $rLogout = httpCall('/api/auth/logout.php', [], ["Authorization: Bearer {$tok1}"]);
    $uAfterLogout = getAuthenticatedUser($conn, $tok1);
    $uStatus = $conn->query("SELECT status FROM users WHERE id = {$uid}")->fetch_row()[0];
    ok('HTTP logout with Bearer token returns success', $rLogout['code'] === 200 && ($rLogout['body']['success'] ?? false) === true, (string) $rLogout['raw']);
    ok('HTTP logout revokes token & sets user offline', $uAfterLogout === null && $uStatus === 'offline', "status=$uStatus");

    // 5. Reset password (OTP flow) revokes ALL active tokens
    $rL2 = httpCall('/api/auth/login.php', ['email' => $verifiedEmail, 'password' => $initPass]);
    $tok2 = $rL2['body']['token'] ?? '';
    $otp = '482913';
    $otpHash = password_hash($otp, PASSWORD_DEFAULT);
    $oStmt = $conn->prepare("INSERT INTO email_otps (email, purpose, otp_hash, expires_at, attempts, max_attempts, resend_available_at) VALUES (?, 'forgot_password', ?, DATE_ADD(NOW(), INTERVAL 10 MINUTE), 0, 5, DATE_ADD(NOW(), INTERVAL 1 MINUTE))");
    $oStmt->bind_param('ss', $verifiedEmail, $otpHash);
    $oStmt->execute();
    $oStmt->close();

    $newPass1 = 'UpdatedOtpPass!456';
    $rOtpReset = httpCall('/api/auth/update_password_with_otp.php', [
        'email' => $verifiedEmail,
        'otp' => $otp,
        'new_password' => $newPass1,
        'confirm_password' => $newPass1,
        'purpose' => 'forgot_password',
    ]);
    ok('HTTP update_password_with_otp succeeds', $rOtpReset['code'] === 200 && ($rOtpReset['body']['success'] ?? false) === true, (string) $rOtpReset['raw']);
    ok('All tokens revoked after OTP password update', getAuthenticatedUser($conn, $tok2) === null);

    // 6. Legacy reset_password.php revokes ALL active tokens
    $rL3 = httpCall('/api/auth/login.php', ['email' => $verifiedEmail, 'password' => $newPass1]);
    $tok3 = $rL3['body']['token'] ?? '';
    $rstTok = bin2hex(random_bytes(16));
    $pStmt = $conn->prepare("INSERT INTO password_resets (email, token, expiry) VALUES (?, ?, DATE_ADD(NOW(), INTERVAL 1 HOUR))");
    $pStmt->bind_param('ss', $verifiedEmail, $rstTok);
    $pStmt->execute();
    $pStmt->close();

    $newPass2 = 'LegacyResetPass!789';
    $rLegacy = httpCall('/api/auth/reset_password.php', ['token' => $rstTok, 'new_password' => $newPass2]);
    ok('HTTP legacy reset_password.php succeeds', $rLegacy['code'] === 200 && ($rLegacy['body']['status'] ?? '') === 'success', (string) $rLegacy['raw']);
    ok('All tokens revoked after legacy password reset', getAuthenticatedUser($conn, $tok3) === null);

    // 7. VULN-005 LIVE HTTP checks on update_profile.php
    $rImgOk = httpCall('/api/profile/update_profile.php', ['user_id' => $uid, 'full_name' => 'QA E2E Updated']);
    ok('HTTP update_profile without profile_image succeeds (200)', $rImgOk['code'] === 200 && ($rImgOk['body']['status'] ?? '') === 'success', (string) $rImgOk['raw']);
    foreach ([
        'https://evil.example/a.png',
        'javascript:alert(1)',
        '../../.env',
        'uploads/profile/shell.php',
    ] as $badImg) {
        $rb = httpCall('/api/profile/update_profile.php', ['user_id' => $uid, 'profile_image' => $badImg]);
        ok("HTTP update_profile rejects bad profile_image ($badImg) with 400", $rb['code'] === 400 && ($rb['body']['status'] ?? '') === 'error', "code={$rb['code']} raw={$rb['raw']}");
    }

    // 8. Final safety check: production/dev `skillsharex` untouched
    $prodUt = (int) $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
    ok('Production/dev DB `skillsharex` untouched (no user_tokens table)', $prodUt === 0);
} finally {
    // Clean up only our synthetic test rows inside skillsharex_test
    $conn->query("DELETE FROM user_tokens WHERE user_id IN ({$uid}, {$unvId})");
    $conn->query("DELETE FROM email_otps WHERE email = '{$verifiedEmail}'");
    $conn->query("DELETE FROM password_resets WHERE email = '{$verifiedEmail}'");
    $conn->query("DELETE FROM users WHERE id IN ({$uid}, {$unvId})");
    $conn->close();

    // Stop ephemeral PHP built-in server cleanly
    proc_terminate($proc);
    proc_close($proc);
    @unlink(__DIR__ . '/phase1_http_server.log');
    @unlink(__DIR__ . '/phase1_http_server.err.log');
}

echo sprintf("\nE2E HTTP SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
