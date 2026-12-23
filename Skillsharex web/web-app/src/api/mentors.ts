import { apiClient, normalizeResponse } from './client';
import type { MentorData, MentorDetail } from '../types';

export async function getTopMentors(userId?: number): Promise<MentorData[]> {
  const { data } = await apiClient.get('/api/mentors/top_mentors.php', {
    params: userId && userId > 0 ? { user_id: userId } : undefined,
  });
  const res = normalizeResponse<MentorData[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function getMentorsList(params: {
  userId?: number;
  skill?: string;
  search?: string;
  sort?: 'rating' | 'online' | 'reviews';
}): Promise<MentorData[]> {
  const query: Record<string, string | number> = {};
  if (params.userId && params.userId > 0) query.user_id = params.userId;
  if (params.skill && params.skill !== 'All') query.skill = params.skill;
  if (params.search?.trim()) query.search = params.search.trim();
  if (params.sort) query.sort = params.sort;

  const { data } = await apiClient.get('/api/mentors/get_mentors_list.php', { params: query });
  const res = normalizeResponse<MentorData[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function getMentorDetail(mentorId: number): Promise<MentorDetail | null> {
  const { data } = await apiClient.get('/api/mentors/get_mentor_detail.php', {
    params: { mentor_id: mentorId },
  });
  const res = normalizeResponse<MentorDetail | null>(data);
  return res.ok ? res.data : null;
}
