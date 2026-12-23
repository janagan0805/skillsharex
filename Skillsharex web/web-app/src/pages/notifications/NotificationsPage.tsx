import React from 'react';
import { useNavigate } from 'react-router-dom';
import { Bell, CheckCheck, RefreshCw } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useNotifications } from '../../hooks/useNotifications';
import type { NotificationItem } from '../../types';
import { Spinner } from '../../components/Spinner';
import { EmptyState } from '../../components/EmptyState';
import { formatTimestamp } from '../../utils/format';

export const NotificationsPage: React.FC = () => {
  const { user } = useAuth();
  const navigate = useNavigate();
  const { notifications, unreadCount, isLoading, error, refresh, markOneRead, markAllRead } =
    useNotifications(user?.id);

  const handleOpen = async (item: NotificationItem) => {
    if (!item.is_read) {
      await markOneRead(item.id);
    }
    const tid = item.target_id;
    switch (item.target_type) {
      case 'course':
        if (tid && tid > 0) navigate(`/courses/${tid}`);
        break;
      case 'mentor':
        if (tid && tid > 0) navigate(`/mentors/${tid}`);
        break;
      case 'learning_detail':
        if (tid && tid > 0) navigate(`/learnings/${tid}`);
        break;
      case 'topic_approval':
        navigate('/mentor-approvals');
        break;
      case 'post_detail':
        if (tid && tid > 0) navigate(`/community/${tid}`);
        break;
      default:
        break;
    }
  };

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold text-app-fg">Notifications</h1>
          <p className="mt-1 text-sm text-app-muted">
            {unreadCount > 0 ? `${unreadCount} unread notification(s)` : 'You are all caught up.'}
          </p>
        </div>

        <div className="flex items-center gap-2">
          <button type="button" onClick={refresh} className="btn-secondary py-2 text-xs">
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
          {unreadCount > 0 && (
            <button type="button" onClick={markAllRead} className="btn-primary py-2 text-xs">
              <CheckCheck className="h-4 w-4" /> Mark all read
            </button>
          )}
        </div>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-app-error-container px-4 py-3 text-sm text-app-error-container-fg dark:border-red-900">
          {error}
        </div>
      )}

      {isLoading && notifications.length === 0 ? (
        <Spinner label="Loading notifications..." />
      ) : notifications.length === 0 ? (
        <EmptyState
          icon={Bell}
          title="No notifications yet"
          description="Updates about enrollments, topic approvals, community replies, and reviews will show up here."
        />
      ) : (
        <div className="space-y-3">
          {notifications.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => handleOpen(item)}
              className={`card flex w-full items-start gap-3 p-4 text-left transition hover:border-primary/40 ${
                item.is_read ? '' : 'border-primary/30 bg-primary-container/40'
              }`}
            >
              <span
                className={`mt-2 h-2.5 w-2.5 shrink-0 rounded-full ${
                  item.is_read ? 'bg-transparent' : 'bg-[#544DCA] dark:bg-[#9D96FF]'
                }`}
              />
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="text-sm font-bold text-app-fg">{item.title}</p>
                  <span className="text-[11px] text-app-muted">{formatTimestamp(item.created_at)}</span>
                </div>
                <p className="mt-1 text-sm text-app-muted">{item.message}</p>
              </div>
            </button>
          ))}
        </div>
      )}
    </div>
  );
};
