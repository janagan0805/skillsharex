<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

// Phase 3 Batch 4: Mandatory server-side authentication (SELF scope).
$authUser = requireAuth($conn);
$userId = requireSelfOrForbidden($authUser, $_GET['user_id'] ?? null, 'user_id');

$sql = "
SELECT id, user_id, title, message, type, target_type, target_id, is_read, created_at
FROM notifications
WHERE user_id = ?
ORDER BY created_at DESC
LIMIT 50
";

$stmt = $conn->prepare($sql);
$stmt->bind_param("i", $userId);
$stmt->execute();
$result = $stmt->get_result();

$items = [];
while ($row = $result->fetch_assoc()) {
    $items[] = [
        "id" => (int) $row['id'],
        "title" => $row['title'],
        "message" => $row['message'],
        "type" => $row['type'],
        "target_type" => $row['target_type'],
        "target_id" => $row['target_id'] !== null ? (int) $row['target_id'] : null,
        "is_read" => (int) $row['is_read'] === 1,
        "created_at" => $row['created_at']
    ];
}
$stmt->close();

echo json_encode([
    "success" => true,
    "message" => "Notifications fetched successfully",
    "data" => $items
]);
