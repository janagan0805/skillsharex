<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

// Phase 3 Batch 1: Mandatory server-side authentication (SELF scope).
$authUser = requireAuth($conn);
$userId = requireSelfOrForbidden($authUser, $_GET['user_id'] ?? null, 'user_id');

$sql = "
SELECT 
    c.id,
    c.title AS course_name,
    c.description,
    c.image_path AS cover_image,
    c.rating,
    c.rating_count,
    c.status
FROM courses c
WHERE c.user_id = ?
  AND NOT EXISTS (
      SELECT 1
      FROM user_deleted_courses udc
      WHERE udc.user_id = ?
        AND udc.course_id = c.id
        AND udc.course_type = 'created'
  )
ORDER BY c.created_at DESC
";

$stmt = $conn->prepare($sql);
$stmt->bind_param("ii", $userId, $userId);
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
