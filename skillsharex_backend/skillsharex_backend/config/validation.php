<?php
/**
 * Shared strict input validation helpers for SkillShare X backend.
 */

/**
 * Validates a user-supplied profile_image value for update_profile.php (VULN-005).
 *
 * Allowed values:
 *   - null: omit / leave existing DB value unchanged
 *   - "": clear avatar
 *   - Server-generated relative path: uploads/profile/<safe_name>.(jpg|jpeg|png|webp|gif)
 *     (optionally verified to exist inside the real uploads/profile/ directory).
 *
 * Rejects arbitrary URLs, javascript:/data:/file: schemes, path traversal,
 * query/fragment strings, null bytes, non-string values, and disallowed extensions.
 *
 * @param mixed $rawValue
 * @param string|null $uploadsProfileDir Absolute path to uploads/profile directory
 * @param bool $requireExists Verify the resolved file exists inside $uploadsProfileDir
 * @return array{valid: bool, value: ?string, error: ?string}
 */
function validateProfileImagePath($rawValue, ?string $uploadsProfileDir = null, bool $requireExists = true): array
{
    if ($rawValue === null) {
        return ['valid' => true, 'value' => null, 'error' => null];
    }

    if (!is_string($rawValue)) {
        return ['valid' => false, 'value' => null, 'error' => 'Invalid profile image path type.'];
    }

    // Reject control characters / null bytes before trimming
    if (strpos($rawValue, "\0") !== false || preg_match('/[\x00-\x1F\x7F]/', $rawValue)) {
        return ['valid' => false, 'value' => null, 'error' => 'Invalid characters in profile image path.'];
    }

    $trimmed = trim($rawValue);
    if ($trimmed === '') {
        return ['valid' => true, 'value' => '', 'error' => null];
    }

    // Reject schemes, absolute paths, backslashes, traversal, query strings, fragments
    if (
        strpos($trimmed, '://') !== false ||
        preg_match('/^(javascript|data|vbscript|file):/i', $trimmed) ||
        strpos($trimmed, '\\') !== false ||
        strpos($trimmed, '..') !== false ||
        strpos($trimmed, '?') !== false ||
        strpos($trimmed, '#') !== false ||
        str_starts_with($trimmed, '/')
    ) {
        return ['valid' => false, 'value' => null, 'error' => 'Invalid profile image path format.'];
    }

    // Match server-generated format used by upload_profile_image.php and existing uploads/profile/* files
    if (!preg_match('#^uploads/profile/[A-Za-z0-9][A-Za-z0-9_-]*\.(jpg|jpeg|png|webp|gif)$#i', $trimmed)) {
        return ['valid' => false, 'value' => null, 'error' => 'Profile image must be a valid uploads/profile/ image path.'];
    }

    if ($requireExists && $uploadsProfileDir !== null) {
        $realBase = realpath($uploadsProfileDir);
        if ($realBase === false) {
            return ['valid' => false, 'value' => null, 'error' => 'Profile uploads directory is unavailable.'];
        }
        $fileName = substr($trimmed, strlen('uploads/profile/'));
        $realTarget = realpath($realBase . DIRECTORY_SEPARATOR . $fileName);
        if (
            $realTarget === false ||
            strpos($realTarget, $realBase . DIRECTORY_SEPARATOR) !== 0 ||
            !is_file($realTarget)
        ) {
            return ['valid' => false, 'value' => null, 'error' => 'Referenced profile image does not exist.'];
        }
    }

    return ['valid' => true, 'value' => $trimmed, 'error' => null];
}
