import React, { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '@educhain/auth-lib';
import { useNotifications } from '@educhain/realtime';
import { Badge, Button, EduChainLogo, PageTransition, ThemeToggle } from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';

const BellSvg: React.FC<{ className?: string }> = ({ className = 'h-4 w-4' }) => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className={className} aria-hidden="true">
    <path strokeLinecap="round" strokeLinejoin="round" d="M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
    <path strokeLinecap="round" strokeLinejoin="round" d="M13.73 21a2 2 0 0 1-3.46 0" />
  </svg>
);

const AlertSvg: React.FC<{ className?: string }> = ({ className = 'h-3.5 w-3.5' }) => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className={className} aria-hidden="true">
    <path strokeLinecap="round" strokeLinejoin="round" d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
    <path strokeLinecap="round" strokeLinejoin="round" d="M12 8v4m0 4h.01" />
  </svg>
);

export interface AdminShellProps {
  title: string;
  children: React.ReactNode;
}

const ADMIN_NAV = [
  { to: '/', label: 'Security Overview', code: 'SEC' },
  { to: '/safety', label: 'Safety & Moderation', code: 'SAF' },
  { to: '/mentor-approvals', label: 'Mentor Approvals', code: 'MNT' },
  { to: '/credits', label: 'Credit Governance', code: 'CRD' },
  { to: '/announcements', label: 'Announcements', code: 'ANN' },
  { to: '/audit-logs', label: 'Audit Logs', code: 'AUD' },
  { to: '/analytics', label: 'Analytics', code: 'ANA' },
  { to: '/notifications', label: 'Safety & Alerts', code: 'ALT' },
] as const;

export const AdminShell: React.FC<AdminShellProps> = ({ title, children }) => {
  const { user, logout, logoutAll } = useAuth();
  const { notifications, unreadCount, connected, markRead, markAllRead } = useNotifications();
  const location = useLocation();
  const navigate = useNavigate();

  const [bellOpen, setBellOpen] = useState(false);
  const bellRef = useRef<HTMLDivElement>(null);

  const urgentUnreadCount = notifications.filter((n) => n.urgent && !n.readAt).length;

  useEffect(() => {
    setBellOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    const onOutside = (event: MouseEvent) => {
      if (bellRef.current && !bellRef.current.contains(event.target as Node)) {
        setBellOpen(false);
      }
    };
    document.addEventListener('mousedown', onOutside);
    return () => document.removeEventListener('mousedown', onOutside);
  }, []);

  const isActive = (to: string) =>
    to === '/' ? location.pathname === '/' : location.pathname.startsWith(to);

  return (
    <div className="flex min-h-screen bg-frost-soft text-navy-900 dark:bg-dusk-950 dark:text-frost-soft">
      {/* Slate Navy Command Sidebar */}
      <aside className="hidden w-64 shrink-0 flex-col justify-between border-r border-mist/25 bg-navy-600 p-4 text-white dark:bg-dusk-900 md:flex">
        <div className="space-y-6">
          <Link to="/" className="block">
            <EduChainLogo variant="navy" size="sm" showTagline />
          </Link>
          <Badge tone="champagne">Faculty Admin Portal</Badge>

          <nav aria-label="Admin Navigation" className="space-y-1.5 text-sm">
            {ADMIN_NAV.map((item) => {
              const active = isActive(item.to);
              return (
                <Link
                  key={item.to}
                  to={item.to}
                  className={`relative flex items-center justify-between rounded-xl px-3 py-2.5 font-medium transition ${
                    active
                      ? 'bg-white/14 text-white shadow-frost-sm'
                      : 'text-frost/75 hover:bg-white/8 hover:text-white'
                  }`}
                >
                  {active && (
                    <span className="absolute bottom-1.5 left-0 top-1.5 w-1 rounded-r-full bg-terracotta" />
                  )}
                  <span>{item.label}</span>
                  <span className="rounded bg-white/10 px-1.5 py-0.5 font-mono text-[10px] text-champagne">
                    {item.code}
                  </span>
                </Link>
              );
            })}
          </nav>
        </div>

        <div className="rounded-2xl border border-white/15 bg-white/8 p-3 text-xs">
          <p className="font-semibold text-white">{user?.fullName ?? 'Faculty Admin'}</p>
          <p className="mt-0.5 truncate font-mono text-[11px] text-champagne/85">
            {user?.email ?? 'admin@college.edu.in'}
          </p>
        </div>
      </aside>

      {/* Command Workspace */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 h-16 border-b border-mist/25 bg-white/90 backdrop-blur-xl dark:border-mist/20 dark:bg-dusk-950/90">
          <div className="mx-auto flex h-full max-w-6xl items-center justify-between gap-4 px-6">
            <div className="flex items-center gap-3">
              <div className="md:hidden">
                <EduChainLogo size="sm" compact />
              </div>
              <h1 className="font-display text-lg font-bold text-navy-900 dark:text-white">
                {title}
              </h1>
              <div className="flex items-center gap-1.5 md:hidden">
                {ADMIN_NAV.map((item) => (
                  <Link
                    key={item.to}
                    to={item.to}
                    className={`rounded-lg px-2.5 py-1 text-xs font-semibold ${
                      isActive(item.to)
                        ? 'bg-navy-600 text-white'
                        : 'bg-frost/50 text-navy-800 dark:bg-dusk-900 dark:text-frost'
                    }`}
                  >
                    {item.label}
                  </Link>
                ))}
              </div>
            </div>

            <div className="flex items-center gap-2">
              {urgentUnreadCount > 0 && (
                <Link
                  to="/notifications"
                  className="hidden items-center gap-1.5 rounded-xl border border-red-300 bg-red-50 px-2.5 py-1 text-xs font-semibold text-red-700 dark:border-red-700/60 dark:bg-red-950/40 dark:text-red-300 sm:inline-flex"
                >
                  <AlertSvg className="h-3.5 w-3.5" />
                  <span>{urgentUnreadCount} Urgent Safety</span>
                </Link>
              )}

              <div ref={bellRef} className="relative">
                <button
                  type="button"
                  aria-label="Admin Alerts"
                  onClick={() => setBellOpen((prev) => !prev)}
                  className="relative inline-flex h-9 w-9 items-center justify-center rounded-xl border border-mist/30 bg-white/85 text-navy-700 transition hover:border-terracotta/45 dark:border-mist/25 dark:bg-dusk-900 dark:text-frost"
                >
                  <BellSvg className="h-4 w-4" />
                  {unreadCount > 0 && (
                    <span className="absolute -right-1 -top-1 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-terracotta px-1 font-mono text-[10px] font-bold text-white ring-2 ring-white dark:ring-dusk-900">
                      {unreadCount > 9 ? '9+' : unreadCount}
                    </span>
                  )}
                </button>

                {bellOpen && (
                  <div className="absolute right-0 mt-2 w-80 rounded-2xl border border-mist/30 bg-white p-3.5 shadow-frost-lg dark:border-mist/25 dark:bg-dusk-900">
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-display text-xs font-bold uppercase tracking-wider text-navy-700 dark:text-champagne">
                        Faculty Alerts · {connected ? 'Live' : 'Sync'}
                      </span>
                      {unreadCount > 0 && (
                        <button
                          type="button"
                          onClick={() => void markAllRead()}
                          className="text-[11px] font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                        >
                          Mark all read
                        </button>
                      )}
                    </div>
                    <div className="mt-2.5 space-y-1.5 text-xs">
                      {notifications.length === 0 ? (
                        <p className="rounded-xl bg-frost/40 p-2.5 text-mist-dark dark:bg-dusk-950/60 dark:text-mist-light">
                          No recent safety or governance alerts.
                        </p>
                      ) : (
                        notifications.slice(0, 4).map((item) => (
                          <button
                            key={item.id}
                            type="button"
                            onClick={() => {
                              setBellOpen(false);
                              if (!item.readAt) void markRead(item.id).catch(() => {});
                              navigate('/notifications');
                            }}
                            className={`block w-full rounded-xl border p-2.5 text-left transition ${
                              item.urgent
                                ? 'border-red-300 bg-red-50/75 dark:border-red-700/50 dark:bg-red-950/35'
                                : 'border-mist/20 bg-frost/25 dark:border-mist/15 dark:bg-dusk-950/50'
                            }`}
                          >
                            <p className="truncate font-semibold text-navy-900 dark:text-white">
                              {item.title}
                            </p>
                            <p className="mt-0.5 line-clamp-2 text-[11px] text-navy-700 dark:text-mist-light">
                              {item.body}
                            </p>
                            <p className="mt-1 font-mono text-[10px] text-mist-dark">
                              {formatIstDateTime(item.createdAt)}
                            </p>
                          </button>
                        ))
                      )}
                      <div className="border-t border-mist/20 pt-2">
                        <Link
                          to="/notifications"
                          className="font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                        >
                          Open Safety &amp; Alerts Feed →
                        </Link>
                      </div>
                    </div>
                  </div>
                )}
              </div>

              <ThemeToggle />
              <Button variant="secondary" size="sm" onClick={() => void logout()}>
                Sign Out
              </Button>
              <Button variant="ghost" size="sm" onClick={() => void logoutAll()}>
                Sign Out All
              </Button>
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-6xl space-y-6 px-6 py-8">
          <PageTransition className="space-y-6">{children}</PageTransition>
        </main>
      </div>
    </div>
  );
};
