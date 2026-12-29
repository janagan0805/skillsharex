<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(["success" => false, "message" => "POST method required"]);
    exit;
}

// Phase 3 Batch 4: Mandatory server-side authentication + CSRF (OWNER scope).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$input = json_decode(file_get_contents("php://input"), true);
if (!is_array($input)) $input = $_POST;

$userId = requireSelfOrForbidden($authUser, $input['user_id'] ?? null, 'user_id');
$notificationId = isset($input['notification_id']) && is_numeric($input['notification_id']) ? (int) $input['notification_id'] : 0;
$markAll = !empty($input['mark_all']);

if ($markAll) {
    $stmt = $conn->prepare("UPDATE notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0");
    $stmt->bind_param("i", $userId);
    $ok = $stmt->execute();
    $stmt->close();
    echo json_encode(["success" => $ok, "message" => $ok ? "All notifications marked as read" : "Failed to update"]);
    exit;
}

if ($notificationId <= 0) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Valid Notification ID required"]);
    exit;
}

// Explicit ownership check (404 missing vs 403 another user's notification)
$chk = $conn->prepare("SELECT user_id FROM notifications WHERE id = ? LIMIT 1");
$chk->bind_param("i", $notificationId);
$chk->execute();
$nRow = $chk->get_result()->fetch_assoc();
$chk->close();

if (!$nRow) {
    http_response_code(404);
    echo json_encode(["success" => false, "message" => "Notification not found"]);
    exit;
}
if ((int) $nRow['user_id'] !== $userId) {
    http_response_code(403);
    echo json_encode(["success" => false, "message" => "Forbidden: You do not own this notification."]);
    exit;
}

$stmt = $conn->prepare("UPDATE notifications SET is_read = 1 WHERE id = ? AND user_id = ?");
$stmt->bind_param("ii", $notificationId, $userId);
$ok = $stmt->execute();
$stmt->close();

echo json_encode(["success" => $ok, "message" => $ok ? "Notification marked as read" : "Failed to update"]);
