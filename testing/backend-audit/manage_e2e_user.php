<?php
declare(strict_types=1);
const TEST_DB = 'skillsharex_test';
$action = $argv[1] ?? '';
mysqli_report(MYSQLI_REPORT_ERROR | MYSQLI_REPORT_STRICT);
$conn = new mysqli('127.0.0.1', 'root', '', TEST_DB, 3306);
$conn->set_charset('utf8mb4');
if ($conn->query('SELECT DATABASE()')->fetch_row()[0] !== TEST_DB) {
    fwrite(STDERR, "SAFETY ABORT\n");
    exit(2);
}
$email = 'qa_web_e2e@example.test';
if ($action === 'seed') {
    $pass = 'WebE2EPass!123';
    $hash = password_hash($pass, PASSWORD_BCRYPT);
    $st = $conn->prepare("INSERT INTO users (full_name, email, email_verified, password, role, phone, status) VALUES ('QA Web E2E', ?, 1, ?, 'learner', '9000000099', 'offline') ON DUPLICATE KEY UPDATE email_verified=1, password=VALUES(password), status='offline'");
    $st->bind_param('ss', $email, $hash);
    $st->execute();
    $st->close();
    $id = (int) $conn->query("SELECT id FROM users WHERE email='$email'")->fetch_row()[0];
    echo "SEEDED id=$id email=$email\n";
} elseif ($action === 'status') {
    $r = $conn->query("SELECT id, status FROM users WHERE email='$email'")->fetch_assoc();
    $id = (int) ($r['id'] ?? 0);
    $tokActive = $id > 0 ? (int) $conn->query("SELECT COUNT(*) FROM user_tokens WHERE user_id=$id AND revoked_at IS NULL")->fetch_row()[0] : 0;
    $tokRevoked = $id > 0 ? (int) $conn->query("SELECT COUNT(*) FROM user_tokens WHERE user_id=$id AND revoked_at IS NOT NULL")->fetch_row()[0] : 0;
    echo "USER id=$id status=" . ($r['status'] ?? 'none') . " active_tokens=$tokActive revoked_tokens=$tokRevoked\n";
} elseif ($action === 'cleanup') {
    $r = $conn->query("SELECT id FROM users WHERE email='$email'")->fetch_assoc();
    if ($r) {
        $id = (int) $r['id'];
        $conn->query("DELETE FROM user_tokens WHERE user_id=$id");
        $conn->query("DELETE FROM users WHERE id=$id");
    }
    echo "CLEANED\n";
} else {
    fwrite(STDERR, "Usage: seed|status|cleanup\n");
    exit(1);
}
$conn->close();
