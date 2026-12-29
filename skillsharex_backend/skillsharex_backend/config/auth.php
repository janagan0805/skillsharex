<?php
/**
 * SkillShare X — Server-Side Opaque Token Authentication Middleware (VULN-001 Phase 1).
 *
 * Security design:
 *   - 256-bit CSPRNG opaque tokens: bin2hex(random_bytes(32)) (64 lowercase hex chars).
 *   - Only SHA-256 token hashes are stored in `user_tokens.token_hash`.
 *   - Expiry & idle timeout enforced using MySQL NOW() to avoid PHP/DB timezone skew.
 *   - Supports Authorization: Bearer <token> (Android/API) and HttpOnly cookie (Web).
 *   - NEVER trusts client-supplied user_id or mentor_id as authenticated identity.
 *
 * IMPORTANT: Phase 1 installs the infrastructure and wires issuance/revocation only.
 * Mandatory requireAuth() enforcement across the 42 protected endpoints happens in
 * Phase 3 after Android and Website clients adopt tokens. VULN-001 remains OPEN
 * until Phase 3 is enabled with zero unauthenticated fallback.
 */

require_once __DIR__ . '/env.php';

if (!defined('AUTH_COOKIE_NAME')) {
    define('AUTH_COOKIE_NAME', 'ssx_session');
}

function getAuthTokenTtlSeconds(): int
{
    $val = (int) env('AUTH_TOKEN_TTL_SECONDS', '604800'); // 7 days
    return $val > 0 ? $val : 604800;
}

function getAuthIdleTtlSeconds(): int
{
    $val = (int) env('AUTH_IDLE_TTL_SECONDS', '259200'); // 3 days
    return $val > 0 ? $val : 259200;
}

function generateOpaqueToken(): string
{
    return bin2hex(random_bytes(32)); // 256 bits -> 64 hex chars
}

function hashAuthToken(string $rawToken): string
{
    return hash('sha256', $rawToken);
}

function isValidTokenFormat(?string $token): bool
{
    return is_string($token) && preg_match('/^[a-f0-9]{64}$/i', $token) === 1;
}

function isHttpsRequest(?array $server = null): bool
{
    $srv = $server ?? $_SERVER;
    if (!empty($srv['HTTPS']) && strtolower((string) $srv['HTTPS']) !== 'off') {
        return true;
    }
    if (!empty($srv['HTTP_X_FORWARDED_PROTO']) && strtolower(trim((string) $srv['HTTP_X_FORWARDED_PROTO'])) === 'https') {
        return true;
    }
    if (isset($srv['SERVER_PORT']) && (int) $srv['SERVER_PORT'] === 443) {
        return true;
    }
    return false;
}

function detectClientType(?array $server = null): string
{
    $srv = $server ?? $_SERVER;
    $explicit = strtolower(trim((string) ($srv['HTTP_X_CLIENT_TYPE'] ?? '')));
    if (in_array($explicit, ['android', 'web'], true)) {
        return $explicit;
    }
    $ua = strtolower((string) ($srv['HTTP_USER_AGENT'] ?? ''));
    if (str_contains($ua, 'okhttp') || str_contains($ua, 'android')) {
        return 'android';
    }
    if (str_contains($ua, 'mozilla') || str_contains($ua, 'chrome') || str_contains($ua, 'safari') || str_contains($ua, 'firefox')) {
        return 'web';
    }
    return 'other';
}

function extractAuthorizationHeader(?array $server = null, ?array $headers = null): ?string
{
    $srv = $server ?? $_SERVER;
    if (!empty($srv['HTTP_AUTHORIZATION'])) {
        return (string) $srv['HTTP_AUTHORIZATION'];
    }
    if (!empty($srv['REDIRECT_HTTP_AUTHORIZATION'])) {
        return (string) $srv['REDIRECT_HTTP_AUTHORIZATION'];
    }
    if ($headers !== null) {
        foreach ($headers as $k => $v) {
            if (strtolower((string) $k) === 'authorization') {
                return (string) $v;
            }
        }
    } elseif (function_exists('getallheaders')) {
        $all = @getallheaders();
        if (is_array($all)) {
            foreach ($all as $k => $v) {
                if (strtolower((string) $k) === 'authorization') {
                    return (string) $v;
                }
            }
        }
    }
    return null;
}

/**
 * Extracts and strictly validates the opaque token from Bearer header or HttpOnly cookie.
 * Returns lowercase 64-hex string or null if missing/malformed.
 */
function extractRequestToken(?array $server = null, ?array $cookies = null, ?array $headers = null): ?string
{
    $authHeader = extractAuthorizationHeader($server, $headers);
    if ($authHeader !== null && preg_match('/^\s*Bearer\s+(.*)$/i', $authHeader, $m)) {
        $candidate = strtolower(trim($m[1]));
        if (isValidTokenFormat($candidate)) {
            return $candidate;
        }
        return null; // Reject ANY malformed Bearer token (incl. hyphens/spaces) — never fall through to cookie!
    }

    $cookieBag = $cookies ?? $_COOKIE;
    if (isset($cookieBag[AUTH_COOKIE_NAME]) && is_string($cookieBag[AUTH_COOKIE_NAME])) {
        $candidate = strtolower(trim($cookieBag[AUTH_COOKIE_NAME]));
        if (isValidTokenFormat($candidate)) {
            return $candidate;
        }
    }

    return null;
}

function setAuthCookie(string $rawToken, int $ttlSeconds): void
{
    if (headers_sent()) {
        return;
    }
    setcookie(AUTH_COOKIE_NAME, $rawToken, [
        'expires' => time() + $ttlSeconds,
        'path' => '/',
        'secure' => isHttpsRequest(),
        'httponly' => true,
        'samesite' => 'Lax',
    ]);
}

function clearAuthCookie(): void
{
    if (headers_sent()) {
        return;
    }
    setcookie(AUTH_COOKIE_NAME, '', [
        'expires' => time() - 3600,
        'path' => '/',
        'secure' => isHttpsRequest(),
        'httponly' => true,
        'samesite' => 'Lax',
    ]);
}

function isUserTokensTableReady(mysqli $conn): bool
{
    static $cache = [];
    $cid = spl_object_id($conn);
    if (array_key_exists($cid, $cache)) {
        return $cache[$cid];
    }
    $res = @$conn->query("SHOW TABLES LIKE 'user_tokens'");
    $ready = ($res !== false && $res->num_rows > 0);
    if ($res instanceof mysqli_result) {
        $res->free();
    }
    $cache[$cid] = $ready;
    return $ready;
}

/**
 * Creates a new SHA-256-hashed opaque token in `user_tokens`.
 * Returns raw token string on success, or null if table is not yet migrated / DB error.
 */
function issueAuthToken(mysqli $conn, int $userId, string $clientType = 'other', bool $setCookie = true): ?string
{
    if ($userId <= 0) {
        return null;
    }
    if (!in_array($clientType, ['android', 'web', 'other'], true)) {
        $clientType = 'other';
    }
    if (!isUserTokensTableReady($conn)) {
        error_log('SkillShareX auth warning: user_tokens table missing; run migration_v13_user_tokens.sql on staging.');
        return null;
    }

    $rawToken = generateOpaqueToken();
    $tokenHash = hashAuthToken($rawToken);
    $ttl = getAuthTokenTtlSeconds();

    $stmt = $conn->prepare("
        INSERT INTO user_tokens (user_id, token_hash, client_type, last_used_at, expires_at)
        VALUES (?, ?, ?, NOW(), DATE_ADD(NOW(), INTERVAL ? SECOND))
    ");
    if (!$stmt) {
        error_log('SkillShareX issueAuthToken prepare failed');
        return null;
    }
    $stmt->bind_param('issi', $userId, $tokenHash, $clientType, $ttl);
    $ok = $stmt->execute();
    $stmt->close();

    if (!$ok) {
        error_log('SkillShareX issueAuthToken execute failed');
        return null;
    }

    if ($setCookie) {
        setAuthCookie($rawToken, $ttl);
    }

    return $rawToken;
}

/**
 * Validates the current request's token against `user_tokens` + `users`.
 * Enforces revocation, absolute expiry, idle timeout, and email_verified = 1.
 * NEVER falls back to client-supplied user_id or mentor_id.
 */
function getAuthenticatedUser(mysqli $conn, ?string $rawTokenOverride = null): ?array
{
    $rawToken = $rawTokenOverride !== null
        ? (isValidTokenFormat($rawTokenOverride) ? strtolower($rawTokenOverride) : null)
        : extractRequestToken();

    if ($rawToken === null || !isUserTokensTableReady($conn)) {
        return null;
    }

    $tokenHash = hashAuthToken($rawToken);
    $idleTtl = getAuthIdleTtlSeconds();

    $stmt = $conn->prepare("
        SELECT
            t.id AS token_id,
            t.user_id,
            u.full_name,
            u.email,
            u.role,
            u.profile_image,
            u.email_verified
        FROM user_tokens t
        JOIN users u ON u.id = t.user_id
        WHERE t.token_hash = ?
          AND t.revoked_at IS NULL
          AND t.expires_at > NOW()
          AND (t.last_used_at IS NULL OR t.last_used_at > DATE_SUB(NOW(), INTERVAL ? SECOND))
          AND u.email_verified = 1
        LIMIT 1
    ");
    if (!$stmt) {
        return null;
    }
    $stmt->bind_param('si', $tokenHash, $idleTtl);
    $stmt->execute();
    $row = $stmt->get_result()->fetch_assoc();
    $stmt->close();

    if (!$row) {
        return null;
    }

    // Update rolling idle activity timestamp
    $tokenId = (int) $row['token_id'];
    $upd = $conn->prepare("UPDATE user_tokens SET last_used_at = NOW() WHERE id = ?");
    if ($upd) {
        $upd->bind_param('i', $tokenId);
        $upd->execute();
        $upd->close();
    }

    return [
        'id' => (int) $row['user_id'],
        'full_name' => (string) $row['full_name'],
        'email' => (string) $row['email'],
        'role' => (string) $row['role'],
        'profile_image' => $row['profile_image'],
        'token_id' => $tokenId,
    ];
}

/**
 * Enforces authentication (intended for Phase 3 cutover on protected endpoints).
 * Exits with HTTP 401 JSON if no valid server-verified token is presented.
 */
function requireAuth(mysqli $conn): array
{
    $user = getAuthenticatedUser($conn);
    if ($user === null) {
        http_response_code(401);
        echo json_encode([
            'success' => false,
            'status' => 'error',
            'message' => 'Authentication required. Please log in again.',
            'data' => null,
        ]);
        exit;
    }
    return $user;
}

function requireRole(array $authUser, array $allowedRoles): void
{
    if (!in_array($authUser['role'] ?? '', $allowedRoles, true)) {
        http_response_code(403);
        echo json_encode([
            'success' => false,
            'status' => 'error',
            'message' => 'Forbidden: insufficient permissions.',
            'data' => null,
        ]);
        exit;
    }
}

function revokeCurrentToken(mysqli $conn, ?string $rawTokenOverride = null): bool
{
    $rawToken = $rawTokenOverride !== null
        ? (isValidTokenFormat($rawTokenOverride) ? strtolower($rawTokenOverride) : null)
        : extractRequestToken();

    clearAuthCookie();

    if ($rawToken === null || !isUserTokensTableReady($conn)) {
        return false;
    }

    $tokenHash = hashAuthToken($rawToken);
    $stmt = $conn->prepare("UPDATE user_tokens SET revoked_at = NOW() WHERE token_hash = ? AND revoked_at IS NULL");
    if (!$stmt) {
        return false;
    }
    $stmt->bind_param('s', $tokenHash);
    $ok = $stmt->execute();
    $affected = $stmt->affected_rows;
    $stmt->close();

    return $ok && $affected > 0;
}

function revokeAllUserTokens(mysqli $conn, int $userId): bool
{
    if ($userId <= 0 || !isUserTokensTableReady($conn)) {
        return false;
    }
    $stmt = $conn->prepare("UPDATE user_tokens SET revoked_at = NOW() WHERE user_id = ? AND revoked_at IS NULL");
    if (!$stmt) {
        return false;
    }
    $stmt->bind_param('i', $userId);
    $ok = $stmt->execute();
    $stmt->close();
    return $ok;
}

/**
 * Phase 3 helper: returns true when the request carries a valid-format token in
 * the HttpOnly cookie and NOT in an Authorization: Bearer header.
 */
function isCookieAuthenticatedRequest(?array $server = null, ?array $cookies = null, ?array $headers = null): bool
{
    $authHeader = extractAuthorizationHeader($server, $headers);
    if ($authHeader !== null && preg_match('/^\s*Bearer\s+/i', $authHeader)) {
        return false; // Bearer header takes precedence; do not treat as cookie-auth
    }
    $cookieBag = $cookies ?? $_COOKIE;
    return isset($cookieBag[AUTH_COOKIE_NAME])
        && is_string($cookieBag[AUTH_COOKIE_NAME])
        && isValidTokenFormat(trim($cookieBag[AUTH_COOKIE_NAME]));
}

/**
 * Phase 3 helper: validates CSRF protection for cookie-authenticated state-changing
 * requests. Pure Authorization: Bearer requests (Android/API) are exempt because
 * browsers never attach Bearer headers automatically across origins.
 *
 * Checks:
 *   1. Exact `X-Requested-With: SkillShareXWeb` custom header.
 *   2. If `Origin` header is present, it must match same-origin (`Host`) OR the
 *      explicit `CORS_ALLOWED_ORIGINS` allowlist in config/cors.php.
 */
function requireCsrfForCookieAuth(?array $server = null, ?array $cookies = null, ?array $headers = null): void
{
    $res = checkCsrfForCookieAuth($server, $cookies, $headers);
    if (!$res['ok']) {
        http_response_code(403);
        $msg = $res['reason'] === 'untrusted_origin'
            ? 'CSRF validation failed: untrusted request origin.'
            : 'CSRF validation failed: missing or invalid X-Requested-With header.';
        echo json_encode([
            'success' => false,
            'status' => 'error',
            'message' => $msg,
            'data' => null,
        ]);
        exit;
    }
}

/**
 * Pure (non-exiting) helper for unit testing CSRF logic without terminating PHP CLI.
 */
function checkCsrfForCookieAuth(?array $server = null, ?array $cookies = null, ?array $headers = null): array
{
    if (!isCookieAuthenticatedRequest($server, $cookies, $headers)) {
        return ['ok' => true, 'reason' => 'not_cookie_auth'];
    }
    $srv = $server ?? $_SERVER;
    $xrw = '';
    if (!empty($srv['HTTP_X_REQUESTED_WITH'])) {
        $xrw = trim((string) $srv['HTTP_X_REQUESTED_WITH']);
    } elseif ($headers !== null) {
        foreach ($headers as $k => $v) {
            if (strtolower((string) $k) === 'x-requested-with') {
                $xrw = trim((string) $v);
                break;
            }
        }
    } elseif (function_exists('getallheaders')) {
        foreach (@getallheaders() ?: [] as $k => $v) {
            if (strtolower((string) $k) === 'x-requested-with') {
                $xrw = trim((string) $v);
                break;
            }
        }
    }
    if ($xrw !== 'SkillShareXWeb') {
        return ['ok' => false, 'reason' => 'missing_or_invalid_xrw'];
    }
    $origin = isset($srv['HTTP_ORIGIN']) ? trim((string) $srv['HTTP_ORIGIN']) : '';
    if ($origin !== '') {
        require_once __DIR__ . '/cors.php';
        $allowedByList = resolveCorsOrigin($origin) !== null;
        $sameOrigin = false;
        $host = trim((string) ($srv['HTTP_HOST'] ?? ''));
        if ($host !== '' && $origin !== 'null') {
            $parsed = @parse_url($origin);
            if (is_array($parsed) && isset($parsed['host'])) {
                $originHostPort = $parsed['host'] . (isset($parsed['port']) ? ':' . $parsed['port'] : '');
                $sameOrigin = strcasecmp($originHostPort, $host) === 0;
            }
        }
        if (!$allowedByList && !$sameOrigin) {
            return ['ok' => false, 'reason' => 'untrusted_origin'];
        }
    }
    return ['ok' => true, 'reason' => 'valid_cookie_csrf'];
}

/**
 * Pure (non-exiting) helper for verifying self-scoped identity matches `$authUser['id']`.
 * - Omitted / null / '' -> defaults strictly to `$authUser['id']`.
 * - Explicit non-numeric or <= 0 -> invalid (400).
 * - Explicit ID !== `$authUser['id']` -> forbidden (403) — NEVER silently rewritten!
 */
function checkSelfOrForbidden(array $authUser, mixed $suppliedId, string $fieldLabel = 'user_id'): array
{
    $authId = (int) ($authUser['id'] ?? 0);
    if ($authId <= 0) {
        return ['ok' => false, 'code' => 401, 'message' => 'Authentication required.', 'user_id' => 0];
    }
    if ($suppliedId === null || $suppliedId === '') {
        return ['ok' => true, 'code' => 200, 'message' => 'ok', 'user_id' => $authId];
    }
    if (is_bool($suppliedId) || is_array($suppliedId) || !is_numeric($suppliedId) || (int) $suppliedId <= 0) {
        return ['ok' => false, 'code' => 400, 'message' => "Valid $fieldLabel is required.", 'user_id' => 0];
    }
    $targetId = (int) $suppliedId;
    if ($targetId !== $authId) {
        return [
            'ok' => false,
            'code' => 403,
            'message' => 'Forbidden: cannot access or modify another user account.',
            'user_id' => 0,
        ];
    }
    return ['ok' => true, 'code' => 200, 'message' => 'ok', 'user_id' => $authId];
}

function requireSelfOrForbidden(array $authUser, mixed $suppliedId, string $fieldLabel = 'user_id'): int
{
    $res = checkSelfOrForbidden($authUser, $suppliedId, $fieldLabel);
    if (!$res['ok']) {
        http_response_code($res['code']);
        echo json_encode([
            'success' => false,
            'status' => 'error',
            'message' => $res['message'],
            'data' => null,
        ]);
        exit;
    }
    return $res['user_id'];
}

/**
 * Housekeeping helper: deletes expired or revoked tokens older than retention window.
 */
function purgeExpiredAuthTokens(mysqli $conn): int
{
    if (!isUserTokensTableReady($conn)) {
        return 0;
    }
    $stmt = $conn->prepare("DELETE FROM user_tokens WHERE expires_at <= NOW() OR revoked_at IS NOT NULL");
    if (!$stmt) {
        return 0;
    }
    $stmt->execute();
    $deleted = max(0, (int) $stmt->affected_rows);
    $stmt->close();
    return $deleted;
}
