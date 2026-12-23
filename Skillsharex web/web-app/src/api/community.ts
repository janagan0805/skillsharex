import { apiClient, normalizeResponse } from './client';
import type { ApiResult, CommunityPost, HiddenPost, PostComment } from '../types';

/**
 * Fetches community feed posts from api/community/feed.php.
 * Intentionally ignores the discontinued `upcoming_events` field.
 */
export async function fetchCommunityFeed(
  userId: number,
  limit = 20,
  offset = 0
): Promise<CommunityPost[]> {
  const { data } = await apiClient.get('/api/community/feed.php', {
    params: { user_id: userId, limit, offset },
  });
  const record = (data || {}) as Record<string, unknown>;
  return Array.isArray(record.feed_posts) ? (record.feed_posts as CommunityPost[]) : [];
}

export async function getPostDetails(
  postId: number,
  userId: number
): Promise<{ success: boolean; post: CommunityPost | null; comments: PostComment[]; message?: string }> {
  const { data } = await apiClient.get('/api/community/get_post_details.php', {
    params: { post_id: postId, user_id: userId },
  });
  const record = (data || {}) as Record<string, unknown>;
  return {
    success: Boolean(record.success),
    post: (record.post as CommunityPost) || null,
    comments: Array.isArray(record.comments) ? (record.comments as PostComment[]) : [],
    message: typeof record.message === 'string' ? record.message : undefined,
  };
}

export async function createCommunityPost(payload: {
  userId: number;
  title: string;
  content: string;
  topic: string;
  image?: File | null;
}): Promise<ApiResult<{ post_id?: number; image_path?: string | null }>> {
  const form = new FormData();
  form.append('user_id', String(payload.userId));
  form.append('title', payload.title);
  form.append('content', payload.content);
  form.append('topic', payload.topic);
  if (payload.image) {
    form.append('image', payload.image);
  }
  const { data } = await apiClient.post('/api/community/create_post.php', form);
  const res = normalizeResponse(data);
  return {
    ...res,
    data: {
      post_id: typeof res.raw?.post_id === 'number' ? res.raw.post_id : undefined,
      image_path: typeof res.raw?.image_path === 'string' ? res.raw.image_path : null,
    },
  };
}

export async function togglePostLike(
  userId: number,
  postId: number
): Promise<{ success: boolean; is_liked: boolean; like_count: number }> {
  const { data } = await apiClient.post('/api/community/toggle_like.php', {
    user_id: userId,
    post_id: postId,
  });
  const record = (data || {}) as Record<string, unknown>;
  return {
    success: Boolean(record.success),
    is_liked: Boolean(record.is_liked),
    like_count: Number(record.like_count || 0),
  };
}

export async function addPostComment(payload: {
  user_id: number;
  post_id: number;
  content: string;
  parent_comment_id?: number | null;
}): Promise<{ success: boolean; comment_id?: number; parent_comment_id?: number | null; comment_count?: number; message?: string }> {
  const { data } = await apiClient.post('/api/community/add_comment.php', payload);
  const record = (data || {}) as Record<string, unknown>;
  return {
    success: Boolean(record.success),
    comment_id: typeof record.comment_id === 'number' ? record.comment_id : undefined,
    parent_comment_id:
      typeof record.parent_comment_id === 'number' ? record.parent_comment_id : null,
    comment_count: typeof record.comment_count === 'number' ? record.comment_count : undefined,
    message: typeof record.message === 'string' ? record.message : undefined,
  };
}

export async function hideCommunityPost(userId: number, postId: number): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/community/hide_post.php', {
    user_id: userId,
    post_id: postId,
  });
  return normalizeResponse(data);
}

export async function unhideCommunityPost(userId: number, postId: number): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/community/unhide_post.php', {
    user_id: userId,
    post_id: postId,
  });
  return normalizeResponse(data);
}

export async function getHiddenPosts(userId: number): Promise<HiddenPost[]> {
  const { data } = await apiClient.get('/api/community/get_hidden_posts.php', {
    params: { user_id: userId },
  });
  const res = normalizeResponse<HiddenPost[]>(data);
  return Array.isArray(res.data) ? res.data : [];
}

export async function deleteCommunityPost(userId: number, postId: number): Promise<ApiResult<null>> {
  const { data } = await apiClient.post('/api/community/delete_post.php', {
    user_id: userId,
    post_id: postId,
  });
  return normalizeResponse(data);
}
