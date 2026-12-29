<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

// Phase 3 Batch 2: Mandatory server-side authentication (SELF scope).
$authUser = requireAuth($conn);
$userId = requireSelfOrForbidden($authUser, $_GET['user_id'] ?? null, 'user_id');
$courseId = isset($_GET['course_id']) && is_numeric($_GET['course_id']) ? (int) $_GET['course_id'] : 0;

if ($courseId <= 0) {
    http_response_code(400);
    echo json_encode(["success" => false, "enrolled" => false, "status" => null]);
    exit;
}

$stmt = $conn->prepare("SELECT status FROM enrollments WHERE user_id = ? AND course_id = ? LIMIT 1");
$stmt->bind_param("ii", $userId, $courseId);
$stmt->execute();
$row = $stmt->get_result()->fetch_assoc();
$stmt->close();

$isEnrolled = $row !== null && $row['status'] !== 'cancelled';

echo json_encode([
    "success" => true,
    "enrolled" => $isEnrolled,
    "status" => $row['status'] ?? null
]);
