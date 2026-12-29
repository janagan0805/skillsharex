<?php
ini_set('display_errors', '0');
header("Content-Type: application/json; charset=utf-8");
require_once __DIR__ . '/../../config/cors.php';
applySkillShareXCors(['POST', 'OPTIONS']);

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    echo json_encode(["success" => false, "message" => "Only POST method allowed", "data" => null]);
    exit;
}

require_once __DIR__ . '/../../config/config.php';
require_once __DIR__ . '/../../config/response.php';
require_once __DIR__ . '/../../config/mailer.php';
require_once __DIR__ . '/../../config/auth.php';

$data = $_POST;
if (empty($data)) {
    $decoded = json_decode(file_get_contents("php://input"), true);
    if (is_array($decoded)) $data = $decoded;
}

$email = strtolower(trim((string) ($data['email'] ?? '')));
$otp = trim((string) ($data['otp'] ?? ''));
$newPassword = (string) ($data['new_password'] ?? '');
$confirmPassword = (string) ($data['confirm_password'] ?? $newPassword);
$purpose = trim((string) ($data['purpose'] ?? 'forgot_password'));
if (!in_array($purpose, ['password_change', 'forgot_password'], true)) {
    $purpose = 'forgot_password';
}

if ($email === '' || !filter_var($email, FILTER_VALIDATE_EMAIL)) {
    sendResponse(false, "Valid email address is required");
}

if (strlen($newPassword) < 6) {
    sendResponse(false, "New password must be at least 6 characters");
}

if ($newPassword !== $confirmPassword) {
    sendResponse(false, "Passwords do not match");
}

// Re-verify OTP and consume on success so it cannot be replayed
$verify = verifyStoredPurposeOtp($conn, $email, $purpose, $otp, true);
if (!$verify['ok']) {
    sendResponse(false, $verify['message']);
}

$hashedPassword = password_hash($newPassword, PASSWORD_DEFAULT);
$stmt = $conn->prepare("UPDATE users SET password = ? WHERE email = ?");
$stmt->bind_param("ss", $hashedPassword, $email);

if ($stmt->execute() && $stmt->affected_rows >= 0) {
    $stmt->close();
    // Phase 1: Revoke all active tokens for this user on password change/reset
    $uidStmt = $conn->prepare("SELECT id FROM users WHERE email = ? LIMIT 1");
    if ($uidStmt) {
        $uidStmt->bind_param("s", $email);
        $uidStmt->execute();
        if ($uRow = $uidStmt->get_result()->fetch_assoc()) {
            revokeAllUserTokens($conn, (int) $uRow['id']);
        }
        $uidStmt->close();
    }
    clearAuthCookie();
    sendResponse(true, "Password updated successfully");
} else {
    $stmt->close();
    sendResponse(false, "Failed to update password. Please try again.");
}
