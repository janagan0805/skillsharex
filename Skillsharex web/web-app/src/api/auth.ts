import { apiClient, normalizeResponse } from './client';
import type { ApiResult, AuthUser } from '../types';

export interface LoginResult extends ApiResult<AuthUser | null> {
  emailVerified?: boolean;
}

export async function loginUser(email: string, password: string): Promise<LoginResult> {
  const { data } = await apiClient.post('/api/auth/login.php', { email, password });
  const normalized = normalizeResponse<AuthUser | null>(data);
  const raw = normalized.raw || {};
  const rawUser = raw.user as Record<string, unknown> | undefined;

  const user: AuthUser | null = rawUser
    ? {
        id: Number(rawUser.id),
        full_name: String(rawUser.full_name || ''),
        email: String(rawUser.email || email),
        role: String(rawUser.role || 'mentor'),
        profile_image: rawUser.profile_image ? String(rawUser.profile_image) : null,
      }
    : null;

  return {
    ...normalized,
    data: user,
    emailVerified: typeof raw.email_verified === 'boolean' ? raw.email_verified : undefined,
  };
}

export async function registerUser(payload: {
  full_name: string;
  email: string;
  password: string;
  phone: string;
}): Promise<ApiResult<{ requires_verification?: boolean; email?: string; expires_in?: number; resend_cooldown?: number } | null>> {
  const { data } = await apiClient.post('/api/auth/register.php', payload);
  return normalizeResponse(data);
}

export async function verifyRegistrationOtp(
  email: string,
  otp: string
): Promise<ApiResult<{ email_verified?: boolean } | null>> {
  const { data } = await apiClient.post('/api/auth/verify_registration_otp.php', { email, otp });
  return normalizeResponse(data);
}

export async function resendRegistrationOtp(
  email: string
): Promise<ApiResult<{ expires_in?: number; resend_cooldown?: number; retry_after?: number } | null>> {
  const { data } = await apiClient.post('/api/auth/resend_registration_otp.php', { email });
  return normalizeResponse(data);
}

export async function requestPasswordOtp(
  email: string,
  purpose: 'forgot_password' | 'password_change'
): Promise<ApiResult<{ expires_in?: number; resend_cooldown?: number; retry_after?: number } | null>> {
  const { data } = await apiClient.post('/api/auth/request_password_otp.php', { email, purpose });
  return normalizeResponse(data);
}

export async function verifyPasswordOtp(
  email: string,
  otp: string,
  purpose: 'forgot_password' | 'password_change'
): Promise<ApiResult<{ verified?: boolean } | null>> {
  const { data } = await apiClient.post('/api/auth/verify_password_otp.php', { email, otp, purpose });
  return normalizeResponse(data);
}

export async function updatePasswordWithOtp(payload: {
  email: string;
  otp: string;
  new_password: string;
  confirm_password: string;
  purpose: 'forgot_password' | 'password_change';
}): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/auth/update_password_with_otp.php', payload);
  return normalizeResponse(data);
}

/**
 * logout.php reads ONLY $_POST['user_id'] (no JSON body fallback).
 */
export async function logoutUser(userId: number): Promise<ApiResult<null>> {
  const form = new URLSearchParams();
  form.append('user_id', String(userId));
  const { data } = await apiClient.post('/api/auth/logout.php', form, {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
  });
  return normalizeResponse(data);
}
