<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . "/../../config/db.php";
require_once __DIR__ . "/../../config/auth.php";

// Phase 3 Batch 1: Mandatory server-side authentication (SELF scope).
$authUser = requireAuth($conn);
$user_id = requireSelfOrForbidden($authUser, $_GET['user_id'] ?? null, 'user_id');

$stmt = $conn->prepare(
    "SELECT id, full_name as name, role, profile_image as avatar_url FROM users WHERE id = ?"
);
$stmt->bind_param("i", $user_id);
$stmt->execute();

$result = $stmt->get_result();
$user = $result->fetch_assoc();
$stmt->close();

echo json_encode([
    "success" => true,
    "user" => $user
]);
