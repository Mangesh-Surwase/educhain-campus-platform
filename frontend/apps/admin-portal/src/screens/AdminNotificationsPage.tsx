import React, { useCallback, useEffect, useState } from 'react';
import { EduChainApiError, type NotificationDto } from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { useNotifications } from '@educhain/realtime';
import { Alert, Badge, Button, Card, EmptyState, SkeletonCard } from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import { AdminShell } from '../components/AdminShell';

export const AdminNotificationsPage: React.FC = () => {
  const { communicationApi } = useAuth();
  const { unreadCount, latestNotification, markRead, markAllRead } = useNotifications();
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [items, setItems] = useState<NotificationDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadFeed = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await communicationApi.listNotifications({ unreadOnly, page: 0, size: 25 });
      setItems(res.items);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [communicationApi, unreadOnly]);

  useEffect(() => {
    void loadFeed();
  }, [loadFeed]);

  useEffect(() => {
    if (!latestNotification) return;
    setItems((prev) =>
      [latestNotification, ...prev.filter((entry) => entry.id !== latestNotification.id)].slice(
        0,
        25,
      ),
    );
  }, [latestNotification]);

  return (
    <AdminShell title="Safety Incidents & System Alerts">
      {error && <Alert tone="error">{error}</Alert>}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex rounded-2xl border border-mist/25 bg-white/85 p-1 dark:border-mist/20 dark:bg-dusk-900">
          <button
            type="button"
            onClick={() => setUnreadOnly(false)}
            className={`rounded-xl px-4 py-1.5 text-xs font-semibold ${
              !unreadOnly ? 'bg-navy-600 text-white' : 'text-navy-700 dark:text-frost'
            }`}
          >
            All Alerts
          </button>
          <button
            type="button"
            onClick={() => setUnreadOnly(true)}
            className={`rounded-xl px-4 py-1.5 text-xs font-semibold ${
              unreadOnly ? 'bg-navy-600 text-white' : 'text-navy-700 dark:text-frost'
            }`}
          >
            Unread ({unreadCount})
          </button>
        </div>

        <Button
          type="button"
          variant="primary"
          size="sm"
          disabled={unreadCount === 0}
          onClick={() => void markAllRead().then(loadFeed)}
        >
          Mark all read
        </Button>
      </div>

      <Card title="Faculty Safety & Escalation Feed" subtitle="High-priority harassment reports and credit alerts.">
        {loading ? (
          <SkeletonCard />
        ) : items.length === 0 ? (
          <EmptyState
            variant="inbox"
            title="No alerts in queue"
            description="Urgent safety escalations and admin announcements appear here in real time."
          />
        ) : (
          <div className="space-y-3">
            {items.map((item) => (
              <div
                key={item.id}
                className={`flex flex-col justify-between gap-3 rounded-2xl border p-4 sm:flex-row sm:items-center ${
                  item.urgent
                    ? 'border-red-300 bg-red-50/75 dark:border-red-700/50 dark:bg-red-950/30'
                    : 'border-mist/25 bg-frost/20 dark:bg-dusk-950/50'
                }`}
              >
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    {item.urgent && <Badge tone="danger">Urgent Safety</Badge>}
                    <Badge tone={item.readAt ? 'neutral' : 'terracotta'}>{item.type}</Badge>
                    <span className="font-mono text-[11px] text-mist-dark">
                      {formatIstDateTime(item.createdAt)}
                    </span>
                  </div>
                  <p className="font-display text-sm font-bold text-navy-900 dark:text-white">
                    {item.title}
                  </p>
                  <p className="text-sm text-navy-700 dark:text-frost/85">{item.body}</p>
                </div>

                {!item.readAt && (
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    onClick={() => void markRead(item.id).then(loadFeed)}
                  >
                    Acknowledge
                  </Button>
                )}
              </div>
            ))}
          </div>
        )}
      </Card>
    </AdminShell>
  );
};
