import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import type { NotificationDto, NotificationPreferencesDto } from '@educhain/api-client';
import { RealtimeProvider } from '@educhain/realtime';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { NotificationsPage } from '../screens/NotificationsPage';
import { SettingsPage } from '../screens/SettingsPage';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

interface CommMockState {
  notifications: NotificationDto[];
  prefs: NotificationPreferencesDto;
  markedAllRead: boolean;
  updatedPrefs?: Partial<NotificationPreferencesDto>;
}

const CommBootstrap: React.FC<{ state: CommMockState; children: React.ReactNode }> = ({
  state,
  children,
}) => {
  const { apiClient, setSession, isAuthenticated } = useAuth();

  useEffect(() => {
    apiClient.defaults.adapter = async (cfg) => {
      const url = cfg.url ?? '';
      const method = (cfg.method ?? 'get').toLowerCase();
      const params = (cfg.params ?? {}) as Record<string, unknown>;

      const ok = (data: unknown, meta?: unknown) => ({
        status: 200,
        statusText: 'OK',
        headers: {},
        config: cfg,
        data: { success: true, data, meta, timestamp: new Date().toISOString() },
      });

      if (url === '/api/users/me') {
        return ok({
          userId: 10,
          fullName: 'Riya Sharma',
          departmentId: 1,
          departmentCode: 'COMP',
          yearOfStudy: 2,
          division: 'A',
          bio: 'Verified campus developer.',
          skillsKnownSummary: ['Java'],
          skillsWantedSummary: ['React'],
          languages: ['English'],
          timezone: 'Asia/Kolkata',
          onboardingCompleted: true,
          profileCompleteness: 95,
          reliabilityScore: 5.0,
          transcriptSlug: 'riya-10',
        });
      }
      if (url === '/api/users/me/privacy') {
        return ok({
          showEmail: false,
          showYear: true,
          showCredits: false,
          showInLeaderboard: true,
          showTranscript: true,
          searchable: true,
        });
      }
      if (url === '/api/users/me/notification-preferences') {
        return ok([{ channel: 'IN_APP', eventGroup: 'EXCHANGE', enabled: true }]);
      }
      if (url === '/api/users/me/blocks') {
        return ok([]);
      }
      if (url === '/api/notifications' && method === 'get') {
        const unreadOnly = Boolean(params.unreadOnly);
        const list = unreadOnly
          ? state.notifications.filter((n) => !n.readAt)
          : state.notifications;
        return ok(list, { page: 0, size: 15, totalElements: list.length, totalPages: 1 });
      }
      if (url === '/api/notifications/unread-count') {
        return ok({ unreadCount: state.notifications.filter((n) => !n.readAt).length });
      }
      if (url.startsWith('/api/notifications/') && url.endsWith('/read')) {
        const id = url.split('/')[3];
        const now = '2026-12-13T04:10:00Z';
        state.notifications = state.notifications.map((n) =>
          n.id === id ? { ...n, readAt: now } : n,
        );
        return ok(state.notifications.find((n) => n.id === id));
      }
      if (url === '/api/notifications/read-all') {
        state.markedAllRead = true;
        const now = '2026-12-13T04:10:00Z';
        state.notifications = state.notifications.map((n) => ({ ...n, readAt: n.readAt ?? now }));
        return ok({ markedRead: 1 });
      }
      if (url === '/api/notifications/preferences' && method === 'get') {
        return ok(state.prefs);
      }
      if (url === '/api/notifications/preferences' && method === 'put') {
        const payload = JSON.parse(typeof cfg.data === 'string' ? cfg.data : '{}');
        state.updatedPrefs = payload;
        state.prefs = { ...state.prefs, ...payload, updatedAt: new Date().toISOString() };
        return ok(state.prefs);
      }
      return ok({});
    };

    if (!isAuthenticated) {
      setSession({
        accessToken: makeFakeJwt('student'),
        expiresIn: 900,
        user: {
          id: 10,
          fullName: 'Riya Sharma',
          email: 'riya@college.edu.in',
          primaryPortal: 'STUDENT',
          roles: ['STUDENT'],
          twoFactorEnabled: false,
        },
      });
    }
  }, [apiClient, isAuthenticated, setSession, state]);

  return isAuthenticated ? <>{children}</> : <div>Bootstrapping...</div>;
};

function makeState(): CommMockState {
  return {
    markedAllRead: false,
    prefs: {
      userId: 10,
      emailEnabled: true,
      inAppEnabled: true,
      chatDigestEnabled: true,
      quietHoursStart: '22:30',
      quietHoursEnd: '06:30',
      updatedAt: '2026-12-13T03:00:00Z',
    },
    notifications: [
      {
        id: 'n-1',
        userId: 10,
        type: 'EXCHANGE_ACCEPTED',
        title: 'Exchange Request Accepted',
        body: 'Arjun accepted your Spring Boot mentoring request.',
        deepLink: '/requests',
        urgent: false,
        channelStatus: { IN_APP: 'DELIVERED', EMAIL: 'SENT' },
        readAt: null,
        createdAt: '2026-12-13T03:30:00Z',
      },
      {
        id: 'n-2',
        userId: 10,
        type: 'CREDIT_SETTLED',
        title: 'Credits Settled (+12.0 Cr)',
        body: 'Session #88 payout credited to your wallet.',
        deepLink: '/wallet',
        urgent: false,
        channelStatus: { IN_APP: 'DELIVERED' },
        readAt: '2026-12-12T10:00:00Z',
        createdAt: '2026-12-12T09:00:00Z',
      },
    ],
  };
}

function renderCommApp(initialPath: string, state: CommMockState) {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
              <CommBootstrap state={state}>
                <Routes>
                  <Route element={<ProtectedProfileLayout portal="student" />}>
                    <Route
                      path="/notifications"
                      element={<NotificationsPage portalName="Student Portal" />}
                    />
                    <Route
                      path="/settings"
                      element={<SettingsPage portalName="Student Portal" />}
                    />
                  </Route>
                </Routes>
              </CommBootstrap>
            </RealtimeProvider>
          </AuthProvider>
        </MemoryRouter>
      </ToastProvider>
    </ThemeProvider>,
  );
}

describe('notifications inbox, header bell, and channel preferences', () => {
  it('displays live unread count in header bell popover, filters unread feed, and marks all read', async () => {
    const state = makeState();
    renderCommApp('/notifications', state);

    expect(
      await screen.findByText('Exchange Request Accepted', {}, { timeout: 5000 }),
    ).toBeInTheDocument();
    expect(screen.getByText('Credits Settled (+12.0 Cr)')).toBeInTheDocument();
    await waitFor(
      () => expect(screen.getByLabelText('1 unread notifications')).toHaveTextContent('1'),
      { timeout: 5000 },
    );

    // Open Bell popover in PortalShell, verify link, then toggle closed
    const bellBtn = screen.getByRole('button', { name: 'Notifications' });
    fireEvent.click(bellBtn);
    expect(await screen.findByRole('link', { name: /View all notifications/i })).toBeInTheDocument();
    fireEvent.click(bellBtn);

    // Switch feed to Unread filter
    fireEvent.click(screen.getByRole('button', { name: /^Unread/i }));
    await waitFor(() => {
      expect(screen.queryByText('Credits Settled (+12.0 Cr)')).not.toBeInTheDocument();
    });
    expect(screen.getByText('Exchange Request Accepted')).toBeInTheDocument();

    // Mark all read
    const markAllButtons = screen.getAllByRole('button', { name: /Mark all read/i });
    fireEvent.click(markAllButtons[markAllButtons.length - 1]);
    await waitFor(() => expect(state.markedAllRead).toBe(true));
    expect(await screen.findByText('No unread notifications')).toBeInTheDocument();
  });

  it('saves communication-service channel toggles and IST quiet hours in SettingsPage Notifications tab', async () => {
    const state = makeState();
    renderCommApp('/settings?tab=notifications', state);

    expect(
      await screen.findByText('Notification Channel Preferences & Quiet Hours', {}, { timeout: 5000 }),
    ).toBeInTheDocument();

    const digestCheckbox = await screen.findByLabelText(
      /Offline Peer Chat Digest/i,
      {},
      { timeout: 5000 },
    );
    fireEvent.click(digestCheckbox);
    fireEvent.change(screen.getByLabelText('Quiet Hours Start (24h, HH:mm)'), {
      target: { value: '22:00' },
    });
    fireEvent.change(screen.getByLabelText('Quiet Hours End (24h, HH:mm)'), {
      target: { value: '07:00' },
    });

    fireEvent.click(screen.getByRole('button', { name: 'Save Channel Preferences' }));

    await waitFor(
      () => {
        expect(state.updatedPrefs).toMatchObject({
          emailEnabled: true,
          inAppEnabled: true,
          chatDigestEnabled: false,
          quietHoursStart: '22:00',
          quietHoursEnd: '07:00',
        });
      },
      { timeout: 5000 },
    );
    expect(
      await screen.findByText(
        'Real-time notification channels and quiet hours updated.',
        {},
        { timeout: 5000 },
      ),
    ).toBeInTheDocument();
  });
});
