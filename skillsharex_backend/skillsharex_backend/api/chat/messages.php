<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';

$method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
if (!in_array($method, ['GET', 'POST'], true)) {
    http_response_code(405);
    echo json_encode(["status" => "error", "message" => "Method not allowed"]);
    exit;
}

// Phase 3 Batch 5: Mandatory server-side authentication (OWNER/participant scope).
$authUser = requireAuth($conn);
$authId = (int) $authUser['id'];

if ($method === 'POST') {
    requireCsrfForCookieAuth();
    // Send Message
    $data = json_decode(file_get_contents("php://input"), true);
    if (!is_array($data)) $data = $_POST;

    $senderId = requireSelfOrForbidden($authUser, $data['sender_id'] ?? null, 'sender_id');
    $receiverId = isset($data['receiver_id']) && is_numeric($data['receiver_id']) ? (int) $data['receiver_id'] : 0;
    $message = isset($data['message']) && is_string($data['message']) ? trim($data['message']) : '';

    if ($receiverId <= 0 || $message === '') {
        http_response_code(400);
        die(json_encode(["status" => "error", "message" => "Missing fields"]));
    }

    $stmt = $conn->prepare("INSERT INTO messages (sender_id, receiver_id, message) VALUES (?, ?, ?)");
    $stmt->bind_param("iis", $senderId, $receiverId, $message);

    if ($stmt->execute()) {
        echo json_encode(["status" => "success", "message" => "Message sent"]);
    } else {
        http_response_code(500);
        echo json_encode(["status" => "error", "message" => "Failed to send message"]);
    }
    $stmt->close();

} elseif ($method === 'GET') {
    // Get Messages — caller MUST be a participant in the conversation
    $u1 = isset($_GET['user1']) && is_numeric($_GET['user1']) ? (int) $_GET['user1'] : 0;
    $u2 = isset($_GET['user2']) && is_numeric($_GET['user2']) ? (int) $_GET['user2'] : 0;

    if ($u1 <= 0 || $u2 <= 0) {
        http_response_code(400);
        die(json_encode(["status" => "error", "message" => "user1 and user2 required"]));
    }
    if ($authId !== $u1 && $authId !== $u2) {
        http_response_code(403);
        echo json_encode(["status" => "error", "message" => "Forbidden: You are not a participant in this conversation."]);
        exit;
    }

    // Fetch conversation between two users
    $sql = "SELECT m.*, u.full_name as sender_name
            FROM messages m
            JOIN users u ON m.sender_id = u.id
            WHERE (sender_id = ? AND receiver_id = ?)
               OR (sender_id = ? AND receiver_id = ?)
            ORDER BY created_at ASC";

    $stmt = $conn->prepare($sql);
    $stmt->bind_param("iiii", $u1, $u2, $u2, $u1);
    $stmt->execute();
    $result = $stmt->get_result();

    $messages = [];
    while ($row = $result->fetch_assoc()) {
        $messages[] = $row;
    }
    $stmt->close();

    echo json_encode(["status" => "success", "data" => $messages]);
}
?>
