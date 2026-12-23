import { apiClient, normalizeResponse } from './client';
import type { ApiResult, RecentlyDeletedItem } from '../types';

export async function getRecentlyDeletedItems(userId: number): Promise<RecentlyDeletedItem[]> {
  const { data } = await apiClient.get('/api/recently_deleted/get_items.php', {
    params: { user_id: userId },
  });
  const res = normalizeResponse<RecentlyDeletedItem[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function restoreDeletedItem(payload: {
  user_id: number;
  item_type: 'post' | 'course';
  item_id: number;
  course_type?: 'created' | 'enrolled' | null;
}): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/recently_deleted/restore_item.php', payload);
  return normalizeResponse(data);
}

export async function permanentlyDeleteItem(payload: {
  user_id: number;
  item_type: 'post' | 'course';
  item_id: number;
  course_type?: 'created' | 'enrolled' | null;
}): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/recently_deleted/permanent_delete_item.php', payload);
  return normalizeResponse(data);
}
