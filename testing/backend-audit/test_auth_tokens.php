<?php
/**
 * Executable PHP CLI unit tests for VULN-001 Phase 1 token infrastructure
 * (skillsharex_backend/skillsharex_backend/config/auth.php).
 * Does NOT require a database connection.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

$passed = 0;
$failed = 0;

function check(string $label, bool $cond): void
{
    global $passed, $failed;
    if ($cond) {
        $passed++;
        echo "[PASS] $label\n";
    } else {
        $failed++;
        echo "[FAIL] $label\n";
    }
}

$t1 = generateOpaqueToken();
$t2 = generateOpaqueToken();

check('token length is 64 hex chars (256-bit)', strlen($t1) === 64 && ctype_xdigit($t1));
check('consecutive tokens are unique', $t1 !== $t2);
check('SHA-256 hash length is 64 hex chars', strlen(hashAuthToken($t1)) === 64);
check('SHA-256 hash never equals raw token', hashAuthToken($t1) !== $t1);
check('SHA-256 hash is deterministic', hashAuthToken($t1) === hashAuthToken($t1));

check('valid lowercase 64-hex token accepted', isValidTokenFormat($t1) === true);
check('valid uppercase 64-hex token accepted', isValidTokenFormat(strtoupper($t1)) === true);
check('short token rejected', isValidTokenFormat('abcd1234') === false);
check('63-char hex token rejected', isValidTokenFormat(substr($t1, 0, 63)) === false);
check('65-char hex token rejected', isValidTokenFormat($t1 . 'a') === false);
check('non-hex token rejected', isValidTokenFormat(str_repeat('z', 64)) === false);
check('SQLi string rejected', isValidTokenFormat("' OR '1'='1") === false);
check('CRLF injection rejected', isValidTokenFormat($t1 . "\r\n") === false);
check('null token rejected', isValidTokenFormat(null) === false);

// Header & Cookie extraction
check(
    'extracts valid Bearer token from HTTP_AUTHORIZATION',
    extractRequestToken(['HTTP_AUTHORIZATION' => "Bearer $t1"], []) === $t1
);
check(
    'extracts valid Bearer token case-insensitively',
    extractRequestToken(['HTTP_AUTHORIZATION' => 'bearer ' . strtoupper($t1)], []) === strtolower($t1)
);
check(
    'extracts valid Bearer token from REDIRECT_HTTP_AUTHORIZATION',
    extractRequestToken(['REDIRECT_HTTP_AUTHORIZATION' => "Bearer $t1"], []) === $t1
);
check(
    'malformed Bearer token does NOT fall back to cookie',
    extractRequestToken(['HTTP_AUTHORIZATION' => 'Bearer invalid'], [AUTH_COOKIE_NAME => $t2]) === null
);
check(
    'malformed Bearer token with punctuation/hyphen does NOT fall back to cookie',
    extractRequestToken(['HTTP_AUTHORIZATION' => 'Bearer not-valid!'], [AUTH_COOKIE_NAME => $t2]) === null
);
check(
    'extracts valid token from HttpOnly cookie when no Authorization header',
    extractRequestToken([], [AUTH_COOKIE_NAME => $t2]) === $t2
);
check(
    'rejects malformed cookie token',
    extractRequestToken([], [AUTH_COOKIE_NAME => 'not-a-valid-token']) === null
);
check(
    'returns null when neither header nor cookie present',
    extractRequestToken([], []) === null
);

// HTTPS detection
check('detects HTTPS from HTTPS=on', isHttpsRequest(['HTTPS' => 'on']) === true);
check('detects HTTPS from X-Forwarded-Proto=https', isHttpsRequest(['HTTP_X_FORWARDED_PROTO' => 'https']) === true);
check('detects HTTPS from port 443', isHttpsRequest(['SERVER_PORT' => 443]) === true);
check('detects HTTP locally when HTTPS absent', isHttpsRequest(['SERVER_PORT' => 80]) === false);

// Client type detection
check('detects android via X-Client-Type', detectClientType(['HTTP_X_CLIENT_TYPE' => 'android']) === 'android');
check('detects android via OkHttp UA', detectClientType(['HTTP_USER_AGENT' => 'okhttp/4.12.0']) === 'android');
check('detects web via Chrome UA', detectClientType(['HTTP_USER_AGENT' => 'Mozilla/5.0 Chrome/130']) === 'web');
check('defaults unknown UA to other', detectClientType(['HTTP_USER_AGENT' => 'curl/8.0']) === 'other');

echo sprintf("\nSUMMARY: %d passed, %d failed (total %d)\n", $passed, $failed, $passed + $failed);
exit($failed === 0 ? 0 : 1);
