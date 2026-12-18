import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '@educhain/auth-lib';
import { useNotifications } from '@educhain/realtime';
import {
  AnimatedCounter,
  Badge,
  Button,
  EduChainLogo,
  Modal,
  PageTransition,
  ThemeToggle,
} from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import { AnimatePresence, motion } from 'framer-motion';
import {
  Bell,
  Calendar,
  ChevronDown,
  Clock,
  Coins,
  Compass,
  FileCheck2,
  Flame,
  Gift,
  Inbox,
  LayoutDashboard,
  LogOut,
  Menu,
  MessageSquare,
  PanelLeftClose,
  PanelLeftOpen,
  Radio,
  Search,
  Settings,
  ShieldAlert,
  ShieldCheck,
  Sparkles,
  Star,
  TrendingUp,
  Trophy,
  UserCheck,
  Users,
  Video,
  X,
} from 'lucide-react';
import { useProfile } from '../ProfileContext';

export interface PortalShellProps {
  portalName: string;
  hideNavigation?: boolean;
  children: React.ReactNode;
}

interface NavItem {
  to: string;
  label: string;
  group: 'Discover' | 'Workspace' | 'Account';
  icon: React.ComponentType<{ className?: string }>;
}

const MiniProgressRing: React.FC<{ percent: number; isMentor: boolean }> = ({
  percent,
  isMentor,
}) => {
  const clamped = Math.max(0, Math.min(100, percent));
  const r = 14;
  const c = 2 * Math.PI * r;
  const dashOffset = c - (clamped / 100) * c;

  return (
    <svg width="36" height="36" viewBox="0 0 36 36" className="shrink-0 -rotate-90" aria-hidden="true">
      <circle
        cx="18"
        cy="18"
        r={r}
        fill="none"
        stroke={isMentor ? 'rgba(255,255,255,0.16)' : 'rgba(125,147,178,0.28)'}
        strokeWidth="3"
      />
      <circle
        cx="18"
        cy="18"
        r={r}
        fill="none"
        stroke={clamped >= 80 ? '#CB8B59' : '#FDE4BC'}
        strokeWidth="3"
        strokeLinecap="round"
        strokeDasharray={c}
        strokeDashoffset={dashOffset}
      />
    </svg>
  );
};

export const PortalShell: React.FC<PortalShellProps> = ({
  portalName,
  hideNavigation = false,
  children,
}) => {
  const { portal, user, isAuthenticated, reviewApi, creditApi, logout, logoutAll } = useAuth();
  const {
    notifications,
    unreadCount,
    connected: realtimeConnected,
    markRead: markNotificationRead,
    markAllRead: markAllNotificationsRead,
  } = useNotifications();
  const { profile } = useProfile();
  const location = useLocation();
  const navigate = useNavigate();

  const [collapsed, setCollapsed] = useState(false);
  const [mobileDrawerOpen, setMobileDrawerOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [notifOpen, setNotifOpen] = useState(false);
  const [accountOpen, setAccountOpen] = useState(false);
  const [pendingReviewsCount, setPendingReviewsCount] = useState(0);
  const [walletBalance, setWalletBalance] = useState<number | null>(null);

  const notifRef = useRef<HTMLDivElement>(null);
  const accountRef = useRef<HTMLDivElement>(null);

  const isMentor = portal === 'mentor';
  const exploreRoute = isMentor ? '/learn' : '/explore';

  const navItems: NavItem[] = useMemo(
    () => [
      { to: '/', label: 'Overview', group: 'Discover', icon: LayoutDashboard },
      {
        to: exploreRoute,
        label: isMentor ? 'Learn' : 'Explore',
        group: 'Discover',
        icon: Compass,
      },
      { to: '/bounties', label: 'Bounties', group: 'Discover', icon: Flame },
      { to: '/mentors', label: 'Mentors', group: 'Discover', icon: Users },
      { to: '/webinars', label: 'Webinars', group: 'Discover', icon: Radio },
      { to: '/office-hours', label: 'Office Hours', group: 'Discover', icon: Clock },
      { to: '/rewards', label: 'Rewards Store', group: 'Discover', icon: Gift },
      { to: '/leaderboard', label: 'Leaderboard', group: 'Discover', icon: Trophy },
      { to: '/my-skills', label: 'My Skills', group: 'Workspace', icon: Sparkles },
      { to: '/mentorships', label: 'Mentorships', group: 'Workspace', icon: UserCheck },
      { to: '/requests', label: 'Requests', group: 'Workspace', icon: Inbox },
      { to: '/schedule', label: 'Schedule', group: 'Workspace', icon: Calendar },
      { to: '/sessions', label: 'Sessions', group: 'Workspace', icon: Video },
      { to: '/messages', label: 'Messages', group: 'Workspace', icon: MessageSquare },
      ...(isMentor
        ? [
            {
              to: '/verifications',
              label: 'Verifications',
              group: 'Workspace' as const,
              icon: ShieldCheck,
            },
            {
              to: '/impact',
              label: 'Mentor Impact',
              group: 'Workspace' as const,
              icon: TrendingUp,
            },
            {
              to: '/apply',
              label: 'Mentor Status',
              group: 'Account' as const,
              icon: FileCheck2,
            },
          ]
        : []),
      { to: '/wallet', label: 'Credit Wallet', group: 'Account', icon: Coins },
      { to: '/notifications', label: 'Notifications', group: 'Account', icon: Bell },
      { to: '/profile', label: 'Profile & Availability', group: 'Account', icon: UserCheck },
      { to: '/settings', label: 'Settings', group: 'Account', icon: Settings },
    ],
    [exploreRoute, isMentor],
  );

  const activeTitle = useMemo(() => {
    const exact = navItems.find((item) => item.to === location.pathname);
    if (exact) {
      const titles: Record<string, string> = {
        '/': 'Dashboard Overview',
        '/explore': 'Skill Explorer',
        '/learn': 'Peer Learning',
        '/bounties': 'Bounty Board',
        '/mentors': 'Mentor Directory',
        '/mentorships': '1:1 Mentorships',
        '/impact': 'Mentor Impact',
        '/webinars': 'Broadcast Webinars',
        '/office-hours': 'Office Hours',
        '/apply': 'Mentor Application',
        '/my-skills': 'Studio Workspace',
        '/requests': 'Requests Center',
        '/schedule': 'Calendar & Slots',
        '/sessions': 'Live Classrooms',
        '/verifications': 'Review Queue',
        '/wallet': 'Credit Wallet',
        '/messages': 'Peer Chat',
        '/notifications': 'Notifications',
        '/rewards': 'Campus Rewards Store',
        '/leaderboard': 'Campus Leaderboard',
        '/profile': 'Profile Workspace',
        '/settings': 'Portal Settings',
      };
      return titles[exact.to] ?? exact.label;
    }
    if (location.pathname.startsWith('/skills/')) return 'Skill Detail';
    if (location.pathname.startsWith('/mentorships/')) return 'Mentorship Workspace';
    if (location.pathname.startsWith('/sessions/')) return 'Live Classroom';
    if (location.pathname.startsWith('/u/')) return 'Campus Showcase';
    if (location.pathname.startsWith('/onboarding')) return 'Campus Onboarding';
    if (location.pathname.startsWith('/transcript/')) return 'Skill Transcript';
    return portalName;
  }, [location.pathname, navItems, portalName]);

  // Close mobile drawer on route change
  useEffect(() => {
    setMobileDrawerOpen(false);
    setNotifOpen(false);
    setAccountOpen(false);
  }, [location.pathname]);

  // Global Ctrl+K / Cmd+K quick search shortcut
  useEffect(() => {
    if (hideNavigation) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setSearchOpen((prev) => !prev);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [hideNavigation]);

  // Close popovers on outside click
  useEffect(() => {
    const onClickOutside = (event: MouseEvent) => {
      const target = event.target as Node;
      if (notifRef.current && !notifRef.current.contains(target)) {
        setNotifOpen(false);
      }
      if (accountRef.current && !accountRef.current.contains(target)) {
        setAccountOpen(false);
      }
    };
    document.addEventListener('mousedown', onClickOutside);
    return () => document.removeEventListener('mousedown', onClickOutside);
  }, []);

  // Lazy wallet balance sync for top utility bar pill
  useEffect(() => {
    if (hideNavigation || !isAuthenticated) return;
    let active = true;
    creditApi
      .getWallet()
      .then((wallet) => {
        if (active && typeof wallet?.balance === 'number') {
          setWalletBalance(wallet.balance);
        }
      })
      .catch(() => {
        // Silent fallback when credit service is offline or unmocked in non-credit unit tests
      });
    return () => {
      active = false;
    };
  }, [hideNavigation, isAuthenticated, creditApi, location.pathname]);

  // Lazy notification count check when notification popover opens
  useEffect(() => {
    if (hideNavigation || !notifOpen) return;
    let active = true;
    reviewApi
      .listPendingReviews()
      .then((items) => {
        if (active && Array.isArray(items)) {
          setPendingReviewsCount(items.length);
        }
      })
      .catch(() => {
        if (active) setPendingReviewsCount(0);
      });
    return () => {
      active = false;
    };
  }, [hideNavigation, notifOpen, reviewApi]);

  const fullName = profile?.fullName || user?.fullName || 'Riya Sharma';
  const initials = fullName
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase())
    .join('');
  const completeness = profile?.profileCompleteness ?? 0;
  const reliability = profile?.reliabilityScore ?? 5.0;

  const isRouteActive = (to: string) => {
    if (to === '/') return location.pathname === '/';
    return location.pathname === to || location.pathname.startsWith(`${to}/`);
  };

  const filteredQuickNav = navItems.filter((item) =>
    item.label.toLowerCase().includes(searchQuery.trim().toLowerCase()),
  );

  const handleQuickSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const q = searchQuery.trim();
    setSearchOpen(false);
    setSearchQuery('');
    navigate(q ? `${exploreRoute}?q=${encodeURIComponent(q)}` : exploreRoute);
  };

  const renderNavContent = (isCompact: boolean) => {
    const groups: Array<'Discover' | 'Workspace' | 'Account'> = ['Discover', 'Workspace', 'Account'];
    return (
      <div className="flex h-full flex-col justify-between overflow-y-auto px-3 py-4">
        <div className="space-y-5">
          {/* Brand Header */}
          <div className="flex items-center justify-between gap-2 px-1.5">
            <Link to="/" className="min-w-0">
              <EduChainLogo
                variant={isMentor ? 'navy' : 'default'}
                compact={isCompact}
                size="sm"
                showTagline={!isCompact}
              />
            </Link>
            <button
              type="button"
              onClick={() => setCollapsed((prev) => !prev)}
              title={isCompact ? 'Expand sidebar' : 'Collapse sidebar'}
              aria-label={isCompact ? 'Expand sidebar' : 'Collapse sidebar'}
              className={`hidden h-8 w-8 shrink-0 items-center justify-center rounded-xl transition md:inline-flex ${
                isMentor
                  ? 'text-frost/80 hover:bg-white/10 hover:text-white'
                  : 'text-navy-600 hover:bg-frost/60 dark:text-frost dark:hover:bg-navy-800/70'
              }`}
            >
              {isCompact ? (
                <PanelLeftOpen className="h-4 w-4" aria-hidden="true" />
              ) : (
                <PanelLeftClose className="h-4 w-4" aria-hidden="true" />
              )}
            </button>
          </div>

          {!isCompact && (
            <div className="px-1.5">
              <Badge tone={isMentor ? 'champagne' : 'brand'}>{portalName}</Badge>
            </div>
          )}

          {/* Grouped Vertical Links (single line, zero wrap) */}
          <nav aria-label="Portal Navigation" className="space-y-4">
            {groups.map((groupName) => {
              const groupItems = navItems.filter((n) => n.group === groupName);
              return (
                <div key={groupName} className="space-y-1">
                  {!isCompact && (
                    <p
                      className={`px-2.5 text-[10px] font-semibold uppercase tracking-[0.14em] ${
                        isMentor ? 'text-frost/60' : 'text-mist-dark dark:text-mist-light'
                      }`}
                    >
                      {groupName}
                    </p>
                  )}
                  {groupItems.map((item) => {
                    const active = isRouteActive(item.to);
                    const Icon = item.icon;
                    return (
                      <Link
                        key={item.to}
                        to={item.to}
                        title={isCompact ? item.label : undefined}
                        className={`group relative flex items-center gap-3 whitespace-nowrap rounded-xl px-3 py-2 text-sm font-medium transition ${
                          isCompact ? 'justify-center px-2' : ''
                        } ${
                          active
                            ? isMentor
                              ? 'bg-white/14 text-white shadow-frost-sm'
                              : 'bg-navy-600 text-white shadow-frost-sm dark:bg-frost dark:text-navy-900'
                            : isMentor
                              ? 'text-frost/85 hover:bg-white/10 hover:text-white'
                              : 'text-navy-700 hover:bg-frost/55 dark:text-frost dark:hover:bg-navy-800/70'
                        }`}
                      >
                        {active && (
                          <span
                            aria-hidden="true"
                            className="absolute left-0 top-1.5 bottom-1.5 w-1 rounded-r-full bg-terracotta"
                          />
                        )}
                        <Icon
                          className={`h-4 w-4 shrink-0 ${
                            active
                              ? 'text-champagne dark:text-terracotta'
                              : isMentor
                                ? 'text-frost/75 group-hover:text-champagne'
                                : 'text-mist-dark group-hover:text-terracotta dark:text-mist-light'
                          }`}
                        />
                        {!isCompact && <span className="truncate">{item.label}</span>}
                      </Link>
                    );
                  })}
                </div>
              );
            })}
          </nav>
        </div>

        {/* Bottom Profile Completeness Card */}
        <div className="mt-6 pt-3">
          <Link
            to="/profile"
            className={`flex items-center gap-3 rounded-2xl border p-2.5 transition ${
              isCompact ? 'justify-center p-2' : ''
            } ${
              isMentor
                ? 'border-white/15 bg-white/8 hover:bg-white/14'
                : 'border-mist/25 bg-frost/35 hover:border-terracotta/40 hover:bg-frost/60 dark:border-mist/20 dark:bg-dusk-950/70'
            }`}
          >
            <div className="relative flex h-9 w-9 shrink-0 items-center justify-center">
              <MiniProgressRing percent={completeness} isMentor={isMentor} />
              <span
                className={`absolute font-display text-[11px] font-bold ${
                  isMentor ? 'text-white' : 'text-navy-900 dark:text-white'
                }`}
              >
                {initials || 'EC'}
              </span>
            </div>
            {!isCompact && (
              <div className="min-w-0 flex-1">
                <p
                  className={`truncate text-xs font-semibold ${
                    isMentor ? 'text-white' : 'text-navy-900 dark:text-white'
                  }`}
                >
                  {fullName}
                </p>
                <p
                  className={`truncate font-mono text-[11px] ${
                    isMentor ? 'text-champagne/90' : 'text-mist-dark dark:text-mist-light'
                  }`}
                >
                  {profile?.departmentCode ? `${profile.departmentCode} · ` : ''}
                  {completeness}% Complete
                </p>
              </div>
            )}
          </Link>
        </div>
      </div>
    );
  };

  if (hideNavigation) {
    return (
      <div className="min-h-screen bg-frost-soft text-navy-900 dark:bg-dusk-950 dark:text-frost-soft">
        <header
          className={`sticky top-0 z-30 border-b backdrop-blur-xl ${
            isMentor
              ? 'border-mist/25 bg-navy-600 text-white dark:bg-dusk-900/95'
              : 'border-mist/25 bg-white/88 text-navy-900 dark:border-mist/20 dark:bg-dusk-950/88 dark:text-frost-soft'
          }`}
        >
          <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-6">
            <div className="flex items-center gap-3">
              <Link to="/">
                <EduChainLogo variant={isMentor ? 'navy' : 'default'} size="sm" />
              </Link>
              <Badge tone={isMentor ? 'champagne' : 'brand'}>{portalName}</Badge>
            </div>
            <div className="flex items-center gap-2.5">
              <ThemeToggle />
              <Button variant="secondary" size="sm" onClick={() => void logout()}>
                <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                Sign Out
              </Button>
            </div>
          </div>
        </header>
        <main className="mx-auto max-w-6xl space-y-6 px-6 py-8">
          <PageTransition className="space-y-6">{children}</PageTransition>
        </main>
      </div>
    );
  }

  return (
    <div className="flex min-h-screen bg-frost-soft text-navy-900 dark:bg-dusk-950 dark:text-frost-soft">
      {/* Desktop Fixed Left Sidebar */}
      <aside
        className={`hidden shrink-0 border-r transition-all duration-200 md:sticky md:top-0 md:flex md:h-screen md:flex-col ${
          collapsed ? 'w-[76px]' : 'w-64'
        } ${
          isMentor
            ? 'border-mist/20 bg-navy-600 text-white dark:bg-dusk-900'
            : 'border-mist/25 bg-white/95 text-navy-900 dark:border-mist/20 dark:bg-dusk-900/95 dark:text-frost-soft'
        }`}
      >
        {renderNavContent(collapsed)}
      </aside>

      {/* Mobile Slide-Over Sidebar Drawer */}
      <AnimatePresence>
        {mobileDrawerOpen && (
          <div className="fixed inset-0 z-40 flex md:hidden">
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              onClick={() => setMobileDrawerOpen(false)}
              className="fixed inset-0 bg-dusk-950/60 backdrop-blur-sm"
            />
            <motion.aside
              initial={{ x: '-100%' }}
              animate={{ x: 0 }}
              exit={{ x: '-100%' }}
              transition={{ type: 'spring', stiffness: 320, damping: 32 }}
              className={`relative z-10 flex h-full w-72 flex-col shadow-frost-lg ${
                isMentor
                  ? 'bg-navy-600 text-white dark:bg-dusk-900'
                  : 'bg-white text-navy-900 dark:bg-dusk-900 dark:text-frost-soft'
              }`}
            >
              <button
                type="button"
                aria-label="Close navigation menu"
                onClick={() => setMobileDrawerOpen(false)}
                className="absolute right-3 top-4 rounded-lg p-1.5 opacity-75 hover:opacity-100"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
              {renderNavContent(false)}
            </motion.aside>
          </div>
        )}
      </AnimatePresence>

      {/* Main Content Area + Slim Sticky Top Utility Bar */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 h-16 border-b border-mist/25 bg-white/85 backdrop-blur-xl dark:border-mist/20 dark:bg-dusk-950/85">
          <div className="mx-auto flex h-full max-w-6xl items-center justify-between gap-3 px-4 sm:px-6">
            <div className="flex min-w-0 items-center gap-3">
              <button
                type="button"
                aria-label="Open navigation menu"
                onClick={() => setMobileDrawerOpen(true)}
                className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border border-mist/30 bg-frost/40 text-navy-700 hover:bg-frost/70 dark:border-mist/20 dark:bg-dusk-900 dark:text-frost md:hidden"
              >
                <Menu className="h-4 w-4" aria-hidden="true" />
              </button>
              <div className="min-w-0">
                <h1 className="truncate font-display text-base font-bold text-navy-900 dark:text-white sm:text-lg">
                  {activeTitle}
                </h1>
              </div>
            </div>

            <div className="flex shrink-0 items-center gap-2 sm:gap-2.5">
              {/* Ctrl+K Quick Search Trigger */}
              <button
                type="button"
                onClick={() => setSearchOpen(true)}
                aria-label="Quick search skills and navigation"
                className="inline-flex h-9 items-center gap-2 rounded-xl border border-mist/30 bg-frost/45 px-3 text-xs font-medium text-navy-700 transition hover:border-terracotta/45 hover:bg-frost/75 dark:border-mist/25 dark:bg-dusk-900 dark:text-frost"
              >
                <Search className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                <span className="hidden lg:inline">Quick search…</span>
                <kbd className="hidden rounded border border-mist/35 bg-white/80 px-1.5 py-0.5 font-mono text-[10px] text-mist-dark dark:bg-dusk-950 dark:text-mist-light sm:inline">
                  Ctrl K
                </kbd>
              </button>

              {/* Live Credit Balance Pill */}
              <Link
                to="/wallet"
                aria-label="Open Credit Wallet"
                className="inline-flex items-center gap-1.5 rounded-xl border border-terracotta/35 bg-champagne/75 px-2.5 py-1.5 text-xs font-semibold text-navy-900 transition hover:bg-champagne dark:border-champagne/30 dark:bg-champagne/15 dark:text-champagne"
              >
                <Coins className="h-3.5 w-3.5 text-terracotta-700 dark:text-champagne" aria-hidden="true" />
                {walletBalance !== null ? (
                  <>
                    <AnimatedCounter
                      value={Number(walletBalance.toFixed(2))}
                      decimals={1}
                      durationMs={400}
                      className="font-mono font-bold"
                    />
                    <span className="font-mono text-[11px] opacity-85">Cr</span>
                  </>
                ) : (
                  <span className="font-mono font-semibold">Wallet</span>
                )}
              </Link>

              {/* Reliability / Credit Balance Pill */}
              <Link
                to="/profile"
                className="hidden items-center gap-1.5 rounded-xl border border-terracotta/30 bg-champagne/55 px-2.5 py-1.5 text-xs font-semibold text-navy-900 transition hover:bg-champagne/80 dark:border-champagne/25 dark:bg-champagne/15 dark:text-champagne sm:inline-flex"
              >
                <Star className="h-3.5 w-3.5 fill-terracotta text-terracotta" aria-hidden="true" />
                <AnimatedCounter
                  value={Number(reliability.toFixed(1))}
                  durationMs={400}
                  className="font-mono font-bold"
                />
                <span className="hidden text-[11px] opacity-80 xl:inline">Trust</span>
              </Link>

              {/* Notification Bell Popover */}
              <div ref={notifRef} className="relative">
                <button
                  type="button"
                  aria-label="Notifications"
                  onClick={() => setNotifOpen((prev) => !prev)}
                  className="relative inline-flex h-9 w-9 items-center justify-center rounded-xl border border-mist/30 bg-white/80 text-navy-700 transition hover:border-terracotta/45 hover:bg-frost/50 dark:border-mist/25 dark:bg-dusk-900 dark:text-frost"
                >
                  <Bell className="h-4 w-4" aria-hidden="true" />
                  {unreadCount > 0 ? (
                    <span
                      aria-label={`${unreadCount} unread notifications`}
                      className="absolute -right-1 -top-1 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-terracotta px-1 font-mono text-[10px] font-bold text-white ring-2 ring-white dark:ring-dusk-900"
                    >
                      {unreadCount > 9 ? '9+' : unreadCount}
                    </span>
                  ) : (
                    pendingReviewsCount > 0 && (
                      <span className="absolute right-1.5 top-1.5 h-2 w-2 rounded-full bg-terracotta ring-2 ring-white dark:ring-dusk-900" />
                    )
                  )}
                </button>

                {notifOpen && (
                  <div className="absolute right-0 mt-2 w-80 rounded-2xl border border-mist/30 bg-white p-3.5 shadow-frost-lg dark:border-mist/25 dark:bg-dusk-900 sm:w-96">
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <p className="font-display text-xs font-bold uppercase tracking-wider text-navy-700 dark:text-champagne">
                          Notifications
                        </p>
                        <span
                          className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 font-mono text-[10px] font-semibold ${
                            realtimeConnected
                              ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300'
                              : 'bg-frost/60 text-mist-dark dark:bg-dusk-950 dark:text-mist-light'
                          }`}
                        >
                          {realtimeConnected ? 'Connected' : 'Updated'}
                        </span>
                      </div>
                      {unreadCount > 0 && (
                        <button
                          type="button"
                          onClick={() => void markAllNotificationsRead()}
                          className="text-[11px] font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                        >
                          Mark all read
                        </button>
                      )}
                    </div>

                    <div className="mt-2.5 space-y-2 text-xs">
                      {pendingReviewsCount > 0 && (
                        <Link
                          to="/sessions"
                          className="block rounded-xl border border-terracotta/30 bg-champagne/40 p-2.5 text-navy-900 hover:bg-champagne/65 dark:bg-champagne/10 dark:text-white"
                        >
                          <strong className="font-semibold">
                            {pendingReviewsCount} pending peer review{pendingReviewsCount > 1 ? 's' : ''}
                          </strong>
                          <p className="mt-0.5 text-[11px] opacity-80">
                            Rate your recent completed sessions cleanly.
                          </p>
                        </Link>
                      )}

                      {notifications.length > 0 ? (
                        <div className="max-h-64 space-y-1.5 overflow-y-auto pr-0.5">
                          {notifications.slice(0, 4).map((item) => (
                            <button
                              key={item.id}
                              type="button"
                              onClick={() => {
                                setNotifOpen(false);
                                if (!item.readAt) {
                                  void markNotificationRead(item.id).catch(() => {});
                                }
                                navigate(item.deepLink || '/notifications');
                              }}
                              className={`block w-full rounded-xl border p-2.5 text-left transition ${
                                item.urgent
                                  ? 'border-red-300/80 bg-red-50/75 hover:bg-red-100/70 dark:border-red-700/60 dark:bg-red-950/35'
                                  : !item.readAt
                                    ? 'border-terracotta/30 bg-champagne/30 hover:bg-champagne/50 dark:border-champagne/25 dark:bg-navy-800/70'
                                    : 'border-mist/20 bg-frost/25 hover:bg-frost/50 dark:border-mist/15 dark:bg-dusk-950/50'
                              }`}
                            >
                              <div className="flex items-center justify-between gap-2">
                                <span className="truncate font-semibold text-navy-900 dark:text-white">
                                  {item.title}
                                </span>
                                {!item.readAt && (
                                  <span className="h-2 w-2 shrink-0 rounded-full bg-terracotta" />
                                )}
                              </div>
                              <p className="mt-0.5 line-clamp-2 text-[11px] text-navy-700 dark:text-mist-light">
                                {item.body}
                              </p>
                              <p className="mt-1 font-mono text-[10px] text-mist-dark dark:text-mist">
                                {formatIstDateTime(item.createdAt)}
                              </p>
                            </button>
                          ))}
                        </div>
                      ) : (
                        pendingReviewsCount === 0 && (
                          <p className="rounded-xl bg-frost/40 p-2.5 text-mist-dark dark:bg-dusk-950/60 dark:text-mist-light">
                            You are caught up on session reviews and notifications.
                          </p>
                        )
                      )}

                      <div className="flex items-center justify-between border-t border-mist/20 pt-2">
                        <Link
                          to="/notifications"
                          className="font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                        >
                          View all notifications →
                        </Link>
                        <Link
                          to="/settings?tab=notifications"
                          className="font-semibold text-navy-700 hover:underline dark:text-frost"
                        >
                          Preferences
                        </Link>
                      </div>
                    </div>
                  </div>
                )}
              </div>

              <ThemeToggle />

              {/* Account Dropdown */}
              <div ref={accountRef} className="relative">
                <button
                  type="button"
                  aria-label="Account menu"
                  onClick={() => setAccountOpen((prev) => !prev)}
                  className="inline-flex h-9 items-center gap-2 rounded-xl border border-mist/30 bg-white/85 px-2.5 text-xs font-semibold text-navy-900 transition hover:border-terracotta/45 hover:bg-frost/50 dark:border-mist/25 dark:bg-dusk-900 dark:text-white"
                >
                  <span className="flex h-6 w-6 items-center justify-center rounded-lg bg-navy-600 font-display text-[11px] font-bold text-champagne">
                    {initials || 'EC'}
                  </span>
                  <span className="hidden max-w-[110px] truncate sm:inline">{fullName}</span>
                  <ChevronDown className="h-3.5 w-3.5 opacity-70" aria-hidden="true" />
                </button>

                {accountOpen && (
                  <div className="absolute right-0 mt-2 w-56 rounded-2xl border border-mist/30 bg-white p-2 shadow-frost-lg dark:border-mist/25 dark:bg-dusk-900">
                    <div className="border-b border-mist/20 px-3 py-2">
                      <p className="truncate text-xs font-semibold text-navy-900 dark:text-white">
                        {fullName}
                      </p>
                      <p className="truncate font-mono text-[11px] text-mist-dark dark:text-mist-light">
                        {user?.email ?? portalName}
                      </p>
                    </div>
                    <div className="mt-1.5 space-y-1">
                      <Link
                        to="/profile"
                        className="flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-navy-800 hover:bg-frost/55 dark:text-frost dark:hover:bg-navy-800/70"
                      >
                        <UserCheck className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                        Profile & Availability
                      </Link>
                      <button
                        type="button"
                        onClick={() => void logout()}
                        className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-navy-800 hover:bg-frost/55 dark:text-frost dark:hover:bg-navy-800/70"
                      >
                        <LogOut className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                        Sign Out
                      </button>
                      <button
                        type="button"
                        onClick={() => void logoutAll()}
                        className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-red-700 hover:bg-red-50 dark:text-red-300 dark:hover:bg-red-950/40"
                      >
                        <ShieldAlert className="h-3.5 w-3.5" aria-hidden="true" />
                        Sign Out All Devices
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-6xl flex-1 space-y-6 px-4 py-7 sm:px-6">
          <PageTransition className="space-y-6">{children}</PageTransition>
        </main>
      </div>

      {/* Ctrl+K Quick Search Palette */}
      <Modal
        open={searchOpen}
        onClose={() => setSearchOpen(false)}
        title="Quick Search & Jump"
        description="Search campus skill offers or jump straight to a portal view."
      >
        <form onSubmit={handleQuickSearchSubmit} className="space-y-4">
          <div className="flex items-center gap-2 rounded-xl border border-mist/35 bg-frost/30 px-3 py-2.5 dark:border-mist/25 dark:bg-dusk-950/70">
            <Search className="h-4 w-4 text-terracotta" aria-hidden="true" />
            <input
              type="text"
              autoFocus
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search Spring Boot, DSA, Docker, or a portal section…"
              className="w-full bg-transparent text-sm text-navy-900 outline-none placeholder:text-mist-dark dark:text-white dark:placeholder:text-mist-light"
            />
          </div>

          {searchQuery.trim() && (
            <Button type="submit" variant="primary" size="sm" className="w-full justify-between">
              <span>Search skill marketplace for "{searchQuery.trim()}"</span>
              <span className="font-mono text-xs">Enter ↵</span>
            </Button>
          )}

          <div className="space-y-1">
            <p className="text-[11px] font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
              Portal Shortcuts
            </p>
            <div className="grid gap-1.5 sm:grid-cols-2">
              {filteredQuickNav.map((item) => {
                const Icon = item.icon;
                return (
                  <button
                    key={item.to}
                    type="button"
                    onClick={() => {
                      setSearchOpen(false);
                      setSearchQuery('');
                      navigate(item.to);
                    }}
                    className="flex items-center gap-2.5 rounded-xl border border-mist/20 px-3 py-2 text-left text-xs font-medium text-navy-800 transition hover:border-terracotta/45 hover:bg-frost/45 dark:text-frost dark:hover:bg-navy-800/70"
                  >
                    <Icon className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                    <span>{item.label}</span>
                  </button>
                );
              })}
            </div>
          </div>
        </form>
      </Modal>
    </div>
  );
};
