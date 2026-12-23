import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  BookOpen,
  Clock,
  MessageSquare,
  RotateCcw,
  Trash2,
} from 'lucide-react';
import {
  getRecentlyDeletedItems,
  permanentlyDeleteItem,
  restoreDeletedItem,
} from '../../api/recentlyDeleted';
import { extractErrorMessage } from '../../api/client';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import type { RecentlyDeletedItem } from '../../types';
import { Modal } from '../../components/Modal';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { resolveMediaUrl } from '../../utils/format';

function formatExactDateTime(raw: string): string {
  const normalized = raw.includes('T') ? raw : raw.replace(' ', 'T');
  const d = new Date(normalized);
  if (Number.isNaN(d.getTime())) return raw;
  return d.toLocaleString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export const RecentlyDeletedPage: React.FC = () => {
  const { user } = useAuth();
  const { showToast } = useToast();
  const userId = user?.id || 0;

  const [items, setItems] = useState<RecentlyDeletedItem[]>([]);
  const [filter, setFilter] = useState<'all' | 'post' | 'course'>('all');
  const [isLoading, setIsLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [busyKey, setBusyKey] = useState<string | null>(null);
  const [confirmTarget, setConfirmTarget] = useState<RecentlyDeletedItem | null>(null);

  const itemKey = (item: RecentlyDeletedItem) =>
    `${item.item_type}-${item.item_id}-${item.course_type || 'none'}`;

  const loadItems = useCallback(async () => {
    if (!userId) return;
    setIsLoading(true);
    setErrorMsg(null);
    try {
      const list = await getRecentlyDeletedItems(userId);
      setItems(list);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setIsLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    loadItems();
  }, [loadItems]);

  const handleRestore = async (item: RecentlyDeletedItem) => {
    const key = itemKey(item);
    setBusyKey(key);
    try {
      const res = await restoreDeletedItem({
        user_id: userId,
        item_type: item.item_type,
        item_id: item.item_id,
        course_type: item.course_type,
      });
      if (res.ok) {
        setItems((prev) => prev.filter((i) => itemKey(i) !== key));
        showToast(
          res.message ||
            (item.item_type === 'post'
              ? 'Post restored to Community.'
              : 'Course restored to My Courses.'),
          'success'
        );
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setBusyKey(null);
    }
  };

  const handlePermanentDelete = async () => {
    if (!confirmTarget) return;
    const key = itemKey(confirmTarget);
    setBusyKey(key);
    try {
      const res = await permanentlyDeleteItem({
        user_id: userId,
        item_type: confirmTarget.item_type,
        item_id: confirmTarget.item_id,
        course_type: confirmTarget.course_type,
      });
      if (res.ok) {
        setItems((prev) => prev.filter((i) => itemKey(i) !== key));
        showToast(res.message || 'Item permanently deleted.', 'success');
      } else {
        showToast(res.message, 'error');
      }
    } catch (err) {
      showToast(extractErrorMessage(err), 'error');
    } finally {
      setBusyKey(null);
      setConfirmTarget(null);
    }
  };

  const postCount = items.filter((i) => i.item_type === 'post').length;
  const courseCount = items.filter((i) => i.item_type === 'course').length;
  const displayed =
    filter === 'all' ? items : items.filter((i) => i.item_type === filter);

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div>
        <h1 className="text-2xl font-extrabold text-app-fg">Recently Deleted</h1>
        <p className="mt-1 text-sm text-app-muted">
          Restore your deleted Community Posts or My Courses, or permanently remove them. Only your own deleted items appear here.
        </p>
      </div>

      {/* Filter Tabs */}
      <div className="flex gap-2 overflow-x-auto border-b border-app-border">
        {[
          { key: 'all', label: `All (${items.length})` },
          { key: 'post', label: `Community Posts (${postCount})` },
          { key: 'course', label: `Courses (${courseCount})` },
        ].map(({ key, label }) => (
          <button
            key={key}
            type="button"
            onClick={() => setFilter(key as 'all' | 'post' | 'course')}
            className={`shrink-0 border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
              filter === key
                ? 'border-primary text-primary'
                : 'border-transparent text-app-muted hover:text-app-fg'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {errorMsg && (
        <div className="rounded-xl border border-red-200 bg-app-error-container px-4 py-3 text-sm text-app-error-container-fg dark:border-red-900">
          {errorMsg}
        </div>
      )}

      {isLoading ? (
        <Spinner label="Loading recently deleted items..." />
      ) : displayed.length === 0 ? (
        <EmptyState
          icon={Trash2}
          title="No recently deleted items"
          description={
            filter === 'all'
              ? 'Deleted Community Posts and My Courses will appear here so you can restore or permanently delete them.'
              : `No deleted ${filter === 'post' ? 'Community Posts' : 'Courses'} right now.`
          }
          action={
            <div className="flex flex-wrap justify-center gap-2">
              <Link to="/community" className="btn-secondary">
                Go to Community
              </Link>
              <Link to="/my-courses" className="btn-secondary">
                Go to My Courses
              </Link>
            </div>
          }
        />
      ) : (
        <div className="space-y-4">
          {displayed.map((item) => {
            const key = itemKey(item);
            const imgUrl = resolveMediaUrl(item.image_path);
            const isBusy = busyKey === key;
            const isPost = item.item_type === 'post';

            return (
              <article key={key} className="card p-5">
                <div className="flex flex-col gap-4 sm:flex-row sm:items-start">
                  <div className="h-20 w-full shrink-0 overflow-hidden rounded-xl bg-app-surface-variant sm:w-28">
                    {imgUrl ? (
                      <img src={imgUrl} alt={item.title} className="h-full w-full object-cover" />
                    ) : (
                      <div className="flex h-full items-center justify-center text-app-muted">
                        {isPost ? (
                          <MessageSquare className="h-7 w-7" />
                        ) : (
                          <BookOpen className="h-7 w-7" />
                        )}
                      </div>
                    )}
                  </div>

                  <div className="min-w-0 flex-1 space-y-1.5">
                    <div className="flex flex-wrap items-center gap-2">
                      <span
                        className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                          isPost
                            ? 'bg-primary-container text-primary-container-fg'
                            : 'bg-blue-100 text-blue-800 dark:bg-blue-900/40 dark:text-blue-300'
                        }`}
                      >
                        {isPost ? (
                          <>
                            <MessageSquare className="h-3 w-3" /> Community Post
                          </>
                        ) : (
                          <>
                            <BookOpen className="h-3 w-3" /> Course
                          </>
                        )}
                      </span>
                      {item.meta_label && (
                        <span className="text-xs font-medium text-app-muted capitalize">
                          {item.meta_label}
                        </span>
                      )}
                    </div>

                    <h2 className="text-base font-bold text-app-fg">{item.title}</h2>
                    {item.content_preview && (
                      <p className="line-clamp-2 text-sm text-app-muted">{item.content_preview}</p>
                    )}

                    <p className="inline-flex items-center gap-1.5 text-xs text-app-muted">
                      <Clock className="h-3.5 w-3.5" />
                      Deleted {formatExactDateTime(item.deleted_at)}
                    </p>
                  </div>

                  <div className="flex shrink-0 flex-wrap gap-2 sm:flex-col">
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => handleRestore(item)}
                      className="btn-primary flex-1 py-2 text-xs sm:flex-none"
                    >
                      <RotateCcw className="h-3.5 w-3.5" />
                      Restore
                    </button>
                    <button
                      type="button"
                      disabled={isBusy}
                      onClick={() => setConfirmTarget(item)}
                      className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-xl border border-red-300 bg-transparent px-3.5 py-2 text-xs font-semibold text-red-600 transition hover:bg-red-50 disabled:opacity-60 dark:border-red-800 dark:text-red-400 dark:hover:bg-red-950/40 sm:flex-none"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                      Permanently Delete
                    </button>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}

      {/* Permanent Delete Confirmation Modal */}
      <Modal
        open={Boolean(confirmTarget)}
        onClose={() => !busyKey && setConfirmTarget(null)}
        title="Permanently delete this item?"
      >
        <div className="space-y-3 text-sm text-app-muted">
          <p>
            Are you sure you want to permanently delete{' '}
            <strong className="text-app-fg">{confirmTarget?.title}</strong>?
          </p>
          {confirmTarget?.item_type === 'course' ? (
            <p className="rounded-xl bg-app-surface-variant/70 px-3 py-2 text-xs text-app-fg">
              This will permanently remove the course from your My Courses and Recently Deleted list. The shared course record and other users&apos; enrollments are never affected.
            </p>
          ) : (
            <p className="text-xs text-red-600 dark:text-red-400">
              This action cannot be undone. All likes and comments on this post will also be permanently deleted.
            </p>
          )}
        </div>
        <div className="mt-5 flex justify-end gap-2">
          <button
            type="button"
            disabled={Boolean(busyKey)}
            onClick={() => setConfirmTarget(null)}
            className="btn-secondary"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={Boolean(busyKey)}
            onClick={handlePermanentDelete}
            className="rounded-xl bg-red-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-red-700 disabled:opacity-60"
          >
            {busyKey ? 'Deleting...' : 'Permanently Delete'}
          </button>
        </div>
      </Modal>
    </div>
  );
};
