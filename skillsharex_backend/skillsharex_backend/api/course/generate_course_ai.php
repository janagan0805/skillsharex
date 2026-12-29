<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';
require_once __DIR__ . '/../../config/response.php';
require_once __DIR__ . '/../../config/course_ai_helper.php';

// Phase 3 Batch 2: Enforce POST + mandatory auth + CSRF + course-owner check (paid Gemini API).
if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    sendResponse(false, "POST method required.", null, 405);
}

$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$input = json_decode(file_get_contents("php://input"), true);
if (!is_array($input)) $input = $_POST;

$courseId = isset($input['course_id']) && is_numeric($input['course_id']) ? (int) $input['course_id'] : 0;
$force = !empty($input['force']);

if ($courseId <= 0) {
    sendResponse(false, "Valid course_id is required.", null, 400);
}

$ownStmt = $conn->prepare("SELECT user_id FROM courses WHERE id = ? LIMIT 1");
$ownStmt->bind_param("i", $courseId);
$ownStmt->execute();
$ownRow = $ownStmt->get_result()->fetch_assoc();
$ownStmt->close();

if (!$ownRow) {
    sendResponse(false, "Course not found.", null, 404);
}
if ((int) $ownRow['user_id'] !== (int) $authUser['id']) {
    sendResponse(false, "Forbidden: Only the course owner can generate AI course details.", null, 403);
}

$result = generateAndStoreCourseAiDetails($conn, $courseId, $force);
if ($result['ok']) {
    sendResponse(
        true,
        $result['cached'] ? "Course overview loaded." : "Course overview updated successfully.",
        $result['data']
    );
} else {
    sendResponse(false, $result['message'], null, 502);
}
