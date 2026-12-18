import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import { ThemeProvider } from '@educhain/ui';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { OnboardingPage } from '../screens/OnboardingPage';
import { PortalHomePage } from '../screens/PortalHomePage';
import { ProfilePage } from '../screens/ProfilePage';
import { PublicTranscriptPage } from '../screens/PublicTranscriptPage';
import { SettingsPage } from '../screens/SettingsPage';
import { ShowcaseProfilePage } from '../screens/ShowcaseProfilePage';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

interface MockState {
  onboardingCompleted: boolean;
  privacyUpdated: boolean;
  availabilityUpdated: boolean;
  unblockedIds: number[];
  blockedIds: number[];
}

const TestSessionBootstrap: React.FC<{ state: MockState; children: React.ReactNode }> = ({
  state,
  children,
}) => {
  const { apiClient, setSession, isAuthenticated } = useAuth();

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
      if (url === '/api/users/me' && method === 'get') {
        return ok({
          userId: 10,
          fullName: 'Riya Sharma',
          displayName: 'Riya',
          prnNumber: 'PRN2026101',
          departmentId: 1,
          departmentName: 'Computer Engineering',
          departmentCode: 'COMP',
          yearOfStudy: 2,
          division: 'A',
          bio: state.onboardingCompleted ? 'Java microservices & React enthusiast.' : '',
          skillsKnownSummary: state.onboardingCompleted ? ['Java', 'Spring Boot'] : [],
          skillsWantedSummary: state.onboardingCompleted ? ['React', 'Docker'] : [],
          languages: ['English'],
          timezone: 'Asia/Kolkata',
          onboardingCompleted: state.onboardingCompleted,
          profileCompleteness: state.onboardingCompleted ? 90 : 40,
          reliabilityScore: 5.0,
          transcriptSlug: 'riya-sharma-10',
        });
      }
      if (url === '/api/users/me/onboarding' && method === 'put') {
        state.onboardingCompleted = true;
        return ok({
          userId: 10,
          fullName: 'Riya Sharma',
          displayName: 'Riya',
          prnNumber: 'PRN2026101',
          departmentId: 1,
          departmentName: 'Computer Engineering',
          departmentCode: 'COMP',
          yearOfStudy: 2,
          division: 'A',
          bio: 'Computer Engineering sophomore passionate about Java microservices and peer learning.',
          skillsKnownSummary: ['Java', 'Spring Boot'],
          skillsWantedSummary: ['React'],
          languages: ['English'],
          timezone: 'Asia/Kolkata',
          onboardingCompleted: true,
          profileCompleteness: 90,
          reliabilityScore: 5.0,
          transcriptSlug: 'riya-sharma-10',
        });
      }
      if (url === '/api/users/me/availability' && method === 'get') {
        return ok({
          weeklySlots: [{ id: 1, dayOfWeek: 1, startTime: '17:00:00', endTime: '19:00:00', mode: 'BOTH' }],
          exceptions: [],
        });
      }
      if (url === '/api/users/me/availability' && method === 'put') {
        state.availabilityUpdated = true;
        return ok({
          weeklySlots: JSON.parse(typeof cfg.data === 'string' ? cfg.data : '[]'),
          exceptions: [],
        });
      }
      if (url === '/api/users/me/achievements' && method === 'get') {
        return ok([
          {
            id: 5,
            title: 'Smart India Hackathon Winner',
            category: 'HACKATHON',
            issuer: 'AICTE',
            achievedDate: '2026-08-15',
            createdAt: new Date().toISOString(),
          },
        ]);
      }
      if (url === '/api/users/me/privacy' && method === 'get') {
        return ok({
          showEmail: false,
          showYear: true,
          showCredits: false,
          showInLeaderboard: true,
          showTranscript: true,
          searchable: true,
        });
      }
      if (url === '/api/users/me/privacy' && method === 'put') {
        state.privacyUpdated = true;
        return ok(JSON.parse(typeof cfg.data === 'string' ? cfg.data : '{}'));
      }
      if (url === '/api/users/me/notification-preferences' && method === 'get') {
        return ok([
          { channel: 'IN_APP', eventGroup: 'EXCHANGE', enabled: true },
          { channel: 'EMAIL', eventGroup: 'SAFETY', enabled: true },
        ]);
      }
      if (url === '/api/users/me/blocks' && method === 'get') {
        return ok([{ blockedUserId: 99, fullName: 'Spam User', blockedAt: new Date().toISOString() }]);
      }
      if (url === '/api/users/99/block' && method === 'delete') {
        state.unblockedIds.push(99);
        return ok(null);
      }
      if (url === '/api/users/22/showcase' && method === 'get') {
        return ok({
          profile: {
            userId: 22,
            fullName: 'Arjun Patil',
            displayName: 'Arjun',
            departmentId: 1,
            departmentName: 'Computer Engineering',
            departmentCode: 'COMP',
            yearOfStudy: 4,
            division: 'A',
            bio: 'Senior backend mentor helping juniors with distributed systems.',
            githubUrl: 'https://github.com/arjun-patil',
            skillsKnownSummary: ['Java', 'Kubernetes'],
            skillsWantedSummary: ['Rust'],
            languages: ['English', 'Marathi'],
            reliabilityScore: 4.9,
            transcriptSlug: 'arjun-patil-22',
          },
          avatarUrl: 'http://localhost:9000/avatars/22.png',
          achievements: [
            {
              id: 8,
              title: 'ICPC Regionalist',
              category: 'COMPETITION',
              issuer: 'ICPC',
              achievedDate: '2025-12-10',
              proofFileId: 'file-8',
              proofUrl: 'http://localhost:9000/attachments/file-8.pdf',
              createdAt: new Date().toISOString(),
            },
          ],
        });
      }
      if (url === '/api/users/22/block' && method === 'post') {
        state.blockedIds.push(22);
        return ok(null);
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
          prnNumber: 'PRN2026101',
          departmentId: 1,
          yearOfStudy: 2,
          division: 'A',
          primaryPortal: 'STUDENT',
          roles: ['STUDENT'],
          twoFactorEnabled: false,
        },
      });
    }
  }, [apiClient, isAuthenticated, setSession, state]);

  return isAuthenticated ? <>{children}</> : <div>Initializing session...</div>;
};

function renderWithRouter(initialPath: string, state: MockState) {
  return render(
    <ThemeProvider>
      <MemoryRouter initialEntries={[initialPath]}>
        <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <TestSessionBootstrap state={state}>
            <Routes>
              <Route element={<ProtectedProfileLayout portal="student" />}>
                <Route path="/onboarding" element={<OnboardingPage portalName="Student Portal" />} />
                <Route
                  path="/"
                  element={
                    <PortalHomePage portalName="Student Portal" nextPhaseSummary="Next: Phase 2D" />
                  }
                />
                <Route path="/profile" element={<ProfilePage portalName="Student Portal" />} />
                <Route path="/u/:id" element={<ShowcaseProfilePage portalName="Student Portal" />} />
                <Route path="/settings" element={<SettingsPage portalName="Student Portal" />} />
              </Route>
              <Route
                path="/transcript/:slug"
                element={<PublicTranscriptPage portalName="Student Portal" />}
              />
            </Routes>
          </TestSessionBootstrap>
        </AuthProvider>
      </MemoryRouter>
    </ThemeProvider>,
  );
}

describe('portal-ui', () => {
  it('redirects incomplete users from / to 3-step onboarding wizard and submits all steps', async () => {
    const state: MockState = {
      onboardingCompleted: false,
      privacyUpdated: false,
      availabilityUpdated: false,
      unblockedIds: [],
      blockedIds: [],
    };
    renderWithRouter('/', state);

    expect(await screen.findByText('Complete Campus Onboarding')).toBeInTheDocument();
    expect(screen.getByText('Step 1 of 3')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('About / Bio'), {
      target: {
        value: 'Computer Engineering sophomore passionate about Java microservices and peer learning.',
      },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Continue to Skills' }));

    expect(await screen.findByText('Step 2 of 3')).toBeInTheDocument();
    fireEvent.change(await screen.findByLabelText('Skills You Know'), {
      target: { value: 'Java, Spring Boot' },
    });
    fireEvent.change(screen.getByLabelText('Skills You Want to Learn'), {
      target: { value: 'React' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Continue to Availability' }));

    expect(await screen.findByText('Step 3 of 3')).toBeInTheDocument();
    fireEvent.click(
      await screen.findByRole('button', { name: 'Complete Onboarding & Continue' }),
    );

    expect(await screen.findByText(/Welcome back, Riya Sharma/)).toBeInTheDocument();
    expect(state.onboardingCompleted).toBe(true);
    expect(state.availabilityUpdated).toBe(true);
  });

  it('renders profile, 7-day weekly availability matrix, and achievements on /profile', async () => {
    const state: MockState = {
      onboardingCompleted: true,
      privacyUpdated: false,
      availabilityUpdated: false,
      unblockedIds: [],
      blockedIds: [],
    };
    renderWithRouter('/profile', state);

    expect(await screen.findByText('Campus Profile & Avatar')).toBeInTheDocument();
    expect(await screen.findByLabelText('Weekly availability matrix')).toBeInTheDocument();
    expect(await screen.findByText('17:00 – 19:00')).toBeInTheDocument();
    expect(await screen.findByText('Smart India Hackathon Winner')).toBeInTheDocument();
  });

  it('supports tabbed Privacy, Appearance theme switcher, and Security unblocking on /settings', async () => {
    const state: MockState = {
      onboardingCompleted: true,
      privacyUpdated: false,
      availabilityUpdated: false,
      unblockedIds: [],
      blockedIds: [],
    };
    renderWithRouter('/settings', state);

    expect(await screen.findByText('Privacy Controls')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Save Privacy Settings' }));
    await waitFor(() => expect(state.privacyUpdated).toBe(true));

    fireEvent.click(screen.getByRole('tab', { name: /Appearance & Theme/i }));
    expect(await screen.findByText('Winter Dusk & Warm Amber Theme')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Winter Dusk Dark/i }));
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');

    fireEvent.click(screen.getByRole('tab', { name: /Security & Sessions/i }));
    expect(await screen.findByText('Spam User')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Unblock' }));
    await waitFor(() => expect(state.unblockedIds).toEqual([99]));
    expect(screen.queryByText('Spam User')).not.toBeInTheDocument();
  });

  it('renders peer showcase profile /u/:id with achievements and confirms block action', async () => {
    const state: MockState = {
      onboardingCompleted: true,
      privacyUpdated: false,
      availabilityUpdated: false,
      unblockedIds: [],
      blockedIds: [],
    };
    renderWithRouter('/u/22', state);

    expect(await screen.findByText('Arjun Patil')).toBeInTheDocument();
    expect(await screen.findByText('ICPC Regionalist')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'View Certificate / Proof' })).toHaveAttribute(
      'href',
      'http://localhost:9000/attachments/file-8.pdf',
    );

    fireEvent.click(screen.getByRole('button', { name: 'Block User' }));
    expect(await screen.findByRole('dialog')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Block' }));
    await waitFor(() => expect(state.blockedIds).toEqual([22]));
  });

  it('renders public skill transcript /transcript/:slug without login', async () => {
    const PublicHarness: React.FC = () => {
      const { apiClient } = useAuth();
      apiClient.defaults.adapter = async (cfg) => ({
        status: 200,
        statusText: 'OK',
        headers: {},
        config: cfg,
        data: {
          success: true,
          data: {
            transcriptSlug: 'arjun-patil-22',
            fullName: 'Arjun Patil',
            departmentName: 'Computer Engineering',
            departmentCode: 'COMP',
            yearOfStudy: 4,
            division: 'A',
            bio: 'Senior backend mentor.',
            githubUrl: 'https://github.com/arjun-patil',
            skillsKnownSummary: ['Java', 'Kubernetes'],
            reliabilityScore: 4.9,
            achievements: [
              {
                id: 8,
                title: 'ICPC Regionalist',
                category: 'COMPETITION',
                issuer: 'ICPC',
                achievedDate: '2025-12-10',
                createdAt: new Date().toISOString(),
              },
            ],
            generatedAt: '2026-12-03T08:00:00Z',
          },
          timestamp: new Date().toISOString(),
        },
      });

      return (
        <Routes>
          <Route
            path="/transcript/:slug"
            element={<PublicTranscriptPage portalName="Student Portal" />}
          />
        </Routes>
      );
    };

    render(
      <MemoryRouter initialEntries={['/transcript/arjun-patil-22']}>
        <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
          <PublicHarness />
        </AuthProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText('EduChain Verified Campus Skill Transcript')).toBeInTheDocument();
    expect(await screen.findByText('Arjun Patil')).toBeInTheDocument();
    expect(await screen.findByText('ICPC Regionalist')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Print / Save PDF' })).toBeInTheDocument();
  });

  it('renders collapsible sidebar navigation, quick search palette, and account sign-out menu', async () => {
    const state: MockState = {
      onboardingCompleted: true,
      privacyUpdated: false,
      availabilityUpdated: false,
      unblockedIds: [],
      blockedIds: [],
    };
    renderWithRouter('/', state);

    expect(await screen.findByRole('navigation', { name: 'Portal Navigation' })).toBeInTheDocument();
    expect(await screen.findByText('Skills Offered')).toBeInTheDocument();
    expect(screen.getByText('Trending on Campus')).toBeInTheDocument();
    expect(screen.getByText('Upcoming Classrooms')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Collapse sidebar' }));
    expect(screen.getByRole('button', { name: 'Expand sidebar' })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Quick search skills and navigation' }));
    expect(await screen.findByRole('dialog', { name: 'Quick Search & Jump' })).toBeInTheDocument();
    fireEvent.click(screen.getByLabelText('Close modal'));

    fireEvent.click(screen.getByRole('button', { name: 'Account menu' }));
    expect(screen.getByRole('button', { name: 'Sign Out' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Sign Out All Devices' })).toBeInTheDocument();
  });
});
