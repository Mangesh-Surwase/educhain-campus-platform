import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import type {
  PendingReviewItemDto,
  ReviewDto,
  SessionDto,
  UserReviewsPageDto,
} from '@educhain/api-client';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { SessionsHubPage } from '../screens/SessionsHubPage';
import { ShowcaseProfilePage } from '../screens/ShowcaseProfilePage';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

interface ReviewMockState {
  pending: PendingReviewItemDto[];
  sessions: SessionDto[];
  userReviews: UserReviewsPageDto;
  submittedReviewsCount: number;
  editedReviewsCount: number;
}

function makeInitialState(): ReviewMockState {
  const futureEditLimit = new Date(Date.now() + 12 * 3_600_000).toISOString();
  return {
    submittedReviewsCount: 0,
    editedReviewsCount: 0,
    pending: [
      {
        sessionId: 91,
        revieweeId: 22,
        revieweeName: 'Vikram Senior',
        roleOfReviewee: 'TEACHER',
        scheduledStart: '2026-12-08T12:00:00Z',
        actualEnd: '2026-12-08T13:00:00Z',
        effectiveMinutes: 60,
        status: 'COMPLETED',
      },
    ],
    sessions: [
      {
        id: 91,
        bookingId: 55,
        requestId: 702,
        teacherId: 22,
        teacherName: 'Vikram Senior',
        learnerId: 10,
        learnerName: 'Riya Sharma',
        roomName: 'EduChainSession-B55-abc123',
        scheduledStart: '2026-12-08T12:00:00Z',
        scheduledEnd: '2026-12-08T13:00:00Z',
        actualStart: '2026-12-08T12:00:00Z',
        actualEnd: '2026-12-08T13:00:00Z',
        effectiveMinutes: 60,
        status: 'COMPLETED',
        noShowUserId: null,
        provider: 'JITSI',
        sessionMode: 'PEER_1ON1',
        maxParticipants: 2,
        safetyFlagged: false,
        agenda: 'Spring Boot Review',
        prepLinks: [],
        disputeReason: null,
        createdAt: '2026-12-08T10:00:00Z',
        updatedAt: '2026-12-08T13:00:00Z',
      },
    ],
    userReviews: {
      reputation: {
        userId: 22,
        ratingCount: 1,
        ratingSum: 4,
        bayesianScore: 4.0,
        completedSessions: 5,
        noShows: 0,
        reliability: 100,
        updatedAt: '2026-12-08T13:00:00Z',
      },
      reviews: [
        {
          id: 301,
          sessionId: 88,
          reviewerId: 10,
          reviewerName: 'Riya Sharma',
          revieweeId: 22,
          revieweeName: 'Vikram Senior',
          roleOfReviewee: 'TEACHER',
          rating: 4,
          comment: 'Very clear explanation of JPA transactions.',
          tags: ['Clear Explanations'],
          isPublic: true,
          status: 'VISIBLE',
          editedUntil: futureEditLimit,
          createdAt: '2026-12-08T13:05:00Z',
          updatedAt: '2026-12-08T13:05:00Z',
        },
      ],
    },
  };
}

const ReviewTestBootstrap: React.FC<{ state: ReviewMockState; children: React.ReactNode }> = ({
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

      const ok = (data: unknown, meta?: unknown, statusCode = 200) => ({
        status: statusCode,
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
      if (url === '/api/sessions/me' && method === 'get') {
        return ok(state.sessions);
      }
      if (url === '/api/reviews/pending' && method === 'get') {
        return ok(state.pending);
      }
      if (url === '/api/reviews' && method === 'post') {
        state.submittedReviewsCount += 1;
        const created: ReviewDto = {
          id: 399,
          sessionId: Number(body.sessionId),
          reviewerId: 10,
          reviewerName: 'Riya Sharma',
          revieweeId: 22,
          revieweeName: 'Vikram Senior',
          roleOfReviewee: 'TEACHER',
          rating: Number(body.rating ?? 5),
          comment: String(body.comment ?? ''),
          tags: Array.isArray(body.tags) ? (body.tags as string[]) : [],
          isPublic: true,
          status: 'VISIBLE',
          editedUntil: new Date(Date.now() + 24 * 3_600_000).toISOString(),
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
        };
        state.pending = [];
        return ok(created, undefined, 201);
      }
      if (url === '/api/users/22/showcase' && method === 'get') {
        return ok({
          profile: {
            userId: 22,
            fullName: 'Vikram Senior',
            departmentCode: 'COMP',
            yearOfStudy: 4,
            skillsKnownSummary: ['Java', 'Spring Boot'],
            skillsWantedSummary: ['Go'],
            languages: ['English'],
            onboardingCompleted: true,
            profileCompleteness: 95,
            reliabilityScore: 4.9,
          },
          achievements: [],
        });
      }
      if (url === '/api/reviews/users/22' && method === 'get') {
        return ok(state.userReviews, { page: 0, size: 10, totalElements: 1, totalPages: 1 });
      }
      if (url === '/api/reviews/301' && method === 'put') {
        state.editedReviewsCount += 1;
        state.userReviews = {
          ...state.userReviews,
          reputation: { ...state.userReviews.reputation, ratingSum: 5, bayesianScore: 4.17 },
          reviews: state.userReviews.reviews.map((r) =>
            r.id === 301
              ? {
                  ...r,
                  rating: Number(body.rating ?? 5),
                  comment: String(body.comment ?? r.comment),
                }
              : r,
          ),
        };
        return ok(state.userReviews.reviews[0]);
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

function renderWithRouter(initialPath: string, state: ReviewMockState) {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <ReviewTestBootstrap state={state}>
              <Routes>
                <Route element={<ProtectedProfileLayout portal="student" />}>
                  <Route path="/sessions" element={<SessionsHubPage portalName="Student Portal" />} />
                  <Route path="/u/:id" element={<ShowcaseProfilePage portalName="Student Portal" />} />
                </Route>
              </Routes>
            </ReviewTestBootstrap>
          </AuthProvider>
        </MemoryRouter>
      </ToastProvider>
    </ThemeProvider>,
  );
}

describe('Phase 5D Reviews & Peer Reputation UI', () => {
  it('submits a 5-star review with tags from PendingReviewsSection on SessionsHubPage', async () => {
    const state = makeInitialState();
    renderWithRouter('/sessions', state);

    expect(await screen.findByText(/Share Post-Session Feedback \(1\)/i)).toBeInTheDocument();

    const rateBtns = screen.getAllByRole('button', { name: /Rate Session/i });
    fireEvent.click(rateBtns[0]);

    expect(await screen.findByText(/Rate Session with Vikram Senior/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Rate 5 stars' }));
    fireEvent.click(screen.getByRole('button', { name: 'Clear Explanations' }));
    fireEvent.change(screen.getByLabelText('Written Feedback (Optional)'), {
      target: { value: 'Awesome architecture walkthrough!' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Submit Review' }));

    await waitFor(() => expect(state.submittedReviewsCount).toBe(1));
    await waitFor(() =>
      expect(screen.queryByText(/Share Post-Session Feedback/i)).not.toBeInTheDocument(),
    );
  });

  it('displays Bayesian reputation on ShowcaseProfilePage and supports 24h review editing', async () => {
    const state = makeInitialState();
    renderWithRouter('/u/22', state);

    expect(await screen.findByText('Peer Reviews & Bayesian Reputation')).toBeInTheDocument();
    expect(screen.getByText('Very clear explanation of JPA transactions.')).toBeInTheDocument();
    expect(screen.getByText(/4\.00 ★ \(1 reviews\)/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Edit Review/i }));
    fireEvent.click(await screen.findByRole('button', { name: 'Rate 5 stars' }));
    fireEvent.change(screen.getByLabelText('Written Feedback (Optional)'), {
      target: { value: 'Updated: crystal clear JPA isolation walkthrough!' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save Updated Review' }));

    await waitFor(() => expect(state.editedReviewsCount).toBe(1));
    expect(
      await screen.findByText('Updated: crystal clear JPA isolation walkthrough!'),
    ).toBeInTheDocument();
    expect(screen.getByText(/4\.17 ★ \(1 reviews\)/i)).toBeInTheDocument();
  });
});
