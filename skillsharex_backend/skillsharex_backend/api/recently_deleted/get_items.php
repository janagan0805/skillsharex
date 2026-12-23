<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';

$userId = isset($_GET['user_id']) && is_numeric($_GET['user_id']) ? (int) $_GET['user_id'] : 0;
if ($userId <= 0) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Valid user_id is required", "data" => []]);
    exit;
}

$items = [];

// 1. Logged-in user's own soft-deleted Community Posts
$pStmt = $conn->prepare("
    SELECT id, title, content, topic, image_path, deleted_at
    FROM community_posts
    WHERE user_id = ? AND deleted_at IS NOT NULL
    ORDER BY deleted_at DESC
");
$pStmt->bind_param("i", $userId);
$pStmt->execute();
$pRes = $pStmt->get_result();
while ($row = $pRes->fetch_assoc()) {
    $dt = DateTime::createFromFormat('Y-m-d H:i:s', (string) $row['deleted_at']);
    $content = trim((string) ($row['content'] ?? ''));
    $items[] = [
        "item_type" => "post",
        "item_id" => (int) $row['id'],
        "course_type" => null,
        "title" => (string) ($row['title'] ?? 'Untitled Post'),
        "content_preview" => mb_substr($content, 0, 180),
        "meta_label" => (string) ($row['topic'] ?? 'Discussion'),
        "image_path" => $row['image_path'],
        "deleted_at" => $dt ? $dt->format(DateTime::ATOM) : (string) $row['deleted_at']
    ];
}
$pStmt->close();

// 2. Logged-in user's own soft-deleted Courses (via user_deleted_courses — never affects other users)
$cStmt = $conn->prepare("
    SELECT
        udc.course_id AS id,
        udc.course_type,
        udc.deleted_at,
        c.title,
        c.description,
        c.category,
        c.image_path
    FROM user_deleted_courses udc
    JOIN courses c ON c.id = udc.course_id
    WHERE udc.user_id = ?
      AND udc.permanently_deleted_at IS NULL
    ORDER BY udc.deleted_at DESC
");
$cStmt->bind_param("i", $userId);
$cStmt->execute();
$cRes = $cStmt->get_result();
while ($row = $cRes->fetch_assoc()) {
    $dt = DateTime::createFromFormat('Y-m-d H:i:s', (string) $row['deleted_at']);
    $desc = trim((string) ($row['description'] ?? ''));
    $items[] = [
        "item_type" => "course",
        "item_id" => (int) $row['id'],
        "course_type" => (string) $row['course_type'],
        "title" => (string) ($row['title'] ?? 'Untitled Course'),
        "content_preview" => mb_substr($desc, 0, 180),
        "meta_label" => (string) ($row['category'] ?? ($row['course_type'] === 'created' ? 'My Course' : 'Enrolled Course')),
        "image_path" => $row['image_path'],
        "deleted_at" => $dt ? $dt->format(DateTime::ATOM) : (string) $row['deleted_at']
    ];
}
$cStmt->close();

// Sort unified list newest deletion first
usort($items, function ($a, $b) {
    return strcmp($b['deleted_at'], $a['deleted_at']);
});

echo json_encode([
    "success" => true,
    "message" => "Recently deleted items fetched successfully",
    "data" => $items
], JSON_UNESCAPED_SLASHES);
$conn->close();
