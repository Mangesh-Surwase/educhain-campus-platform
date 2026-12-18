import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import type { BookingDto } from '@educhain/api-client';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { ScheduleCalendarPage } from '../screens/ScheduleCalendarPage';

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

interface ScheduleMockState {
  bookings: BookingDto[];
  icsDownloadedIds: number[];
  rescheduleCalled: number;
  cancelCalled: number;
}

function makeInitialState(): ScheduleMockState {
  const futureFarStart = new Date(Date.now() + 48 * 3_600_000).toISOString();
  const futureFarEnd = new Date(Date.now() + 49 * 3_600_000).toISOString();
  const futureSoonStart = new Date(Date.now() + 45 * 60_000).toISOString();
  const futureSoonEnd = new Date(Date.now() + 105 * 60_000).toISOString();

  return {
    icsDownloadedIds: [],
    rescheduleCalled: 0,
    cancelCalled: 0,
    bookings: [
      {
        id: 55,
        requestId: 702,
        teacherId: 22,
        teacherName: 'Vikram Senior',
        learnerId: 10,
        learnerName: 'Riya Sharma',
        offerTitle: 'Spring Boot Microservices',
        skillName: 'Java',
        startAt: futureFarStart,
        endAt: futureFarEnd,
        mode: 'ONLINE',
        meetingType: 'ONE_ON_ONE',
        status: 'CONFIRMED',
        rescheduleCount: 0,
        agenda: 'Distributed locks & Saga pattern',
        createdAt: '2026-12-08T10:00:00Z',
        updatedAt: '2026-12-08T10:00:00Z',
      },
      {
        id: 56,
        requestId: 703,
        teacherId: 10,
        teacherName: 'Riya Sharma',
        learnerId: 33,
        learnerName: 'Kabir Verma',
        offerTitle: 'React TypeScript Testing Workshop',
        skillName: 'React',
        startAt: futureSoonStart,
        endAt: futureSoonEnd,
        mode: 'ONLINE',
        meetingType: 'ONE_ON_ONE',
        status: 'CONFIRMED',
        rescheduleCount: 2,
        createdAt: '2026-12-08T09:00:00Z',
        updatedAt: '2026-12-08T09:00:00Z',
      },
    ],
  };
}

const ScheduleTestBootstrap: React.FC<{ state: ScheduleMockState; children: React.ReactNode }> = ({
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

      const ok = (data: unknown) => ({
        status: 200,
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
      if (url === '/api/schedule/bookings/me' && method === 'get') {
        return ok(state.bookings);
      }
      if (url === '/api/schedule/free-slots' && method === 'get') {
        const nextStart = new Date(Date.now() + 72 * 3_600_000).toISOString();
        const nextEnd = new Date(Date.now() + 73 * 3_600_000).toISOString();
        return ok([
          {
            startAt: nextStart,
            endAt: nextEnd,
            mode: 'ONLINE',
            istDate: '2026-12-12',
            istStartTime: '18:00',
            istEndTime: '19:00',
          },
        ]);
      }
      if (url === '/api/schedule/bookings/55/ics' && method === 'get') {
        state.icsDownloadedIds.push(55);
        return {
          status: 200,
          statusText: 'OK',
          headers: { 'content-type': 'text/calendar' },
          config: cfg,
          data: new Blob(['BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n'], { type: 'text/calendar' }),
        };
      }
      if (url === '/api/schedule/bookings/55/reschedule' && method === 'post') {
        state.rescheduleCalled += 1;
        state.bookings = state.bookings.map((b) =>
          b.id === 55
            ? {
                ...b,
                startAt: String(body.startAt ?? b.startAt),
                endAt: String(body.endAt ?? b.endAt),
                rescheduleCount: b.rescheduleCount + 1,
              }
            : b,
        );
        return ok(state.bookings.find((b) => b.id === 55));
      }
      if (url === '/api/schedule/bookings/56/cancel' && method === 'post') {
        state.cancelCalled += 1;
        state.bookings = state.bookings.map((b) =>
          b.id === 56 ? { ...b, status: 'CANCELLED' } : b,
        );
        return ok(state.bookings.find((b) => b.id === 56));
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

function renderSchedule(state: ScheduleMockState) {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <MemoryRouter initialEntries={['/schedule']}>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <ScheduleTestBootstrap state={state}>
              <Routes>
                <Route element={<ProtectedProfileLayout portal="student" />}>
                  <Route path="/schedule" element={<ScheduleCalendarPage portalName="Student Portal" />} />
                </Route>
              </Routes>
            </ScheduleTestBootstrap>
          </AuthProvider>
        </MemoryRouter>
      </ToastProvider>
    </ThemeProvider>,
  );
}

describe('Phase 4D ScheduleCalendarPage UI', () => {
  it('supports .ics calendar export, conflict-free reschedule, max reschedule guard, and <2h late-cancel warning', async () => {
    const state = makeInitialState();
    const createObjectUrlSpy = vi.fn(() => 'blob:mock-ics-url');
    const revokeObjectUrlSpy = vi.fn();
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    Object.defineProperty(window.URL, 'createObjectURL', {
      value: createObjectUrlSpy,
      writable: true,
    });
    Object.defineProperty(window.URL, 'revokeObjectURL', {
      value: revokeObjectUrlSpy,
      writable: true,
    });

    renderSchedule(state);

    expect(await screen.findByText('Spring Boot Microservices')).toBeInTheDocument();
    expect(screen.getByText('React TypeScript Testing Workshop')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Max Reschedules Reached' })).toBeDisabled();

    // 1. Trigger .ics export on booking #55 (+48h, rendered second chronologically after +45m #56)
    const downloadBtns = screen.getAllByRole('button', { name: /Download \.ics/i });
    fireEvent.click(downloadBtns[1]);
    await waitFor(() => expect(state.icsDownloadedIds).toEqual([55]));

    // 2. Reschedule booking #55 using a live IST slot
    fireEvent.click(screen.getByRole('button', { name: 'Reschedule' }));
    const slotOption = await screen.findByRole('button', { name: /18:00–19:00 IST/i });
    fireEvent.click(slotOption);
    fireEvent.change(screen.getByLabelText('Reason for Rescheduling (Optional)'), {
      target: { value: 'Moved to evening slot after lab' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Reschedule' }));

    await waitFor(() => expect(state.rescheduleCalled).toBe(1));
    expect(await screen.findAllByText(/1 of 2 reschedules used/i)).not.toHaveLength(0);

    // 3. Cancel booking #56 (< 2h away, rendered first chronologically) and verify late-cancel warning banner
    const cancelBtns = screen.getAllByRole('button', { name: 'Cancel' });
    fireEvent.click(cancelBtns[0]);
    expect(
      await screen.findByText(/Late Cancellation Notice \(< 2 hours before start\)/i),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Confirm Cancellation' }));
    await waitFor(() => expect(state.cancelCalled).toBe(1));
  }, 15_000);
});
