<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';
require_once __DIR__ . '/../../config/learning_helper.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(["success" => false, "message" => "POST method required"]);
    exit;
}

// Phase 3 Batch 2: Mandatory server-side authentication + CSRF (OWNER: enrollee only).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$input = json_decode(file_get_contents("php://input"), true);
if (!is_array($input)) {
    $input = $_POST;
}

$userId = requireSelfOrForbidden($authUser, $input['user_id'] ?? null, 'user_id');
$enrollmentId = isset($input['enrollment_id']) && is_numeric($input['enrollment_id']) ? (int) $input['enrollment_id'] : 0;
$topicId = isset($input['topic_id']) && is_numeric($input['topic_id']) ? (int) $input['topic_id'] : 0;

if ($enrollmentId <= 0 || $topicId <= 0) {
    http_response_code(400);
    echo json_encode(["success" => false, "message" => "Valid enrollment_id and topic_id are required"]);
    exit;
}

// Verify enrollment ownership explicitly (404 missing vs 403 another user's enrollment)
$stmt = $conn->prepare("
    SELECT e.id AS enrollment_id, e.user_id AS owner_id, e.course_id, e.status AS enrollment_status,
           c.user_id AS mentor_id, c.title AS course_name,
           ct.id AS topic_id, ct.topic_title, ct.prerequisite_topic_id
    FROM enrollments e
    JOIN courses c ON c.id = e.course_id
    JOIN course_topics ct ON ct.id = ? AND ct.course_id = e.course_id
    WHERE e.id = ?
    LIMIT 1
");
$stmt->bind_param("ii", $topicId, $enrollmentId);
$stmt->execute();
$row = $stmt->get_result()->fetch_assoc();
$stmt->close();

if (!$row) {
    http_response_code(404);
    echo json_encode(["success" => false, "message" => "Enrollment or topic not found"]);
    exit;
}
if ((int) $row['owner_id'] !== $userId) {
    http_response_code(403);
    echo json_encode(["success" => false, "message" => "Forbidden: You do not own this enrollment."]);
    exit;
}

if ($row['enrollment_status'] === 'cancelled') {
    echo json_encode(["success" => false, "message" => "Enrollment is cancelled"]);
    exit;
}

// Check prerequisite lock
$prereqId = $row['prerequisite_topic_id'] !== null ? (int) $row['prerequisite_topic_id'] : null;
if ($prereqId !== null) {
    $pr = $conn->prepare("SELECT status FROM learning_topic_progress WHERE enrollment_id = ? AND topic_id = ? LIMIT 1");
    $pr->bind_param("ii", $enrollmentId, $prereqId);
    $pr->execute();
    $prRow = $pr->get_result()->fetch_assoc();
    $pr->close();
    if (!$prRow || $prRow['status'] !== 'completed') {
        echo json_encode(["success" => false, "message" => "Complete and get mentor approval for the previous topic first."]);
        exit;
    }
}

$mentorId = (int) $row['mentor_id'];
$courseId = (int) $row['course_id'];

$chk = $conn->prepare("SELECT id, status FROM learning_topic_progress WHERE enrollment_id = ? AND topic_id = ? LIMIT 1");
$chk->bind_param("ii", $enrollmentId, $topicId);
$chk->execute();
$existing = $chk->get_result()->fetch_assoc();
$chk->close();

if ($existing && in_array($existing['status'], ['completed', 'awaiting_approval'], true)) {
    echo json_encode(["success" => true, "message" => "Topic already in progress or completed", "data" => ["status" => $existing['status']]]);
    exit;
}

if ($existing) {
    $upd = $conn->prepare("UPDATE learning_topic_progress SET status = 'in_progress', mentor_id = ? WHERE id = ?");
    $eid = (int) $existing['id'];
    $upd->bind_param("ii", $mentorId, $eid);
    $upd->execute();
    $upd->close();
    $isNewStart = ($existing['status'] === 'not_started' || $existing['status'] === 'rejected');
} else {
    $ins = $conn->prepare("
        INSERT INTO learning_topic_progress (enrollment_id, topic_id, learner_id, mentor_id, status)
        VALUES (?, ?, ?, ?, 'in_progress')
    ");
    $ins->bind_param("iiii", $enrollmentId, $topicId, $userId, $mentorId);
    $ins->execute();
    $ins->close();
    $isNewStart = true;
}

if ($isNewStart) {
    logLearningActivity(
        $conn,
        $userId,
        $enrollmentId,
        $courseId,
        $topicId,
        'topic_started',
        "Started: {$row['topic_title']}",
        "Began learning \"{$row['topic_title']}\" in {$row['course_name']}."
    );
}

echo json_encode([
    "success" => true,
    "message" => "Topic marked as In Progress",
    "data" => ["status" => "in_progress"]
]);
$conn->close();
