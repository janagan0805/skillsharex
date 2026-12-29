<?php
/**
 * Phase 3 Batch 1 — Live HTTP & DB Security/Regression Test Suite.
 * Strictly isolated to `skillsharex_test`. Cleans up all synthetic records.
 * NEVER touches `skillsharex`.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

const TEST_DB = 'skillsharex_test';
const PORT = 18094;
const BASE_URL = 'http://127.0.0.1:18094';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');
$active = $conn->query('SELECT DATABASE()')->fetch_row()[0];
if ($active !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT: active DB is '$active'\n");
    exit(2);
}

// Ensure DDL-only supporting tables exist in skillsharex_test (zero rows copied from skillsharex!)
$conn->query("
    CREATE TABLE IF NOT EXISTS `courses` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `user_id` int(11) NOT NULL,
        `title` varchar(255) NOT NULL,
        `category` varchar(100) DEFAULT NULL,
        `description` text DEFAULT NULL,
        `image_path` varchar(255) DEFAULT NULL,
        `rating` decimal(2,1) DEFAULT 0.0,
        `rating_count` int(11) DEFAULT 0,
        `status` enum('active','inactive') NOT NULL DEFAULT 'active',
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `user_deleted_courses` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `user_id` int(11) NOT NULL,
        `course_id` int(11) NOT NULL,
        `course_type` enum('created','enrolled') NOT NULL DEFAULT 'created',
        `deleted_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `sessions` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `mentor_id` int(11) NOT NULL,
        `learner_id` int(11) DEFAULT NULL,
        `title` varchar(255) DEFAULT NULL,
        `status` varchar(50) DEFAULT 'scheduled',
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");

// Ensure notifications_enabled column exists on test users table (idempotent)
$colChk = $conn->query("SHOW COLUMNS FROM users LIKE 'notifications_enabled'");
if ($colChk->num_rows === 0) {
    $conn->query("ALTER TABLE users ADD COLUMN `notifications_enabled` tinyint(1) NOT NULL DEFAULT 1");
}
$colChk->free();

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');
$outLog = __DIR__ . '/p3_b1_server.log';
$errLog = __DIR__ . '/p3_b1_server.err.log';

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
$emailA = "p3b1_a_{$sfx}@example.test";
$emailB = "p3b1_b_{$sfx}@example.test";
$pwHash = password_hash('Batch1Pass!123', PASSWORD_BCRYPT);

$st = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status) VALUES (?, ?, 1, ?, ?, ?, 'online')");
$na = 'QA User A'; $ra = 'learner'; $pa = '9000000101';
$st->bind_param('sssss', $na, $emailA, $pwHash, $ra, $pa);
$st->execute();
$idA = (int) $st->insert_id;

$nb = 'QA User B'; $rb = 'mentor'; $pb = '9000000202';
$st->bind_param('sssss', $nb, $emailB, $pwHash, $rb, $pb);
$st->execute();
$idB = (int) $st->insert_id;
$st->close();

// Seed synthetic courses for User B (1 active + 1 inactive)
$cs = $conn->prepare("INSERT INTO courses (user_id, title, category, description, status) VALUES (?, ?, 'Testing', 'Synthetic course', ?)");
$tAct = 'Active Mentor Course'; $sAct = 'active';
$cs->bind_param('iss', $idB, $tAct, $sAct);
$cs->execute();
$cActId = (int) $cs->insert_id;
$tInact = 'Draft Mentor Course'; $sInact = 'inactive';
$cs->bind_param('iss', $idB, $tInact, $sInact);
$cs->execute();
$cInactId = (int) $cs->insert_id;
$cs->close();

// Issue real tokens in skillsharex_test
$tokA = issueAuthToken($conn, $idA, 'android', false);
$tokACookie = issueAuthToken($conn, $idA, 'web', false);
$tokB = issueAuthToken($conn, $idB, 'android', false);

// Expired token for User A
$tokExp = generateOpaqueToken();
$expHash = hashAuthToken($tokExp);
$conn->query("INSERT INTO user_tokens (user_id, token_hash, client_type, last_used_at, expires_at) VALUES ($idA, '$expHash', 'android', DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY))");

$tokensIssued = [$tokA, $tokACookie, $tokB, $tokExp];

try {
    // 1. NEG-AUTH: Unauthenticated -> 401 on ALL 7 mandatory Batch 1 endpoints
    $protected = [
        ['POST', '/api/auth/logout.php', ['user_id' => $idA]],
        ['GET', "/api/user/get_user.php?user_id={$idA}", null],
        ['GET', "/api/profile/get_profile.php?user_id={$idA}", null],
        ['POST', '/api/profile/update_profile.php', ['user_id' => $idA, 'full_name' => 'Spoof']],
        ['POST', '/api/profile/update_skills.php', ['user_id' => $idA, 'skill_name' => 'Hack']],
        ['POST', '/api/profile/upload_profile_image.php', ['user_id' => $idA]],
        ['GET', "/api/profile/get_my_courses.php?user_id={$idA}", null],
    ];
    foreach ($protected as [$m, $p, $b]) {
        $r = call($m, $p, $b);
        ok('NEG-AUTH-01', "No token $m $p -> 401", $r['code'] === 401, "code={$r['code']} raw={$r['raw']}");
    }

    // 2. Forged, malformed (with valid cookie!), and expired tokens -> 401
    $fake = bin2hex(random_bytes(32));
    ok('NEG-AUTH-02', 'Forged token on get_profile -> 401', call('GET', "/api/profile/get_profile.php?user_id={$idA}", null, ["Authorization: Bearer $fake"])['code'] === 401);
    ok('NEG-AUTH-03', 'Malformed Bearer does NOT fall back to cookie -> 401', call('GET', "/api/profile/get_profile.php?user_id={$idA}", null, ['Authorization: Bearer not-valid', "Cookie: ssx_session=$tokACookie"])['code'] === 401);
    ok('NEG-AUTH-05', 'Expired token on get_profile -> 401', call('GET', "/api/profile/get_profile.php?user_id={$idA}", null, ["Authorization: Bearer $tokExp"])['code'] === 401);

    // 3. NEG-METH: Wrong HTTP verbs -> 405
    foreach (['/api/auth/logout.php', '/api/profile/update_profile.php', '/api/profile/update_skills.php', '/api/profile/upload_profile_image.php'] as $ep) {
        $r = call('GET', $ep, null, ["Authorization: Bearer $tokA"]);
        ok('NEG-METH-01', "GET $ep -> 405", $r['code'] === 405, "code={$r['code']}");
    }

    // 4. NEG-BOLA: User A acting on User B -> 403 (and DB unchanged!)
    $hdrA = ["Authorization: Bearer $tokA"];
    ok('NEG-BOLA-01', 'User A reads User B get_profile -> 403', call('GET', "/api/profile/get_profile.php?user_id={$idB}", null, $hdrA)['code'] === 403);
    ok('NEG-BOLA-02', 'User A updates User B update_profile -> 403', call('POST', '/api/profile/update_profile.php', ['user_id' => $idB, 'full_name' => 'Hacked'], $hdrA)['code'] === 403);
    $nameB = $conn->query("SELECT full_name FROM users WHERE id={$idB}")->fetch_row()[0];
    ok('NEG-BOLA-02DB', 'User B full_name unchanged after cross-user attack', $nameB === 'QA User B', $nameB);
    // Send form-urlencoded body matching upload_profile_image.php's $_POST contract
    $formCtx = stream_context_create([
        'http' => [
            'method' => 'POST',
            'header' => "Content-Type: application/x-www-form-urlencoded\r\nAccept: application/json\r\nAuthorization: Bearer $tokA\r\n",
            'content' => http_build_query(['user_id' => $idB]),
            'ignore_errors' => true,
            'timeout' => 8,
        ],
    ]);
    @file_get_contents(BASE_URL . '/api/profile/upload_profile_image.php', false, $formCtx);
    preg_match('/\s(\d{3})\s?/', $http_response_header[0] ?? 'HTTP/1.1 0', $um);
    $upCode = isset($um[1]) ? (int) $um[1] : 0;
    ok('NEG-BOLA-03', 'User A uploads avatar for User B (form POST) -> 403', $upCode === 403, "code=$upCode");
    ok('NEG-BOLA-18', 'User A calls logout with user_id=B -> 403', call('POST', '/api/auth/logout.php', ['user_id' => $idB], $hdrA)['code'] === 403);
    ok('NEG-BOLA-USR', 'User A reads User B get_user -> 403', call('GET', "/api/user/get_user.php?user_id={$idB}", null, $hdrA)['code'] === 403);
    ok('NEG-BOLA-SKL', 'User A modifies User B update_skills -> 403', call('POST', '/api/profile/update_skills.php', ['user_id' => $idB, 'skill_name' => 'Spoof'], $hdrA)['code'] === 403);
    ok('NEG-BOLA-MYC', 'User A reads User B get_my_courses -> 403', call('GET', "/api/profile/get_my_courses.php?user_id={$idB}", null, $hdrA)['code'] === 403);

    // 5. NEG-CSRF: Cookie-authenticated mutations require X-Requested-With: SkillShareXWeb + trusted Origin
    $ckHdr = ["Cookie: ssx_session=$tokACookie"];
    ok('NEG-CSRF-01', 'Cookie update_profile missing X-Requested-With -> 403', call('POST', '/api/profile/update_profile.php', ['full_name' => 'NoCSRF'], $ckHdr)['code'] === 403);
    ok('NEG-CSRF-02', 'Cookie update_profile wrong X-Requested-With -> 403', call('POST', '/api/profile/update_profile.php', ['full_name' => 'BadCSRF'], array_merge($ckHdr, ['X-Requested-With: evil']))['code'] === 403);
    ok('NEG-CSRF-03', 'Cookie update_profile evil Origin -> 403', call('POST', '/api/profile/update_profile.php', ['full_name' => 'EvilOrg'], array_merge($ckHdr, ['X-Requested-With: SkillShareXWeb', 'Origin: https://evil.example']))['code'] === 403);
    ok('NEG-CSRF-LO', 'Cookie logout missing X-Requested-With -> 403 (token kept active)', call('POST', '/api/auth/logout.php', [], $ckHdr)['code'] === 403 && getAuthenticatedUser($conn, $tokACookie) !== null);

    // 6. POS-AND: Valid Android Bearer (NO X-Requested-With required!)
    $rGU = call('GET', "/api/user/get_user.php?user_id={$idA}", null, $hdrA);
    ok('POS-AND-USR', 'Android Bearer get_user own profile -> 200', $rGU['code'] === 200 && ($rGU['body']['success'] ?? false) === true);
    $rGP = call('GET', "/api/profile/get_profile.php?user_id={$idA}", null, $hdrA);
    ok('POS-AND-PRF', 'Android Bearer get_profile own PII -> 200', $rGP['code'] === 200 && ($rGP['body']['data']['email'] ?? '') === $emailA);
    $rUP = call('POST', '/api/profile/update_profile.php', ['user_id' => $idA, 'full_name' => 'QA User A Updated'], $hdrA);
    ok('POS-AND-UPD', 'Android Bearer update_profile without CSRF header -> 200', $rUP['code'] === 200 && ($rUP['body']['status'] ?? '') === 'success');
    $rSK = call('POST', '/api/profile/update_skills.php', ['user_id' => $idA, 'skill_name' => 'PHPUnitQA', 'type' => 'learner'], $hdrA);
    ok('POS-AND-SKL', 'Android Bearer update_skills own -> 200', $rSK['code'] === 200 && ($rSK['body']['status'] ?? '') === 'success');
    $rMC = call('GET', "/api/profile/get_my_courses.php?user_id={$idB}", null, ["Authorization: Bearer $tokB"]);
    ok('POS-AND-MYC', 'Android Bearer User B get_my_courses -> 200 (2 courses)', $rMC['code'] === 200 && count($rMC['body']['data'] ?? []) === 2);

    // 7. VULN-005 regression with valid auth token
    $rImgBad = call('POST', '/api/profile/update_profile.php', ['user_id' => $idA, 'profile_image' => 'javascript:alert(1)'], $hdrA);
    ok('POS-REG-01', 'VULN-005 rejects javascript: URL with 400 when authenticated', $rImgBad['code'] === 400);

    // 8. POS-WEB: Valid Cookie + X-Requested-With: SkillShareXWeb
    $rWebUpd = call('POST', '/api/profile/update_profile.php', ['full_name' => 'QA User A Web'], array_merge($ckHdr, ['X-Requested-With: SkillShareXWeb', 'Origin: http://localhost:5173']));
    ok('POS-WEB-01', 'Web cookie update_profile with valid CSRF + allowed Origin -> 200', $rWebUpd['code'] === 200 && ($rWebUpd['body']['status'] ?? '') === 'success');

    // 9. OPT_AUTH get_user_courses.php visibility
    $rGuestCourses = call('GET', "/api/profile/get_user_courses.php?user_id={$idB}");
    $rOtherCourses = call('GET', "/api/profile/get_user_courses.php?user_id={$idB}", null, $hdrA);
    $rOwnerCourses = call('GET', "/api/profile/get_user_courses.php?user_id={$idB}", null, ["Authorization: Bearer $tokB"]);
    ok('POS-OPT-GST', 'Guest viewing Mentor B courses sees active ONLY (1)', $rGuestCourses['code'] === 200 && count($rGuestCourses['body']['data'] ?? []) === 1 && ($rGuestCourses['body']['data'][0]['status'] ?? '') === 'active');
    ok('POS-OPT-OTH', 'User A viewing Mentor B courses sees active ONLY (1)', $rOtherCourses['code'] === 200 && count($rOtherCourses['body']['data'] ?? []) === 1);
    ok('POS-OPT-OWN', 'Owner Mentor B sees active + draft (2)', $rOwnerCourses['code'] === 200 && count($rOwnerCourses['body']['data'] ?? []) === 2);

    // 10. Logout revokes Bearer token & subsequent call returns 401!
    $rOutA = call('POST', '/api/auth/logout.php', ['user_id' => $idA], $hdrA);
    ok('POS-OUT-AND', 'Android Bearer logout -> 200 & revokes token', $rOutA['code'] === 200 && getAuthenticatedUser($conn, $tokA) === null);
    ok('NEG-AUTH-04', 'Revoked token on get_profile -> 401', call('GET', "/api/profile/get_profile.php?user_id={$idA}", null, $hdrA)['code'] === 401);

    // Cookie logout clears cookie & revokes token
    $rOutW = call('POST', '/api/auth/logout.php', [], array_merge($ckHdr, ['X-Requested-With: SkillShareXWeb', 'Origin: http://localhost:5173']));
    $ckCleared = false;
    foreach ($rOutW['cookies'] as $ck) {
        if (str_contains($ck, 'ssx_session=;') || str_contains($ck, 'ssx_session=deleted') || stripos($ck, 'expires=') !== false) {
            $ckCleared = true;
        }
    }
    ok('POS-OUT-WEB', 'Web cookie logout -> 200, revokes token & clears cookie', $rOutW['code'] === 200 && $ckCleared && getAuthenticatedUser($conn, $tokACookie) === null);

    // 11. Zero raw tokens in server logs + production DB untouched
    $logs = (is_file($outLog) ? file_get_contents($outLog) : '') . (is_file($errLog) ? file_get_contents($errLog) : '');
    $leaked = false;
    foreach ($tokensIssued as $t) {
        if ($t && str_contains($logs, $t)) $leaked = true;
    }
    ok('SEC-LOG-01', 'Server logs contain zero raw tokens', !$leaked);
    $prodUt = (int) $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
    ok('SEC-ISO-01', 'Production/dev DB `skillsharex` untouched (no user_tokens table)', $prodUt === 0);
} finally {
    $conn->query("DELETE FROM user_skills WHERE user_id IN ($idA, $idB)");
    $conn->query("DELETE FROM skills WHERE name = 'PHPUnitQA'");
    $conn->query("DELETE FROM courses WHERE id IN ($cActId, $cInactId)");
    $conn->query("DELETE FROM user_tokens WHERE user_id IN ($idA, $idB)");
    $conn->query("DELETE FROM users WHERE id IN ($idA, $idB)");
    $conn->close();

    proc_terminate($proc);
    proc_close($proc);
    @unlink($outLog);
    @unlink($errLog);
}

echo sprintf("\nBATCH 1 LIVE SECURITY SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
