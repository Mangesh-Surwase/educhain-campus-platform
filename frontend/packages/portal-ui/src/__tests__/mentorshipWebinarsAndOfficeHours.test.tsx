import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { BroadcastWebinarsPage } from '../screens/BroadcastWebinarsPage';
import { MentorApplicationPage } from '../screens/MentorApplicationPage';
import { MentorOfficeHoursPage } from '../screens/MentorOfficeHoursPage';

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
    let submittedApp: Record<string, unknown> | null = null;
    let registered = false;
    let booked = false;

    apiClient.defaults.adapter = async (cfg) => {
      const url = cfg.url ?? '';
      const method = (cfg.method ?? 'get').toLowerCase();

      if (url === '/api/mentorship/applications/me' && method === 'get') {
        if (!submittedApp) {
          return {
            status: 404,
            statusText: 'Not Found',
            headers: {},
            config: cfg,
            data: { success: false, error: { code: 'NOT_FOUND', message: 'No application' } },
          };
        }
        return { status: 200, statusText: 'OK', headers: {}, config: cfg, data: { success: true, data: submittedApp } };
      }

      if (url === '/api/mentorship/applications' && method === 'post') {
        const body = typeof cfg.data === 'string' ? JSON.parse(cfg.data) : cfg.data;
        submittedApp = {
          id: 1,
          userId: 25,
          applicantName: 'Sneha Kulkarni',
          ...body,
          proofFileIds: [],
          status: 'SUBMITTED',
          createdAt: '2026-12-15T10:00:00Z',
          updatedAt: '2026-12-15T10:00:00Z',
        };
        return { status: 201, statusText: 'Created', headers: {}, config: cfg, data: { success: true, data: submittedApp } };
      }

      if (url === '/api/mentorship/broadcasts' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: [
              {
                id: 11,
                hostId: 99,
                hostName: 'Aditya Deshmukh',
                title: 'How I Cracked TCS Digital & Live Q&A',
                topicCategory: 'PLACEMENT_EXPERIENCE',
                companyOrTag: 'TCS Digital',
                description: 'NQT coding patterns, interview rounds, and Q&A.',
                scheduledStart: '2026-12-20T12:00:00Z',
                durationMinutes: 60,
                maxCapacity: 100,
                registeredCount: registered ? 1 : 0,
                status: 'PUBLISHED',
                sessionId: 501,
                registeredByMe: registered,
                createdAt: '2026-12-15T10:00:00Z',
              },
            ],
          },
        };
      }

      if (url === '/api/mentorship/broadcasts/11/register' && method === 'post') {
        registered = true;
        return {
          status: 201,
          statusText: 'Created',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              id: 30,
              broadcastId: 11,
              studentId: 25,
              studentName: 'Riya Sharma',
              questionPrompt: 'How many DSA mediums?',
              status: 'REGISTERED',
              registeredAt: '2026-12-15T10:05:00Z',
            },
          },
        };
      }

      if (url === '/api/mentorship/office-hours' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: [
              {
                id: 7,
                mentorId: 99,
                mentorName: 'Aditya Deshmukh',
                weekday: 'FRIDAY',
                specificDate: null,
                startTime: '17:00:00',
                endTime: '17:30:00',
                capacity: 2,
                bookedCount: booked ? 1 : 0,
                mode: 'ONLINE',
                topic: 'Resume & Backend Review',
                recurring: true,
                active: true,
                createdAt: '2026-12-15T10:00:00Z',
              },
            ],
          },
        };
      }

      if (url === '/api/mentorship/office-hours/bookings/me' && method === 'get') {
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: booked
              ? [
                  {
                    id: 71,
                    slotId: 7,
                    mentorId: 99,
                    mentorName: 'Aditya Deshmukh',
                    studentId: 25,
                    studentName: 'Riya Sharma',
                    bookingDate: '2026-12-18',
                    topicNote: 'Resume check',
                    status: 'BOOKED',
                    sessionId: 601,
                    createdAt: '2026-12-15T10:05:00Z',
                  },
                ]
              : [],
          },
        };
      }

      if (url === '/api/mentorship/office-hours/7/book' && method === 'post') {
        booked = true;
        return {
          status: 201,
          statusText: 'Created',
          headers: {},
          config: cfg,
          data: {
            success: true,
            data: {
              id: 71,
              slotId: 7,
              mentorId: 99,
              mentorName: 'Aditya Deshmukh',
              studentId: 25,
              studentName: 'Riya Sharma',
              bookingDate: '2026-12-18',
              topicNote: 'Resume check',
              status: 'BOOKED',
              sessionId: 601,
              createdAt: '2026-12-15T10:05:00Z',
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
        email: 'user25@college.edu.in',
        fullName: 'Riya Sharma',
        prnNumber: '22010101',
        departmentId: 1,
        yearOfStudy: 3,
        division: 'A',
        roles,
        primaryPortal: portal === 'mentor' ? 'MENTOR' : 'STUDENT',
        twoFactorEnabled: false,
      },
    });
  }, [apiClient, portal, roles, setSession]);

  if (!isAuthenticated) return null;
  return <>{children}</>;
};

describe('Phase 8D Mentorship Application, Webinars & Office Hours UI', () => {
  it('submits a mentor application and renders submitted status', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="mentor" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <MemoryRouter initialEntries={['/apply']}>
              <MockAuthBootstrap portal="mentor" roles={['STUDENT']}>
                <Routes>
                  <Route path="/apply" element={<MentorApplicationPage />} />
                </Routes>
              </MockAuthBootstrap>
            </MemoryRouter>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    await screen.findByText('Apply to Become a Campus Mentor');
    const designationInput = await screen.findByPlaceholderText(/Final Year CSE/i);
    fireEvent.change(designationInput, {
      target: { value: 'Final Year CSE • Placed at TCS Digital' },
    });
    fireEvent.change(screen.getByPlaceholderText(/DSA, System Design/i), {
      target: { value: 'DSA, Java, Spring Boot' },
    });
    fireEvent.change(screen.getByPlaceholderText(/Hackathon wins/i), {
      target: { value: 'Winner of Smart India Hackathon 2025' },
    });
    fireEvent.change(screen.getByPlaceholderText(/Share the topics/i), {
      target: { value: 'I want to mentor juniors for placements and backend architecture.' },
    });

    fireEvent.click(screen.getByRole('button', { name: /Submit Mentor Application/i }));

    await waitFor(() => {
      expect(screen.getAllByText('SUBMITTED').length).toBeGreaterThan(0);
    });
  });

  it('registers for a broadcast webinar and shows Join Live Broadcast button', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <MemoryRouter initialEntries={['/webinars']}>
              <MockAuthBootstrap portal="student" roles={['STUDENT']}>
                <Routes>
                  <Route path="/webinars" element={<BroadcastWebinarsPage />} />
                </Routes>
              </MockAuthBootstrap>
            </MemoryRouter>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    await screen.findByText('How I Cracked TCS Digital & Live Q&A');
    fireEvent.click(screen.getByRole('button', { name: /Reserve Seat/i }));
    await screen.findByText(/Confirm Registration/i);
    fireEvent.click(screen.getByRole('button', { name: /Confirm Registration/i }));

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Join Live Broadcast/i })).toBeInTheDocument();
    });
  });

  it('books a free office hour slot and displays it in My Booked Slots', async () => {
    render(
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <MemoryRouter initialEntries={['/office-hours']}>
              <MockAuthBootstrap portal="student" roles={['STUDENT']}>
                <Routes>
                  <Route path="/office-hours" element={<MentorOfficeHoursPage />} />
                </Routes>
              </MockAuthBootstrap>
            </MemoryRouter>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>,
    );

    await screen.findByText('Resume & Backend Review');
    fireEvent.click(screen.getByRole('button', { name: /Book Office Hour/i }));
    await screen.findByRole('button', { name: /Confirm Free Booking/i });
    fireEvent.click(screen.getByRole('button', { name: /Confirm Free Booking/i }));

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Open Session Room/i })).toBeInTheDocument();
    });
  });
});
