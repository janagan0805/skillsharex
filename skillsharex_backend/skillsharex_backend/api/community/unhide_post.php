<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(["success" => false, "message" => "POST method required"]);
    exit;
}

// Phase 3 Batch 3: Mandatory server-side authentication + CSRF (SELF scope).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$input = json_decode(file_get_contents("php://input"), true);
if (!is_array($input)) {
    $input = $_POST;
}

$userId = requireSelfOrForbidden($authUser, $input['user_id'] ?? null, 'user_id');
$postId = isset($input['post_id']) && is_numeric($input['post_id']) ? (int) $input['post_id'] : 0;

if ($postId <= 0) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Valid post_id is required"]);
    exit;
}

// Verify user exists
$uStmt = $conn->prepare("SELECT id FROM users WHERE id = ? LIMIT 1");
$uStmt->bind_param("i", $userId);
$uStmt->execute();
$userExists = $uStmt->get_result()->num_rows > 0;
$uStmt->close();
if (!$userExists) {
    http_response_code(404);
    echo json_encode(["success" => false, "message" => "User not found"]);
    exit;
}

// Remove ONLY this user's hide record (never affects other users)
$stmt = $conn->prepare("DELETE FROM community_hidden_posts WHERE user_id = ? AND post_id = ?");
$stmt->bind_param("ii", $userId, $postId);
$ok = $stmt->execute();
$stmt->close();

echo json_encode([
    "success" => $ok,
    "message" => $ok ? "Post restored to your Community feed." : "Failed to unhide post."
]);
$conn->close();
