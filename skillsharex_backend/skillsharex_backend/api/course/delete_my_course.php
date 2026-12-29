<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(["success" => false, "message" => "POST method required"]);
    exit;
}

// Phase 3 Batch 2: Mandatory server-side authentication + CSRF (OWNER scope).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$input = json_decode(file_get_contents("php://input"), true);
if (!is_array($input)) {
    $input = $_POST;
}

$userId = requireSelfOrForbidden($authUser, $input['user_id'] ?? null, 'user_id');
$courseId = isset($input['course_id']) && is_numeric($input['course_id']) ? (int) $input['course_id'] : 0;
$courseType = isset($input['course_type']) ? strtolower(trim((string) $input['course_type'])) : '';

if ($courseId <= 0 || !in_array($courseType, ['enrolled', 'created'], true)) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Valid course_id and course_type ('enrolled' or 'created') are required"]);
    exit;
}

// Verify ownership or enrollment strictly on backend (never deletes the shared course row)
if ($courseType === 'created') {
    $cStmt = $conn->prepare("SELECT user_id FROM courses WHERE id = ? LIMIT 1");
    $cStmt->bind_param("i", $courseId);
    $cStmt->execute();
    $cRow = $cStmt->get_result()->fetch_assoc();
    $cStmt->close();

    if (!$cRow) {
        http_response_code(404);
        echo json_encode(["success" => false, "message" => "Course not found."]);
        exit;
    }
    if ((int) $cRow['user_id'] !== $userId) {
        http_response_code(403);
        echo json_encode(["success" => false, "message" => "Forbidden: You do not own this course."]);
        exit;
    }
} else {
    $eStmt = $conn->prepare("SELECT id FROM enrollments WHERE user_id = ? AND course_id = ? LIMIT 1");
    $eStmt->bind_param("ii", $userId, $courseId);
    $eStmt->execute();
    $enrolled = $eStmt->get_result()->num_rows > 0;
    $eStmt->close();

    if (!$enrolled) {
        http_response_code(404);
        echo json_encode(["success" => false, "message" => "Enrollment record not found for this user."]);
        exit;
    }
}

$ins = $conn->prepare("
    INSERT INTO user_deleted_courses (user_id, course_id, course_type, deleted_at, permanently_deleted_at)
    VALUES (?, ?, ?, NOW(), NULL)
    ON DUPLICATE KEY UPDATE
        deleted_at = NOW(),
        permanently_deleted_at = NULL
");
$ins->bind_param("iis", $userId, $courseId, $courseType);
$ok = $ins->execute();
$ins->close();

echo json_encode([
    "success" => $ok,
    "message" => $ok ? "Course moved to Recently Deleted." : "Failed to remove course."
]);
$conn->close();
