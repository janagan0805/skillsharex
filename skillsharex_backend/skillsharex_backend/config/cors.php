<?php
/**
 * Explicit environment-driven CORS middleware for SkillShare X backend.
 *
 * Security rules:
 *   - NEVER emits `Access-Control-Allow-Origin: *` alongside credentials.
 *   - Matches incoming Origin strictly against CORS_ALLOWED_ORIGINS allowlist.
 *   - Handles OPTIONS preflight requests cleanly with HTTP 204.
 */

require_once __DIR__ . '/env.php';

function getAllowedCorsOrigins(): array
{
    $configured = trim(env('CORS_ALLOWED_ORIGINS', ''));
    if ($configured === '') {
        // Safe local development defaults only; set CORS_ALLOWED_ORIGINS in production .env.
        return [
            'http://localhost:5173',
            'http://127.0.0.1:5173',
            'http://localhost:4173',
            'http://127.0.0.1:4173',
        ];
    }

    $origins = [];
    foreach (explode(',', $configured) as $item) {
        $trimmed = rtrim(trim($item), '/');
        if ($trimmed !== '' && $trimmed !== '*') {
            $origins[] = $trimmed;
        }
    }
    return array_values(array_unique($origins));
}

function resolveCorsOrigin(?string $requestOrigin, ?array $allowedOrigins = null): ?string
{
    if ($requestOrigin === null || trim($requestOrigin) === '') {
        return null;
    }
    $normalized = rtrim(trim($requestOrigin), '/');
    if ($normalized === '*' || $normalized === 'null') {
        return null;
    }
    $allowlist = $allowedOrigins ?? getAllowedCorsOrigins();
    foreach ($allowlist as $allowed) {
        if (strcasecmp($normalized, rtrim(trim($allowed), '/')) === 0) {
            return $normalized;
        }
    }
    return null;
}

function applySkillShareXCors(array $methods = ['GET', 'POST', 'OPTIONS']): void
{
    $reqOrigin = $_SERVER['HTTP_ORIGIN'] ?? null;
    $matched = resolveCorsOrigin(is_string($reqOrigin) ? $reqOrigin : null);

    header('Vary: Origin');
    if ($matched !== null) {
        header('Access-Control-Allow-Origin: ' . $matched);
        header('Access-Control-Allow-Credentials: true');
        header('Access-Control-Allow-Methods: ' . implode(', ', $methods));
        header('Access-Control-Allow-Headers: Content-Type, Authorization, X-Requested-With, X-Client-Type');
        header('Access-Control-Max-Age: 600');
    }

    if (($_SERVER['REQUEST_METHOD'] ?? '') === 'OPTIONS') {
        http_response_code($matched !== null || $reqOrigin === null ? 204 : 403);
        exit;
    }
}
