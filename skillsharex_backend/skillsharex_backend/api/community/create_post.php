<?php
header("Content-Type: application/json; charset=utf-8");
if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(["success" => false, "message" => "Only POST method allowed"]);
    exit;
}
require_once __DIR__ . "/../../config/config.php";
require_once __DIR__ . "/../../config/auth.php";
require_once __DIR__ . "/../../config/notifications_helper.php";

// Phase 3 Batch 3: Mandatory server-side authentication + CSRF (SELF scope).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$rawUserId = $_POST['user_id'] ?? null;
$title = trim((string) ($_POST['title'] ?? ""));
$content = trim((string) ($_POST['content'] ?? ""));
$topic = trim((string) ($_POST['topic'] ?? ""));

if (empty($_POST) && empty($_FILES)) {
    $data = json_decode(file_get_contents("php://input"), true);
    if (is_array($data)) {
        $rawUserId = $data['user_id'] ?? null;
        $title = trim((string) ($data['title'] ?? ""));
        $content = trim((string) ($data['content'] ?? ""));
        $topic = trim((string) ($data['topic'] ?? ""));
    }
}

$user_id = requireSelfOrForbidden($authUser, $rawUserId, 'user_id');

if (
    $title === "" || mb_strlen($title) > 80 ||
    $content === "" || mb_strlen($content) > 500 ||
    $topic === ""
) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Invalid input"]);
    exit;
}

// Verify author exists and fetch display name for notifications
$uStmt = $conn->prepare("SELECT full_name FROM users WHERE id = ? LIMIT 1");
$uStmt->bind_param("i", $user_id);
$uStmt->execute();
$author = $uStmt->get_result()->fetch_assoc();
$uStmt->close();

if (!$author) {
    echo json_encode(["success" => false, "message" => "User not found"]);
    exit;
}
$authorName = (string) $author['full_name'];

$image_path = null;
if (isset($_FILES['image']) && $_FILES['image']['error'] === UPLOAD_ERR_OK) {
    $uploadDir = __DIR__ . '/../../uploads/community/';
    if (!is_dir($uploadDir)) {
        mkdir($uploadDir, 0775, true);
    }

    $tmpPath = $_FILES['image']['tmp_name'];
    $fileSize = (int) ($_FILES['image']['size'] ?? 0);
    $fileExt = strtolower(pathinfo($_FILES['image']['name'], PATHINFO_EXTENSION));
    $allowed = ['jpg', 'jpeg', 'png', 'gif', 'webp'];
    $allowedMimes = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
    $imageInfo = is_string($tmpPath) && $tmpPath !== '' ? @getimagesize($tmpPath) : false;

    if (
        in_array($fileExt, $allowed, true) &&
        $fileSize > 0 && $fileSize <= 10 * 1024 * 1024 &&
        $imageInfo !== false && !empty($imageInfo['mime']) &&
        in_array($imageInfo['mime'], $allowedMimes, true)
    ) {
        $newFileName = uniqid('post_', true) . '.' . $fileExt;
        $destPath = $uploadDir . $newFileName;
        if (move_uploaded_file($tmpPath, $destPath)) {
            $image_path = 'uploads/community/' . $newFileName;
        }
    } else {
        http_response_code(400);
        echo json_encode(["success" => false, "message" => "Invalid image file. Allowed: JPEG, PNG, GIF, WebP up to 10 MB."]);
        exit;
    }
}

$stmt = $conn->prepare(
    "INSERT INTO community_posts (user_id, title, content, topic, image_path)
     VALUES (?, ?, ?, ?, ?)"
);
$stmt->bind_param("issss", $user_id, $title, $content, $topic, $image_path);

if (!$stmt->execute()) {
    $stmt->close();
    echo json_encode(["success" => false, "message" => "Database error"]);
    exit;
}
$postId = (int) $stmt->insert_id;
$stmt->close();

// Reuse existing notification pipeline: notify eligible Community users (NEVER author, respects notifications_enabled)
notifyAllUsers(
    $conn,
    "New Community Post",
    "{$authorName} shared a new post in SkillShareX Community: \"{$title}\"",
    "community",
    "post_detail",
    $postId,
    "community_post_{$postId}",
    $user_id
);

echo json_encode([
    "success" => true,
    "post_id" => $postId,
    "image_path" => $image_path
], JSON_UNESCAPED_SLASHES);
$conn->close();
