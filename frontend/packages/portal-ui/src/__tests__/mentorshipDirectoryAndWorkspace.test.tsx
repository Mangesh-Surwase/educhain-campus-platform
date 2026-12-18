import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import { RealtimeProvider } from '@educhain/realtime';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { ProfileProvider } from '../ProfileContext';
import { MentorDirectoryPage } from '../screens/MentorDirectoryPage';
import { MentorshipsWorkspacePage } from '../screens/MentorshipsWorkspacePage';
import { MentorImpactPage } from '../screens/MentorImpactPage';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string, roles: string[]): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '25', aud, roles, exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

const MockAuthBootstrap: React.FC<{
  portal: 'student' | 'mentor';
  roles: string[];
  children: React.ReactNode;
}> = ({ portal, roles, children }) => {
  const { apiClient, setSession, isAuthenticated } = useAuth();

  useEffect(() => {
    let requestsCreated = 0;
    const checkIns = [
      {
        id: 1,
        mentorshipId: 71,
        authorId: 25,
        weekNo: 1,
        mood: 4,
        progressText: 'Completed Arrays & HashMap practice set',
        blockers: null,
        mentorFeedback: 'Great pace! Focus on trees next.',
        createdAt: '2026-12-10T10:00:00Z',
      },
    ];
    const notes: Array<Record<string, unknown>> = [];
    let profileHeadline = 'Final-Year CSE · Backend & System Design Mentor';

    apiClient.defaults.adapter = async (cfg) => {
      const url = cfg.url ?? '';
      const method = (cfg.method ?? 'get').toLowerCase();

      if (url === '/api/mentorship/mentors' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: [
              {
                userId: 99,
                fullName: 'Aditya Deshmukh',
                departmentCode: 'CSE',
                yearOfStudy: 4,
                headline: profileHeadline,
                expertiseAreas: ['Java', 'Spring Boot', 'System Design'],
                mentoringStyle: 'Mock interviews + code reviews',
                languages: ['English', 'Hindi'],
                maxActiveMentees: 5,
                activeMenteesCount: 2,
                acceptingMentees: true,
                mentorPoints: 340,
                totalHours: 18,
                rating: 4.9,
                verificationsCompleted: 6,
                broadcastsHosted: 3,
                updatedAt: '2026-12-15T10:00:00Z',
              },
            ],
          },
        };
      }

      if (url === '/api/mentorship/requests' && method === 'post') {
        requestsCreated += 1;
        const body = typeof cfg.data === 'string' ? JSON.parse(cfg.data) : cfg.data;
        return {
          status: 201,
          statusText: 'Created',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              id: 50 + requestsCreated,
              mentorId: body.mentorId,
              mentorName: 'Aditya Deshmukh',
              menteeId: 25,
              menteeName: 'Sneha Kulkarni',
              goalTitle: body.goalTitle,
              goalDescription: body.goalDescription,
              status: 'PENDING',
              createdAt: '2026-12-15T10:00:00Z',
            },
          },
        };
      }

      if (url === '/api/mentorship/mentorships/me' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: [
              {
                id: 71,
                mentorId: 99,
                mentorName: 'Aditya Deshmukh',
                menteeId: 25,
                menteeName: 'Sneha Kulkarni',
                status: 'ACTIVE',
                startedAt: '2026-12-01T10:00:00Z',
              },
            ],
          },
        };
      }

      if (url === '/api/mentorship/requests/outgoing' && method === 'get') {
        return { status: 200, statusText: 'OK', headers: {}, config: cfg, data: { success: true, data: [] } };
      }

      if (url === '/api/mentorship/requests/incoming' && method === 'get') {
        return { status: 200, statusText: 'OK', headers: {}, config: cfg, data: { success: true, data: [] } };
      }

      if (url === '/api/mentorship/mentorships/71' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              mentorship: {
                id: 71,
                mentorId: 99,
                mentorName: 'Aditya Deshmukh',
                menteeId: 25,
                menteeName: 'Sneha Kulkarni',
                status: 'ACTIVE',
                startedAt: '2026-12-01T10:00:00Z',
              },
              goals: [
                {
                  id: 301,
                  mentorshipId: 71,
                  title: 'Crack Backend SWE Internships',
                  description: 'Master DSA + Spring Boot',
                  status: 'IN_PROGRESS',
                  createdAt: '2026-12-01T10:00:00Z',
                  milestones: [
                    {
                      id: 401,
                      goalId: 301,
                      title: 'Finish 30 graph problems',
                      completedAt: null,
                      createdAt: '2026-12-01T10:00:00Z',
                    },
                  ],
                },
              ],
              checkIns,
              actionItems: [
                {
                  id: 501,
                  mentorshipId: 71,
                  title: 'Submit REST API mini-project',
                  assignedTo: 25,
                  status: 'OPEN',
                  createdAt: '2026-12-01T10:00:00Z',
                },
              ],
              notes,
            },
          },
        };
      }

      if (url === '/api/mentorship/mentorships/71/check-ins' && method === 'post') {
        const body = typeof cfg.data === 'string' ? JSON.parse(cfg.data) : cfg.data;
        const created = {
          id: 100 + checkIns.length,
          mentorshipId: 71,
          authorId: 25,
          ...body,
          createdAt: '2026-12-15T10:00:00Z',
        };
        checkIns.push(created);
        return { status: 201, statusText: 'Created', headers: {}, config: cfg, data: { success: true, data: created } };
      }

      if (url === '/api/mentorship/mentorships/71/notes' && method === 'post') {
        const body = typeof cfg.data === 'string' ? JSON.parse(cfg.data) : cfg.data;
        const created = {
          id: 200 + notes.length,
          mentorshipId: 71,
          authorId: 25,
          ...body,
          createdAt: '2026-12-15T10:00:00Z',
        };
        notes.push(created);
        return { status: 201, statusText: 'Created', headers: {}, config: cfg, data: { success: true, data: created } };
      }

      if (url === '/api/mentorship/mentors/me/impact' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              userId: 25,
              mentorPoints: 420,
              totalHours: 24,
              rating: 4.9,
              activeMenteesCount: 2,
              maxActiveMentees: 5,
              completedMentorshipsCount: 3,
              verificationsCompleted: 8,
              broadcastsHosted: 4,
            },
          },
        };
      }

      if (url === '/api/mentorship/mentors/25' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              userId: 25,
              fullName: 'Sneha Kulkarni',
              headline: profileHeadline,
              expertiseAreas: ['Java', 'Spring Boot'],
              mentoringStyle: 'Weekly project feedback',
              languages: ['English'],
              maxActiveMentees: 5,
              activeMenteesCount: 2,
              acceptingMentees: true,
              mentorPoints: 420,
              totalHours: 24,
              rating: 4.9,
              verificationsCompleted: 8,
              broadcastsHosted: 4,
              updatedAt: '2026-12-15T10:00:00Z',
            },
          },
        };
      }

      if (url === '/api/mentorship/mentors/me/profile' && method === 'put') {
        const body = typeof cfg.data === 'string' ? JSON.parse(cfg.data) : cfg.data;
        profileHeadline = body.headline;
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              userId: 25,
              fullName: 'Sneha Kulkarni',
              headline: profileHeadline,
              expertiseAreas: body.expertiseAreas,
              mentoringStyle: body.mentoringStyle,
              languages: body.languages ?? ['English'],
              maxActiveMentees: body.maxActiveMentees,
              activeMenteesCount: 2,
              acceptingMentees: body.acceptingMentees,
              mentorPoints: 420,
              totalHours: 24,
              rating: 4.9,
              verificationsCompleted: 8,
              broadcastsHosted: 4,
              updatedAt: '2026-12-15T10:00:00Z',
            },
          },
        };
      }

      return { status: 200, statusText: 'OK', headers: {}, config: cfg, data: { success: true, data: {} } };
    };

    setSession({
      accessToken: makeFakeJwt(portal, roles),
      expiresIn: 900,
      user: {
        id: 25,
        email: 'sneha@educhain.edu',
        fullName: 'Sneha Kulkarni',
        roles,
        primaryPortal: portal === 'mentor' ? 'MENTOR' : 'STUDENT',
        twoFactorEnabled: false,
      },
    });
  }, [apiClient, portal, roles, setSession]);

  if (!isAuthenticated) return null;
  return <>{children}</>;
};

describe('Phase 8E Mentor Directory, 1:1 Workspace & Mentor Impact UI', () => {
  it('browses approved mentors and submits a mentorship request goal brief', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
              <ProfileProvider>
                <MemoryRouter initialEntries={['/mentors']}>
                  <MockAuthBootstrap portal="student" roles={['STUDENT']}>
                    <Routes>
                      <Route path="/mentors" element={<MentorDirectoryPage portalName="Student Portal" />} />
                    </Routes>
                  </MockAuthBootstrap>
                </MemoryRouter>
              </ProfileProvider>
            </RealtimeProvider>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText('Aditya Deshmukh')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /request mentorship/i }));

    fireEvent.change(screen.getByPlaceholderText(/prepare for backend swe/i), {
      target: { value: 'Crack Backend Engineering Internships' },
    });
    fireEvent.change(screen.getByPlaceholderText(/share your current level/i), {
      target: { value: 'Need weekly system design & DSA code reviews before placements.' },
    });
    fireEvent.click(screen.getByRole('button', { name: /send request/i }));

    await waitFor(() => {
      expect(screen.getByText(/mentorship request sent/i)).toBeInTheDocument();
    });
  });

  it('renders 1:1 mentorship workspace, logs weekly check-in, and loads Mock Interview Rubric', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
              <ProfileProvider>
                <MemoryRouter initialEntries={['/mentorships/71']}>
                  <MockAuthBootstrap portal="student" roles={['STUDENT']}>
                    <Routes>
                      <Route
                        path="/mentorships/:id"
                        element={<MentorshipsWorkspacePage portalName="Student Portal" />}
                      />
                    </Routes>
                  </MockAuthBootstrap>
                </MemoryRouter>
              </ProfileProvider>
            </RealtimeProvider>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText('Crack Backend SWE Internships')).toBeInTheDocument();
    expect(screen.getByText('Finish 30 graph problems')).toBeInTheDocument();

    fireEvent.change(screen.getByPlaceholderText(/what progress did you make/i), {
      target: { value: 'Solved 15 graph BFS/DFS problems this week' },
    });
    fireEvent.click(screen.getByRole('button', { name: /log check-in/i }));

    expect(await screen.findByText('Week 2')).toBeInTheDocument();
    expect(screen.getByText('Solved 15 graph BFS/DFS problems this week')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /load mock interview rubric/i }));
    fireEvent.click(screen.getByRole('button', { name: /save note/i }));

    expect(await screen.findByText('MOCK_INTERVIEW_RUBRIC')).toBeInTheDocument();
    expect(screen.getByText(/Problem Solving & Algorithms/i)).toBeInTheDocument();
  });

  it('displays mentor impact metrics and updates mentor profile settings', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="mentor" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <RealtimeProvider wsBaseUrl="http://localhost:8080" disableSocket>
              <ProfileProvider>
                <MemoryRouter initialEntries={['/impact']}>
                  <MockAuthBootstrap portal="mentor" roles={['STUDENT', 'MENTOR']}>
                    <Routes>
                      <Route path="/impact" element={<MentorImpactPage portalName="Mentor / Senior Portal" />} />
                    </Routes>
                  </MockAuthBootstrap>
                </MemoryRouter>
              </ProfileProvider>
            </RealtimeProvider>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText('420')).toBeInTheDocument();
    expect(screen.getByText('2 / 5')).toBeInTheDocument();
    expect(screen.getByText('24h')).toBeInTheDocument();

    fireEvent.change(screen.getByPlaceholderText(/backend & system design mentor/i), {
      target: { value: 'Senior CSE · Distributed Systems & Placement Mentor' },
    });
    fireEvent.click(screen.getByRole('button', { name: /save mentor profile/i }));

    await waitFor(() => {
      expect(screen.getByText(/mentor profile updated/i)).toBeInTheDocument();
    });
  });
});
