import axios from 'axios';
import type { ApiResult } from '../types';

const API_BASE = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '');

export const apiClient = axios.create({
  baseURL: API_BASE || undefined,
  timeout: 35000,
  headers: {
    Accept: 'application/json',
  },
});

/**
 * Normalizes the existing PHP backend's three envelope formats:
 *   A: { success: boolean, message: string, data?: T }
 *   B: { status: "success" | "error", message: string, data?: T, user?: T }
 *   C: { status: boolean, message: string, data?: T }
 */
export function normalizeResponse<T = unknown>(payload: unknown): ApiResult<T> {
  if (!payload || typeof payload !== 'object') {
    return {
      ok: false,
      message: 'Unexpected server response.',
      data: null as T,
    };
  }

  const record = payload as Record<string, unknown>;
  let ok = false;

  if (typeof record.success === 'boolean') {
    ok = record.success;
  } else if (typeof record.status === 'boolean') {
    ok = record.status;
  } else if (typeof record.status === 'string') {
    ok = record.status.toLowerCase() === 'success' || record.status.toLowerCase() === 'ok';
  }

  const message =
    typeof record.message === 'string' && record.message.trim()
      ? record.message.trim()
      : ok
      ? 'Success'
      : 'Request failed. Please try again.';

  const data = (record.data !== undefined ? record.data : null) as T;

  return { ok, message, data, raw: record };
}

export function extractErrorMessage(err: unknown, fallback = 'Network error. Please try again.'): string {
  if (axios.isAxiosError(err)) {
    const body = err.response?.data as Record<string, unknown> | string | undefined;
    if (body && typeof body === 'object') {
      if (typeof body.message === 'string' && body.message.trim()) {
        return body.message.trim();
      }
      if (typeof body.error === 'string' && body.error.trim()) {
        return body.error.trim();
      }
    }
    if (err.code === 'ECONNABORTED') {
      return 'Request timed out. Please try again.';
    }
    if (err.response?.status === 404) {
      return 'Backend endpoint not found (404). Verify Apache/XAMPP is serving skillsharex_backend.';
    }
    if (err.response?.status === 403) {
      return 'You do not have permission to perform this action.';
    }
    if (!err.response) {
      return 'Unable to reach the server. Confirm Apache/XAMPP and MySQL are running.';
    }
    return fallback;
  }
  if (err instanceof Error && err.message.trim()) {
    return err.message;
  }
  return fallback;
}
