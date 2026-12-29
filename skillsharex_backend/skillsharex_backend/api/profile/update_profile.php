<?php
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/auth.php';
require_once __DIR__ . '/../../config/validation.php';

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    die(json_encode(["status" => "error", "message" => "POST required"]));
}

// Phase 3 Batch 1: Mandatory server-side authentication + CSRF (SELF scope).
$authUser = requireAuth($conn);
requireCsrfForCookieAuth();

$input = json_decode(file_get_contents("php://input"), true);
if (!is_array($input)) {
    $input = $_POST;
}

$userId = requireSelfOrForbidden($authUser, $input['user_id'] ?? null, 'user_id');

$fullName = isset($input['full_name']) ? trim((string) $input['full_name']) : null;
$role = isset($input['role']) ? trim((string) $input['role']) : null;
$phone = isset($input['phone']) ? trim((string) $input['phone']) : null;
$profileImagePresent = array_key_exists('profile_image', $input);
$profileImage = null;
if ($profileImagePresent) {
    $imgCheck = validateProfileImagePath(
        $input['profile_image'],
        __DIR__ . '/../../uploads/profile',
        true
    );
    if (!$imgCheck['valid']) {
        http_response_code(400);
        die(json_encode(["status" => "error", "message" => $imgCheck['error']]));
    }
    $profileImage = $imgCheck['value'];
}

$interestsValue = null;
if (isset($input['interests'])) {
    if (is_array($input['interests'])) {
        $cleaned = array_values(array_filter(array_map('trim', $input['interests']), fn($i) => $i !== ''));
        $interestsValue = implode(', ', $cleaned);
    } else {
        $interestsValue = trim((string) $input['interests']);
    }
}

if ($phone !== null && $phone !== '' && !preg_match('/^[0-9]{10,15}$/', $phone)) {
    die(json_encode(["status" => "error", "message" => "Invalid phone number"]));
}

$fields = [];
$params = [];
$types = "";

if ($fullName !== null && $fullName !== '') {
    $fields[] = "full_name = ?";
    $params[] = $fullName;
    $types .= "s";
}
if ($role !== null && in_array($role, ['learner', 'mentor'], true)) {
    $fields[] = "role = ?";
    $params[] = $role;
    $types .= "s";
}
if ($phone !== null) {
    $fields[] = "phone = ?";
    $params[] = $phone;
    $types .= "s";
}
if ($interestsValue !== null) {
    $fields[] = "interests = ?";
    $params[] = $interestsValue;
    $types .= "s";
}
if ($profileImage !== null) {
    $fields[] = "profile_image = ?";
    $params[] = $profileImage;
    $types .= "s";
}

if (!empty($fields)) {
    $sql = "UPDATE users SET " . implode(", ", $fields) . " WHERE id = ?";
    $params[] = $userId;
    $types .= "i";

    $stmt = $conn->prepare($sql);
    $stmt->bind_param($types, ...$params);

    if (!$stmt->execute()) {
        $stmt->close();
        die(json_encode(["status" => "error", "message" => "Failed to update profile info"]));
    }
    $stmt->close();
}

// Safely sync skills using prepared statements
if (isset($input['skills']) && is_array($input['skills'])) {
    $delStmt = $conn->prepare("DELETE FROM user_skills WHERE user_id = ?");
    $delStmt->bind_param("i", $userId);
    $delStmt->execute();
    $delStmt->close();

    $insert = $conn->prepare("INSERT INTO user_skills (user_id, skill_id, type) VALUES (?, ?, 'mentor')");
    $seenSkills = [];

    foreach ($input['skills'] as $skillName) {
        $skillName = trim((string) $skillName);
        if ($skillName === '') continue;
        $lowerKey = strtolower($skillName);
        if (isset($seenSkills[$lowerKey])) continue;
        $seenSkills[$lowerKey] = true;

        $check = $conn->prepare("SELECT id FROM skills WHERE name = ? LIMIT 1");
        $check->bind_param("s", $skillName);
        $check->execute();
        $res = $check->get_result();

        if ($res->num_rows > 0) {
            $skillId = (int) $res->fetch_assoc()['id'];
            $check->close();
        } else {
            $check->close();
            $create = $conn->prepare("INSERT INTO skills (name) VALUES (?)");
            $create->bind_param("s", $skillName);
            $create->execute();
            $skillId = (int) $create->insert_id;
            $create->close();
        }

        $insert->bind_param("ii", $userId, $skillId);
        $insert->execute();
    }
    $insert->close();
}

echo json_encode(["status" => "success", "message" => "Profile updated successfully"]);
