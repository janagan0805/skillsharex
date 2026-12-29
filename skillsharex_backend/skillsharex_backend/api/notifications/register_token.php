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
$token = trim((string) ($input['fcm_token'] ?? ''));

if ($token === '') {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Valid fcm_token is required"]);
    exit;
}

$stmt = $conn->prepare("UPDATE users SET fcm_token = ? WHERE id = ?");
$stmt->bind_param("si", $token, $userId);
$ok = $stmt->execute();
$stmt->close();

echo json_encode([
    "success" => $ok,
    "message" => $ok ? "FCM token registered" : "Failed to save FCM token"
]);
