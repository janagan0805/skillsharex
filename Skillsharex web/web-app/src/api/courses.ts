import { apiClient, normalizeResponse } from './client';
import type { ApiResult, CourseAiDetails, CourseDetail, EnrolledCourseItem, OwnedCourse } from '../types';

export async function getCourseDetail(courseId: number, autoGenerate = true): Promise<ApiResult<CourseDetail | null>> {
  const { data } = await apiClient.get('/api/course/get_course_detail.php', {
    params: { course_id: courseId, auto_generate: autoGenerate ? 1 : 0 },
  });
  return normalizeResponse<CourseDetail | null>(data);
}

export async function generateCourseAi(courseId: number, force = false): Promise<ApiResult<CourseAiDetails | null>> {
  const { data } = await apiClient.post('/api/course/generate_course_ai.php', {
    course_id: courseId,
    force,
  });
  return normalizeResponse<CourseAiDetails | null>(data);
}

export async function enrollCourse(userId: number, courseId: number): Promise<ApiResult<{ enrollment_id?: number; status?: string; already_enrolled?: boolean } | null>> {
  const { data } = await apiClient.post('/api/course/enroll_course.php', {
    user_id: userId,
    course_id: courseId,
  });
  return normalizeResponse(data);
}

export async function checkEnrollment(
  userId: number,
  courseId: number
): Promise<{ enrolled: boolean; status: string | null }> {
  const { data } = await apiClient.get('/api/course/check_enrollment.php', {
    params: { user_id: userId, course_id: courseId },
  });
  const record = data as Record<string, unknown>;
  return {
    enrolled: Boolean(record.enrolled),
    status: typeof record.status === 'string' ? record.status : null,
  };
}

export async function getEnrolledCourses(userId: number): Promise<EnrolledCourseItem[]> {
  const { data } = await apiClient.get('/api/course/get_enrolled_courses.php', {
    params: { user_id: userId },
  });
  const res = normalizeResponse<EnrolledCourseItem[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function getUserOwnedCourses(userId: number): Promise<OwnedCourse[]> {
  const { data } = await apiClient.get('/api/profile/get_user_courses.php', {
    params: { user_id: userId },
  });
  const res = normalizeResponse<OwnedCourse[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function createCourse(payload: {
  userId: number;
  title: string;
  category: string;
  description: string;
  status: 'active' | 'inactive';
  image: File;
}): Promise<ApiResult<{ course_id?: number }>> {
  const form = new FormData();
  form.append('user_id', String(payload.userId));
  form.append('title', payload.title);
  form.append('category', payload.category);
  form.append('description', payload.description);
  form.append('status', payload.status);
  form.append('image', payload.image);

  const { data } = await apiClient.post('/api/course/create_course.php', form);
  const res = normalizeResponse<{ course_id?: number }>(data);
  return {
    ...res,
    data: { course_id: typeof res.raw?.course_id === 'number' ? res.raw.course_id : undefined },
  };
}

export async function updateCourse(payload: {
  courseId: number;
  userId: number;
  title: string;
  category?: string;
  description: string;
  status: 'active' | 'inactive';
}): Promise<ApiResult<null>> {
  const form = new URLSearchParams();
  form.append('course_id', String(payload.courseId));
  form.append('user_id', String(payload.userId));
  form.append('title', payload.title);
  if (payload.category !== undefined) form.append('category', payload.category);
  form.append('description', payload.description);
  form.append('status', payload.status);

  const { data } = await apiClient.post('/api/course/update_course.php', form, {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
  });
  return normalizeResponse(data);
}

export async function deleteMyCourse(
  userId: number,
  courseId: number,
  courseType: 'created' | 'enrolled' = 'created'
): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/course/delete_my_course.php', {
    user_id: userId,
    course_id: courseId,
    course_type: courseType,
  });
  return normalizeResponse(data);
}
