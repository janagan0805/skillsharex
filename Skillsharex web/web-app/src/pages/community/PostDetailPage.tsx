import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  CornerDownRight,
  EyeOff,
  Heart,
  MessageCircle,
  Send,
  Trash2,
  X,
} from 'lucide-react';
import {
  addPostComment,
  deleteCommunityPost,
  getPostDetails,
  hideCommunityPost,
  togglePostLike,
  unhideCommunityPost,
} from '../../api/community';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import type { CommunityPost, PostComment } from '../../types';
import { Avatar } from '../../components/Avatar';
import { Modal } from '../../components/Modal';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp, resolveMediaUrl } from '../../utils/format';

export const PostDetailPage: React.FC = () => {
  const { postId } = useParams<{ postId: string }>();
  const numericId = Number(postId || 0);
  const navigate = useNavigate();
  const { user } = useAuth();
  const { showToast } = useToast();
  const userId = user?.id || 0;

  const [post, setPost] = useState<CommunityPost | null>(null);
  const [comments, setComments] = useState<PostComment[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [commentText, setCommentText] = useState('');
  const [replyTarget, setReplyTarget] = useState<PostComment | null>(null);
  const [isSending, setIsSending] = useState(false);
  const [showDelete, setShowDelete] = useState(false);

  const loadPost = useCallback(async () => {
    if (!numericId || !userId) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const res = await getPostDetails(numericId, userId);
      if (res.success && res.post) {
        setPost(res.post);
        setComments(res.comments);
      } else {
        setErrorMsg(res.message || 'Post not found or unavailable.');
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [numericId, userId]);

  useEffect(() => {
    loadPost();
  }, [loadPost]);

  const { topLevel, repliesMap } = useMemo(() => {
    const map = new Map<string, PostComment[]>();
    const top: PostComment[] = [];
    for (const c of comments) {
      if (!c.parent_comment_id) {
        top.push(c);
      } else {
        const list = map.get(c.parent_comment_id) || [];
        list.push(c);
        map.set(c.parent_comment_id, list);
      }
    }
    return { topLevel: top, repliesMap: map };
  }, [comments]);

  const handleToggleLike = async () => {
    if (!post) return;
    try {
      const res = await togglePostLike(userId, numericId);
      if (res.success) {
        setPost({ ...post, is_liked: res.is_liked, like_count: res.like_count });
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    }
  };

  const handleSendComment = async (e: React.FormEvent) => {
    e.preventDefault();
    const text = commentText.trim();
    if (!text) return;
    setIsSending(true);
    try {
      const res = await addPostComment({
        user_id: userId,
        post_id: numericId,
        content: text,
        parent_comment_id: replyTarget ? Number(replyTarget.comment_id) : null,
      });
      if (res.success) {
        setCommentText('');
        setReplyTarget(null);
        await loadPost();
      } else {
        showToast(res.message || 'Failed to add comment.', 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setIsSending(false);
    }
  };

  const handleHide = async () => {
    try {
      const res = await hideCommunityPost(userId, numericId);
      if (res.ok) {
        showToast(
          'Post hidden from your feed.',
          'info',
          {
            label: 'Undo',
            onClick: async () => {
              try {
                const undoRes = await unhideCommunityPost(userId, numericId);
                if (undoRes.ok) {
                  showToast('Post restored to your Community feed.', 'success');
                } else {
                  showToast(undoRes.message || 'Could not undo hide.', 'error');
                }
              } catch (err) {
                showToast(extractErrorMessage(err), 'error');
              }
            },
          },
          6500
        );
        navigate('/community', { replace: true });
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    }
  };

  const handleDelete = async () => {
    try {
      const res = await deleteCommunityPost(userId, numericId);
      if (res.ok) {
        showToast('Post moved to Recently Deleted.', 'success');
        navigate('/community', { replace: true });
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setShowDelete(false);
    }
  };

  if (isLoading) return <Spinner fullScreen label="Loading discussion..." />;

  if (errorMsg || !post) {
    return (
      <div className="mx-auto max-w-3xl space-y-4">
        <Link to="/community" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary">
          <ArrowLeft className="h-4 w-4" /> Back to Community
        </Link>
        <EmptyState icon={MessageCircle} title="Post unavailable" description={errorMsg || 'Not found.'} />
      </div>
    );
  }

  const imgUrl = resolveMediaUrl(post.post_image);
  const isAuthor = post.author_id === userId;

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <Link to="/community" className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline">
        <ArrowLeft className="h-4 w-4" /> Back to Community
      </Link>

      <article className="card p-6">
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center gap-3">
            <Avatar src={post.user_avatar_url} name={post.user_name} size="md" />
            <div>
              <p className="text-sm font-bold text-app-fg">{post.user_name}</p>
              <div className="flex items-center gap-2 text-xs text-app-muted">
                <span className="capitalize font-medium text-primary">{post.post_type}</span>
                <span>·</span>
                <span>{formatTimestamp(post.timestamp)}</span>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-1">
            <button
              type="button"
              onClick={handleHide}
              title="Hide for You"
              className="rounded-lg p-2 text-app-muted hover:bg-app-surface-variant hover:text-app-fg"
            >
              <EyeOff className="h-4 w-4" />
            </button>
            {isAuthor && (
              <button
                type="button"
                onClick={() => setShowDelete(true)}
                title="Delete post"
                className="rounded-lg p-2 text-red-500 hover:bg-red-50 dark:hover:bg-red-950/40"
              >
                <Trash2 className="h-4 w-4" />
              </button>
            )}
          </div>
        </div>

        <h1 className="mt-4 text-xl font-extrabold text-app-fg">{post.post_title}</h1>
        <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-app-fg">
          {post.post_content}
        </p>

        {imgUrl && (
          <img
            src={imgUrl}
            alt={post.post_title}
            className="mt-4 max-h-[28rem] w-full rounded-xl object-cover"
          />
        )}

        <div className="mt-5 flex items-center gap-6 border-t border-app-border pt-3">
          <button
            type="button"
            onClick={handleToggleLike}
            className={`inline-flex items-center gap-1.5 text-sm font-semibold transition ${
              post.is_liked ? 'text-rose-500' : 'text-app-muted hover:text-rose-500'
            }`}
          >
            <Heart className={`h-4 w-4 ${post.is_liked ? 'fill-rose-500' : ''}`} />
            {post.like_count} {post.like_count === 1 ? 'Like' : 'Likes'}
          </button>
          <span className="inline-flex items-center gap-1.5 text-sm font-medium text-app-muted">
            <MessageCircle className="h-4 w-4" />
            {post.comment_count} {post.comment_count === 1 ? 'Comment' : 'Comments'}
          </span>
        </div>
      </article>

      {/* Comment Composer */}
      <form onSubmit={handleSendComment} className="card space-y-3 p-4">
        {replyTarget && (
          <div className="flex items-center justify-between rounded-lg bg-primary-container px-3 py-1.5 text-xs text-primary-container-fg">
            <span>
              Replying to <strong>{replyTarget.user_name}</strong>
            </span>
            <button type="button" onClick={() => setReplyTarget(null)}>
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        )}
        <div className="flex gap-2">
          <input
            type="text"
            value={commentText}
            onChange={(e) => setCommentText(e.target.value)}
            placeholder={replyTarget ? 'Write a reply...' : 'Write a comment...'}
            className="input-field flex-1"
          />
          <button type="submit" disabled={isSending || !commentText.trim()} className="btn-primary px-4">
            <Send className="h-4 w-4" />
          </button>
        </div>
      </form>

      {/* Threaded Comments */}
      <div className="space-y-3">
        <h2 className="text-base font-bold text-app-fg">Discussion</h2>
        {topLevel.length === 0 ? (
          <div className="card p-6 text-center text-sm text-app-muted">
            No comments yet. Start the conversation!
          </div>
        ) : (
          topLevel.map((comment) => {
            const replies = repliesMap.get(comment.comment_id) || [];
            return (
              <div key={comment.comment_id} className="card p-4">
                <CommentItem
                  comment={comment}
                  onReply={() => setReplyTarget(comment)}
                />
                {replies.length > 0 && (
                  <div className="ml-6 mt-3 space-y-3 border-l-2 border-primary-container pl-4">
                    {replies.map((reply) => (
                      <div key={reply.comment_id} className="flex items-start gap-2">
                        <CornerDownRight className="mt-1 h-3.5 w-3.5 shrink-0 text-app-muted" />
                        <div className="min-w-0 flex-1">
                          <CommentItem comment={reply} onReply={() => setReplyTarget(comment)} />
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            );
          })
        )}
      </div>

      <Modal open={showDelete} onClose={() => setShowDelete(false)} title="Move post to Recently Deleted?">
        <p className="text-sm text-app-muted">
          This post will be removed from the Community feed and moved to your Recently Deleted page, where you can restore it or permanently delete it.
        </p>
        <div className="mt-5 flex justify-end gap-2">
          <button type="button" onClick={() => setShowDelete(false)} className="btn-secondary">
            Cancel
          </button>
          <button
            type="button"
            onClick={handleDelete}
            className="rounded-xl bg-red-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-red-700"
          >
            Delete
          </button>
        </div>
      </Modal>
    </div>
  );
};

const CommentItem: React.FC<{ comment: PostComment; onReply: () => void }> = ({
  comment,
  onReply,
}) => (
  <div className="flex items-start gap-3">
    <Avatar src={comment.user_avatar_url} name={comment.user_name} size="sm" />
    <div className="min-w-0 flex-1">
      <div className="flex flex-wrap items-center gap-2">
        <span className="text-sm font-semibold text-app-fg">{comment.user_name}</span>
        <span className="text-[11px] text-app-muted">{formatTimestamp(comment.timestamp)}</span>
      </div>
      <p className="mt-1 text-sm text-app-fg">{comment.content}</p>
      <button
        type="button"
        onClick={onReply}
        className="mt-1 text-xs font-semibold text-primary hover:underline"
      >
        Reply
      </button>
    </div>
  </div>
);
