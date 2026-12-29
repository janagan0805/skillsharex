<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(["success" => false, "message" => "POST method required"]);
    exit;
}

// Phase 3 Batch 4: Mandatory server-side authentication + CSRF (SELF scope).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$input = json_decode(file_get_contents("php://input"), true);
if (!is_array($input)) $input = $_POST;

$userId = requireSelfOrForbidden($authUser, $input['user_id'] ?? null, 'user_id');
$subject = trim((string) ($input['subject'] ?? ''));
$message = trim((string) ($input['message'] ?? ''));

if ($subject === '' || $message === '') {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Subject and feedback message are required"]);
    exit;
}

$stmt = $conn->prepare("INSERT INTO feedback (user_id, subject, message) VALUES (?, ?, ?)");
$stmt->bind_param("iss", $userId, $subject, $message);
$ok = $stmt->execute();
$stmt->close();

echo json_encode([
    "success" => $ok,
    "message" => $ok ? "Thank you! Your feedback has been submitted." : "Failed to submit feedback"
]);
