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

if ($method === 'POST') {
    requireCsrfForCookieAuth();
    // Start Live Session (or Request)
    $data = json_decode(file_get_contents("php://input"), true);
    if (!is_array($data)) $data = $_POST;

    $mentorId = isset($data['mentor_id']) && is_numeric($data['mentor_id']) ? (int) $data['mentor_id'] : 0;
    $learnerId = requireSelfOrForbidden($authUser, $data['learner_id'] ?? null, 'learner_id');
    $skillId = isset($data['skill_id']) && is_numeric($data['skill_id']) ? (int) $data['skill_id'] : 0;

    if ($mentorId <= 0 || $skillId <= 0) {
        http_response_code(400);
        die(json_encode(["status" => "error", "message" => "Missing fields"]));
    }

    $stmt = $conn->prepare("INSERT INTO sessions (mentor_id, learner_id, skill_id, status) VALUES (?, ?, ?, 'pending')");
    $stmt->bind_param("iii", $mentorId, $learnerId, $skillId);

    if ($stmt->execute()) {
        echo json_encode([
            "status" => "success",
            "message" => "Session requested",
            "session_id" => $stmt->insert_id
        ]);
    } else {
        http_response_code(500);
        echo json_encode(["status" => "error", "message" => "Failed to create session"]);
    }
    $stmt->close();

} elseif ($method === 'GET') {
    // Get Session Status / List (participant only)
    $userId = requireSelfOrForbidden($authUser, $_GET['user_id'] ?? null, 'user_id');

    $sql = "SELECT s.*, sk.name as skill_name, u.full_name as other_party_name
            FROM sessions s
            JOIN skills sk ON s.skill_id = sk.id
            JOIN users u ON (CASE WHEN s.mentor_id = ? THEN s.learner_id ELSE s.mentor_id END) = u.id
            WHERE s.mentor_id = ? OR s.learner_id = ?
            ORDER BY s.created_at DESC";

    $stmt = $conn->prepare($sql);
    $stmt->bind_param("iii", $userId, $userId, $userId);
    $stmt->execute();
    $result = $stmt->get_result();

    $sessions = [];
    while ($row = $result->fetch_assoc()) {
        $sessions[] = $row;
    }
    $stmt->close();

    echo json_encode(["status" => "success", "data" => $sessions]);
}
?>
