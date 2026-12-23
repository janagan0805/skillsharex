import { apiClient, normalizeResponse } from './client';
import type { ApiResult, NotificationItem } from '../types';

export async function getNotifications(userId: number): Promise<NotificationItem[]> {
  const { data } = await apiClient.get('/api/notifications/get_notifications.php', {
    params: { user_id: userId },
  });
  const res = normalizeResponse<NotificationItem[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function markNotificationRead(payload: {
  user_id: number;
  notification_id?: number;
  mark_all?: boolean;
}): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/notifications/mark_read.php', payload);
  return normalizeResponse(data);
}

export async function updateNotificationPreference(
  userId: number,
  enabled: boolean
): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/notifications/update_preference.php', {
    user_id: userId,
    enabled,
  });
  return normalizeResponse(data);
}
