<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

// Phase 3 Batch 2: Mandatory server-side authentication (SELF scope).
$authUser = requireAuth($conn);
$userId = requireSelfOrForbidden($authUser, $_GET['user_id'] ?? null, 'user_id');
$limit = isset($_GET['limit']) && is_numeric($_GET['limit']) ? (int) $_GET['limit'] : 50;
if ($limit < 1) $limit = 50;
if ($limit > 100) $limit = 100;

$sql = "
    SELECT
        la.id,
        la.enrollment_id,
        la.course_id,
        la.topic_id,
        la.activity_type,
        la.activity_title,
        la.activity_description,
        la.created_at,
        c.title AS course_name
    FROM learning_activities la
    LEFT JOIN courses c ON c.id = la.course_id
    WHERE la.learner_id = ?
    ORDER BY la.created_at DESC, la.id DESC
    LIMIT ?
";

$stmt = $conn->prepare($sql);
$stmt->bind_param("ii", $userId, $limit);
$stmt->execute();
$res = $stmt->get_result();

$items = [];
while ($row = $res->fetch_assoc()) {
    $items[] = [
        "id" => (int) $row['id'],
        "enrollment_id" => $row['enrollment_id'] !== null ? (int) $row['enrollment_id'] : null,
        "course_id" => $row['course_id'] !== null ? (int) $row['course_id'] : null,
        "course_name" => (string) ($row['course_name'] ?? ''),
        "topic_id" => $row['topic_id'] !== null ? (int) $row['topic_id'] : null,
        "activity_type" => (string) $row['activity_type'],
        "activity_title" => (string) $row['activity_title'],
        "activity_description" => (string) ($row['activity_description'] ?? ''),
        "created_at" => (string) $row['created_at']
    ];
}
$stmt->close();

echo json_encode([
    "success" => true,
    "message" => "Learning history fetched",
    "data" => $items
], JSON_UNESCAPED_SLASHES);
$conn->close();
