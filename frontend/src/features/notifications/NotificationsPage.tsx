import { useCallback, useEffect, useState } from 'react';
import type { NotificationItem } from '../../shared/api/types';
import {
  listNotifications,
  markAllNotificationsRead,
  markNotificationRead,
} from './notificationsApi';

export function NotificationsPage() {
  const [items, setItems] = useState<NotificationItem[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadNotifications = useCallback(async () => {
    setLoading(true);
    setError(null);
    const res = await listNotifications(false);
    setLoading(false);
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setItems(res.data.items);
    setUnreadCount(res.data.unreadCount);
  }, []);

  useEffect(() => {
    void loadNotifications();
  }, [loadNotifications]);

  async function handleMarkRead(id: string) {
    setError(null);
    const res = await markNotificationRead(id);
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    setItems((prev) => prev.map((item) => (item.id === id ? res.data : item)));
    setUnreadCount((count) => Math.max(0, count - 1));
  }

  async function handleMarkAllRead() {
    setError(null);
    const res = await markAllNotificationsRead();
    if (!res.ok) {
      setError(res.error.detail);
      return;
    }
    const nowIso = new Date().toISOString();
    setItems((prev) => prev.map((item) => ({ ...item, readAt: item.readAt ?? nowIso })));
    setUnreadCount(0);
  }

  return (
    <section className="panel" aria-labelledby="notifications-heading">
      <div className="row" style={{ justifyContent: 'space-between' }}>
        <div>
          <h1 id="notifications-heading">Deadline Notifications</h1>
          <p className="muted">
            Fixed 24-hour and due-time reminders. <strong>{unreadCount} unread</strong>
          </p>
        </div>
        {unreadCount > 0 && (
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => void handleMarkAllRead()}
          >
            Mark all read
          </button>
        )}
      </div>

      {loading && <p role="status">Loading notifications...</p>}
      {!loading && error && (
        <div role="alert" className="banner banner-error">
          <p>{error}</p>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => void loadNotifications()}
          >
            Retry
          </button>
        </div>
      )}
      {!loading && !error && items.length === 0 && (
        <p className="muted">No deadline reminders yet.</p>
      )}
      {!loading && !error && items.length > 0 && (
        <ul className="stack" style={{ listStyle: 'none', padding: 0 }}>
          {items.map((item) => (
            <li key={item.id} className="task-card">
              <div className="row" style={{ justifyContent: 'space-between' }}>
                <div>
                  <strong>{item.taskTitle}</strong>
                  <p className="muted">
                    {item.kind === 'BEFORE_24_HOURS' ? '24 hours before deadline' : 'At deadline'} ·{' '}
                    {new Date(item.scheduledAt).toLocaleString()}
                  </p>
                </div>
                <div className="row">
                  <span className="badge">{item.readAt ? 'Read' : 'Unread'}</span>
                  {!item.readAt && (
                    <button
                      type="button"
                      className="btn btn-primary"
                      onClick={() => void handleMarkRead(item.id)}
                    >
                      Mark read
                    </button>
                  )}
                </div>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
