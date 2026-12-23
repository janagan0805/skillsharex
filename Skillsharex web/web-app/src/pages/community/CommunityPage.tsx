import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  EyeOff,
  Heart,
  ImagePlus,
  MessageCircle,
  MoreVertical,
  Plus,
  Search,
  Trash2,
  X,
} from 'lucide-react';
import {
  createCommunityPost,
  deleteCommunityPost,
  fetchCommunityFeed,
  hideCommunityPost,
  togglePostLike,
  unhideCommunityPost,
} from '../../api/community';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import type { CommunityPost } from '../../types';
import { Avatar } from '../../components/Avatar';
import { Modal } from '../../components/Modal';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp, resolveMediaUrl } from '../../utils/format';

const PAGE_SIZE = 20;
const TOPICS = [
  'Android Development',
  'Web Development',
  'UI/UX',
  'Career Guidance',
  'General Discussion',
];

export const CommunityPage: React.FC = () => {
  const { user } = useAuth();
  const { showToast } = useToast();
  const userId = user?.id || 0;

  const [posts, setPosts] = useState<CommunityPost[]>([]);
  const [hasMore, setHasMore] = useState(false);
  const [isLoading, setIsLoading] = useState(true);
  const [isLoadingMore, setIsLoadingMore] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [openMenuId, setOpenMenuId] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<CommunityPost | null>(null);

  // Create Post Modal
  const [createOpen, setCreateOpen] = useState(false);
  const [title, setTitle] = useState('');
  const [content, setContent] = useState('');
  const [topic, setTopic] = useState(TOPICS[0]);
  const [imageFile, setImageFile] = useState<File | null>(null);
  const [imagePreview, setImagePreview] = useState<string | null>(null);
  const [isPosting, setIsPosting] = useState(false);
  const [formError, setFormError] = useState('');

  const loadFeed = useCallback(async () => {
    if (!userId) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const list = await fetchCommunityFeed(userId, PAGE_SIZE, 0);
      setPosts(list);
      setHasMore(list.length >= PAGE_SIZE);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    loadFeed();
  }, [loadFeed]);

  const handleLoadMore = async () => {
    setIsLoadingMore(true);
    try {
      const more = await fetchCommunityFeed(userId, PAGE_SIZE, posts.length);
      setPosts((prev) => {
        const seen = new Set(prev.map((p) => p.post_id));
        return [...prev, ...more.filter((p) => !seen.has(p.post_id))];
      });
      setHasMore(more.length >= PAGE_SIZE);
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setIsLoadingMore(false);
    }
  };

  const handleToggleLike = async (post: CommunityPost) => {
    const postIdNum = Number(post.post_id);
    // Optimistic update
    setPosts((prev) =>
      prev.map((p) =>
        p.post_id === post.post_id
          ? {
              ...p,
              is_liked: !p.is_liked,
              like_count: Math.max(0, p.like_count + (p.is_liked ? -1 : 1)),
            }
          : p
      )
    );
    try {
      const res = await togglePostLike(userId, postIdNum);
      if (res.success) {
        setPosts((prev) =>
          prev.map((p) =>
            p.post_id === post.post_id
              ? { ...p, is_liked: res.is_liked, like_count: res.like_count }
              : p
          )
        );
      }
    } catch {
      loadFeed();
    }
  };

  useEffect(() => {
    if (!openMenuId) return;
    const handleOutside = () => setOpenMenuId(null);
    const handleKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpenMenuId(null);
    };
    window.addEventListener('click', handleOutside);
    window.addEventListener('keydown', handleKey);
    return () => {
      window.removeEventListener('click', handleOutside);
      window.removeEventListener('keydown', handleKey);
    };
  }, [openMenuId]);

  const handleHide = async (post: CommunityPost) => {
    setOpenMenuId(null);
    const postIdNum = Number(post.post_id);
    try {
      const res = await hideCommunityPost(userId, postIdNum);
      if (res.ok) {
        setPosts((prev) => prev.filter((p) => p.post_id !== post.post_id));
        showToast(
          'Post hidden from your feed.',
          'info',
          {
            label: 'Undo',
            onClick: async () => {
              try {
                const undoRes = await unhideCommunityPost(userId, postIdNum);
                if (undoRes.ok) {
                  setPosts((prev) => {
                    if (prev.some((p) => p.post_id === post.post_id)) return prev;
                    return [post, ...prev].sort((a, b) =>
                      (b.timestamp || '').localeCompare(a.timestamp || '')
                    );
                  });
                  showToast('Post restored to your feed.', 'success');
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
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    try {
      const res = await deleteCommunityPost(userId, Number(deleteTarget.post_id));
      if (res.ok) {
        setPosts((prev) => prev.filter((p) => p.post_id !== deleteTarget.post_id));
        showToast('Post moved to Recently Deleted.', 'success');
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setDeleteTarget(null);
    }
  };

  const handleCreatePost = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError('');
    if (!title.trim() || title.trim().length > 80) {
      setFormError('Title is required (max 80 characters).');
      return;
    }
    if (!content.trim() || content.trim().length > 500) {
      setFormError('Content is required (max 500 characters).');
      return;
    }

    setIsPosting(true);
    try {
      const res = await createCommunityPost({
        userId,
        title: title.trim(),
        content: content.trim(),
        topic,
        image: imageFile,
      });
      if (res.ok) {
        showToast('Post published to Community!', 'success');
        setCreateOpen(false);
        setTitle('');
        setContent('');
        setTopic(TOPICS[0]);
        setImageFile(null);
        setImagePreview(null);
        await loadFeed();
      } else {
        setFormError(res.message || 'Failed to publish post.');
      }
    } catch (err) {
      setFormError(extractErrorMessage(err));
    } finally {
      setIsPosting(false);
    }
  };

  const filteredPosts = posts.filter((post) => {
    const q = search.trim().toLowerCase();
    if (!q) return true;
    return (
      post.post_title.toLowerCase().includes(q) ||
      post.post_content.toLowerCase().includes(q) ||
      post.post_type.toLowerCase().includes(q) ||
      post.user_name.toLowerCase().includes(q)
    );
  });

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-extrabold text-app-fg">Community</h1>
          <p className="mt-1 text-sm text-app-muted">
            Share insights, ask questions, and learn together with peers.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Link to="/community/hidden" className="btn-secondary">
            <EyeOff className="h-4 w-4" />
            Hidden Posts
          </Link>
          <button type="button" onClick={() => setCreateOpen(true)} className="btn-gradient">
            <Plus className="h-4 w-4" />
            New Post
          </button>
        </div>
      </div>

      <div className="relative">
        <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-app-muted" />
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search posts by title, topic, or author..."
          className="input-field pl-10 pr-10"
        />
        {search && (
          <button
            type="button"
            onClick={() => setSearch('')}
            className="absolute right-3 top-1/2 -translate-y-1/2 text-app-muted hover:text-app-fg"
          >
            <X className="h-4 w-4" />
          </button>
        )}
      </div>

      {errorMsg && (
        <div className="rounded-xl border border-red-200 bg-app-error-container px-4 py-3 text-sm text-app-error-container-fg dark:border-red-900">
          {errorMsg}
        </div>
      )}

      {isLoading ? (
        <Spinner label="Loading community feed..." />
      ) : filteredPosts.length === 0 ? (
        <EmptyState
          icon={MessageCircle}
          title="No posts found"
          description="Be the first to start a discussion in the SkillShareX community."
          action={
            <button type="button" onClick={() => setCreateOpen(true)} className="btn-primary">
              Create Post
            </button>
          }
        />
      ) : (
        <div className="space-y-4">
          {filteredPosts.map((post) => {
            const imgUrl = resolveMediaUrl(post.post_image);
            const isAuthor = post.author_id === userId;

            return (
              <article key={post.post_id} className="card p-5">
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <Avatar src={post.user_avatar_url} name={post.user_name} size="md" />
                    <div>
                      <p className="text-sm font-bold text-app-fg">{post.user_name}</p>
                      <div className="flex flex-wrap items-center gap-2 text-xs text-app-muted">
                        <span className="capitalize font-medium text-primary">{post.post_type}</span>
                        <span>·</span>
                        <span>{formatTimestamp(post.timestamp)}</span>
                      </div>
                    </div>
                  </div>

                  <div className="relative" onClick={(e) => e.stopPropagation()}>
                    <button
                      type="button"
                      onClick={() => setOpenMenuId(openMenuId === post.post_id ? null : post.post_id)}
                      className="rounded-lg p-1.5 text-app-muted hover:bg-app-surface-variant hover:text-app-fg"
                      aria-label="Post options"
                    >
                      <MoreVertical className="h-4 w-4" />
                    </button>
                    {openMenuId === post.post_id && (
                      <div className="absolute right-0 top-9 z-20 w-48 overflow-hidden rounded-xl border border-app-border bg-app-surface shadow-lg">
                        <button
                          type="button"
                          onClick={() => handleHide(post)}
                          className="flex w-full items-center gap-2 px-3.5 py-2.5 text-left text-xs font-medium text-app-fg hover:bg-app-surface-variant"
                        >
                          <EyeOff className="h-3.5 w-3.5" /> Hide for You
                        </button>
                        {isAuthor && (
                          <button
                            type="button"
                            onClick={() => {
                              setOpenMenuId(null);
                              setDeleteTarget(post);
                            }}
                            className="flex w-full items-center gap-2 px-3.5 py-2.5 text-left text-xs font-medium text-red-600 hover:bg-red-50 dark:text-red-400 dark:hover:bg-red-950/40"
                          >
                            <Trash2 className="h-3.5 w-3.5" /> Delete
                          </button>
                        )}
                      </div>
                    )}
                  </div>
                </div>

                <Link to={`/community/${post.post_id}`} className="mt-3 block group">
                  <h2 className="text-base font-bold text-app-fg transition group-hover:text-primary">
                    {post.post_title}
                  </h2>
                  <p className="mt-1.5 whitespace-pre-line text-sm leading-relaxed text-app-muted">
                    {post.post_content}
                  </p>
                  {imgUrl && (
                    <img
                      src={imgUrl}
                      alt={post.post_title}
                      className="mt-3 max-h-96 w-full rounded-xl object-cover"
                    />
                  )}
                </Link>

                <div className="mt-4 flex items-center gap-5 border-t border-app-border pt-3">
                  <button
                    type="button"
                    onClick={() => handleToggleLike(post)}
                    className={`inline-flex items-center gap-1.5 text-sm font-medium transition ${
                      post.is_liked ? 'text-rose-500' : 'text-app-muted hover:text-rose-500'
                    }`}
                  >
                    <Heart className={`h-4 w-4 ${post.is_liked ? 'fill-rose-500' : ''}`} />
                    {post.like_count}
                  </button>

                  <Link
                    to={`/community/${post.post_id}`}
                    className="inline-flex items-center gap-1.5 text-sm font-medium text-app-muted transition hover:text-primary"
                  >
                    <MessageCircle className="h-4 w-4" />
                    {post.comment_count}
                  </Link>
                </div>
              </article>
            );
          })}

          {hasMore && (
            <div className="flex justify-center pt-2">
              <button
                type="button"
                disabled={isLoadingMore}
                onClick={handleLoadMore}
                className="btn-secondary"
              >
                {isLoadingMore ? 'Loading...' : 'Load More Posts'}
              </button>
            </div>
          )}
        </div>
      )}

      {/* Create Post Modal */}
      <Modal
        open={createOpen}
        onClose={() => !isPosting && setCreateOpen(false)}
        title="Create Community Post"
        maxWidth="max-w-lg"
      >
        <form onSubmit={handleCreatePost} className="space-y-4">
          <div>
            <label className="mb-1 block text-xs font-semibold text-app-muted">Topic</label>
            <select value={topic} onChange={(e) => setTopic(e.target.value)} className="input-field">
              {TOPICS.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
          </div>

          <div>
            <div className="mb-1 flex items-center justify-between text-xs text-app-muted">
              <label className="font-semibold">Title</label>
              <span>{title.length}/80</span>
            </div>
            <input
              type="text"
              maxLength={80}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Write a clear title..."
              className="input-field"
            />
          </div>

          <div>
            <div className="mb-1 flex items-center justify-between text-xs text-app-muted">
              <label className="font-semibold">Content</label>
              <span>{content.length}/500</span>
            </div>
            <textarea
              rows={4}
              maxLength={500}
              value={content}
              onChange={(e) => setContent(e.target.value)}
              placeholder="Share your thoughts, tips, or question..."
              className="input-field resize-none"
            />
          </div>

          <div>
            <label className="flex cursor-pointer items-center justify-center gap-2 rounded-xl border border-dashed border-app-border px-4 py-3 text-sm font-medium text-primary hover:border-primary">
              <ImagePlus className="h-4 w-4" />
              {imageFile ? imageFile.name : 'Add optional photo'}
              <input
                type="file"
                accept="image/jpeg,image/png,image/webp,image/gif"
                onChange={(e) => {
                  const file = e.target.files?.[0] || null;
                  setImageFile(file);
                  setImagePreview(file ? URL.createObjectURL(file) : null);
                }}
                className="hidden"
              />
            </label>
            {imagePreview && (
              <div className="relative mt-2">
                <img src={imagePreview} alt="Preview" className="h-40 w-full rounded-xl object-cover" />
                <button
                  type="button"
                  onClick={() => {
                    setImageFile(null);
                    setImagePreview(null);
                  }}
                  className="absolute right-2 top-2 rounded-full bg-black/60 p-1 text-white"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            )}
          </div>

          {formError && (
            <div className="rounded-xl border border-red-200 bg-app-error-container px-3.5 py-2.5 text-sm text-app-error-container-fg dark:border-red-900">
              {formError}
            </div>
          )}

          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setCreateOpen(false)} disabled={isPosting} className="btn-secondary">
              Cancel
            </button>
            <button type="submit" disabled={isPosting} className="btn-primary">
              {isPosting ? 'Publishing...' : 'Publish Post'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Delete Confirm Modal */}
      <Modal
        open={Boolean(deleteTarget)}
        onClose={() => setDeleteTarget(null)}
        title="Move post to Recently Deleted?"
      >
        <p className="text-sm text-app-muted">
          This post will be removed from the Community feed and moved to your Recently Deleted page, where you can restore it or permanently delete it.
        </p>
        <div className="mt-5 flex justify-end gap-2">
          <button type="button" onClick={() => setDeleteTarget(null)} className="btn-secondary">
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
