<?php
declare(strict_types=1);

http_response_code(410);
header('Content-Type: application/json; charset=UTF-8');
header('Cache-Control: no-store');

echo json_encode([
    'status' => false,
    'error' => 'endpoint_retired',
    'message' => 'This endpoint has been permanently retired. Please use the supported API.',
    'replacement' => 'api/dashboard/available_courses.php',
], JSON_UNESCAPED_SLASHES);
exit;
