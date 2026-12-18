import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { BountyBoardPage } from '../screens/BountyBoardPage';
import { ExploreMarketplacePage } from '../screens/ExploreMarketplacePage';
import { SkillDetailPage } from '../screens/SkillDetailPage';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

interface MarketplaceMockState {
  liked: boolean;
  likesCount: number;
  comments: Array<{
    id: number;
    offerId: number;
    authorId: number;
    authorName: string;
    content: string;
    createdAt: string;
    updatedAt: string;
  }>;
  needsCount: number;
}

const TestBootstrap: React.FC<{ state: MarketplaceMockState; children: React.ReactNode }> = ({
  state,
  children,
}) => {
  const { apiClient, isAuthenticated, setSession } = useAuth();

  useEffect(() => {
    apiClient.defaults.adapter = async (cfg) => {
      const url = cfg.url ?? '';
      const method = (cfg.method ?? 'get').toLowerCase();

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
          skillsKnownSummary: ['Java'],
          skillsWantedSummary: ['React'],
          languages: ['English'],
          onboardingCompleted: true,
          profileCompleteness: 90,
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
      if (url === '/api/skills/trending') {
        return ok([
          {
            id: 12,
            ownerId: 22,
            teacher: { userId: 22, fullName: 'Vikram Senior', departmentCode: 'COMP' },
            skillId: 1,
            skillName: 'Java',
            categoryId: 1,
            categoryName: 'Programming',
            title: 'Spring Boot Microservices',
            description: 'Deep dive into Spring Boot & REST APIs.',
            level: 'ADVANCED',
            mode: 'ONLINE',
            creditRatePerHour: 8,
            sessionLengthOptions: [30, 60],
            verifiedLevel: 'ADVANCED',
            avgRating: 4.9,
            sessionsCount: 15,
            likesCount: state.likesCount,
            commentsCount: state.comments.length,
            likedByMe: state.liked,
            bookmarkedByMe: false,
            tags: ['spring'],
            createdAt: '2026-12-01T10:00:00Z',
          },
        ]);
      }
      if (url === '/api/skills/offers' && method === 'get') {
        return ok(
          [
            {
              id: 12,
              ownerId: 22,
              teacher: { userId: 22, fullName: 'Vikram Senior', departmentCode: 'COMP' },
              skillId: 1,
              skillName: 'Java',
              categoryId: 1,
              categoryName: 'Programming',
              title: 'Spring Boot Microservices',
              description: 'Deep dive into Spring Boot & REST APIs.',
              level: 'ADVANCED',
              mode: 'ONLINE',
              creditRatePerHour: 8,
              sessionLengthOptions: [30, 60],
              verifiedLevel: 'ADVANCED',
              avgRating: 4.9,
              sessionsCount: 15,
              likesCount: state.likesCount,
              commentsCount: state.comments.length,
              likedByMe: state.liked,
              bookmarkedByMe: false,
              tags: ['spring'],
              createdAt: '2026-12-01T10:00:00Z',
            },
          ],
          { page: 0, size: 12, totalElements: 1, totalPages: 1 },
        );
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
            sessionLengthOptions: [30, 60],
            status: 'ACTIVE',
            verifiedLevel: 'ADVANCED',
            avgRating: 4.9,
            sessionsCount: 15,
            likesCount: state.likesCount,
            commentsCount: state.comments.length,
            tags: ['spring'],
            createdAt: '2026-12-01T10:00:00Z',
            updatedAt: '2026-12-01T10:00:00Z',
          },
          teacher: { userId: 22, fullName: 'Vikram Senior', departmentCode: 'COMP', yearOfStudy: 4, reliabilityScore: 4.9 },
          media: [
            {
              id: 3,
              fileId: 'm-1',
              url: 'http://localhost:9000/skill-media/m-1',
              mediaType: 'SCREENSHOT',
              caption: 'Architecture Slide',
              sortOrder: 0,
              createdAt: '2026-12-01T10:00:00Z',
            },
          ],
          proofs: [],
          comments: [...state.comments],
          likedByMe: state.liked,
          bookmarkedByMe: false,
          verificationStatus: 'VERIFIED',
        });
      }
      if (url === '/api/skills/offers/12/like' && method === 'post') {
        state.liked = true;
        state.likesCount += 1;
        return ok({ likesCount: state.likesCount });
      }
      if (url === '/api/skills/offers/12/comments' && method === 'post') {
        const body = (typeof cfg.data === 'string' ? JSON.parse(cfg.data) : (cfg.data ?? {})) as {
          content?: string;
        };
        const created = {
          id: 99 + state.comments.length,
          offerId: 12,
          authorId: 10,
          authorName: 'Riya Sharma',
          content: body.content ?? '',
          createdAt: '2026-12-05T06:00:00Z',
          updatedAt: '2026-12-05T06:00:00Z',
        };
        state.comments = [...state.comments, created];
        return ok(created);
      }
      if (url === '/api/skills/needs' && method === 'get') {
        return ok([
          {
            id: 50,
            ownerId: 10,
            ownerName: 'Riya Sharma',
            skillId: 1,
            skillName: 'Java',
            categoryName: 'Programming',
            title: 'Need Java Streams Revision',
            description: 'Quiz on Friday, looking for hands-on stream problems.',
            desiredLevel: 'INTERMEDIATE',
            urgency: 'HIGH',
            budgetCredits: 8,
            status: 'OPEN',
            bountyStatus: 'OPEN',
            expiresAt: '2026-12-08T06:00:00Z',
            createdAt: '2026-12-05T06:00:00Z',
            updatedAt: '2026-12-05T06:00:00Z',
          },
        ]);
      }
      if (url === '/api/skills/needs' && method === 'post') {
        state.needsCount += 1;
        return ok({
          id: 51,
          ownerId: 10,
          ownerName: 'Riya Sharma',
          skillId: 1,
          skillName: 'Java',
          categoryName: 'Programming',
          title: 'Urgent Spring JPA Tuning Help',
          description: 'Need help debugging N+1 queries for capstone submission.',
          desiredLevel: 'INTERMEDIATE',
          urgency: 'HIGH',
          budgetCredits: 8,
          status: 'OPEN',
          bountyStatus: 'OPEN',
          expiresAt: '2026-12-08T06:00:00Z',
          createdAt: '2026-12-05T06:00:00Z',
          updatedAt: '2026-12-05T06:00:00Z',
        });
      }
      if (url === '/api/skills/needs/50/suggestions') {
        return ok([
          {
            offer: {
              id: 12,
              ownerId: 22,
              skillId: 1,
              skillName: 'Java',
              categoryId: 1,
              categoryName: 'Programming',
              title: 'Spring Boot Microservices',
              description: 'Deep dive',
              level: 'ADVANCED',
              mode: 'ONLINE',
              creditRatePerHour: 8,
              sessionLengthOptions: [60],
              avgRating: 4.9,
              sessionsCount: 15,
              likesCount: 2,
              commentsCount: 0,
              likedByMe: false,
              bookmarkedByMe: false,
              tags: [],
              createdAt: '2026-12-01T10:00:00Z',
            },
            score: 0.91,
            sharedWeeklySlots: 4,
            reason: 'Teaches Java • 4 shared free slots/wk • 4.9 rating • ADVANCED level',
          },
        ]);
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

function renderPage(initialPath: string, state: MarketplaceMockState) {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
        <TestBootstrap state={state}>
          <Routes>
            <Route element={<ProtectedProfileLayout portal="student" />}>
              <Route path="/explore" element={<ExploreMarketplacePage portalName="Student Portal" />} />
              <Route path="/skills/:id" element={<SkillDetailPage portalName="Student Portal" />} />
              <Route path="/bounties" element={<BountyBoardPage portalName="Student Portal" />} />
            </Route>
          </Routes>
        </TestBootstrap>
      </AuthProvider>
    </MemoryRouter>,
  );
}

describe('skill marketplace UI', () => {
  it('renders Explore Marketplace with trending skills and offers grid', async () => {
    const state: MarketplaceMockState = { liked: false, likesCount: 2, comments: [], needsCount: 1 };
    renderPage('/explore', state);

    expect(await screen.findByText('Explore Campus Skills')).toBeInTheDocument();
    expect(await screen.findAllByText('Spring Boot Microservices')).not.toHaveLength(0);
    expect(await screen.findByText('Verified ADVANCED')).toBeInTheDocument();
    expect(await screen.findByText('ADVANCED Track')).toBeInTheDocument();
  });

  it('supports liking and commenting on Skill Detail page', async () => {
    const state: MarketplaceMockState = { liked: false, likesCount: 2, comments: [], needsCount: 1 };
    renderPage('/skills/12', state);

    expect(await screen.findByText('Architecture Slide')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Like (2)' }));
    expect(await screen.findByRole('button', { name: 'Liked (3)' })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Post a Question or Comment'), {
      target: { value: 'Does this cover Docker Compose?' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Post Comment' }));

    expect(await screen.findByText('Does this cover Docker Compose?')).toBeInTheDocument();
  });

  it('loads explainable suggested teachers and posts urgent bounties', async () => {
    const state: MarketplaceMockState = { liked: false, likesCount: 2, comments: [], needsCount: 1 };
    renderPage('/bounties', state);

    expect(await screen.findByText('Need Java Streams Revision')).toBeInTheDocument();
    expect(await screen.findByText('Urgent Bounty Spotlight')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Find Suggested Teachers' }));
    expect(
      await screen.findByText('Teaches Java • 4 shared free slots/wk • 4.9 rating • ADVANCED level'),
    ).toBeInTheDocument();
    expect(await screen.findByText('4 shared slots/wk')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Headline'), {
      target: { value: 'Urgent Spring JPA Tuning Help' },
    });
    fireEvent.change(screen.getByLabelText('Details'), {
      target: { value: 'Need help debugging N+1 queries for capstone submission.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Post to Board' }));

    await waitFor(() => expect(state.needsCount).toBe(2));
    expect(await screen.findByText('Urgent Spring JPA Tuning Help')).toBeInTheDocument();
  });
});
