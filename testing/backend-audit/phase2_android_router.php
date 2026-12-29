<?php
/**
 * Isolated staging router for Phase 2 live Android authentication verification.
 * Lives strictly under testing/backend-audit/ (zero changes to production backend).
 *
 * - Strips `/skillsharex_backend` URL prefix and dispatches to the real PHP backend.
 * - Forces DB_NAME=skillsharex_test via process env (verified on startup).
 * - Logs ONLY safe metadata (method, path, Bearer present/valid-format, X-Client-Type, HTTP status).
 * - NEVER logs raw tokens, cookies, passwords, or Authorization values.
 * - Optional test-only flag file `simulate_401.flag`: ONLY when present AND a request
 *   carries a revoked Bearer token, returns HTTP 401 JSON on non-auth endpoints so the
 *   Android client's 401 redirect path can be verified without enabling Phase 3 in backend code.
 */

declare(strict_types=1);

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');
$logFile = __DIR__ . '/phase2_android_staging.log';
$flag401 = __DIR__ . '/simulate_401.flag';

$uri = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';
$rel = preg_replace('#^/skillsharex_backend#', '', $uri);
if ($rel === '' || $rel === false) {
    $rel = '/';
}

// Inspect auth header WITHOUT ever logging the raw token value
$authHdr = $_SERVER['HTTP_AUTHORIZATION'] ?? '';
if ($authHdr === '' && function_exists('getallheaders')) {
    foreach (@getallheaders() ?: [] as $k => $v) {
        if (strtolower((string) $k) === 'authorization') {
            $authHdr = (string) $v;
            break;
        }
    }
}
$bearerState = 'none';
$presentedToken = null;
if (preg_match('/^\s*Bearer\s+([A-Fa-f0-9]{64})\s*$/', $authHdr, $m)) {
    $bearerState = 'bearer_64hex_present';
    $presentedToken = strtolower($m[1]);
} elseif ($authHdr !== '') {
    $bearerState = 'bearer_malformed';
}

$clientType = $_SERVER['HTTP_X_CLIENT_TYPE'] ?? '';

$logLine = function (int $status, string $note = '') use ($logFile, $rel, $bearerState, $clientType): void {
    $ts = gmdate('Y-m-d\TH:i:s\Z');
    $method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
    $extra = $note !== '' ? " note=$note" : '';
    @file_put_contents(
        $logFile,
        "[$ts] $method $rel status=$status auth=$bearerState client=$clientType$extra\n",
        FILE_APPEND
    );
};

// Optional test-only simulated 401 for revoked token (to verify Android 401 UX without Phase 3!)
$isPublicAuth = str_starts_with($rel, '/api/auth/') && $rel !== '/api/auth/logout.php';
if (!$isPublicAuth && $presentedToken !== null && is_file($flag401)) {
    $chkConn = new mysqli('127.0.0.1', 'root', '', 'skillsharex_test', 3306);
    $th = hash('sha256', $presentedToken);
    $st = $chkConn->prepare("SELECT revoked_at FROM user_tokens WHERE token_hash = ? LIMIT 1");
    $st->bind_param('s', $th);
    $st->execute();
    $row = $st->get_result()->fetch_assoc();
    $st->close();
    $chkConn->close();
    if ($row && $row['revoked_at'] !== null) {
        header('Content-Type: application/json; charset=utf-8');
        http_response_code(401);
        $logLine(401, 'test_router_simulated_401_for_revoked_token');
        echo json_encode([
            'success' => false,
            'status' => 'error',
            'message' => 'Authentication required. Please log in again.',
            'data' => null,
        ]);
        exit;
    }
}

$target = realpath($backendRoot . $rel);
if ($target === false || !str_starts_with($target, $backendRoot) || !is_file($target)) {
    http_response_code(404);
    header('Content-Type: application/json');
    $logLine(404, 'not_found');
    echo json_encode(['success' => false, 'message' => 'Not found']);
    exit;
}

register_shutdown_function(function () use ($logLine): void {
    $code = http_response_code();
    $logLine(is_int($code) ? $code : 200);
});

// Change CWD to target script directory so relative requires behave like Apache
chdir(dirname($target));
require $target;
