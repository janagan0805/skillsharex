import { apiClient, normalizeResponse } from './client';
import type { CourseSummary, MentorData, OnlineMentor } from '../types';

export async function getOnlineMentors(userId?: number): Promise<OnlineMentor[]> {
  const { data } = await apiClient.get('/api/dashboard/online_mentors.php', {
    params: userId && userId > 0 ? { user_id: userId } : undefined,
  });
  const res = normalizeResponse<OnlineMentor[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function getRecommendedMentors(userId: number): Promise<MentorData[]> {
  const { data } = await apiClient.get('/api/dashboard/recommended_mentors.php', {
    params: { user_id: userId },
  });
  const res = normalizeResponse<MentorData[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function getAvailableCourses(params?: {
  category?: string;
  userId?: number;
}): Promise<CourseSummary[]> {
  const query: Record<string, string | number> = {};
  if (params?.category && params.category !== 'All') query.category = params.category;
  if (params?.userId && params.userId > 0) query.user_id = params.userId;

  const { data } = await apiClient.get('/api/dashboard/available_courses.php', { params: query });
  const res = normalizeResponse<CourseSummary[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}
