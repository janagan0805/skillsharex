<?php
// config/db.php
require_once __DIR__ . '/env.php';

$host = env('DB_HOST', 'localhost');
$user = env('DB_USER', 'root');
$password = env('DB_PASS', '');
$dbname = env('DB_NAME', 'skillsharex');

$conn = new mysqli($host, $user, $password, $dbname);

if ($conn->connect_error) {
    error_log("SkillShareX DB connection failed: " . $conn->connect_error);
    http_response_code(500);
    die(json_encode([
        "status" => false,
        "message" => "Database connection failed. Please try again later.",
        "data" => null
    ]));
}

// Set charset to utf8mb4
$conn->set_charset("utf8mb4");
?>
