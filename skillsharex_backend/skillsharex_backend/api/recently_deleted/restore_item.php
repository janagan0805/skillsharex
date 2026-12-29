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
$itemType = strtolower(trim((string) ($input['item_type'] ?? '')));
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
        $stmt = $conn->prepare("SELECT id, user_id, deleted_at FROM community_posts WHERE id = ? FOR UPDATE");
        $stmt->bind_param("i", $itemId);
        $stmt->execute();
        $row = $stmt->get_result()->fetch_assoc();
        $stmt->close();

        if (!$row) {
            $conn->rollback();
            http_response_code(404);
            echo json_encode(["success" => false, "message" => "Post not found."]);
            exit;
        }
        if ((int) $row['user_id'] !== $userId) {
            $conn->rollback();
            http_response_code(403);
            echo json_encode(["success" => false, "message" => "Forbidden: You can only restore your own posts."]);
            exit;
        }
        if ($row['deleted_at'] === null) {
            $conn->commit();
            echo json_encode(["success" => true, "message" => "Post is already active."]);
            exit;
        }

        $upd = $conn->prepare("UPDATE community_posts SET deleted_at = NULL, deleted_by = NULL WHERE id = ? AND user_id = ?");
        $upd->bind_param("ii", $itemId, $userId);
        $upd->execute();
        $upd->close();

        $conn->commit();
        echo json_encode(["success" => true, "message" => "Community post restored to your feed."]);
    } catch (Throwable $e) {
        $conn->rollback();
        error_log("restore_item.php post error: " . $e->getMessage());
        http_response_code(500);
        echo json_encode(["success" => false, "message" => "Failed to restore post."]);
    }
    $conn->close();
    exit;
}

// item_type === 'course' (restore ONLY current user's user_deleted_courses entry)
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
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "This course was permanently deleted and cannot be restored."]);
    exit;
}

$del = $conn->prepare("
    DELETE FROM user_deleted_courses
    WHERE user_id = ? AND course_id = ? AND course_type = ? AND permanently_deleted_at IS NULL
");
$del->bind_param("iis", $userId, $itemId, $courseType);
$ok = $del->execute();
$del->close();

echo json_encode([
    "success" => $ok,
    "message" => $ok ? "Course restored to your My Courses." : "Failed to restore course."
]);
$conn->close();
