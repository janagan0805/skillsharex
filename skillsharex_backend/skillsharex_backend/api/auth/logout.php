<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . "/../../config/cors.php";
applySkillShareXCors(['POST', 'OPTIONS']);

if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
    http_response_code(405);
    echo json_encode([
        "success" => false,
        "status" => "error",
        "message" => "POST method required",
        "data" => null
    ]);
    exit;
}

require_once __DIR__ . "/../../config/config.php";
require_once __DIR__ . "/../../config/response.php";
require_once __DIR__ . "/../../config/auth.php";

// Phase 3 Batch 1: Mandatory server-side authentication + CSRF (no legacy fallback).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$rawInput = file_get_contents("php://input");
$jsonBody = is_string($rawInput) ? json_decode($rawInput, true) : null;
$suppliedUserId = $_POST['user_id'] ?? (is_array($jsonBody) ? ($jsonBody['user_id'] ?? null) : null);
$uid = requireSelfOrForbidden($authUser, $suppliedUserId, 'user_id');

revokeCurrentToken($conn);
$update = $conn->prepare("UPDATE users SET status='offline' WHERE id=?");
$update->bind_param("i", $uid);
$update->execute();
$update->close();

sendResponse(true, "Logged out");
exit;
