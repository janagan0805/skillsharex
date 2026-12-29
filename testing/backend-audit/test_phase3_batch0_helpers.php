<?php
/**
 * Phase 3 Batch 0 — Unit Tests for Shared Auth/CSRF/Identity Helpers
 * in config/auth.php.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

$passed = 0;
$failed = 0;

function t(string $label, bool $cond, string $detail = ''): void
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

$tok = generateOpaqueToken();
$tok2 = generateOpaqueToken();

// 1. isCookieAuthenticatedRequest()
t('Cookie-only valid 64-hex detected as cookie auth', isCookieAuthenticatedRequest([], [AUTH_COOKIE_NAME => $tok]) === true);
t('Bearer header takes precedence (NOT cookie auth)', isCookieAuthenticatedRequest(['HTTP_AUTHORIZATION' => "Bearer $tok"], [AUTH_COOKIE_NAME => $tok2]) === false);
t('Bearer-only without cookie is NOT cookie auth', isCookieAuthenticatedRequest(['HTTP_AUTHORIZATION' => "Bearer $tok"], []) === false);
t('Malformed Bearer header with cookie is NOT treated as cookie auth', isCookieAuthenticatedRequest(['HTTP_AUTHORIZATION' => 'Bearer bad'], [AUTH_COOKIE_NAME => $tok]) === false);
t('Malformed cookie token is NOT cookie auth', isCookieAuthenticatedRequest([], [AUTH_COOKIE_NAME => 'short']) === false);
t('No header and no cookie is NOT cookie auth', isCookieAuthenticatedRequest([], []) === false);

// 2. checkCsrfForCookieAuth()
t('Android Bearer request passes CSRF check without X-Requested-With', checkCsrfForCookieAuth(['HTTP_AUTHORIZATION' => "Bearer $tok"], [])['ok'] === true);
t('Cookie request missing X-Requested-With rejected', checkCsrfForCookieAuth([], [AUTH_COOKIE_NAME => $tok])['ok'] === false);
t('Cookie request wrong X-Requested-With rejected', checkCsrfForCookieAuth(['HTTP_X_REQUESTED_WITH' => 'evil'], [AUTH_COOKIE_NAME => $tok])['ok'] === false);
t('Cookie request valid X-Requested-With + no Origin accepted', checkCsrfForCookieAuth(['HTTP_X_REQUESTED_WITH' => 'SkillShareXWeb'], [AUTH_COOKIE_NAME => $tok])['ok'] === true);
t('Cookie request valid X-Requested-With + same-origin Host accepted', checkCsrfForCookieAuth(['HTTP_X_REQUESTED_WITH' => 'SkillShareXWeb', 'HTTP_ORIGIN' => 'https://app.example.test:8443', 'HTTP_HOST' => 'app.example.test:8443'], [AUTH_COOKIE_NAME => $tok])['ok'] === true);
t('Cookie request valid X-Requested-With + dev allowlisted Origin accepted', checkCsrfForCookieAuth(['HTTP_X_REQUESTED_WITH' => 'SkillShareXWeb', 'HTTP_ORIGIN' => 'http://localhost:5173', 'HTTP_HOST' => '127.0.0.1:80'], [AUTH_COOKIE_NAME => $tok])['ok'] === true);
t('Cookie request valid X-Requested-With + evil Origin rejected', checkCsrfForCookieAuth(['HTTP_X_REQUESTED_WITH' => 'SkillShareXWeb', 'HTTP_ORIGIN' => 'https://evil.example', 'HTTP_HOST' => 'app.example.test'], [AUTH_COOKIE_NAME => $tok])['ok'] === false);
t('Cookie request valid X-Requested-With + null Origin rejected', checkCsrfForCookieAuth(['HTTP_X_REQUESTED_WITH' => 'SkillShareXWeb', 'HTTP_ORIGIN' => 'null', 'HTTP_HOST' => 'app.example.test'], [AUTH_COOKIE_NAME => $tok])['ok'] === false);

// 3. checkSelfOrForbidden()
$auth = ['id' => 42, 'role' => 'learner'];
$rOmit = checkSelfOrForbidden($auth, null);
t('Omitted user_id defaults strictly to auth id', $rOmit['ok'] === true && $rOmit['user_id'] === 42);
$rEmpty = checkSelfOrForbidden($auth, '');
t('Empty string user_id defaults strictly to auth id', $rEmpty['ok'] === true && $rEmpty['user_id'] === 42);
$rMatch = checkSelfOrForbidden($auth, '42');
t('Matching user_id string accepted', $rMatch['ok'] === true && $rMatch['user_id'] === 42);
$rMatchInt = checkSelfOrForbidden($auth, 42);
t('Matching user_id int accepted', $rMatchInt['ok'] === true && $rMatchInt['user_id'] === 42);
$rMismatch = checkSelfOrForbidden($auth, '99');
t('Mismatched user_id returns 403 Forbidden (NOT silently rewritten)', $rMismatch['ok'] === false && $rMismatch['code'] === 403);
$rZero = checkSelfOrForbidden($auth, 0);
t('Zero user_id returns 400', $rZero['ok'] === false && $rZero['code'] === 400);
$rNeg = checkSelfOrForbidden($auth, -5);
t('Negative user_id returns 400', $rNeg['ok'] === false && $rNeg['code'] === 400);
$rAlpha = checkSelfOrForbidden($auth, 'abc');
t('Non-numeric user_id returns 400', $rAlpha['ok'] === false && $rAlpha['code'] === 400);
$rBool = checkSelfOrForbidden($auth, true);
t('Boolean user_id returns 400', $rBool['ok'] === false && $rBool['code'] === 400);
$rUnauth = checkSelfOrForbidden(['id' => 0], 42);
t('Missing auth id returns 401', $rUnauth['ok'] === false && $rUnauth['code'] === 401);

echo sprintf("\nBATCH 0 HELPER SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
