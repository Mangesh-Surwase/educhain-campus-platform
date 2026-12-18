import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import { RealtimeProvider } from '@educhain/realtime';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { AdminMentorApprovalsPage } from '../screens/AdminMentorApprovalsPage';
import { AdminSafetyQueuePage } from '../screens/AdminSafetyQueuePage';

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
    let reportStatus = 'OPEN';
    let appStatus = 'SUBMITTED';

    apiClient.defaults.adapter = async (cfg) => {
      const url = cfg.url ?? '';
      const method = (cfg.method ?? 'get').toLowerCase();

      if (url === '/api/admin/reports' && method === 'get') {
        const items =
          reportStatus === 'OPEN'
            ? [
                {
                  id: 101,
                  reporterId: 25,
                  targetType: 'SESSION',
                  targetId: 77,
                  reportedUserId: 88,
                  reason: 'Inappropriate verbal harassment during live session.',
                  category: 'HARASSMENT',
                  severity: 'CRITICAL',
                  priority: 'URGENT',
                  sessionId: 77,
                  incidentId: 901,
                  incidentSnapshotJson: '{"sessionId":77,"reportedUserId":88}',
                  status: 'OPEN',
                  createdAt: '2026-12-17T08:00:00Z',
                },
              ]
            : [];
        return { status: 200, statusText: 'OK', headers: {}, config: cfg, data: { success: true, data: items } };
      }

      if (url === '/api/admin/reports/101/action' && method === 'post') {
        const body = typeof cfg.data === 'string' ? JSON.parse(cfg.data) : cfg.data;
        reportStatus = 'RESOLVED';
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              id: 501,
              reportId: 101,
              adminId: 1,
              targetUserId: 88,
              actionType: body.actionType,
              note: body.note,
              createdAt: '2026-12-17T08:05:00Z',
            },
          },
        };
      }

      if (url === '/api/admin/mentors/applications' && method === 'get') {
        const apps =
          appStatus === 'SUBMITTED'
            ? [
                {
                  id: 55,
                  userId: 41,
                  applicantName: 'Aditya Deshmukh',
                  type: 'SENIOR_STUDENT',
                  yearOrDesignation: 'Final Year CSE',
                  expertiseAreas: ['Java', 'System Design'],
                  achievements: 'SIH Winner 2025',
                  proofFileIds: [],
                  motivation: 'Help juniors prepare for backend interviews.',
                  status: 'SUBMITTED',
                  createdAt: '2026-12-17T07:00:00Z',
                  updatedAt: '2026-12-17T07:00:00Z',
                },
              ]
            : [];
        return { status: 200, statusText: 'OK', headers: {}, config: cfg, data: { success: true, data: apps } };
      }

      if (url === '/api/admin/mentors/applications/55/decision' && method === 'post') {
        const body = typeof cfg.data === 'string' ? JSON.parse(cfg.data) : cfg.data;
        appStatus = body.approved ? 'APPROVED' : 'REJECTED';
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              id: 55,
              userId: 41,
              applicantName: 'Aditya Deshmukh',
              type: 'SENIOR_STUDENT',
              yearOrDesignation: 'Final Year CSE',
              expertiseAreas: ['Java', 'System Design'],
              achievements: 'SIH Winner 2025',
              proofFileIds: [],
              motivation: 'Help juniors prepare for backend interviews.',
              status: appStatus,
              reviewedBy: 1,
              reviewNote: body.reviewNote,
              createdAt: '2026-12-17T07:00:00Z',
              updatedAt: '2026-12-17T08:10:00Z',
            },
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

describe('Phase 9C Admin Safety Queue & Mentor Approvals UI', () => {
  it('displays urgent safety report and applies SUSPEND_7D moderation action', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="admin" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
              <MemoryRouter initialEntries={['/safety']}>
                <AdminMockBootstrap>
                  <Routes>
                    <Route path="/safety" element={<AdminSafetyQueuePage />} />
                  </Routes>
                </AdminMockBootstrap>
              </MemoryRouter>
            </RealtimeProvider>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/Report #101/i)).toBeInTheDocument();
    expect(screen.getByText('URGENT')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /take action/i }));
    fireEvent.change(screen.getByPlaceholderText(/investigation findings/i), {
      target: { value: 'Confirmed harassment in live session #77.' },
    });
    fireEvent.click(screen.getByRole('button', { name: /confirm action/i }));

    await waitFor(() => {
      expect(screen.getByText(/moderation action recorded/i)).toBeInTheDocument();
    });
  });

  it('lists pending mentor applications and approves an applicant', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="admin" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
              <MemoryRouter initialEntries={['/mentor-approvals']}>
                <AdminMockBootstrap>
                  <Routes>
                    <Route path="/mentor-approvals" element={<AdminMentorApprovalsPage />} />
                  </Routes>
                </AdminMockBootstrap>
              </MemoryRouter>
            </RealtimeProvider>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/Aditya Deshmukh/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /^approve$/i }));
    fireEvent.change(screen.getByPlaceholderText(/verified placement/i), {
      target: { value: 'Verified SIH winner and placement credentials.' },
    });
    fireEvent.click(screen.getByRole('button', { name: /confirm approval/i }));

    await waitFor(() => {
      expect(screen.getByText(/mentor application approved/i)).toBeInTheDocument();
    });
  });
});
