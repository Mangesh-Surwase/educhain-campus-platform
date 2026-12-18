import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeAll, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import { RealtimeProvider } from '@educhain/realtime';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { AdminAnalyticsPage } from '../screens/AdminAnalyticsPage';
import { AdminAnnouncementsPage } from '../screens/AdminAnnouncementsPage';
import { AdminAuditLogsPage } from '../screens/AdminAuditLogsPage';

beforeAll(() => {
  if (typeof globalThis.ResizeObserver === 'undefined') {
    globalThis.ResizeObserver = class {
      observe() {}
      unobserve() {}
      disconnect() {}
    };
  }
});

afterEach(() => {
  cleanup();
});

function makeAdminJwt(): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(
    JSON.stringify({ sub: '1', aud: 'admin', roles: ['ADMIN', 'SUPER_ADMIN'], exp: 9999999999 }),
  );
  return `${header}.${payload}.sig`;
}

const AdminMockBootstrap: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { apiClient, setSession, isAuthenticated } = useAuth();

  useEffect(() => {
    const announcements: Array<Record<string, unknown>> = [];

    apiClient.defaults.adapter = async (cfg) => {
      const url = cfg.url ?? '';
      const method = (cfg.method ?? 'get').toLowerCase();

      if (url === '/api/admin/announcements' && method === 'get') {
        return { status: 200, statusText: 'OK', headers: {}, config: cfg, data: { success: true, data: announcements } };
      }

      if (url === '/api/admin/announcements' && method === 'post') {
        const body = typeof cfg.data === 'string' ? JSON.parse(cfg.data) : cfg.data;
        const created = {
          id: 10 + announcements.length,
          adminId: 1,
          ...body,
          active: true,
          createdAt: '2026-12-17T09:00:00Z',
        };
        announcements.push(created);
        return { status: 201, statusText: 'Created', headers: {}, config: cfg, data: { success: true, data: created } };
      }

      if (url === '/api/admin/audit-logs' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: [
              {
                id: 91,
                actorId: 1,
                action: 'MODERATION_SUSPEND_7D',
                entityType: 'Report',
                entityId: '101',
                detailsJson: '{"targetUserId":88}',
                createdAt: '2026-12-17T08:30:00Z',
              },
            ],
          },
        };
      }

      if (url === '/api/admin/analytics/overview' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              totalReports: 12,
              openReports: 3,
              openUrgentReports: 2,
              resolvedReports: 9,
              totalSuspensions: 4,
              activeAnnouncements: 1,
              auditLogCount: 25,
            },
          },
        };
      }

      if (url === '/api/admin/analytics/trends' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: [
              {
                date: '2026-12-17',
                urgentReportsOpened: 2,
                reportsResolved: 5,
                suspensionsIssued: 2,
                mentorsApproved: 4,
                announcementsPublished: 1,
              },
            ],
          },
        };
      }

      return { status: 200, statusText: 'OK', headers: {}, config: cfg, data: { success: true, data: {} } };
    };

    setSession({
      accessToken: makeAdminJwt(),
      expiresIn: 900,
      user: {
        id: 1,
        email: 'admin@college.edu.in',
        fullName: 'Dr. Kavita Rao',
        roles: ['ADMIN', 'SUPER_ADMIN'],
        primaryPortal: 'ADMIN',
        twoFactorEnabled: true,
      },
    });
  }, [apiClient, setSession]);

  if (!isAuthenticated) return null;
  return <>{children}</>;
};

describe('Phase 9D Announcements, Audit Logs & Analytics UI', () => {
  it('publishes a campus announcement and renders it in active list', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="admin" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
              <MemoryRouter initialEntries={['/announcements']}>
                <AdminMockBootstrap>
                  <Routes>
                    <Route path="/announcements" element={<AdminAnnouncementsPage />} />
                  </Routes>
                </AdminMockBootstrap>
              </MemoryRouter>
            </RealtimeProvider>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    fireEvent.change(await screen.findByPlaceholderText(/Placement Mock Interviews/i), {
      target: { value: 'Winter Placement Mock Interviews' },
    });
    fireEvent.change(screen.getByPlaceholderText(/Write clear instructions/i), {
      target: { value: 'Book 1:1 mock interview slots with verified seniors this week.' },
    });
    fireEvent.click(screen.getByRole('button', { name: /publish announcement/i }));

    await waitFor(() => {
      expect(screen.getByText('Winter Placement Mock Interviews')).toBeInTheDocument();
    });
  });

  it('renders immutable audit log entries', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="admin" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
              <MemoryRouter initialEntries={['/audit-logs']}>
                <AdminMockBootstrap>
                  <Routes>
                    <Route path="/audit-logs" element={<AdminAuditLogsPage />} />
                  </Routes>
                </AdminMockBootstrap>
              </MemoryRouter>
            </RealtimeProvider>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText('MODERATION_SUSPEND_7D')).toBeInTheDocument();
    expect(screen.getByText(/Report #101/i)).toBeInTheDocument();
  });

  it('renders analytics overview KPIs and Recharts trend container', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="admin" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
              <MemoryRouter initialEntries={['/analytics']}>
                <AdminMockBootstrap>
                  <Routes>
                    <Route path="/analytics" element={<AdminAnalyticsPage />} />
                  </Routes>
                </AdminMockBootstrap>
              </MemoryRouter>
            </RealtimeProvider>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText('Open Urgent Tickets')).toBeInTheDocument();
    expect(screen.getByText('Daily Governance Activity')).toBeInTheDocument();
    expect(screen.getByText('9')).toBeInTheDocument();
  });
});
