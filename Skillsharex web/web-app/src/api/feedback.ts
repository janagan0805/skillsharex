import { apiClient, normalizeResponse } from './client';
import type { ApiResult } from '../types';

export async function submitFeedback(payload: {
  user_id?: number;
  subject: string;
  message: string;
}): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/feedback/submit_feedback.php', payload);
  return normalizeResponse(data);
}
