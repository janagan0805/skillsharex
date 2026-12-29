<?php
ob_start();

header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/cors.php';
applySkillShareXCors(['POST', 'OPTIONS']);

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';
require_once __DIR__ . '/../../config/notifications_helper.php';

function sendCourseUpdateResponse($status, $message, $httpCode = null) {
    ob_clean();
    if ($httpCode !== null) {
        http_response_code($httpCode);
    }
    echo json_encode([
        "status" => $status,
        "message" => $message
    ]);
    exit;
}

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendCourseUpdateResponse(false, "Invalid request method", 405);
}

// Phase 3 Batch 2: Mandatory server-side authentication + CSRF (OWNER scope).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$courseId = isset($_POST['course_id']) && is_numeric($_POST['course_id']) ? (int) $_POST['course_id'] : 0;
$userId   = requireSelfOrForbidden($authUser, $_POST['user_id'] ?? null, 'user_id');
$title    = trim((string) ($_POST['title'] ?? ''));
$category = isset($_POST['category']) ? trim((string) $_POST['category']) : null;
$status   = trim((string) ($_POST['status'] ?? ''));
$description = trim((string) ($_POST['description'] ?? ''));

if ($courseId <= 0 || $title === '' || $status === '') {
    sendCourseUpdateResponse(false, "Missing required fields", 400);
}

$allowedStatuses = ['active', 'inactive'];
if (!in_array($status, $allowedStatuses, true)) {
    sendCourseUpdateResponse(false, "Invalid status value", 400);
}

// Fetch existing course and explicitly enforce ownership (404 missing vs 403 non-owner)
$prevStmt = $conn->prepare("SELECT user_id, title, status FROM courses WHERE id = ? AND deleted_at IS NULL LIMIT 1");
$prevStmt->bind_param("i", $courseId);
$prevStmt->execute();
$prevRow = $prevStmt->get_result()->fetch_assoc();
$prevStmt->close();

if (!$prevRow) {
    sendCourseUpdateResponse(false, "Course not found", 404);
}
if ((int) $prevRow['user_id'] !== $userId) {
    sendCourseUpdateResponse(false, "Forbidden: You do not own this course.", 403);
}
$prevStatus = $prevRow['status'];

if ($status === 'active') {
    $checkSql = "SELECT id FROM courses WHERE user_id = ? AND status = 'active' AND id != ? AND deleted_at IS NULL LIMIT 1";
    $checkStmt = $conn->prepare($checkSql);
    $checkStmt->bind_param("ii", $userId, $courseId);
    $checkStmt->execute();
    $checkStmt->store_result();
    if ($checkStmt->num_rows > 0) {
        $checkStmt->close();
        sendCourseUpdateResponse(false, "You already have another active course. Deactivate it first.");
    }
    $checkStmt->close();
}

if ($category !== null && $category !== '') {
    $sql = "UPDATE courses SET title = ?, category = ?, description = ?, status = ? WHERE id = ? AND user_id = ?";
    $stmt = $conn->prepare($sql);
    $stmt->bind_param("ssssii", $title, $category, $description, $status, $courseId, $userId);
} else {
    $sql = "UPDATE courses SET title = ?, description = ?, status = ? WHERE id = ? AND user_id = ?";
    $stmt = $conn->prepare($sql);
    $stmt->bind_param("sssii", $title, $description, $status, $courseId, $userId);
}

if (!$stmt->execute()) {
    $stmt->close();
    sendCourseUpdateResponse(false, "Failed to update course");
}
$stmt->close();

// Targeted notification only on real activation/deactivation transition
if ($prevStatus !== $status) {
    $eventKey = "course_{$courseId}_status_{$status}_" . date('YmdH');
    if ($status === 'active') {
        createNotification($conn, $userId, "Course Activated", "Your course \"{$title}\" is now active and visible to learners.", "course", "course", $courseId, $eventKey);
        notifyAllUsers($conn, "Course Now Available", "\"{$title}\" is now active on SkillShareX.", "course", "course", $courseId, $eventKey, $userId);
    } else {
        createNotification($conn, $userId, "Course Deactivated", "Your course \"{$title}\" has been set to inactive.", "course", "course", $courseId, $eventKey);
    }
}

sendCourseUpdateResponse(true, "Course updated successfully");
