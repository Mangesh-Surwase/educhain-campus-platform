import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import type { SessionDetailDto, SessionNoteDto } from '@educhain/api-client';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { SessionRoomPage } from '../screens/SessionRoomPage';
import { SessionsHubPage } from '../screens/SessionsHubPage';

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

interface SessionMockState {
  detail: SessionDetailDto;
  notes: SessionNoteDto[];
  heartbeatCount: number;
  safetyReportsCount: number;
}

function makeInitialState(): SessionMockState {
  const start = new Date(Date.now() - 5 * 60_000).toISOString();
  const end = new Date(Date.now() + 55 * 60_000).toISOString();

  return {
    heartbeatCount: 0,
    safetyReportsCount: 0,
    notes: [
      {
        id: 1,
        sessionId: 91,
        authorId: 22,
        authorName: 'Vikram Senior',
        content: 'Clone repository before we walk through tests.',
        visibility: 'BOTH',
        createdAt: '2026-12-09T11:55:00Z',
        updatedAt: '2026-12-09T11:55:00Z',
      },
    ],
    detail: {
      session: {
        id: 91,
        bookingId: 55,
        requestId: 702,
        teacherId: 22,
        teacherName: 'Vikram Senior',
        learnerId: 10,
        learnerName: 'Riya Sharma',
        roomName: 'EduChainSession-B55-abc123',
        scheduledStart: start,
        scheduledEnd: end,
        actualStart: null,
        actualEnd: null,
        effectiveMinutes: 0,
        status: 'SCHEDULED',
        noShowUserId: null,
        provider: 'JITSI',
        sessionMode: 'PEER_1ON1',
        maxParticipants: 2,
        safetyFlagged: false,
        agenda: 'Cover Spring Data JPA locking & Flyway',
        prepLinks: ['https://github.com/riya/educhain-prep'],
        disputeReason: null,
        createdAt: '2026-12-09T10:00:00Z',
        updatedAt: '2026-12-09T10:00:00Z',
      },
      participants: [
        {
          userId: 22,
          fullName: 'Vikram Senior',
          role: 'TEACHER',
          firstJoinAt: start,
          totalSeconds: 180,
        },
        {
          userId: 10,
          fullName: 'Riya Sharma',
          role: 'LEARNER',
          totalSeconds: 0,
        },
      ],
    },
  };
}

const SessionTestBootstrap: React.FC<{ state: SessionMockState; children: React.ReactNode }> = ({
  state,
  children,
}) => {
  const { apiClient, isAuthenticated, setSession } = useAuth();

  useEffect(() => {
    apiClient.defaults.adapter = async (cfg) => {
      const url = cfg.url ?? '';
      const method = (cfg.method ?? 'get').toLowerCase();
      const body = (typeof cfg.data === 'string' ? JSON.parse(cfg.data) : (cfg.data ?? {})) as Record<
        string,
        unknown
      >;

      const ok = (data: unknown, statusCode = 200) => ({
        status: statusCode,
        statusText: 'OK',
        headers: {},
        config: cfg,
        data: { success: true, data, timestamp: new Date().toISOString() },
      });

      if (url === '/api/departments') {
        return ok([{ id: 1, name: 'Computer Engineering', code: 'COMP' }]);
      }
      if (url === '/api/users/me') {
        return ok({
          userId: 10,
          fullName: 'Riya Sharma',
          prnNumber: 'PRN2026101',
          departmentId: 1,
          departmentCode: 'COMP',
          yearOfStudy: 2,
          division: 'A',
          skillsKnownSummary: ['React'],
          skillsWantedSummary: ['Java'],
          languages: ['English'],
          onboardingCompleted: true,
          profileCompleteness: 90,
          reliabilityScore: 5.0,
        });
      }
      if (url === '/api/sessions/me' && method === 'get') {
        return ok([state.detail.session]);
      }
      if (url === '/api/reviews/pending' && method === 'get') {
        return ok([]);
      }
      if (url === '/api/sessions/91' && method === 'get') {
        return ok(state.detail);
      }
      if (url === '/api/sessions/91/notes' && method === 'get') {
        return ok(state.notes);
      }
      if (url === '/api/sessions/91/join-token' && method === 'get') {
        state.detail = {
          ...state.detail,
          session: { ...state.detail.session, status: 'LIVE' },
          participants: state.detail.participants.map((p) =>
            p.userId === 10 ? { ...p, firstJoinAt: new Date().toISOString() } : p,
          ),
        };
        return ok({
          sessionId: 91,
          provider: 'JITSI',
          domain: 'meet.jit.si',
          roomName: 'EduChainSession-B55-abc123',
          jwt: null,
          moderator: false,
          sessionMode: 'PEER_1ON1',
          expiresAt: new Date(Date.now() + 3_600_000).toISOString(),
        });
      }
      if (url === '/api/sessions/91/heartbeat' && method === 'post') {
        state.heartbeatCount += 1;
        state.detail = {
          ...state.detail,
          session: { ...state.detail.session, effectiveMinutes: state.heartbeatCount },
        };
        return ok(state.detail);
      }
      if (url === '/api/sessions/91/notes' && method === 'post') {
        const created: SessionNoteDto = {
          id: state.notes.length + 1,
          sessionId: 91,
          authorId: 10,
          authorName: 'Riya Sharma',
          content: String(body.content ?? ''),
          visibility: (body.visibility as 'BOTH' | 'PRIVATE') ?? 'BOTH',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
        };
        state.notes = [...state.notes, created];
        return ok(created, 201);
      }
      if (url === '/api/sessions/91/confirm' && method === 'post') {
        state.detail = {
          ...state.detail,
          session: { ...state.detail.session, status: 'AWAITING_CONFIRMATION' },
          participants: state.detail.participants.map((p) =>
            p.userId === 10 ? { ...p, confirmedAt: new Date().toISOString() } : p,
          ),
        };
        return ok(state.detail);
      }
      if (url === '/api/sessions/91/safety-report' && method === 'post') {
        state.safetyReportsCount += 1;
        state.detail = {
          ...state.detail,
          session: {
            ...state.detail.session,
            safetyFlagged: true,
            status: 'DISPUTED',
            disputeReason: '[SAFETY_REPORT] HARASSMENT',
          },
        };
        return ok(
          {
            id: 401,
            sessionId: 91,
            reporterId: 10,
            reportedUserId: 22,
            category: body.category,
            severity: body.severity,
            description: body.description,
            endSessionImmediately: Boolean(body.endSessionImmediately),
            createdAt: new Date().toISOString(),
          },
          201,
        );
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
  }, [apiClient, isAuthenticated, setSession]);

  return isAuthenticated ? <>{children}</> : <div>Loading...</div>;
};

function renderSessionRoute(initialPath: string, state: SessionMockState) {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <SessionTestBootstrap state={state}>
              <Routes>
                <Route element={<ProtectedProfileLayout portal="student" />}>
                  <Route path="/sessions" element={<SessionsHubPage portalName="Student Portal" />} />
                  <Route path="/sessions/:id" element={<SessionRoomPage portalName="Student Portal" />} />
                </Route>
              </Routes>
            </SessionTestBootstrap>
          </AuthProvider>
        </MemoryRouter>
      </ToastProvider>
    </ThemeProvider>,
  );
}

describe('Phase 5C SessionsHubPage & SessionRoomPage', () => {
  it('lists scheduled rooms on SessionsHubPage with classroom navigation', async () => {
    const state = makeInitialState();
    renderSessionRoute('/sessions', state);

    expect(await screen.findByText(/EduChainSession-B55-abc123/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Enter Classroom/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Report Misconduct/i })).toBeInTheDocument();
  });

  it('embeds Jitsi iframe, adds notes, confirms completion, and locks room on urgent safety report', async () => {
    const state = makeInitialState();
    renderSessionRoute('/sessions/91', state);

    expect(await screen.findByText('Cover Spring Data JPA locking & Flyway')).toBeInTheDocument();
    expect(screen.getByText('Clone repository before we walk through tests.')).toBeInTheDocument();

    // Join live classroom
    fireEvent.click(screen.getByRole('button', { name: /Join Live Classroom/i }));
    const iframe = await screen.findByTitle('EduChain Live Classroom');
    expect(iframe).toHaveAttribute(
      'src',
      'https://meet.jit.si/EduChainSession-B55-abc123#config.prejoinPageEnabled=false',
    );
    expect(screen.getByText('30s Heartbeat Active')).toBeInTheDocument();

    // Add a private takeaway note
    fireEvent.click(screen.getByRole('button', { name: 'Private' }));
    fireEvent.change(screen.getByLabelText('Add Takeaway or Action Item'), {
      target: { value: 'Practice pessimistic lock ordering.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save Note' }));
    expect(await screen.findByText('Practice pessimistic lock ordering.')).toBeInTheDocument();

    // Confirm completion -> AWAITING_CONFIRMATION
    fireEvent.click(screen.getByRole('button', { name: /Confirm Completion/i }));
    await waitFor(() => expect(state.detail.session.status).toBe('AWAITING_CONFIRMATION'));

    // Submit urgent harassment report -> freezes room & shows lock banner
    fireEvent.click(screen.getByRole('button', { name: /Report Misconduct \/ Harassment/i }));
    fireEvent.change(screen.getByLabelText('What Happened?'), {
      target: { value: 'Used unacceptable remarks while screen sharing.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Submit Urgent Safety Report' }));

    await waitFor(() => expect(state.safetyReportsCount).toBe(1));
    expect(await screen.findByText(/Room Locked Due to Safety Incident/i)).toBeInTheDocument();
    expect(screen.queryByTitle('EduChain Live Classroom')).not.toBeInTheDocument();
  });
});
