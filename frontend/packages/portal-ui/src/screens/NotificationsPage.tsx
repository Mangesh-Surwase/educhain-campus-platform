import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  EduChainApiError,
  type NotificationDto,
  type PageMeta,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { useNotifications } from '@educhain/realtime';
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  SkeletonCard,
} from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import {
  ArrowRight,
  CheckCheck,
  Radio,
  ShieldAlert,
  SlidersHorizontal,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface NotificationsPageProps {
  portalName: string;
}

const DEFAULT_META: PageMeta = {
  page: 0,
  size: 15,
  totalElements: 0,
  totalPages: 0,
};

export const NotificationsPage: React.FC<NotificationsPageProps> = ({ portalName }) => {
  const { communicationApi } = useAuth();
  const {
    connected,
    unreadCount,
    latestNotification,
    markRead: markRealtimeRead,
    markAllRead: markAllRealtimeRead,
    refreshNotifications,
  } = useNotifications();
  const navigate = useNavigate();

  const [unreadOnly, setUnreadOnly] = useState(false);
  const [page, setPage] = useState(0);
  const [items, setItems] = useState<NotificationDto[]>([]);
  const [meta, setMeta] = useState<PageMeta>(DEFAULT_META);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [markingAll, setMarkingAll] = useState(false);

  const loadFeed = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await communicationApi.listNotifications({
        unreadOnly,
        page,
        size: 15,
      });
      setItems(res.items);
      setMeta(res.meta);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [communicationApi, page, unreadOnly]);

  useEffect(() => {
    void loadFeed();
  }, [loadFeed]);

  // Prepend live STOMP notification on page 0 without redundant refetch
  useEffect(() => {
    if (!latestNotification || page !== 0) return;
    setItems((prev) => {
      if (unreadOnly && latestNotification.readAt) return prev;
      return [latestNotification, ...prev.filter((item) => item.id !== latestNotification.id)].slice(
        0,
        15,
      );
    });
  }, [latestNotification, page, unreadOnly]);

  const handleMarkRead = async (item: NotificationDto, openDeepLink = false) => {
    setBusyId(item.id);
    setError(null);
    try {
      if (!item.readAt) {
        await markRealtimeRead(item.id);
        const nowIso = new Date().toISOString();
        setItems((prev) =>
          unreadOnly
            ? prev.filter((entry) => entry.id !== item.id)
            : prev.map((entry) =>
                entry.id === item.id ? { ...entry, readAt: entry.readAt ?? nowIso } : entry,
              ),
        );
      }
      if (openDeepLink && item.deepLink) {
        if (item.deepLink.startsWith('http')) {
          window.open(item.deepLink, '_blank', 'noopener,noreferrer');
        } else {
          navigate(item.deepLink);
        }
      }
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setBusyId(null);
    }
  };

  const handleMarkAllRead = async () => {
    setMarkingAll(true);
    setError(null);
    setStatusMessage(null);
    try {
      await markAllRealtimeRead();
      const nowIso = new Date().toISOString();
      setItems((prev) =>
        unreadOnly ? [] : prev.map((entry) => (entry.readAt ? entry : { ...entry, readAt: nowIso })),
      );
      await refreshNotifications();
      setStatusMessage('All notifications marked as read.');
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setMarkingAll(false);
    }
  };

  return (
    <PortalShell portalName={portalName}>
      {statusMessage && <Alert tone="success">{statusMessage}</Alert>}
      {error && <Alert tone="error">{error}</Alert>}

      <section className="rounded-3xl border border-mist/30 bg-gradient-to-br from-navy-600 via-navy-700 to-dusk-900 p-6 text-white shadow-frost-md">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div className="space-y-1.5">
            <div className="flex flex-wrap items-center gap-2">
              <Badge tone="champagne">Real-Time Alerts</Badge>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-white/12 px-2.5 py-0.5 font-mono text-[11px] text-frost">
                <Radio
                  className={`h-3 w-3 ${connected ? 'text-emerald-300' : 'text-champagne/75'}`}
                  aria-hidden="true"
                />
                {connected ? 'Real-Time Alerts Active' : 'Synced'}
              </span>
            </div>
            <h2 className="font-display text-2xl font-extrabold">Notifications Inbox</h2>
            <p className="text-sm text-frost/85">
              Exchange requests, scheduled reminders, credit settlements, chat digests, and safety alerts.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Button
              type="button"
              variant="secondary"
              size="sm"
              onClick={() => navigate('/settings?tab=notifications')}
            >
              <SlidersHorizontal className="mr-1.5 h-3.5 w-3.5" aria-hidden="true" />
              Preferences
            </Button>
            <Button
              type="button"
              variant="primary"
              size="sm"
              loading={markingAll}
              disabled={unreadCount === 0}
              onClick={() => void handleMarkAllRead()}
            >
              <CheckCheck className="mr-1.5 h-3.5 w-3.5" aria-hidden="true" />
              Mark all read
            </Button>
          </div>
        </div>
      </section>

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex rounded-2xl border border-mist/25 bg-white/85 p-1 shadow-frost-sm dark:border-mist/20 dark:bg-dusk-900">
          <button
            type="button"
            onClick={() => {
              setPage(0);
              setUnreadOnly(false);
            }}
            className={`rounded-xl px-4 py-1.5 text-xs font-semibold transition ${
              !unreadOnly
                ? 'bg-navy-600 text-white'
                : 'text-navy-700 hover:bg-frost/50 dark:text-frost'
            }`}
          >
            All Notifications
          </button>
          <button
            type="button"
            onClick={() => {
              setPage(0);
              setUnreadOnly(true);
            }}
            className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-1.5 text-xs font-semibold transition ${
              unreadOnly
                ? 'bg-navy-600 text-white'
                : 'text-navy-700 hover:bg-frost/50 dark:text-frost'
            }`}
          >
            Unread
            {unreadCount > 0 && <Badge tone="terracotta">{unreadCount}</Badge>}
          </button>
        </div>

        <p className="font-mono text-xs text-mist-dark dark:text-mist-light">
          {meta.totalElements} {meta.totalElements === 1 ? 'notification' : 'notifications'}
        </p>
      </div>

      <Card>
        {loading ? (
          <div className="space-y-3">
            <SkeletonCard />
            <SkeletonCard />
          </div>
        ) : items.length === 0 ? (
          <EmptyState
            variant="inbox"
            title={unreadOnly ? 'No unread notifications' : 'Your notification feed is clear'}
            description={
              unreadOnly
                ? 'Switch back to All Notifications to browse earlier campus updates.'
                : 'Incoming exchange updates, reminders, and credit settlements appear here instantly.'
            }
            action={
              unreadOnly ? (
                <Button type="button" variant="secondary" size="sm" onClick={() => setUnreadOnly(false)}>
                  View All Activity
                </Button>
              ) : undefined
            }
          />
        ) : (
          <div className="divide-y divide-mist/20">
            {items.map((item) => {
              const isUnread = !item.readAt;
              return (
                <article
                  key={item.id}
                  className={`flex flex-col justify-between gap-3 py-4 transition sm:flex-row sm:items-start ${
                    item.urgent
                      ? 'rounded-2xl border border-red-300/70 bg-red-50/70 px-4 dark:border-red-700/50 dark:bg-red-950/25'
                      : isUnread
                        ? 'rounded-2xl bg-champagne/25 px-4 dark:bg-navy-800/35'
                        : 'px-2'
                  }`}
                >
                  <div className="min-w-0 flex-1 space-y-1.5">
                    <div className="flex flex-wrap items-center gap-2">
                      {item.urgent && (
                        <span className="inline-flex items-center gap-1 rounded-full bg-red-600 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wider text-white">
                          <ShieldAlert className="h-3 w-3" aria-hidden="true" />
                          Urgent Safety
                        </span>
                      )}
                      {isUnread && (
                        <span
                          aria-label="Unread notification"
                          className="h-2 w-2 rounded-full bg-terracotta"
                        />
                      )}
                      <Badge tone={item.urgent ? 'danger' : isUnread ? 'terracotta' : 'neutral'}>
                        {item.type}
                      </Badge>
                      <span className="font-mono text-[11px] text-mist-dark dark:text-mist-light">
                        {formatIstDateTime(item.createdAt)}
                      </span>
                    </div>

                    <h3 className="font-display text-sm font-bold text-navy-900 dark:text-white">
                      {item.title}
                    </h3>
                    <p className="text-sm leading-relaxed text-navy-700 dark:text-frost/90">
                      {item.body}
                    </p>
                  </div>

                  <div className="flex shrink-0 flex-wrap items-center gap-2">
                    {item.deepLink && (
                      <Button
                        type="button"
                        variant={item.urgent ? 'danger' : 'secondary'}
                        size="sm"
                        loading={busyId === item.id}
                        onClick={() => void handleMarkRead(item, true)}
                      >
                        Open
                        <ArrowRight className="ml-1.5 h-3.5 w-3.5" aria-hidden="true" />
                      </Button>
                    )}
                    {isUnread && (
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        loading={busyId === item.id}
                        onClick={() => void handleMarkRead(item, false)}
                      >
                        Mark read
                      </Button>
                    )}
                  </div>
                </article>
              );
            })}
          </div>
        )}

        {meta.totalPages > 1 && (
          <div className="mt-4 flex items-center justify-between border-t border-mist/20 pt-4 text-xs">
            <Button
              type="button"
              variant="secondary"
              size="sm"
              disabled={page <= 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
            >
              Previous
            </Button>
            <span className="font-mono text-mist-dark dark:text-mist-light">
              Page {page + 1} of {meta.totalPages}
            </span>
            <Button
              type="button"
              variant="secondary"
              size="sm"
              disabled={page + 1 >= meta.totalPages}
              onClick={() => setPage((p) => p + 1)}
            >
              Next
            </Button>
          </div>
        )}
      </Card>
    </PortalShell>
  );
};
