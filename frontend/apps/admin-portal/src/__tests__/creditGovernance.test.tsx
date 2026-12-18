import '@testing-library/jest-dom/vitest';
import React, { useEffect } from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from '@educhain/auth-lib';
import type {
  CollegeCreditGrantDto,
  CreditDisputeDto,
  CreditPolicyDto,
  RewardCatalogItemDto,
  RewardRedemptionDto,
} from '@educhain/api-client';
import { ThemeProvider, ToastProvider } from '@educhain/ui';
import { AdminCreditGovernancePage } from '../screens/AdminCreditGovernancePage';

afterEach(() => {
  cleanup();
});

function makeAdminJwt(): string {
  const header = btoa(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const payload = btoa(
    JSON.stringify({ sub: '1', aud: 'admin', roles: ['ADMIN'], exp: 9999999999 }),
  );
  return `${header}.${payload}.sig`;
}

interface AdminMockState {
  policies: CreditPolicyDto[];
  grants: CollegeCreditGrantDto[];
  rewards: RewardCatalogItemDto[];
  redemptions: RewardRedemptionDto[];
  disputes: CreditDisputeDto[];
  adjustments: Array<{ userId: number; amount: number; reason: string }>;
}

function makeState(): AdminMockState {
  return {
    policies: [
      {
        id: 1,
        version: 1,
        effectiveFrom: '2026-12-01T00:00:00Z',
        welcomeBonus: 20,
        baseRatePerHour: 6,
        minRate: 2,
        maxRate: 15,
        qualityMultiplierJson: '{}',
        verifiedBonusPercent: 10,
        monthlyEarnCap: 120,
        monthlyDecayPercent: 5,
        cancellationPenalty: 1,
        noShowPenalty: 2,
        active: true,
        createdAt: '2026-12-01T00:00:00Z',
      },
    ],
    grants: [
      {
        id: 11,
        userId: 22,
        userName: 'Vikram Senior',
        departmentCode: 'COMP',
        sourceType: 'MENTOR_IMPACT',
        suggestedCredits: 15,
        status: 'PENDING_APPROVAL',
        remarks: 'Conducted 10+ verified Spring sessions',
        createdAt: '2026-12-10T09:00:00Z',
      },
    ],
    rewards: [
      {
        id: 50,
        title: '1 Honors Academic Credit',
        description: 'Official Faculty credit endorsement',
        category: 'COLLEGE_CREDIT',
        creditCost: 25,
        stockRemaining: 9,
        active: true,
        updatedAt: '2026-12-10T09:00:00Z',
      },
    ],
    redemptions: [
      {
        id: 71,
        userId: 10,
        rewardId: 50,
        rewardTitle: '1 Honors Academic Credit',
        creditsSpent: 25,
        status: 'REQUESTED',
        createdAt: '2026-12-11T08:00:00Z',
      },
    ],
    disputes: [
      {
        id: 91,
        sessionId: 88,
        raisedBy: 10,
        reason: 'Video room dropped due to power cut on campus wifi',
        status: 'OPEN',
        createdAt: '2026-12-11T08:30:00Z',
      },
    ],
    adjustments: [],
  };
}

const AdminBootstrap: React.FC<{ state: AdminMockState; children: React.ReactNode }> = ({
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

      if (url === '/api/admin/credits/policies' && method === 'get') return ok(state.policies);
      if (url === '/api/admin/credits/grants' && method === 'get') return ok(state.grants);
      if (/^\/api\/admin\/credits\/grants\/\d+\/decision$/.test(url) && method === 'post') {
        const id = Number(url.split('/')[5]);
        const target = state.grants.find((g) => g.id === id)!;
        target.status = body.approve ? 'APPROVED' : 'REJECTED';
        target.approvedCredits = Number(body.approvedCredits ?? target.suggestedCredits);
        return ok(target);
      }
      if (url === '/api/admin/credits/rewards' && method === 'get') return ok(state.rewards);
      if (url === '/api/admin/credits/redemptions' && method === 'get') return ok(state.redemptions);
      if (/^\/api\/admin\/credits\/redemptions\/\d+\/decision$/.test(url) && method === 'post') {
        const id = Number(url.split('/')[5]);
        const target = state.redemptions.find((r) => r.id === id)!;
        target.status = String(body.status) as RewardRedemptionDto['status'];
        return ok(target);
      }
      if (url === '/api/admin/credits/disputes' && method === 'get') return ok(state.disputes);
      if (url === '/api/admin/credits/adjustments' && method === 'post') {
        const rec = {
          userId: Number(body.userId),
          amount: Number(body.amount),
          reason: String(body.reason),
        };
        state.adjustments.push(rec);
        return ok({
          userId: rec.userId,
          balance: 20 + rec.amount,
          escrowHeld: 0,
          lifetimeEarned: 20 + Math.max(0, rec.amount),
          lifetimeSpent: 0,
          earnedThisMonth: Math.max(0, rec.amount),
          monthlyEarnCap: 120,
          frozen: false,
          updatedAt: new Date().toISOString(),
        });
      }
      return ok({});
    };

    if (!isAuthenticated) {
      setSession({
        accessToken: makeAdminJwt(),
        expiresIn: 900,
        user: {
          id: 1,
          email: 'admin@college.edu.in',
          fullName: 'Dr. Kavita Dean',
          primaryPortal: 'ADMIN',
          twoFactorEnabled: true,
          roles: ['ADMIN'],
        },
      });
    }
  }, [apiClient, isAuthenticated, setSession, state]);

  return isAuthenticated ? <>{children}</> : null;
};

function renderConsole(state: AdminMockState) {
  return render(
    <ThemeProvider>
      <ToastProvider>
        <MemoryRouter initialEntries={['/credits']}>
          <AuthProvider portal="admin" apiBaseUrl="http://localhost:8080" skipInitialRefresh>
            <AdminBootstrap state={state}>
              <Routes>
                <Route path="/credits" element={<AdminCreditGovernancePage />} />
              </Routes>
            </AdminBootstrap>
          </AuthProvider>
        </MemoryRouter>
      </ToastProvider>
    </ThemeProvider>,
  );
}

describe('AdminCreditGovernancePage', () => {
  it('approves a pending Faculty grant, fulfills a student reward redemption, and submits manual credit adjustment', async () => {
    const state = makeState();
    renderConsole(state);

    expect(await screen.findByText('Vikram Senior (#22)')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Approve Grant' }));

    await waitFor(() => {
      expect(state.grants[0].status).toBe('APPROVED');
    });

    fireEvent.click(screen.getByRole('button', { name: 'Rewards & Redemptions' }));
    expect((await screen.findAllByText('1 Honors Academic Credit')).length).toBeGreaterThanOrEqual(1);
    fireEvent.click(screen.getByRole('button', { name: 'Fulfill' }));

    await waitFor(() => {
      expect(state.redemptions[0].status).toBe('FULFILLED');
    });

    fireEvent.click(screen.getByRole('button', { name: 'Manual Adjustments' }));
    fireEvent.change(await screen.findByLabelText('Target User ID'), { target: { value: '10' } });
    fireEvent.change(screen.getByLabelText('Amount (+ credit or - debit)'), {
      target: { value: '12.5' },
    });
    fireEvent.change(screen.getByLabelText('Audit Reason'), {
      target: { value: 'Annual hackathon mentorship award' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Apply Manual Adjustment' }));

    await waitFor(() => {
      expect(state.adjustments).toHaveLength(1);
      expect(state.adjustments[0].amount).toBe(12.5);
    });
  });
});
