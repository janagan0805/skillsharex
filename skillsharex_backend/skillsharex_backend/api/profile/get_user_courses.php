<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

$rawUserId = $_GET['user_id'] ?? null;
if ($rawUserId === null || !is_numeric($rawUserId) || (int) $rawUserId <= 0) {
    echo json_encode([
        "status" => false,
        "message" => "Valid User ID is required",
        "data" => []
    ]);
    exit;
}

$userId = (int) $rawUserId;

// Phase 3 Batch 1: OPT_AUTH — owner sees full course list; guests/other users see active only.
$authUser = getAuthenticatedUser($conn);
$isOwner = ($authUser !== null && (int) $authUser['id'] === $userId);
$statusFilter = $isOwner ? "" : "AND c.status = 'active'";

$sql = "
SELECT
    c.id,
    c.title,
    c.category,
    c.description,
    c.image_path,
    c.rating,
    c.rating_count,
    c.status
FROM courses c
WHERE c.user_id = ?
  {$statusFilter}
  AND NOT EXISTS (
      SELECT 1
      FROM user_deleted_courses udc
      WHERE udc.user_id = ?
        AND udc.course_id = c.id
        AND udc.course_type = 'created'
  )
ORDER BY (c.status = 'active') DESC, c.created_at DESC
";

$stmt = $conn->prepare($sql);
$stmt->bind_param("ii", $userId, $userId);
$stmt->execute();
$result = $stmt->get_result();

$courses = [];
while ($row = $result->fetch_assoc()) {
    $courses[] = [
        "id" => (int) $row['id'],
        "title" => $row['title'],
        "category" => $row['category'] ?? '',
        "description" => $row['description'] ?? '',
        "image_path" => $row['image_path'] ?? '',
        "rating" => $row['rating'] !== null ? (float) $row['rating'] : 0.0,
        "rating_count" => $row['rating_count'] !== null ? (int) $row['rating_count'] : 0,
        "status" => $row['status']
    ];
}
$stmt->close();

echo json_encode([
    "status" => true,
    "message" => "Courses fetched successfully",
    "data" => $courses
]);
