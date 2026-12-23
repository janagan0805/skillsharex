import { apiClient, normalizeResponse } from './client';
import type {
  ApiResult,
  EnrolledLearningCourse,
  LearnerSkillProgress,
  LearningActivity,
  LearningDetail,
  MentorApprovalItem,
} from '../types';

export interface MyLearningsPayload {
  success: boolean;
  message: string;
  courses: EnrolledLearningCourse[];
  recent_activities: LearningActivity[];
  pending_approvals_count: number;
}

export async function getMyLearnings(userId: number): Promise<MyLearningsPayload> {
  const { data } = await apiClient.get('/api/learnings/get_my_learnings.php', {
    params: { user_id: userId },
  });
  const record = (data || {}) as Record<string, unknown>;
  return {
    success: Boolean(record.success),
    message: typeof record.message === 'string' ? record.message : '',
    courses: Array.isArray(record.courses) ? (record.courses as EnrolledLearningCourse[]) : [],
    recent_activities: Array.isArray(record.recent_activities)
      ? (record.recent_activities as LearningActivity[])
      : [],
    pending_approvals_count: Number(record.pending_approvals_count || 0),
  };
}

export async function getLearningDetail(
  userId: number,
  enrollmentId: number
): Promise<ApiResult<LearningDetail | null>> {
  const { data } = await apiClient.get('/api/learnings/get_learning_detail.php', {
    params: { user_id: userId, enrollment_id: enrollmentId },
  });
  return normalizeResponse<LearningDetail | null>(data);
}

export async function getLearnerSkills(userId: number): Promise<LearnerSkillProgress[]> {
  const { data } = await apiClient.get('/api/learnings/get_learner_skills.php', {
    params: { user_id: userId },
  });
  const res = normalizeResponse<LearnerSkillProgress[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function getLearningHistory(userId: number, limit = 50): Promise<LearningActivity[]> {
  const { data } = await apiClient.get('/api/learnings/get_learning_history.php', {
    params: { user_id: userId, limit },
  });
  const res = normalizeResponse<LearningActivity[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function getMentorApprovals(
  mentorId: number,
  status: 'awaiting_approval' | 'all' = 'awaiting_approval'
): Promise<MentorApprovalItem[]> {
  const { data } = await apiClient.get('/api/learnings/get_mentor_approvals.php', {
    params: { mentor_id: mentorId, status },
  });
  const res = normalizeResponse<MentorApprovalItem[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function startTopic(payload: {
  user_id: number;
  enrollment_id: number;
  topic_id: number;
}): Promise<ApiResult<{ status?: string } | null>> {
  const { data } = await apiClient.post('/api/learnings/start_topic.php', payload);
  return normalizeResponse(data);
}

export async function submitTopicCompletion(payload: {
  user_id: number;
  enrollment_id: number;
  topic_id: number;
  note: string;
}): Promise<ApiResult<{ progress_id?: number; status?: string } | null>> {
  const { data } = await apiClient.post('/api/learnings/submit_topic_completion.php', payload);
  return normalizeResponse(data);
}

export async function reviewTopicCompletion(payload: {
  mentor_id: number;
  progress_id: number;
  action: 'approve' | 'reject';
  rejection_reason?: string;
}): Promise<ApiResult<{ progress_id?: number; status?: string } | null>> {
  const { data } = await apiClient.post('/api/learnings/review_topic_completion.php', payload);
  return normalizeResponse(data);
}
