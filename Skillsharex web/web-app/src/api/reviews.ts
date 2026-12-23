import { apiClient, normalizeResponse } from './client';
import type { ApiResult, ReviewItem } from '../types';

export interface ReviewsPayload {
  received: ReviewItem[];
  given: ReviewItem[];
}

export async function getMentorReviews(mentorId: number): Promise<ReviewItem[]> {
  const { data } = await apiClient.get('/api/reviews/get_reviews.php', {
    params: { mentor_id: mentorId },
  });
  const record = (data || {}) as Record<string, unknown>;
  return Array.isArray(record.received)
    ? (record.received as ReviewItem[])
    : Array.isArray(record.data)
    ? (record.data as ReviewItem[])
    : [];
}

export async function getUserReviews(userId: number): Promise<ReviewsPayload> {
  const { data } = await apiClient.get('/api/reviews/get_reviews.php', {
    params: { user_id: userId },
  });
  const record = (data || {}) as Record<string, unknown>;
  return {
    received: Array.isArray(record.received) ? (record.received as ReviewItem[]) : [],
    given: Array.isArray(record.given) ? (record.given as ReviewItem[]) : [],
  };
}

export async function addReview(payload: {
  mentor_id: number;
  reviewer_id: number;
  course_id?: number | null;
  rating: number;
  comment: string;
}): Promise<ApiResult<{ id?: number } | null>> {
  const { data } = await apiClient.post('/api/reviews/add_review.php', payload);
  return normalizeResponse(data);
}
