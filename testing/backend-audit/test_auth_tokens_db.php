<?php
/**
 * Staging/CI MySQL integration tests for VULN-001 Phase 1 `user_tokens` lifecycle:
 *   - Token issuance stores SHA-256 hash only (never plaintext)
 *   - Valid token resolves authenticated user
 *   - Invalid / tampered token returns null
 *   - Expired token returns null
 *   - Idle-timed-out token returns null
 *   - Revoked (logout) token returns null
 *   - revokeAllUserTokens() invalidates all sessions for user
 *   - purgeExpiredAuthTokens() cleans expired/revoked rows
 *
 * Safety: refuses non-test/production DB names unless TEST_DB_ALLOWED=true.
 * Reports BLOCKED cleanly when MySQL is unreachable locally.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

$host = env('TEST_DB_HOST', '127.0.0.1');
$port = (int) env('TEST_DB_PORT', '3306');
$user = env('TEST_DB_USER', 'root');
$pass = env('TEST_DB_PASS', '');
$db   = env('TEST_DB_NAME', 'skillsharex_test');

if (!preg_match('/(test|ci|staging)/i', $db) && env('TEST_DB_ALLOWED', 'false') !== 'true') {
    fwrite(STDERR, "SAFETY STOP: Refusing DB '$db'. Use a dedicated test/staging DB name.\n");
    exit(2);
}

mysqli_report(MYSQLI_REPORT_OFF);
$conn = @new mysqli($host, $user, $pass, $db, $port);
if (!$conn || $conn->connect_error) {
    echo "BLOCKED: Test MySQL unreachable at {$host}:{$port}/{$db}. Run this script on staging/CI test DB.\n";
    exit(0);
}
$conn->set_charset('utf8mb4');

if (!isUserTokensTableReady($conn)) {
    echo "BLOCKED: user_tokens table missing in {$db}. Apply database/migration_v13_user_tokens.sql on test DB first.\n";
    exit(0);
}

$passed = 0;
$failed = 0;
function assert_db(string $label, bool $cond): void {
    global $passed, $failed;
    if ($cond) { $passed++; echo "[PASS] $label\n"; }
    else { $failed++; echo "[FAIL] $label\n"; }
}

$testEmail = 'qa_phase1_tok_' . bin2hex(random_bytes(4)) . '@example.test';
$pwHash = password_hash('SyntheticTest!123', PASSWORD_BCRYPT);
$ins = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone) VALUES ('QA Phase1', ?, 1, ?, 'learner', '9000000099')");
$ins->bind_param('ss', $testEmail, $pwHash);
$ins->execute();
$uid = (int) $ins->insert_id;
$ins->close();

try {
    $raw1 = issueAuthToken($conn, $uid, 'android', false);
    assert_db('issueAuthToken returns 64-hex token', isValidTokenFormat($raw1));

    // Verify hash-only storage (plaintext must NOT exist in DB)
    $chkRaw = $conn->prepare("SELECT id FROM user_tokens WHERE token_hash = ?");
    $chkRaw->bind_param('s', $raw1);
    $chkRaw->execute();
    assert_db('plaintext raw token is NOT stored in DB', $chkRaw->get_result()->num_rows === 0);
    $chkRaw->close();

    $u = getAuthenticatedUser($conn, $raw1);
    assert_db('valid token resolves correct user id', $u !== null && $u['id'] === $uid);
    assert_db('invalid token returns null', getAuthenticatedUser($conn, str_repeat('a', 64)) === null);

    // Revoke single token (logout simulation)
    assert_db('revokeCurrentToken succeeds', revokeCurrentToken($conn, $raw1) === true);
    assert_db('revoked token returns null', getAuthenticatedUser($conn, $raw1) === null);

    // Expiry check
    $rawExp = issueAuthToken($conn, $uid, 'web', false);
    $hExp = hashAuthToken((string) $rawExp);
    $conn->query("UPDATE user_tokens SET expires_at = DATE_SUB(NOW(), INTERVAL 1 MINUTE) WHERE token_hash = '{$hExp}'");
    assert_db('expired token returns null', getAuthenticatedUser($conn, $rawExp) === null);

    // Idle timeout check
    $rawIdle = issueAuthToken($conn, $uid, 'web', false);
    $hIdle = hashAuthToken((string) $rawIdle);
    $conn->query("UPDATE user_tokens SET last_used_at = DATE_SUB(NOW(), INTERVAL 10 DAY) WHERE token_hash = '{$hIdle}'");
    assert_db('idle-timed-out token returns null', getAuthenticatedUser($conn, $rawIdle) === null);

    // Revoke all (password reset simulation)
    $rawA = issueAuthToken($conn, $uid, 'android', false);
    $rawB = issueAuthToken($conn, $uid, 'web', false);
    assert_db('revokeAllUserTokens succeeds', revokeAllUserTokens($conn, $uid) === true);
    assert_db('all tokens revoked (A)', getAuthenticatedUser($conn, $rawA) === null);
    assert_db('all tokens revoked (B)', getAuthenticatedUser($conn, $rawB) === null);

    $purged = purgeExpiredAuthTokens($conn);
    assert_db('purgeExpiredAuthTokens removes test rows', $purged >= 4);
} finally {
    $del = $conn->prepare("DELETE FROM users WHERE id = ?");
    $del->bind_param('i', $uid);
    $del->execute();
    $del->close();
    $conn->close();
}

echo sprintf("\nSUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
