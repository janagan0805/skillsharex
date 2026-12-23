import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Eye, EyeOff, Heart, MessageCircle } from 'lucide-react';
import { getHiddenPosts, unhideCommunityPost } from '../../api/community';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import type { HiddenPost } from '../../types';
import { Avatar } from '../../components/Avatar';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp, resolveMediaUrl } from '../../utils/format';

export const HiddenPostsPage: React.FC = () => {
  const { user } = useAuth();
  const { showToast } = useToast();
  const userId = user?.id || 0;

  const [posts, setPosts] = useState<HiddenPost[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  const loadHidden = useCallback(async () => {
    if (!userId) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const list = await getHiddenPosts(userId);
      setPosts(list);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    loadHidden();
  }, [loadHidden]);

  const handleUnhide = async (post: HiddenPost) => {
    setBusyId(post.post_id);
    try {
      const res = await unhideCommunityPost(userId, Number(post.post_id));
      if (res.ok) {
        setPosts((prev) => prev.filter((p) => p.post_id !== post.post_id));
        showToast('Post restored to your Community feed.', 'success');
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <Link
        to="/community"
        className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary hover:underline"
      >
        <ArrowLeft className="h-4 w-4" /> Back to Community
      </Link>

      <div>
        <h1 className="text-2xl font-extrabold text-app-fg">Hidden Posts</h1>
        <p className="mt-1 text-sm text-app-muted">
          Posts you hid from your Community feed. Only you can see this list; other users are unaffected.
        </p>
      </div>

      {errorMsg && (
        <div className="rounded-xl border border-red-200 bg-app-error-container px-4 py-3 text-sm text-app-error-container-fg dark:border-red-900">
          {errorMsg}
        </div>
      )}

      {isLoading ? (
        <Spinner label="Loading hidden posts..." />
      ) : posts.length === 0 ? (
        <EmptyState
          icon={EyeOff}
          title="No hidden posts"
          description="Posts you choose 'Hide for You' on will appear here so you can unhide them anytime."
          action={
            <Link to="/community" className="btn-primary">
              Browse Community
            </Link>
          }
        />
      ) : (
        <div className="space-y-4">
          {posts.map((post) => {
            const imgUrl = resolveMediaUrl(post.post_image);
            return (
              <article key={post.post_id} className="card p-5">
                <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                  <div className="flex items-center gap-3">
                    <Avatar src={post.user_avatar_url} name={post.user_name} size="md" />
                    <div>
                      <p className="text-sm font-bold text-app-fg">{post.user_name}</p>
                      <div className="flex flex-wrap items-center gap-2 text-xs text-app-muted">
                        <span className="capitalize font-medium text-primary">{post.post_type}</span>
                        <span>·</span>
                        <span>Posted {formatTimestamp(post.timestamp)}</span>
                        <span>·</span>
                        <span>Hidden {formatTimestamp(post.hidden_at)}</span>
                      </div>
                    </div>
                  </div>

                  <button
                    type="button"
                    disabled={busyId === post.post_id}
                    onClick={() => handleUnhide(post)}
                    className="btn-primary shrink-0 py-2 text-xs"
                  >
                    <Eye className="h-3.5 w-3.5" />
                    {busyId === post.post_id ? 'Restoring...' : 'Unhide'}
                  </button>
                </div>

                <h2 className="mt-3 text-base font-bold text-app-fg">{post.post_title}</h2>
                <p className="mt-1.5 whitespace-pre-line text-sm leading-relaxed text-app-muted">
                  {post.post_content}
                </p>

                {imgUrl && (
                  <img
                    src={imgUrl}
                    alt={post.post_title}
                    className="mt-3 max-h-72 w-full rounded-xl object-cover"
                  />
                )}

                <div className="mt-4 flex items-center gap-5 border-t border-app-border pt-3 text-xs text-app-muted">
                  <span className="inline-flex items-center gap-1.5">
                    <Heart className="h-3.5 w-3.5" /> {post.like_count}
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <MessageCircle className="h-3.5 w-3.5" /> {post.comment_count}
                  </span>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
};
