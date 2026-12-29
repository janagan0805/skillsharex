<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . "/../../config/config.php";
require_once __DIR__ . "/../../config/auth.php";
require_once __DIR__ . "/../../config/response.php";

// Phase 3 Batch 5: OPT_AUTH — public minimal fields only; exclude caller from verified token.
$authUser = getAuthenticatedUser($conn);
$excludeUserId = $authUser !== null ? (int) $authUser['id'] : 0;

if ($excludeUserId > 0) {
    $stmt = $conn->prepare("SELECT id, full_name, profile_image FROM users WHERE role = 'mentor' AND status = 'online' AND id != ?");
    $stmt->bind_param("i", $excludeUserId);
} else {
    $stmt = $conn->prepare("SELECT id, full_name, profile_image FROM users WHERE role = 'mentor' AND status = 'online'");
}

$stmt->execute();
$result = $stmt->get_result();

$mentors = [];
while ($row = $result->fetch_assoc()) {
    $mentors[] = $row;
}
$stmt->close();

sendResponse(true, "Online mentors", $mentors);
exit;
