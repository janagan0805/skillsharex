<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';

$userId = isset($_GET['user_id']) && is_numeric($_GET['user_id']) ? (int) $_GET['user_id'] : 0;
if ($userId <= 0) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Valid user_id is required", "data" => []]);
    exit;
}

$sql = "
    SELECT
        p.id AS post_id,
        p.user_id AS author_id,
        p.topic AS post_type,
        u.full_name AS user_name,
        u.profile_image AS user_avatar_url,
        p.title AS post_title,
        p.content AS post_content,
        p.image_path,
        p.created_at AS timestamp,
        hp.created_at AS hidden_at,
        (SELECT COUNT(*) FROM post_likes l WHERE l.post_id = p.id) AS like_count,
        (SELECT COUNT(*) FROM post_comments c WHERE c.post_id = p.id) AS comment_count
    FROM community_hidden_posts hp
    JOIN community_posts p ON p.id = hp.post_id
    JOIN users u ON u.id = p.user_id
    WHERE hp.user_id = ?
      AND p.deleted_at IS NULL
    ORDER BY hp.created_at DESC
";

$stmt = $conn->prepare($sql);
$stmt->bind_param("i", $userId);
$stmt->execute();
$res = $stmt->get_result();

$items = [];
while ($row = $res->fetch_assoc()) {
    $dt = DateTime::createFromFormat('Y-m-d H:i:s', (string) ($row['timestamp'] ?? ''));
    $hdt = DateTime::createFromFormat('Y-m-d H:i:s', (string) ($row['hidden_at'] ?? ''));
    $items[] = [
        "post_id" => (string) $row['post_id'],
        "author_id" => (int) $row['author_id'],
        "post_type" => !empty($row['post_type']) ? strtolower($row['post_type']) : 'discussion',
        "user_name" => $row['user_name'],
        "user_avatar_url" => $row['user_avatar_url'],
        "post_title" => $row['post_title'] ?? 'Untitled',
        "post_content" => $row['post_content'],
        "post_image" => $row['image_path'],
        "like_count" => (int) $row['like_count'],
        "comment_count" => (int) $row['comment_count'],
        "timestamp" => $dt ? $dt->format(DateTime::ATOM) : (string) $row['timestamp'],
        "hidden_at" => $hdt ? $hdt->format(DateTime::ATOM) : (string) $row['hidden_at']
    ];
}
$stmt->close();

echo json_encode([
    "success" => true,
    "message" => "Hidden posts fetched successfully",
    "data" => $items
], JSON_UNESCAPED_SLASHES);
$conn->close();
