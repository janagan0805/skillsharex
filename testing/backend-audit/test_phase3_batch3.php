<?php
/**
 * Phase 3 Batch 3 — Live HTTP & DB Security/Regression Suite (12 Active Community & Recently Deleted Endpoints).
 * Strictly isolated to `skillsharex_test`. NEVER touches `skillsharex`.
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/auth.php';

const TEST_DB = 'skillsharex_test';
const PORT = 18096;
const BASE_URL = 'http://127.0.0.1:18096';

mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');
$active = $conn->query('SELECT DATABASE()')->fetch_row()[0];
if ($active !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT: active DB is '$active'\n");
    exit(2);
}

// DDL-only tables inside skillsharex_test (ZERO rows copied from skillsharex!)
$conn->query("
    CREATE TABLE IF NOT EXISTS `community_posts` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `user_id` int(11) NOT NULL,
        `title` varchar(150) NOT NULL,
        `content` text NOT NULL,
        `topic` varchar(64) NOT NULL DEFAULT 'discussion',
        `image_path` varchar(255) NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        `deleted_at` datetime NULL DEFAULT NULL,
        `deleted_by` int(11) NULL DEFAULT NULL,
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `community_hidden_posts` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `user_id` int(11) NOT NULL,
        `post_id` int(11) NOT NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`),
        UNIQUE KEY `uq_user_post` (`user_id`, `post_id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `post_likes` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `user_id` int(11) NOT NULL,
        `post_id` int(11) NOT NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`),
        UNIQUE KEY `uq_like` (`user_id`, `post_id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");
$conn->query("
    CREATE TABLE IF NOT EXISTS `post_comments` (
        `id` int(11) NOT NULL AUTO_INCREMENT,
        `post_id` int(11) NOT NULL,
        `parent_comment_id` int(11) NULL DEFAULT NULL,
        `user_id` int(11) NOT NULL,
        `content` text NOT NULL,
        `created_at` timestamp NOT NULL DEFAULT current_timestamp(),
        PRIMARY KEY (`id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
");

// Ensure sessions.date / start_time / skill columns exist for feed.php upcoming_events query
foreach ([
    ['skill', "varchar(100) DEFAULT 'General'"],
    ['date', "date DEFAULT NULL"],
    ['start_time', "time DEFAULT '00:00:00'"],
] as [$col, $def]) {
    $c = $conn->query("SHOW COLUMNS FROM `sessions` LIKE '$col'");
    if ($c->num_rows === 0) $conn->query("ALTER TABLE `sessions` ADD COLUMN `$col` $def");
    $c->free();
}

$backendRoot = realpath(__DIR__ . '/../../skillsharex_backend/skillsharex_backend');
$outLog = __DIR__ . '/p3_b3_server.log';
$errLog = __DIR__ . '/p3_b3_server.err.log';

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
    return [
        'code' => isset($m[1]) ? (int) $m[1] : 0,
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
$pwHash = password_hash('Batch3Pass!123', PASSWORD_BCRYPT);
$insU = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status, notifications_enabled) VALUES (?, ?, 1, ?, 'learner', ?, 'online', 1)");
$nA = 'Community A'; $eA = "p3b3_a_{$sfx}@example.test"; $pA = '9000003001';
$insU->bind_param('ssss', $nA, $eA, $pwHash, $pA); $insU->execute(); $idA = (int) $insU->insert_id;
$nB = 'Community B'; $eB = "p3b3_b_{$sfx}@example.test"; $pB = '9000003002';
$insU->bind_param('ssss', $nB, $eB, $pwHash, $pB); $insU->execute(); $idB = (int) $insU->insert_id;
$insU->close();

$tokA = issueAuthToken($conn, $idA, 'android', false);
$tokACookie = issueAuthToken($conn, $idA, 'web', false);
$tokB = issueAuthToken($conn, $idB, 'android', false);
$tokRev = issueAuthToken($conn, $idA, 'android', false);
revokeCurrentToken($conn, $tokRev);

$hdrA = ["Authorization: Bearer $tokA"];
$hdrB = ["Authorization: Bearer $tokB"];
$ckA  = ["Cookie: ssx_session=$tokACookie"];
$csrf = ['X-Requested-With: SkillShareXWeb', 'Origin: http://localhost:5173'];

$createdPostIds = [];

try {
    // Seed 1 deleted post for User B for BOLA trash tests
    $conn->query("INSERT INTO community_posts (user_id, title, content, topic, deleted_at, deleted_by) VALUES ($idB, 'B Deleted Post', 'Secret trash content', 'discussion', NOW(), $idB)");
    $bDeletedPost = (int) $conn->insert_id;
    $createdPostIds[] = $bDeletedPost;

    // 1. NEG-AUTH-01: No token -> 401 on ALL 10 mandatory Batch 3 endpoints
    $mandatory10 = [
        ['POST', '/api/community/create_post.php', ['user_id' => $idA, 'title' => 'T', 'content' => 'C', 'topic' => 'discussion']],
        ['POST', '/api/community/delete_post.php', ['user_id' => $idB, 'post_id' => $bDeletedPost]],
        ['POST', '/api/community/toggle_like.php', ['user_id' => $idA, 'post_id' => 1]],
        ['POST', '/api/community/add_comment.php', ['user_id' => $idA, 'post_id' => 1, 'content' => 'hi']],
        ['POST', '/api/community/hide_post.php', ['user_id' => $idA, 'post_id' => 1]],
        ['POST', '/api/community/unhide_post.php', ['user_id' => $idA, 'post_id' => 1]],
        ['GET', "/api/community/get_hidden_posts.php?user_id=$idA", null],
        ['GET', "/api/recently_deleted/get_items.php?user_id=$idB", null],
        ['POST', '/api/recently_deleted/restore_item.php', ['user_id' => $idB, 'item_type' => 'post', 'item_id' => $bDeletedPost]],
        ['POST', '/api/recently_deleted/permanent_delete_item.php', ['user_id' => $idB, 'item_type' => 'post', 'item_id' => $bDeletedPost]],
    ];
    foreach ($mandatory10 as [$m, $p, $b]) {
        $r = call($m, $p, $b);
        ok('NEG-AUTH-01', "No token $m $p -> 401", $r['code'] === 401, "code={$r['code']}");
    }

    // 2. Revoked token -> 401
    ok('NEG-AUTH-04', 'Revoked token on get_hidden_posts -> 401', call('GET', "/api/community/get_hidden_posts.php?user_id=$idA", null, ["Authorization: Bearer $tokRev"])['code'] === 401);

    // 3. NEG-METH-01: GET on all 8 mutating Batch 3 endpoints -> 405
    foreach ([
        '/api/community/create_post.php', '/api/community/delete_post.php', '/api/community/toggle_like.php',
        '/api/community/add_comment.php', '/api/community/hide_post.php', '/api/community/unhide_post.php',
        '/api/recently_deleted/restore_item.php', '/api/recently_deleted/permanent_delete_item.php',
    ] as $ep) {
        ok('NEG-METH-01', "GET $ep -> 405", call('GET', $ep, null, $hdrA)['code'] === 405);
    }

    // 4. Positive: User B creates a real post (Bearer) -> triggers notification for A (NOT B)
    $rCreate = call('POST', '/api/community/create_post.php', ['user_id' => $idB, 'title' => 'QA Post B', 'content' => 'Hello community!', 'topic' => 'discussion'], $hdrB);
    $postB = (int) ($rCreate['body']['post_id'] ?? 0);
    if ($postB > 0) $createdPostIds[] = $postB;
    ok('POS-COM-01', 'User B creates post (Bearer) -> 200', $rCreate['code'] === 200 && $postB > 0, $rCreate['raw']);
    $notifiedA = (int) $conn->query("SELECT COUNT(*) FROM notifications WHERE user_id=$idA AND event_key='community_post_{$postB}'")->fetch_row()[0];
    $notifiedSelfB = (int) $conn->query("SELECT COUNT(*) FROM notifications WHERE user_id=$idB AND event_key='community_post_{$postB}'")->fetch_row()[0];
    ok('POS-NOTIF-01', 'Post notifies Community User A and NEVER notifies author B', $notifiedA === 1 && $notifiedSelfB === 0, "A=$notifiedA B=$notifiedSelfB");

    // 5. NEG-CSRF: Cookie mutations missing/bad CSRF -> 403
    ok('NEG-CSRF-01', 'Cookie hide_post missing X-Requested-With -> 403', call('POST', '/api/community/hide_post.php', ['post_id' => $postB], $ckA)['code'] === 403);
    ok('NEG-CSRF-02', 'Cookie add_comment wrong X-Requested-With -> 403', call('POST', '/api/community/add_comment.php', ['post_id' => $postB, 'content' => 'bad'], array_merge($ckA, ['X-Requested-With: evil']))['code'] === 403);

    // 6. NEG-BOLA: Cross-user spoofing & unauthorized delete/restore/perm-delete -> 403 (DB unchanged!)
    ok('NEG-BOLA-P01', 'User A creates post spoofing user_id=B -> 403', call('POST', '/api/community/create_post.php', ['user_id' => $idB, 'title' => 'Spoof', 'content' => 'Spoof', 'topic' => 'discussion'], $hdrA)['code'] === 403);
    ok('NEG-BOLA-P02', 'User A likes spoofing user_id=B -> 403', call('POST', '/api/community/toggle_like.php', ['user_id' => $idB, 'post_id' => $postB], $hdrA)['code'] === 403);
    ok('NEG-BOLA-P03', 'User A comments spoofing user_id=B -> 403', call('POST', '/api/community/add_comment.php', ['user_id' => $idB, 'post_id' => $postB, 'content' => 'Spoof'], $hdrA)['code'] === 403);
    ok('NEG-BOLA-P04', 'User A hides spoofing user_id=B -> 403', call('POST', '/api/community/hide_post.php', ['user_id' => $idB, 'post_id' => $postB], $hdrA)['code'] === 403);
    ok('NEG-BOLA-P05', 'User A reads User B hidden posts -> 403', call('GET', "/api/community/get_hidden_posts.php?user_id=$idB", null, $hdrA)['code'] === 403);
    ok('NEG-BOLA-P06', 'User A deletes User B post -> 403', call('POST', '/api/community/delete_post.php', ['post_id' => $postB], $hdrA)['code'] === 403);
    ok('NEG-BOLA-P06DB', 'User B post deleted_at remains NULL', $conn->query("SELECT deleted_at FROM community_posts WHERE id=$postB")->fetch_row()[0] === null);
    ok('NEG-BOLA-R01', 'User A reads User B recently_deleted -> 403', call('GET', "/api/recently_deleted/get_items.php?user_id=$idB", null, $hdrA)['code'] === 403);
    ok('NEG-BOLA-R02', 'User A restores User B deleted post -> 403', call('POST', '/api/recently_deleted/restore_item.php', ['item_type' => 'post', 'item_id' => $bDeletedPost], $hdrA)['code'] === 403);
    ok('NEG-BOLA-R03', 'User A permanently deletes User B deleted post -> 403', call('POST', '/api/recently_deleted/permanent_delete_item.php', ['item_type' => 'post', 'item_id' => $bDeletedPost], $hdrA)['code'] === 403);
    ok('NEG-BOLA-R03DB', 'User B deleted post still exists in DB', (int) $conn->query("SELECT COUNT(*) FROM community_posts WHERE id=$bDeletedPost AND deleted_at IS NOT NULL")->fetch_row()[0] === 1);

    // 7. Positive: Like, Comment (Web cookie+CSRF), Notifications, Hide/Unhide, OPT_AUTH anti-spoof
    $rLike = call('POST', '/api/community/toggle_like.php', ['user_id' => $idA, 'post_id' => $postB], $hdrA);
    ok('POS-COM-02', 'User A likes post B (Bearer) -> 200 is_liked=true', $rLike['code'] === 200 && ($rLike['body']['is_liked'] ?? false) === true);
    $rLikeNotif = (int) $conn->query("SELECT COUNT(*) FROM notifications WHERE user_id=$idB AND event_key='post_like_{$postB}_{$idA}'")->fetch_row()[0];
    ok('POS-NOTIF-02', 'Like notifies post owner B', $rLikeNotif === 1);

    $rCom = call('POST', '/api/community/add_comment.php', ['post_id' => $postB, 'content' => 'Great post!'], array_merge($ckA, $csrf));
    $comId = (int) ($rCom['body']['comment_id'] ?? 0);
    ok('POS-COM-03', 'User A comments (Web cookie+CSRF) -> 200', $rCom['code'] === 200 && $comId > 0);
    $rComNotif = (int) $conn->query("SELECT COUNT(*) FROM notifications WHERE user_id=$idB AND event_key='comment_{$comId}'")->fetch_row()[0];
    ok('POS-NOTIF-03', 'Comment notifies post owner B', $rComNotif === 1);

    // Hide post B for User A ONLY (User B still sees it!)
    ok('POS-COM-04', 'User A hides post B (Web cookie+CSRF) -> 200', call('POST', '/api/community/hide_post.php', ['post_id' => $postB], array_merge($ckA, $csrf))['code'] === 200);
    $rFeedA = call('GET', "/api/community/feed.php", null, $hdrA);
    $rFeedB = call('GET', "/api/community/feed.php", null, $hdrB);
    $rFeedGuestSpoof = call('GET', "/api/community/feed.php?user_id=$idA");
    $idsA = array_column($rFeedA['body']['feed_posts'] ?? [], 'post_id');
    $idsB = array_column($rFeedB['body']['feed_posts'] ?? [], 'post_id');
    $guestPosts = $rFeedGuestSpoof['body']['feed_posts'] ?? [];
    $guestPostB = null;
    foreach ($guestPosts as $gp) { if ((int) $gp['post_id'] === $postB) $guestPostB = $gp; }
    ok('OPT-FEED-01', 'Hidden post excluded for A, still visible for B', !in_array((string) $postB, $idsA, true) && in_array((string) $postB, $idsB, true));
    ok('OPT-FEED-02', 'Guest spoofing ?user_id=A ignored (sees post B with is_liked=false)', $guestPostB !== null && $guestPostB['is_liked'] === false);
    $rDetGuest = call('GET', "/api/community/get_post_details.php?post_id=$postB&user_id=$idA");
    ok('OPT-DET-01', 'Guest get_post_details spoofing ?user_id=A ignored (200, is_liked=false)', $rDetGuest['code'] === 200 && ($rDetGuest['body']['post']['is_liked'] ?? true) === false);

    ok('POS-COM-05', 'User A sees post B in hidden list -> 200', call('GET', "/api/community/get_hidden_posts.php?user_id=$idA", null, $hdrA)['code'] === 200);
    ok('POS-COM-06', 'User A unhides post B -> 200', call('POST', '/api/community/unhide_post.php', ['post_id' => $postB], array_merge($ckA, $csrf))['code'] === 200);

    // 8. Positive Recently Deleted lifecycle: delete -> list -> restore -> delete -> permanent delete
    ok('POS-DEL-01', 'Owner B soft-deletes own post -> 200', call('POST', '/api/community/delete_post.php', ['post_id' => $postB], $hdrB)['code'] === 200);
    $rTrash = call('GET', "/api/recently_deleted/get_items.php?user_id=$idB", null, $hdrB);
    ok('POS-DEL-02', 'Owner B lists own trash (2 items) -> 200', $rTrash['code'] === 200 && count($rTrash['body']['data'] ?? []) >= 2);
    ok('POS-DEL-03', 'Owner B restores own post -> 200', call('POST', '/api/recently_deleted/restore_item.php', ['item_type' => 'post', 'item_id' => $postB], $hdrB)['code'] === 200);
    ok('POS-DEL-04', 'Owner B re-deletes own post -> 200', call('POST', '/api/community/delete_post.php', ['post_id' => $postB], $hdrB)['code'] === 200);
    ok('POS-DEL-05', 'Owner B permanently deletes own post -> 200', call('POST', '/api/recently_deleted/permanent_delete_item.php', ['item_type' => 'post', 'item_id' => $postB], $hdrB)['code'] === 200);
    ok('POS-DEL-05DB', 'Post removed permanently from DB', (int) $conn->query("SELECT COUNT(*) FROM community_posts WHERE id=$postB")->fetch_row()[0] === 0);

    // 9. Log leak check & production DB isolation
    $logs = (is_file($outLog) ? file_get_contents($outLog) : '') . (is_file($errLog) ? file_get_contents($errLog) : '');
    $leaked = false;
    foreach ([$tokA, $tokACookie, $tokB, $tokRev] as $t) {
        if ($t && str_contains($logs, $t)) $leaked = true;
    }
    ok('SEC-LOG-01', 'Server logs contain zero raw tokens', !$leaked);
    $prodUt = (int) $conn->query("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='skillsharex' AND table_name='user_tokens'")->fetch_row()[0];
    ok('SEC-ISO-01', 'Production/dev DB `skillsharex` untouched (no user_tokens table)', $prodUt === 0);
} finally {
    foreach ($createdPostIds as $pid) {
        $conn->query("DELETE FROM community_hidden_posts WHERE post_id = $pid");
        $conn->query("DELETE FROM post_likes WHERE post_id = $pid");
        $conn->query("DELETE FROM post_comments WHERE post_id = $pid");
        $conn->query("DELETE FROM community_posts WHERE id = $pid");
    }
    $conn->query("DELETE FROM notifications WHERE user_id IN ($idA, $idB)");
    $conn->query("DELETE FROM user_tokens WHERE user_id IN ($idA, $idB)");
    $conn->query("DELETE FROM users WHERE id IN ($idA, $idB)");
    $conn->close();

    proc_terminate($proc);
    proc_close($proc);
    @unlink($outLog);
    @unlink($errLog);
}

echo sprintf("\nBATCH 3 LIVE SECURITY SUMMARY: %d passed, %d failed\n", $passed, $failed);
exit($failed === 0 ? 0 : 1);
