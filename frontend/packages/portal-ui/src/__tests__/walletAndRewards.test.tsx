import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import type {
  CreditDisputeDto,
  LeaderboardEntryDto,
  LedgerEntryDto,
  RewardCatalogItemDto,
  RewardRedemptionDto,
  WalletDto,
} from '@educhain/api-client';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { ProtectedProfileLayout } from '../components/ProtectedProfileLayout';
import { WalletPage } from '../screens/WalletPage';
import { RewardsStorePage } from '../screens/RewardsStorePage';
import { LeaderboardPage } from '../screens/LeaderboardPage';

afterEach(() => {
  cleanup();
});

function makeFakeJwt(aud: string): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(JSON.stringify({ sub: '10', aud, roles: ['STUDENT'], exp: 9999999999 }));
  return `${header}.${payload}.sig`;
}

interface CreditMockState {
  wallet: WalletDto;
  ledger: LedgerEntryDto[];
  disputes: CreditDisputeDto[];
  rewards: RewardCatalogItemDto[];
  redemptions: RewardRedemptionDto[];
  leaderboardGlobal: LeaderboardEntryDto[];
  leaderboardDept: LeaderboardEntryDto[];
  lastLeaderboardParams?: Record<string, unknown>;
}

function makeInitialState(): CreditMockState {
  return {
    wallet: {
      userId: 10,
      balance: 42.5,
      escrowHeld: 8.0,
      lifetimeEarned: 58.5,
      lifetimeSpent: 16.0,
      earnedThisMonth: 38.5,
      monthlyEarnCap: 120.0,
      frozen: false,
      updatedAt: '2026-12-11T08:00:00Z',
    },
    ledger: [
      {
        id: 2,
        entryType: 'TEACH_EARN',
        amount: 9.68,
        balanceAfter: 42.5,
        escrowAfter: 8.0,
        relatedType: 'SESSION',
        relatedId: 88,
        counterpartyUserId: 15,
        description: 'Taught session #88 (60 min Spring Boot)',
        createdAt: '2026-12-11T07:30:00Z',
      },
      {
        id: 1,
        entryType: 'WELCOME_BONUS',
        amount: 20.0,
        balanceAfter: 20.0,
        escrowAfter: 0.0,
        relatedType: 'USER',
        relatedId: 10,
        counterpartyUserId: null,
        description: 'Campus onboarding welcome bonus credits',
        createdAt: '2026-12-01T06:00:00Z',
      },
    ],
    disputes: [],
    rewards: [
      {
        id: 101,
        title: '1 Honors Academic Credit Endorsement',
        description: 'Official Faculty certificate adding 1 peer-learning credit toward elective honors.',
        category: 'COLLEGE_CREDIT',
        creditCost: 25.0,
        stockRemaining: 10,
        active: true,
        updatedAt: '2026-12-10T10:00:00Z',
      },
      {
        id: 102,
        title: 'Annual Tech Symposium VIP Pass',
        description: 'Priority access to campus hackathon & industry keynote panels.',
        category: 'EVENT_PASS',
        creditCost: 60.0,
        stockRemaining: 5,
        active: true,
        updatedAt: '2026-12-10T10:00:00Z',
      },
    ],
    redemptions: [],
    leaderboardGlobal: [
      { rank: 1, userId: 22, fullName: 'Vikram Senior', departmentCode: 'COMP', scoreCredits: 94.5 },
      { rank: 2, userId: 10, fullName: 'Riya Sharma', departmentCode: 'COMP', scoreCredits: 38.5 },
      { rank: 3, userId: 33, fullName: 'Ananya Verma', departmentCode: 'IT', scoreCredits: 24.0 },
    ],
    leaderboardDept: [
      { rank: 1, userId: 22, fullName: 'Vikram Senior', departmentCode: 'COMP', scoreCredits: 94.5 },
      { rank: 2, userId: 10, fullName: 'Riya Sharma', departmentCode: 'COMP', scoreCredits: 38.5 },
    ],
  };
}

const CreditTestBootstrap: React.FC<{ state: CreditMockState; children: React.ReactNode }> = ({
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
      const params = (cfg.params ?? {}) as Record<string, unknown>;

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
          skillsWantedSummary: ['Spring Boot'],
          languages: ['English'],
          onboardingCompleted: true,
          profileCompleteness: 95,
          reliabilityScore: 4.9,
        });
      }
      if (url === '/api/reviews/pending') {
        return ok([]);
      }
      if (url === '/api/credits/wallet' && method === 'get') {
        return ok(state.wallet);
      }
      if (url === '/api/credits/ledger' && method === 'get') {
        const filtered = params.entryType
          ? state.ledger.filter((l) => l.entryType === params.entryType)
          : state.ledger;
        return ok(filtered, { page: 0, size: 12, totalElements: filtered.length, totalPages: 1 });
      }
      if (url === '/api/credits/disputes/me' && method === 'get') {
        return ok(state.disputes);
      }
      if (url === '/api/credits/disputes' && method === 'post') {
        const created: CreditDisputeDto = {
          id: state.disputes.length + 1,
          sessionId: Number(body.sessionId),
          raisedBy: 10,
          reason: String(body.reason),
          status: 'OPEN',
          createdAt: new Date().toISOString(),
        };
        state.disputes.unshift(created);
        return ok(created);
      }
      if (url === '/api/credits/rewards' && method === 'get') {
        return ok(state.rewards);
      }
      if (url === '/api/credits/rewards/me' && method === 'get') {
        return ok(state.redemptions);
      }
      if (/^\/api\/credits\/rewards\/\d+\/redeem$/.test(url) && method === 'post') {
        const rewardId = Number(url.split('/')[4]);
        const item = state.rewards.find((r) => r.id === rewardId)!;
        item.stockRemaining -= 1;
        state.wallet = {
          ...state.wallet,
          balance: Number((state.wallet.balance - item.creditCost).toFixed(2)),
          lifetimeSpent: Number((state.wallet.lifetimeSpent + item.creditCost).toFixed(2)),
        };
        const created: RewardRedemptionDto = {
          id: state.redemptions.length + 1,
          userId: 10,
          rewardId: item.id,
          rewardTitle: item.title,
          creditsSpent: item.creditCost,
          status: 'REQUESTED',
          createdAt: new Date().toISOString(),
        };
        state.redemptions.unshift(created);
        return ok(created);
      }
      if (url === '/api/credits/leaderboard' && method === 'get') {
        state.lastLeaderboardParams = params;
        return ok(params.scope === 'dept' ? state.leaderboardDept : state.leaderboardGlobal);
      }
      return ok({});
    };

    if (!isAuthenticated) {
      setSession({
        accessToken: makeFakeJwt('student'),
        expiresIn: 900,
        user: {
          id: 10,
          email: 'riya@college.edu.in',
          fullName: 'Riya Sharma',
          primaryPortal: 'STUDENT',
          twoFactorEnabled: false,
          roles: ['STUDENT'],
        },
      });
    }
  }, [apiClient, isAuthenticated, setSession, state]);

  return isAuthenticated ? <>{children}</> : null;
};

function renderRoute(initialPath: string, state: CreditMockState) {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <AuthProvider portal="student" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <CreditTestBootstrap state={state}>
              <Routes>
                <Route element={<ProtectedProfileLayout portal="student" />}>
                  <Route path="/wallet" element={<WalletPage portalName="Student Portal" />} />
                  <Route path="/rewards" element={<RewardsStorePage portalName="Student Portal" />} />
                  <Route
                    path="/leaderboard"
                    element={<LeaderboardPage portalName="Student Portal" />}
                  />
                </Route>
              </Routes>
            </CreditTestBootstrap>
          </AuthProvider>
        </MemoryRouter>
      </ToastProvider>
    </ThemeProvider>,
  );
}

describe('Phase 6C Wallet, Rewards Store & Leaderboard screens', () => {
  it('renders Wallet balance, filters ledger activity, and submits a settlement dispute', async () => {
    const state = makeInitialState();
    renderRoute('/wallet', state);

    expect(await screen.findByText('Transaction History')).toBeInTheDocument();
    expect(await screen.findByText('Taught session #88 (60 min Spring Boot)')).toBeInTheDocument();
    expect(screen.getByText('Campus onboarding welcome bonus credits')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Teaching Earnings' }));
    await waitFor(() => {
      expect(screen.queryByText('Campus onboarding welcome bonus credits')).not.toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Dispute Settlement' }));
    fireEvent.change(await screen.findByLabelText('Session ID'), { target: { value: '88' } });
    fireEvent.change(screen.getByLabelText('What happened?'), {
      target: { value: 'Classroom disconnected mid-session and credit was deducted unfairly.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Submit Dispute' }));

    expect(await screen.findByText('Session #88')).toBeInTheDocument();
    expect(state.disputes).toHaveLength(1);
  });

  it('lists campus rewards, blocks unaffordable items, and redeems an affordable reward cleanly', async () => {
    const state = makeInitialState();
    renderRoute('/rewards', state);

    expect(await screen.findByText('1 Honors Academic Credit Endorsement')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Need More Cr' })).toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: 'Redeem Now' }));
    expect(await screen.findByText('Confirm Reward Redemption')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Confirm & Spend 25\.00 Cr/i }));

    await waitFor(() => {
      expect(state.redemptions).toHaveLength(1);
      expect(state.wallet.balance).toBe(17.5);
    });
    expect(await screen.findByText('REQUESTED')).toBeInTheDocument();
  });

  it('renders Top-3 Campus Leaderboard podium and switches between Global and Department scopes', async () => {
    const state = makeInitialState();
    renderRoute('/leaderboard', state);

    expect(await screen.findByText('Vikram Senior')).toBeInTheDocument();
    expect(screen.getByText('Rank #1')).toBeInTheDocument();
    expect(screen.getByText('Ananya Verma')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Department' }));
    await waitFor(() => {
      expect(state.lastLeaderboardParams?.scope).toBe('dept');
      expect(screen.queryByText('Ananya Verma')).not.toBeInTheDocument();
    });
  });
});
