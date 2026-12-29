<?php
header("Content-Type: application/json");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

// Phase 3 Batch 2: Mandatory server-side authentication (SELF scope).
$authUser = requireAuth($conn);
$userId = requireSelfOrForbidden($authUser, $_GET['user_id'] ?? null, 'user_id');

$sql = "
SELECT 
    id,
    title AS course_name,
    description,
    image_path AS cover_image,
    rating,
    rating_count
FROM courses
WHERE user_id = ? AND deleted_at IS NULL
ORDER BY created_at DESC
";

$stmt = $conn->prepare($sql);
$stmt->bind_param("i", $userId);
$stmt->execute();
$result = $stmt->get_result();

$courses = [];

while ($row = $result->fetch_assoc()) {
    $courses[] = $row;
}

echo json_encode([
    "success" => true,
    "data" => $courses
]);
