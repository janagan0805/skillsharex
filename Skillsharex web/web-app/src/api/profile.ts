import { apiClient, normalizeResponse } from './client';
import type { ApiResult, ProfileData } from '../types';

export async function getProfile(userId: number): Promise<ApiResult<ProfileData | null>> {
  const { data } = await apiClient.get('/api/profile/get_profile.php', {
    params: { user_id: userId },
  });
  return normalizeResponse<ProfileData | null>(data);
}

export async function updateProfile(payload: {
  user_id: number;
  full_name?: string;
  role?: 'learner' | 'mentor';
  phone?: string;
  interests?: string[];
  skills?: string[];
}): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/profile/update_profile.php', payload);
  return normalizeResponse(data);
}

export async function uploadProfileImage(
  userId: number,
  file: File
): Promise<ApiResult<{ image_url: string; updated_at: number } | null>> {
  const form = new FormData();
  form.append('user_id', String(userId));
  form.append('image', file);
  const { data } = await apiClient.post('/api/profile/upload_profile_image.php', form);
  return normalizeResponse(data);
}
