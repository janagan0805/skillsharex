<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(["success" => false, "message" => "POST method required"]);
    exit;
}

// Phase 3 Batch 3: Mandatory server-side authentication + CSRF (OWNER scope).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$input = json_decode(file_get_contents("php://input"), true);
if (!is_array($input)) {
    $input = $_POST;
}

$userId = requireSelfOrForbidden($authUser, $input['user_id'] ?? null, 'user_id');
$itemType = isset($input['item_type']) ? strtolower(trim((string) $input['item_type'])) : '';
$itemId = isset($input['item_id']) && is_numeric($input['item_id']) ? (int) $input['item_id'] : 0;
$courseType = isset($input['course_type']) ? strtolower(trim((string) $input['course_type'])) : '';

if ($itemId <= 0 || !in_array($itemType, ['post', 'course'], true)) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Valid item_type ('post' or 'course') and item_id are required"]);
    exit;
}

if ($itemType === 'post') {
    $conn->begin_transaction();
    try {
        $chk = $conn->prepare("SELECT user_id, deleted_at FROM community_posts WHERE id = ? FOR UPDATE");
        $chk->bind_param("i", $itemId);
        $chk->execute();
        $post = $chk->get_result()->fetch_assoc();
        $chk->close();

        if (!$post) {
            $conn->rollback();
            http_response_code(404);
            echo json_encode(["success" => false, "message" => "Post not found."]);
            exit;
        }
        if ((int) $post['user_id'] !== $userId) {
            $conn->rollback();
            http_response_code(403);
            echo json_encode(["success" => false, "message" => "Forbidden: Only the post owner can permanently delete this post."]);
            exit;
        }
        if ($post['deleted_at'] === null) {
            $conn->rollback();
            http_response_code(400);
            echo json_encode(["success" => false, "message" => "Move the post to Recently Deleted before permanent deletion."]);
            exit;
        }

        // Remove dependent rows cleanly then permanently delete the post
        foreach (['community_hidden_posts', 'post_likes', 'post_comments'] as $tbl) {
            $d = $conn->prepare("DELETE FROM `$tbl` WHERE post_id = ?");
            $d->bind_param("i", $itemId);
            $d->execute();
            $d->close();
        }
        $delPost = $conn->prepare("DELETE FROM community_posts WHERE id = ? AND user_id = ?");
        $delPost->bind_param("ii", $itemId, $userId);
        $delPost->execute();
        $delPost->close();

        $conn->commit();
        echo json_encode(["success" => true, "message" => "Post permanently deleted."]);
    } catch (Throwable $e) {
        $conn->rollback();
        error_log("permanent_delete_item post error: " . $e->getMessage());
        http_response_code(500);
        echo json_encode(["success" => false, "message" => "Failed to permanently delete post."]);
    }
    $conn->close();
    exit;
}

// item_type === 'course'
// Never deletes the original shared course or affects other users!
if (!in_array($courseType, ['enrolled', 'created'], true)) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Valid course_type ('enrolled' or 'created') is required"]);
    exit;
}

$chk = $conn->prepare("
    SELECT id, permanently_deleted_at
    FROM user_deleted_courses
    WHERE user_id = ? AND course_id = ? AND course_type = ?
    LIMIT 1
");
$chk->bind_param("iis", $userId, $itemId, $courseType);
$chk->execute();
$row = $chk->get_result()->fetch_assoc();
$chk->close();

if (!$row) {
    http_response_code(404);
    echo json_encode(["success" => false, "message" => "Deleted course not found for this user."]);
    exit;
}
if ($row['permanently_deleted_at'] !== null) {
    echo json_encode(["success" => true, "message" => "Course was already permanently removed from your account."]);
    exit;
}

$upd = $conn->prepare("
    UPDATE user_deleted_courses
    SET permanently_deleted_at = NOW()
    WHERE user_id = ? AND course_id = ? AND course_type = ?
");
$upd->bind_param("iis", $userId, $itemId, $courseType);
$ok = $upd->execute();
$upd->close();

echo json_encode([
    "success" => $ok,
    "message" => $ok ? "Course permanently removed from your My Courses." : "Failed to permanently delete course."
]);
$conn->close();
