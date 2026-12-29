<?php
ob_start();

header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/cors.php';
applySkillShareXCors(['POST', 'OPTIONS']);

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';
require_once __DIR__ . '/../../config/notifications_helper.php';
require_once __DIR__ . '/../../config/course_ai_helper.php';

function sendCourseCreateResponse($status, $message, $courseId = null, $httpCode = null) {
    ob_clean();
    if ($httpCode !== null) {
        http_response_code($httpCode);
    }
    $payload = ["status" => $status, "message" => $message];
    if ($courseId !== null) $payload["course_id"] = $courseId;
    echo json_encode($payload);
    exit;
}

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendCourseCreateResponse(false, "Invalid request method. Only POST is allowed.", null, 405);
}

// Phase 3 Batch 2: Mandatory server-side authentication + CSRF (SELF scope).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$userId = requireSelfOrForbidden($authUser, $_POST['user_id'] ?? null, 'user_id');
$title = trim((string) ($_POST['title'] ?? ''));
$category = trim((string) ($_POST['category'] ?? ''));
$status = trim((string) ($_POST['status'] ?? ''));
$description = trim((string) ($_POST['description'] ?? ''));

if ($title === '' || $status === '') {
    sendCourseCreateResponse(false, "Missing required fields: title or status.", null, 400);
}

$allowedStatuses = ['active', 'inactive'];
if (!in_array($status, $allowedStatuses, true)) {
    sendCourseCreateResponse(false, "Invalid status. Allowed values: 'active', 'inactive'.");
}

if ($status === 'active') {
    $checkSql = "SELECT id FROM courses WHERE user_id = ? AND status = 'active' AND deleted_at IS NULL LIMIT 1";
    $checkStmt = $conn->prepare($checkSql);
    $checkStmt->bind_param("i", $userId);
    $checkStmt->execute();
    $checkStmt->store_result();
    if ($checkStmt->num_rows > 0) {
        $checkStmt->close();
        sendCourseCreateResponse(false, "You already have an active course. Please deactivate it before creating a new active course.");
    }
    $checkStmt->close();
}

if (!isset($_FILES['image']) || $_FILES['image']['error'] !== UPLOAD_ERR_OK) {
    sendCourseCreateResponse(false, "Image file is required and must be valid.");
}

$fileTmpPath = $_FILES['image']['tmp_name'];
$originalFileName = $_FILES['image']['name'];
$allowedExtensions = ['jpg', 'jpeg', 'png', 'webp'];
$fileExtension = strtolower(pathinfo($originalFileName, PATHINFO_EXTENSION));
$maxBytes = 10 * 1024 * 1024;
$fileSize = (int) ($_FILES['image']['size'] ?? 0);

if (!in_array($fileExtension, $allowedExtensions, true)) {
    sendCourseCreateResponse(false, "Invalid image format. Allowed: jpg, jpeg, png, webp.");
}

if ($fileSize <= 0 || $fileSize > $maxBytes) {
    sendCourseCreateResponse(false, "Image size must be between 1 byte and 10 MB.");
}

$imageInfo = @getimagesize($fileTmpPath);
$allowedMimes = ['image/jpeg', 'image/png', 'image/webp'];
if ($imageInfo === false || empty($imageInfo['mime']) || !in_array($imageInfo['mime'], $allowedMimes, true)) {
    sendCourseCreateResponse(false, "Invalid image file. Please select a valid JPEG, PNG, or WebP photo.");
}

$uploadDir = __DIR__ . '/../../uploads/courses/';
if (!is_dir($uploadDir) && !mkdir($uploadDir, 0775, true)) {
    sendCourseCreateResponse(false, "Server error: Unable to create upload directory.");
}

$newFileName = uniqid('course_', true) . '.' . $fileExtension;
$destinationPath = $uploadDir . $newFileName;
$dbPath = 'uploads/courses/' . $newFileName;

if (!move_uploaded_file($fileTmpPath, $destinationPath)) {
    sendCourseCreateResponse(false, "Failed to upload image.");
}

$catParam = $category !== '' ? $category : null;
$sql = "INSERT INTO courses (user_id, title, category, description, status, image_path) VALUES (?, ?, ?, ?, ?, ?)";
$stmt = $conn->prepare($sql);
if (!$stmt) {
    if (file_exists($destinationPath)) unlink($destinationPath);
    sendCourseCreateResponse(false, "Database error: Unable to prepare statement.");
}

$uid = (int) $userId;
$stmt->bind_param("isssss", $uid, $title, $catParam, $description, $status, $dbPath);

if (!$stmt->execute()) {
    $stmt->close();
    if (file_exists($destinationPath)) unlink($destinationPath);
    sendCourseCreateResponse(false, "Database error: Failed to insert course data.");
}
$newCourseId = (int) $stmt->insert_id;
$stmt->close();

// Trigger deduplicated notifications when a course is created as active
if ($status === 'active') {
    notifyAllUsers(
        $conn,
        "New Course Available",
        "Check out the new course \"{$title}\" on SkillShareX!",
        "course",
        "course",
        $newCourseId,
        "course_new_{$newCourseId}",
        $uid
    );
}

// Attempt initial Gemini AI detail generation safely (non-fatal if Gemini is slow/unavailable)
generateAndStoreCourseAiDetails($conn, $newCourseId, false);

sendCourseCreateResponse(true, "Course created successfully.", $newCourseId);
