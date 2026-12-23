import { useCallback, useEffect, useState } from 'react';
import { getNotifications, markNotificationRead } from '../api/notifications';
import type { NotificationItem } from '../types';

export function useNotifications(userId: number | undefined, pollIntervalMs = 30000) {
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    if (!userId || userId <= 0) {
      setNotifications([]);
      return;
    }
    try {
      setIsLoading(true);
      setError(null);
      const list = await getNotifications(userId);
      setNotifications(list);
    } catch {
      setError('Unable to load notifications.');
    } finally {
      setIsLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    if (!userId || userId <= 0) return;
    refresh();

    const timer = window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        refresh();
      }
    }, pollIntervalMs);

    return () => window.clearInterval(timer);
  }, [userId, pollIntervalMs, refresh]);

  const markOneRead = useCallback(
    async (notificationId: number) => {
      if (!userId) return;
      setNotifications((prev) =>
        prev.map((n) => (n.id === notificationId ? { ...n, is_read: true } : n))
      );
      try {
        await markNotificationRead({ user_id: userId, notification_id: notificationId });
      } catch {
        // revert on failure on next poll
      }
    },
    [userId]
  );

  const markAllRead = useCallback(async () => {
    if (!userId) return;
    setNotifications((prev) => prev.map((n) => ({ ...n, is_read: true })));
    try {
      await markNotificationRead({ user_id: userId, mark_all: true });
    } catch {
      // revert on failure on next poll
    }
  }, [userId]);

  const unreadCount = notifications.filter((n) => !n.is_read).length;

  return {
    notifications,
    unreadCount,
    isLoading,
    error,
    refresh,
    markOneRead,
    markAllRead,
  };
}
