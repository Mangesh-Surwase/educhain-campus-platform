import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import type { ExchangeRequestDetailDto, ExchangeRequestDto } from '@educhain/api-client';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { RequestsHubPage } from '../screens/RequestsHubPage';
import { SkillDetailPage } from '../screens/SkillDetailPage';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

interface ExchangeMockState {
  receivedDetail: ExchangeRequestDetailDto;
  sentDetail: ExchangeRequestDetailDto;
  createdCount: number;
  acceptedBookingId: number | null;
}

function makeInitialState(): ExchangeMockState {
  const receivedReq: ExchangeRequestDto = {
    id: 701,
    requesterId: 33,
    requesterName: 'Kabir Verma',
    providerId: 10,
    providerName: 'Riya Sharma',
    offerId: 12,
    offerTitle: 'React TypeScript Testing Workshop',
    skillName: 'React',
    type: 'LEARN',
    message: 'Need help setting up Vitest mocks cleanly.',
    estimatedMinutes: 60,
    creditAmount: 7,
    prepLinks: ['https://github.com/kabir/ui-tests'],
    status: 'PENDING',
    expiresAt: '2026-12-12T10:00:00Z',
    createdAt: '2026-12-08T10:00:00Z',
    updatedAt: '2026-12-08T10:00:00Z',
  };

  const sentReq: ExchangeRequestDto = {
    id: 702,
    requesterId: 10,
    requesterName: 'Riya Sharma',
    providerId: 22,
    providerName: 'Vikram Senior',
    offerId: 12,
    offerTitle: 'Spring Boot Microservices',
    skillName: 'Java',
    type: 'LEARN',
    message: 'Want to review distributed transactions.',
    estimatedMinutes: 60,
    creditAmount: 8,
    prepLinks: [],
    status: 'ACCEPTED',
    expiresAt: '2026-12-12T10:00:00Z',
    acceptedAt: '2026-12-08T10:30:00Z',
    createdAt: '2026-12-08T09:00:00Z',
    updatedAt: '2026-12-08T10:30:00Z',
  };

  return {
    createdCount: 0,
    acceptedBookingId: null,
    receivedDetail: {
      request: receivedReq,
      history: [
        {
          id: 1,
          fromStatus: null,
          toStatus: 'PENDING',
          actorId: 33,
          reason: 'Initial request submitted',
          createdAt: '2026-12-08T10:00:00Z',
        },
      ],
      counterProposals: [],
      slotProposals: [],
    },
    sentDetail: {
      request: sentReq,
      history: [
        {
          id: 2,
          fromStatus: 'PENDING',
          toStatus: 'ACCEPTED',
          actorId: 22,
          reason: 'Accepted with slot proposal',
          createdAt: '2026-12-08T10:30:00Z',
        },
      ],
      counterProposals: [],
      slotProposals: [
        {
          id: 801,
          requestId: 702,
          proposerId: 22,
          startAt: '2026-12-11T11:30:00Z',
          endAt: '2026-12-11T12:30:00Z',
          mode: 'ONLINE',
          status: 'PROPOSED',
          createdAt: '2026-12-08T10:30:00Z',
        },
      ],
    },
  };
}

const ExchangeTestBootstrap: React.FC<{ state: ExchangeMockState; children: React.ReactNode }> = ({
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

      const ok = (data: unknown, meta?: unknown) => ({
        status: 200,
        statusText: 'OK',
        headers: {},
        config: cfg,
        data: { success: true, data, meta, timestamp: new Date().toISOString() },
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
      if (url === '/api/skills/offers/12' && method === 'get') {
        return ok({
          offer: {
            id: 12,
            ownerId: 22,
            skillId: 1,
            skillName: 'Java',
            categoryId: 1,
            categoryName: 'Programming',
            title: 'Spring Boot Microservices',
            description: 'Deep dive into Spring Boot & REST APIs.',
            level: 'ADVANCED',
            mode: 'ONLINE',
            creditRatePerHour: 8,
            sessionLengthOptions: [30, 45, 60],
            status: 'ACTIVE',
            avgRating: 4.9,
            sessionsCount: 15,
            likesCount: 2,
            commentsCount: 0,
            tags: ['spring'],
            createdAt: '2026-12-01T10:00:00Z',
            updatedAt: '2026-12-01T10:00:00Z',
          },
          teacher: {
            userId: 22,
            fullName: 'Vikram Senior',
            departmentCode: 'COMP',
            yearOfStudy: 4,
            reliabilityScore: 5.0,
          },
          media: [],
          proofs: [],
          comments: [],
          likedByMe: false,
          bookmarkedByMe: false,
          verificationStatus: 'VERIFIED',
        });
      }
      if (url === '/api/schedule/free-slots' && method === 'get') {
        return ok([
          {
            startAt: '2026-12-11T11:30:00Z',
            endAt: '2026-12-11T12:30:00Z',
            mode: 'ONLINE',
            istDate: '2026-12-11',
            istStartTime: '17:00',
            istEndTime: '18:00',
          },
        ]);
      }
      if (url === '/api/exchanges' && method === 'post') {
        state.createdCount += 1;
        return ok({
          id: 799,
          requesterId: 10,
          requesterName: 'Riya Sharma',
          providerId: 22,
          providerName: 'Vikram Senior',
          offerId: 12,
          offerTitle: 'Spring Boot Microservices',
          skillName: 'Java',
          type: body.type ?? 'LEARN',
          message: body.message ?? '',
          estimatedMinutes: body.estimatedMinutes ?? 45,
          creditAmount: body.type === 'SWAP' ? 0 : 6,
          prepLinks: [],
          status: 'PENDING',
          createdAt: '2026-12-08T11:00:00Z',
          updatedAt: '2026-12-08T11:00:00Z',
        });
      }
      if (url === '/api/exchanges' && method === 'get') {
        const role = (cfg.params as { role?: string } | undefined)?.role ?? 'received';
        const items = role === 'sent' ? [state.sentDetail.request] : [state.receivedDetail.request];
        return ok(items, { page: 0, size: 30, totalElements: items.length, totalPages: 1 });
      }
      if (url === '/api/exchanges/701' && method === 'get') {
        return ok(state.receivedDetail);
      }
      if (url === '/api/exchanges/702' && method === 'get') {
        return ok(state.sentDetail);
      }
      if (url === '/api/exchanges/701/counter' && method === 'post') {
        state.receivedDetail = {
          ...state.receivedDetail,
          counterProposals: [
            {
              id: 11,
              proposerId: 10,
              proposedMinutes: Number(body.proposedMinutes ?? 90),
              proposedCredit: 10.5,
              note: String(body.note ?? ''),
              status: 'PENDING',
              createdAt: '2026-12-08T11:10:00Z',
            },
          ],
        };
        return ok(state.receivedDetail);
      }
      if (url === '/api/exchanges/701/accept' && method === 'post') {
        state.receivedDetail = {
          ...state.receivedDetail,
          request: { ...state.receivedDetail.request, status: 'ACCEPTED' },
          slotProposals: [
            {
              id: 901,
              requestId: 701,
              proposerId: 10,
              startAt: '2026-12-11T11:30:00Z',
              endAt: '2026-12-11T12:30:00Z',
              mode: 'ONLINE',
              status: 'PROPOSED',
              createdAt: '2026-12-08T11:15:00Z',
            },
          ],
        };
        return ok(state.receivedDetail);
      }
      if (url === '/api/schedule/proposals/801/accept' && method === 'post') {
        state.acceptedBookingId = 55;
        state.sentDetail = {
          ...state.sentDetail,
          request: { ...state.sentDetail.request, status: 'SCHEDULED' },
          slotProposals: state.sentDetail.slotProposals.map((s) =>
            s.id === 801 ? { ...s, status: 'ACCEPTED' } : s,
          ),
        };
        return ok({
          id: 55,
          requestId: 702,
          teacherId: 22,
          teacherName: 'Vikram Senior',
          learnerId: 10,
          learnerName: 'Riya Sharma',
          offerTitle: 'Spring Boot Microservices',
          skillName: 'Java',
          startAt: '2026-12-11T11:30:00Z',
          endAt: '2026-12-11T12:30:00Z',
          mode: 'ONLINE',
          meetingType: 'ONE_ON_ONE',
          status: 'CONFIRMED',
          rescheduleCount: 0,
          createdAt: '2026-12-08T11:20:00Z',
          updatedAt: '2026-12-08T11:20:00Z',
        });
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

function renderExchangeRoute(initialPath: string, state: ExchangeMockState) {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <ExchangeTestBootstrap state={state}>
              <Routes>
                <Route element={<ProtectedProfileLayout portal="student" />}>
                  <Route path="/skills/:id" element={<SkillDetailPage portalName="Student Portal" />} />
                  <Route path="/requests" element={<RequestsHubPage portalName="Student Portal" />} />
                </Route>
              </Routes>
            </ExchangeTestBootstrap>
          </AuthProvider>
        </MemoryRouter>
      </ToastProvider>
    </ThemeProvider>,
  );
}

describe('Phase 4C Request Skill & Requests Hub UI', () => {
  it('opens RequestSkillModal from SkillDetailPage with live IST slots and credit estimate', async () => {
    const state = makeInitialState();
    renderExchangeRoute('/skills/12', state);

    const requestBtn = await screen.findByRole('button', { name: /Request Skill/i });
    fireEvent.click(requestBtn);

    expect(await screen.findByText(/Request Session: Spring Boot Microservices/i)).toBeInTheDocument();
    expect(await screen.findByText(/17:00–18:00 IST/i)).toBeInTheDocument();

    // Switch duration to 45 min -> 8 cr/hr * 0.75 = 6.00 credits
    fireEvent.click(screen.getByRole('button', { name: '45 min' }));
    expect(screen.getByTestId('credit-estimate-pill')).toHaveTextContent('6.00 credits');

    // Toggle SWAP -> 0.00 credits (Swap), then back to LEARN
    fireEvent.click(screen.getByRole('button', { name: /Skill Swap/i }));
    expect(screen.getByTestId('credit-estimate-pill')).toHaveTextContent('0.00 credits (Swap)');
    fireEvent.click(screen.getByRole('button', { name: /Learn with Credits/i }));

    fireEvent.change(screen.getByLabelText('Introduction & Learning Goal'), {
      target: { value: 'Need hands-on walkthrough of Spring Boot REST architecture.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Send Exchange Request' }));

    await waitFor(() => expect(state.createdCount).toBe(1));
    expect(await screen.findByText(/Request #799/i)).toBeInTheDocument();
  });

  it('supports counter-propose, accept with IST slots, and requester slot confirmation on RequestsHubPage', async () => {
    const state = makeInitialState();
    renderExchangeRoute('/requests', state);

    expect(await screen.findByText(/Need help setting up Vitest mocks cleanly/i)).toBeInTheDocument();

    // Counter-propose 90 min on received request #701
    fireEvent.click(screen.getByRole('button', { name: 'Counter-Propose' }));
    fireEvent.change(screen.getByLabelText('Proposed Duration'), { target: { value: '90' } });
    fireEvent.change(screen.getByLabelText('Note for Learner (Optional)'), {
      target: { value: 'Need 90 min to cover Vitest async patterns' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Send Counter-Proposal' }));

    expect(await screen.findByText(/90 min/i)).toBeInTheDocument();

    // Accept & propose free IST slot
    fireEvent.click(screen.getByRole('button', { name: 'Accept & Propose Slots' }));
    const slotBtn = await screen.findByRole('button', { name: /17:00–18:00 IST/i });
    fireEvent.click(slotBtn);
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Acceptance' }));

    await waitFor(() => expect(state.receivedDetail.request.status).toBe('ACCEPTED'));

    // Switch to Sent tab and confirm provider's proposed slot
    fireEvent.click(screen.getByRole('button', { name: 'Sent' }));
    const confirmSlotBtn = await screen.findByRole('button', { name: 'Confirm Slot' });
    fireEvent.click(confirmSlotBtn);

    await waitFor(() => expect(state.acceptedBookingId).toBe(55));
    expect(state.sentDetail.request.status).toBe('SCHEDULED');
  });
});
