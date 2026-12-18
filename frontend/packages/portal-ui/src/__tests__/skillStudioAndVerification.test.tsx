import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { MySkillsPage } from '../screens/MySkillsPage';
import { VerificationQueuePage } from '../screens/VerificationQueuePage';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: 'student' | 'mentor'): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(
    JSON.stringify({
      sub: aud === 'mentor' ? '22' : '10',
      aud,
      roles: [aud.toUpperCase()],
      exp: 9999999999,
    }),
  );
  return `${header}.${payload}.sig`;
}

interface StudioMockState {
  offersCount: number;
  verifiedIds: number[];
}

const Bootstrap: React.FC<{
  portal: 'student' | 'mentor';
  state: StudioMockState;
  children: React.ReactNode;
}> = ({ portal, state, children }) => {
  const { apiClient, isAuthenticated, setSession } = useAuth();

  useEffect(() => {
    apiClient.defaults.adapter = async (cfg) => {
      const url = cfg.url ?? '';
      const method = (cfg.method ?? 'get').toLowerCase();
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
          userId: portal === 'mentor' ? 22 : 10,
          fullName: portal === 'mentor' ? 'Vikram Mentor' : 'Riya Sharma',
          prnNumber: portal === 'mentor' ? 'PRN202499' : 'PRN2026101',
          departmentId: 1,
          departmentCode: 'COMP',
          yearOfStudy: 4,
          division: 'A',
          skillsKnownSummary: ['Java'],
          skillsWantedSummary: ['React'],
          languages: ['English'],
          onboardingCompleted: true,
          profileCompleteness: 95,
          reliabilityScore: 5.0,
        });
      }
      if (url === '/api/skills/categories') {
        return ok([
          {
            id: 1,
            name: 'Programming',
            slug: 'programming',
            sortOrder: 1,
            skills: [{ id: 1, name: 'Java', slug: 'java', aliases: [] }],
          },
        ]);
      }
      if (url === '/api/skills/offers/me') {
        return ok([]);
      }
      if (url === '/api/skills/needs/me') {
        return ok([]);
      }
      if (url === '/api/skills/bookmarks') {
        return ok([]);
      }
      if (url === '/api/skills/offers' && method === 'post') {
        state.offersCount += 1;
        return ok({
          id: 41,
          ownerId: 10,
          skillId: 1,
          skillName: 'Java',
          categoryId: 1,
          categoryName: 'Programming',
          title: 'Core Java OOP & Collections',
          description: 'Learn collections, streams, generics, and exception handling.',
          level: 'INTERMEDIATE',
          mode: 'BOTH',
          creditRatePerHour: 6,
          sessionLengthOptions: [30, 60],
          status: 'ACTIVE',
          avgRating: 0,
          sessionsCount: 0,
          likesCount: 0,
          commentsCount: 0,
          tags: ['java'],
          createdAt: '2026-12-05T06:00:00Z',
          updatedAt: '2026-12-05T06:00:00Z',
        });
      }
      if (url === '/api/skills/offers/41' && method === 'get') {
        return ok({
          offer: {
            id: 41,
            ownerId: 10,
            skillId: 1,
            skillName: 'Java',
            categoryId: 1,
            categoryName: 'Programming',
            title: 'Core Java OOP & Collections',
            description: 'Learn collections, streams, generics, and exception handling.',
            level: 'INTERMEDIATE',
            mode: 'BOTH',
            creditRatePerHour: 6,
            sessionLengthOptions: [30, 60],
            status: 'ACTIVE',
            avgRating: 0,
            sessionsCount: 0,
            likesCount: 0,
            commentsCount: 0,
            tags: ['java'],
            createdAt: '2026-12-05T06:00:00Z',
            updatedAt: '2026-12-05T06:00:00Z',
          },
          teacher: { userId: 10, fullName: 'Riya Sharma' },
          media: [],
          proofs: [],
          comments: [],
          likedByMe: false,
          bookmarkedByMe: false,
          verificationStatus: 'NONE',
        });
      }
      if (url === '/api/skills/verification-requests' && method === 'get') {
        return ok([
          {
            id: 77,
            offerId: 41,
            offerTitle: 'Core Java OOP & Collections',
            skillName: 'Java',
            ownerId: 10,
            ownerName: 'Riya Sharma',
            requestedAt: '2026-12-05T06:00:00Z',
            status: 'REQUESTED',
            proofs: [
              {
                id: 5,
                offerId: 41,
                type: 'LINK',
                urlOrFileId: 'https://github.com/riya/java-labs',
                resolvedUrl: 'https://github.com/riya/java-labs',
                description: 'Java repo',
                createdAt: '2026-12-05T06:00:00Z',
              },
            ],
          },
        ]);
      }
      if (url === '/api/skills/verification-requests/77/decision' && method === 'post') {
        state.verifiedIds.push(77);
        return ok({
          id: 77,
          offerId: 41,
          offerTitle: 'Core Java OOP & Collections',
          skillName: 'Java',
          ownerId: 10,
          ownerName: 'Riya Sharma',
          requestedAt: '2026-12-05T06:00:00Z',
          status: 'VERIFIED',
          level: 'INTERMEDIATE',
          proofs: [],
        });
      }

      return ok({});
    };

    if (!isAuthenticated) {
      setSession({
        accessToken: makeFakeJwt(portal),
        expiresIn: 900,
        user: {
          id: portal === 'mentor' ? 22 : 10,
          fullName: portal === 'mentor' ? 'Vikram Mentor' : 'Riya Sharma',
          email: portal === 'mentor' ? 'vikram@college.edu.in' : 'riya@college.edu.in',
          primaryPortal: portal === 'mentor' ? 'MENTOR' : 'STUDENT',
          roles: [portal.toUpperCase()],
          twoFactorEnabled: false,
        },
      });
    }
  }, [apiClient, isAuthenticated, portal, setSession]);

  return isAuthenticated ? <>{children}</> : <div>Loading...</div>;
};

describe('My Skills Studio and Mentor Verification Queue UI', () => {
  it('publishes a new skill offer in My Skills Studio', async () => {
    const state: StudioMockState = { offersCount: 0, verifiedIds: [] };
    render(
      <MemoryRouter initialEntries={['/my-skills']}>
        <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <Bootstrap portal="student" state={state}>
            <Routes>
              <Route element={<ProtectedProfileLayout portal="student" />}>
                <Route path="/my-skills" element={<MySkillsPage portalName="Student Portal" />} />
              </Route>
            </Routes>
          </Bootstrap>
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText('My Skills Studio')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Offer Title'), {
      target: { value: 'Core Java OOP & Collections' },
    });
    fireEvent.change(screen.getByLabelText('Offer Description'), {
      target: { value: 'Learn collections, streams, generics, and exception handling.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Publish Offer' }));

    await waitFor(() => expect(state.offersCount).toBe(1));
    expect(await screen.findByText('Core Java OOP & Collections')).toBeInTheDocument();
  });

  it('allows mentors to approve pending verification requests in the queue', async () => {
    const state: StudioMockState = { offersCount: 0, verifiedIds: [] };
    render(
      <MemoryRouter initialEntries={['/verifications']}>
        <AuthProvider portal="mentor" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <Bootstrap portal="mentor" state={state}>
            <Routes>
              <Route element={<ProtectedProfileLayout portal="mentor" />}>
                <Route
                  path="/verifications"
                  element={<VerificationQueuePage portalName="Mentor / Senior Portal" />}
                />
              </Route>
            </Routes>
          </Bootstrap>
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText('Mentor Skill Verification Queue')).toBeInTheDocument();
    expect(await screen.findByText('Core Java OOP & Collections')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Submit Decision' }));

    await waitFor(() => expect(state.verifiedIds).toEqual([77]));
    expect(await screen.findByText(/Decision "VERIFIED" recorded/)).toBeInTheDocument();
  });
});
