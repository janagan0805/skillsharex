<?php
/**
 * Executable PHP CLI security & functional unit tests for VULN-005:
 * validateProfileImagePath() in skillsharex_backend/skillsharex_backend/config/validation.php
 */

declare(strict_types=1);

require_once __DIR__ . '/../../skillsharex_backend/skillsharex_backend/config/validation.php';

$uploadsDir = __DIR__ . '/../../skillsharex_backend/skillsharex_backend/uploads/profile';

$cases = [
    // Positive cases
    ['label' => 'null omits update safely', 'input' => null, 'expectValid' => true, 'expectVal' => null],
    ['label' => 'empty string clears avatar', 'input' => '', 'expectValid' => true, 'expectVal' => ''],
    ['label' => 'whitespace-only clears avatar', 'input' => '   ', 'expectValid' => true, 'expectVal' => ''],
    ['label' => 'existing png upload (Jana_1.png)', 'input' => 'uploads/profile/Jana_1.png', 'expectValid' => true, 'expectVal' => 'uploads/profile/Jana_1.png'],
    ['label' => 'existing timestamped jpg (Ashwin_20_...)', 'input' => 'uploads/profile/Ashwin_20_1798028549_573b3c.jpg', 'expectValid' => true, 'expectVal' => 'uploads/profile/Ashwin_20_1798028549_573b3c.jpg'],
    ['label' => 'existing lowercase png (sibi.png)', 'input' => 'uploads/profile/sibi.png', 'expectValid' => true, 'expectVal' => 'uploads/profile/sibi.png'],

    // Negative / Attack cases
    ['label' => 'reject https arbitrary URL', 'input' => 'https://evil.example/avatar.png', 'expectValid' => false],
    ['label' => 'reject http arbitrary URL', 'input' => 'http://192.168.1.1/avatar.jpg', 'expectValid' => false],
    ['label' => 'reject javascript: XSS scheme', 'input' => 'javascript:alert(1)', 'expectValid' => false],
    ['label' => 'reject data: URI scheme', 'input' => 'data:image/svg+xml,<svg onload=alert(1)>', 'expectValid' => false],
    ['label' => 'reject file: scheme', 'input' => 'file:///etc/passwd', 'expectValid' => false],
    ['label' => 'reject root traversal ../../.env', 'input' => '../../.env', 'expectValid' => false],
    ['label' => 'reject sibling dir traversal', 'input' => 'uploads/profile/../courses/android.png', 'expectValid' => false],
    ['label' => 'reject backslash traversal', 'input' => 'uploads\\profile\\Jana_1.png', 'expectValid' => false],
    ['label' => 'reject leading slash absolute path', 'input' => '/uploads/profile/Jana_1.png', 'expectValid' => false],
    ['label' => 'reject wrong folder uploads/courses', 'input' => 'uploads/courses/android.png', 'expectValid' => false],
    ['label' => 'reject PHP extension', 'input' => 'uploads/profile/shell.php', 'expectValid' => false],
    ['label' => 'reject double extension shell.php.jpg', 'input' => 'uploads/profile/shell.php.jpg', 'expectValid' => false],
    ['label' => 'reject SVG extension', 'input' => 'uploads/profile/xss.svg', 'expectValid' => false],
    ['label' => 'reject query string suffix', 'input' => 'uploads/profile/Jana_1.png?v=1', 'expectValid' => false],
    ['label' => 'reject fragment suffix', 'input' => 'uploads/profile/Jana_1.png#x', 'expectValid' => false],
    ['label' => 'reject null byte injection', 'input' => "uploads/profile/Jana_1.png\0.jpg", 'expectValid' => false],
    ['label' => 'reject CRLF injection', 'input' => "uploads/profile/Jana_1.png\r\n", 'expectValid' => false],
    ['label' => 'reject nonexistent file path', 'input' => 'uploads/profile/does_not_exist_999.png', 'expectValid' => false],
    ['label' => 'reject array non-string type', 'input' => ['uploads/profile/Jana_1.png'], 'expectValid' => false],
    ['label' => 'reject integer non-string type', 'input' => 12345, 'expectValid' => false],
    ['label' => 'reject boolean non-string type', 'input' => true, 'expectValid' => false],
];

$passed = 0;
$failed = 0;

foreach ($cases as $idx => $c) {
    $res = validateProfileImagePath($c['input'], $uploadsDir, true);
    $ok = ($res['valid'] === $c['expectValid']);
    if ($ok && $c['expectValid'] && array_key_exists('expectVal', $c)) {
        $ok = ($res['value'] === $c['expectVal']);
    }
    if ($ok) {
        $passed++;
        echo sprintf("[PASS] #%02d %s\n", $idx + 1, $c['label']);
    } else {
        $failed++;
        echo sprintf("[FAIL] #%02d %s -> got %s\n", $idx + 1, $c['label'], json_encode($res));
    }
}

echo sprintf("\nSUMMARY: %d passed, %d failed (total %d)\n", $passed, $failed, count($cases));
exit($failed === 0 ? 0 : 1);
