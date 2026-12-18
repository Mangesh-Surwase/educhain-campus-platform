import React, { useCallback, useEffect, useState } from 'react';
import {
  EduChainApiError,
  type CollegeCreditGrantDto,
  type CreditDisputeDto,
  type CreditPolicyDto,
  type GrantSourceType,
  type RedemptionStatus,
  type RewardCatalogItemDto,
  type RewardCategory,
  type RewardRedemptionDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Badge, Button, Card, Input, Select, useToast } from '@educhain/ui';
import {
  adminCreditAdjustmentSchema,
  createGrantSchema,
  formatIstDateTime,
  GRANT_SOURCE_OPTIONS,
  REWARD_CATEGORY_OPTIONS,
  saveRewardCatalogSchema,
} from '@educhain/utils';
import { AdminShell } from '../components/AdminShell';

type AdminCreditTab = 'policies' | 'grants' | 'rewards' | 'disputes' | 'adjustments';

const TABS: Array<{ id: AdminCreditTab; label: string }> = [
  { id: 'grants', label: 'Faculty Grants' },
  { id: 'rewards', label: 'Rewards & Redemptions' },
  { id: 'disputes', label: 'Disputes Queue' },
  { id: 'adjustments', label: 'Manual Adjustments' },
  { id: 'policies', label: 'Policy Manager' },
];

function formatErr(err: unknown): string {
  if (err instanceof EduChainApiError) return err.message;
  return err instanceof Error ? err.message : 'Unable to execute admin credit operation.';
}

export const AdminCreditGovernancePage: React.FC = () => {
  const { creditApi } = useAuth();
  const { toast } = useToast();

  const [tab, setTab] = useState<AdminCreditTab>('grants');
  const [policies, setPolicies] = useState<CreditPolicyDto[]>([]);
  const [grants, setGrants] = useState<CollegeCreditGrantDto[]>([]);
  const [rewards, setRewards] = useState<RewardCatalogItemDto[]>([]);
  const [redemptions, setRedemptions] = useState<RewardRedemptionDto[]>([]);
  const [disputes, setDisputes] = useState<CreditDisputeDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Grant Form state
  const [grantUserId, setGrantUserId] = useState('');
  const [grantSource, setGrantSource] = useState<GrantSourceType>('MENTOR_IMPACT');
  const [grantAmount, setGrantAmount] = useState('15');
  const [grantRemarks, setGrantRemarks] = useState('');
  const [grantAutoApprove, setGrantAutoApprove] = useState(false);

  // Catalog Form state
  const [rewardTitle, setRewardTitle] = useState('');
  const [rewardDesc, setRewardDesc] = useState('');
  const [rewardCategory, setRewardCategory] = useState<RewardCategory>('PERK');
  const [rewardCost, setRewardCost] = useState('25');
  const [rewardStock, setRewardStock] = useState('10');

  // Dispute Resolve state
  const [resolutionText, setResolutionText] = useState<Record<number, string>>({});
  const [disputeAdjustUser, setDisputeAdjustUser] = useState<Record<number, string>>({});
  const [disputeAdjustAmt, setDisputeAdjustAmt] = useState<Record<number, string>>({});

  // Manual Adjustment + Freeze state
  const [adjUserId, setAdjUserId] = useState('');
  const [adjAmount, setAdjAmount] = useState('');
  const [adjReason, setAdjReason] = useState('');
  const [freezeUserId, setFreezeUserId] = useState('');

  // Policy Version Form state
  const [welcomeBonus, setWelcomeBonus] = useState('20');
  const [baseRate, setBaseRate] = useState('6');
  const [minRate, setMinRate] = useState('2');
  const [maxRate, setMaxRate] = useState('15');
  const [verifiedPct, setVerifiedPct] = useState('10');
  const [monthlyCap, setMonthlyCap] = useState('120');
  const [decayPct, setDecayPct] = useState('5');
  const [cancelPenalty, setCancelPenalty] = useState('1');
  const [noShowPenalty, setNoShowPenalty] = useState('2');

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [polRes, grantRes, rewardRes, redeemRes, disputeRes] = await Promise.all([
        creditApi.listPolicies(),
        creditApi.listGrants(),
        creditApi.listAdminRewards(),
        creditApi.listAdminRedemptions(),
        creditApi.listAdminDisputes(),
      ]);
      setPolicies(Array.isArray(polRes) ? polRes : []);
      setGrants(Array.isArray(grantRes) ? grantRes : []);
      setRewards(Array.isArray(rewardRes) ? rewardRes : []);
      setRedemptions(Array.isArray(redeemRes) ? redeemRes : []);
      setDisputes(Array.isArray(disputeRes) ? disputeRes : []);

      const activePol = Array.isArray(polRes) ? polRes.find((p) => p.active) ?? polRes[0] : null;
      if (activePol) {
        setWelcomeBonus(String(activePol.welcomeBonus));
        setBaseRate(String(activePol.baseRatePerHour));
        setMinRate(String(activePol.minRate));
        setMaxRate(String(activePol.maxRate));
        setVerifiedPct(String(activePol.verifiedBonusPercent));
        setMonthlyCap(String(activePol.monthlyEarnCap));
        setDecayPct(String(activePol.monthlyDecayPercent));
        setCancelPenalty(String(activePol.cancellationPenalty));
        setNoShowPenalty(String(activePol.noShowPenalty));
      }
    } catch (err) {
      setError(formatErr(err));
    } finally {
      setLoading(false);
    }
  }, [creditApi]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const handleCreateGrant = async (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = createGrantSchema.safeParse({
      userId: grantUserId,
      sourceType: grantSource,
      suggestedCredits: grantAmount,
      remarks: grantRemarks || undefined,
      autoApprove: grantAutoApprove,
    });
    if (!parsed.success) {
      toast({
        tone: 'error',
        title: 'Invalid grant nomination',
        description: parsed.error.issues[0]?.message ?? 'Check fields cleanly.',
      });
      return;
    }
    try {
      await creditApi.createGrant(parsed.data);
      toast({ tone: 'success', title: 'Credit grant saved' });
      setGrantUserId('');
      setGrantRemarks('');
      await loadAll();
    } catch (err) {
      toast({ tone: 'error', title: 'Grant failed', description: formatErr(err) });
    }
  };

  const handleDecideGrant = async (grant: CollegeCreditGrantDto, approve: boolean) => {
    try {
      await creditApi.decideGrant(grant.id, {
        approve,
        approvedCredits: approve ? grant.suggestedCredits : 0,
        remarks: approve ? 'Approved by Faculty Admin' : 'Declined by Faculty Admin',
      });
      toast({
        tone: 'success',
        title: approve ? `Approved ${grant.suggestedCredits} Cr grant` : 'Grant rejected',
      });
      await loadAll();
    } catch (err) {
      toast({ tone: 'error', title: 'Decision failed', description: formatErr(err) });
    }
  };

  const handleCreateReward = async (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = saveRewardCatalogSchema.safeParse({
      title: rewardTitle,
      description: rewardDesc,
      category: rewardCategory,
      creditCost: rewardCost,
      stockRemaining: rewardStock,
      active: true,
    });
    if (!parsed.success) {
      toast({
        tone: 'error',
        title: 'Invalid reward item',
        description: parsed.error.issues[0]?.message ?? 'Check reward inputs.',
      });
      return;
    }
    try {
      await creditApi.createReward(parsed.data);
      toast({ tone: 'success', title: 'Reward catalog item added' });
      setRewardTitle('');
      setRewardDesc('');
      await loadAll();
    } catch (err) {
      toast({ tone: 'error', title: 'Create reward failed', description: formatErr(err) });
    }
  };

  const handleDecideRedemption = async (id: number, status: RedemptionStatus) => {
    try {
      await creditApi.decideRedemption(id, {
        status,
        remarks:
          status === 'REJECTED'
            ? 'Declined & refunded by Faculty Admin'
            : `Marked ${status} by Faculty Admin`,
      });
      toast({ tone: 'success', title: `Redemption #${id} marked ${status}` });
      await loadAll();
    } catch (err) {
      toast({ tone: 'error', title: 'Redemption update failed', description: formatErr(err) });
    }
  };

  const handleResolveDispute = async (dispute: CreditDisputeDto) => {
    const resolution = (resolutionText[dispute.id] ?? '').trim();
    if (resolution.length < 5) {
      toast({
        tone: 'error',
        title: 'Resolution note too short',
        description: 'Enter at least 5 characters explaining the decision.',
      });
      return;
    }
    const creditUserId = disputeAdjustUser[dispute.id]?.trim()
      ? Number(disputeAdjustUser[dispute.id])
      : undefined;
    const adjustmentAmount = disputeAdjustAmt[dispute.id]?.trim()
      ? Number(disputeAdjustAmt[dispute.id])
      : undefined;
    try {
      await creditApi.resolveDispute(dispute.id, {
        resolution,
        creditUserId,
        adjustmentAmount,
      });
      toast({ tone: 'success', title: `Dispute #${dispute.id} resolved` });
      await loadAll();
    } catch (err) {
      toast({ tone: 'error', title: 'Resolve dispute failed', description: formatErr(err) });
    }
  };

  const handleAdjustWallet = async (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = adminCreditAdjustmentSchema.safeParse({
      userId: adjUserId,
      amount: adjAmount,
      reason: adjReason,
    });
    if (!parsed.success) {
      toast({
        tone: 'error',
        title: 'Invalid adjustment',
        description: parsed.error.issues[0]?.message ?? 'Check fields cleanly.',
      });
      return;
    }
    try {
      const updated = await creditApi.adjustWallet(parsed.data);
      toast({
        tone: 'success',
        title: `Wallet #${updated.userId} adjusted`,
        description: `New balance: ${updated.balance.toFixed(2)} Cr`,
      });
      setAdjUserId('');
      setAdjAmount('');
      setAdjReason('');
    } catch (err) {
      toast({ tone: 'error', title: 'Adjustment failed', description: formatErr(err) });
    }
  };

  const handleFreezeToggle = async (frozen: boolean) => {
    const idNum = Number(freezeUserId);
    if (!idNum || idNum <= 0) {
      toast({ tone: 'error', title: 'Enter a valid User ID' });
      return;
    }
    try {
      const updated = await creditApi.setWalletFrozen(idNum, frozen);
      toast({
        tone: 'success',
        title: `Wallet #${updated.userId} ${updated.frozen ? 'frozen' : 'unfrozen'}`,
      });
    } catch (err) {
      toast({ tone: 'error', title: 'Wallet lock failed', description: formatErr(err) });
    }
  };

  const handlePublishPolicy = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const created = await creditApi.createPolicy({
        welcomeBonus: Number(welcomeBonus),
        baseRatePerHour: Number(baseRate),
        minRate: Number(minRate),
        maxRate: Number(maxRate),
        verifiedBonusPercent: Number(verifiedPct),
        monthlyEarnCap: Number(monthlyCap),
        monthlyDecayPercent: Number(decayPct),
        cancellationPenalty: Number(cancelPenalty),
        noShowPenalty: Number(noShowPenalty),
      });
      toast({ tone: 'success', title: `Published Policy v${created.version}` });
      await loadAll();
    } catch (err) {
      toast({ tone: 'error', title: 'Policy update failed', description: formatErr(err) });
    }
  };

  const pendingGrantsCount = grants.filter((g) => g.status === 'PENDING_APPROVAL').length;
  const pendingRedemptionsCount = redemptions.filter((r) => r.status === 'REQUESTED').length;
  const openDisputesCount = disputes.filter((d) => d.status === 'OPEN').length;

  return (
    <AdminShell title="Credit Governance & Policy Console">
      {error && <Alert tone="error">{error}</Alert>}

      {/* Slate Navy Summary Strip */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <div className="rounded-2xl border border-mist/35 bg-white p-4 shadow-frost-sm dark:border-mist/25 dark:bg-dusk-900">
          <p className="text-[11px] font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
            Pending Faculty Grants
          </p>
          <p className="mt-1 font-display text-2xl font-extrabold text-navy-900 dark:text-white">
            {pendingGrantsCount}
          </p>
        </div>
        <div className="rounded-2xl border border-mist/35 bg-white p-4 shadow-frost-sm dark:border-mist/25 dark:bg-dusk-900">
          <p className="text-[11px] font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
            Pending Reward Fulfillments
          </p>
          <p className="mt-1 font-display text-2xl font-extrabold text-navy-900 dark:text-white">
            {pendingRedemptionsCount}
          </p>
        </div>
        <div className="rounded-2xl border border-mist/35 bg-white p-4 shadow-frost-sm dark:border-mist/25 dark:bg-dusk-900">
          <p className="text-[11px] font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
            Open Settlement Disputes
          </p>
          <p className="mt-1 font-display text-2xl font-extrabold text-navy-900 dark:text-white">
            {openDisputesCount}
          </p>
        </div>
      </div>

      {/* Tab Navigation */}
      <div className="flex flex-wrap gap-2 border-b border-mist/30 pb-3 dark:border-mist/20">
        {TABS.map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => setTab(t.id)}
            className={`rounded-xl px-4 py-2 text-xs font-bold transition ${
              tab === t.id
                ? 'bg-navy-600 text-white shadow-frost-sm'
                : 'border border-mist/35 bg-white text-navy-800 hover:bg-frost/50 dark:border-mist/25 dark:bg-dusk-900 dark:text-frost'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {loading && <p className="text-sm text-mist-dark">Loading campus credit governance…</p>}

      {/* Tab 1: Faculty Credit Grants Queue */}
      {tab === 'grants' && (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <div className="lg:col-span-5">
            <Card
              title="Nominate College Credit Grant"
              subtitle="Award official honors or bonus credits directly to high-impact peers."
            >
              <form onSubmit={(e) => void handleCreateGrant(e)} className="space-y-3">
                <Input
                  label="Recipient User ID"
                  type="number"
                  value={grantUserId}
                  onChange={(e) => setGrantUserId(e.target.value)}
                  placeholder="e.g. 22"
                />
                <Select
                  label="Grant Source"
                  value={grantSource}
                  onChange={(e) => setGrantSource(e.target.value as GrantSourceType)}
                  options={GRANT_SOURCE_OPTIONS.map((o) => ({ value: o.value, label: o.label }))}
                />
                <Input
                  label="Suggested Credits"
                  type="number"
                  step="0.5"
                  value={grantAmount}
                  onChange={(e) => setGrantAmount(e.target.value)}
                />
                <Input
                  label="Faculty Remarks"
                  value={grantRemarks}
                  onChange={(e) => setGrantRemarks(e.target.value)}
                  placeholder="e.g. Top Python workshop mentor"
                />
                <label className="flex items-center gap-2 text-xs font-medium text-navy-800 dark:text-frost">
                  <input
                    type="checkbox"
                    checked={grantAutoApprove}
                    onChange={(e) => setGrantAutoApprove(e.target.checked)}
                  />
                  Auto-approve and credit wallet immediately
                </label>
                <Button type="submit" className="w-full">
                  Create Credit Grant
                </Button>
              </form>
            </Card>
          </div>

          <div className="lg:col-span-7">
            <Card
              title="Faculty Credit Grants Queue"
              subtitle="Approve or reject pending honors credit awards."
            >
              {grants.length === 0 ? (
                <p className="text-xs text-mist-dark">No grant nominations recorded yet.</p>
              ) : (
                <div className="space-y-3">
                  {grants.map((g) => (
                    <div
                      key={g.id}
                      className="flex flex-col justify-between gap-3 rounded-2xl border border-mist/30 bg-frost/25 p-4 dark:border-mist/20 dark:bg-dusk-950/60 sm:flex-row sm:items-center"
                    >
                      <div className="space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-display text-sm font-bold text-navy-900 dark:text-white">
                            {g.userName} (#{g.userId})
                          </span>
                          <Badge tone={g.status === 'APPROVED' ? 'success' : g.status === 'REJECTED' ? 'danger' : 'terracotta'}>
                            {g.status}
                          </Badge>
                        </div>
                        <p className="font-mono text-xs text-navy-700 dark:text-frost">
                          {g.sourceType} · Suggested {g.suggestedCredits.toFixed(2)} Cr
                          {g.approvedCredits != null ? ` · Approved ${g.approvedCredits.toFixed(2)} Cr` : ''}
                        </p>
                        {g.remarks && <p className="text-xs text-mist-dark">{g.remarks}</p>}
                      </div>
                      {g.status === 'PENDING_APPROVAL' && (
                        <div className="flex shrink-0 gap-2">
                          <Button size="sm" onClick={() => void handleDecideGrant(g, true)}>
                            Approve Grant
                          </Button>
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={() => void handleDecideGrant(g, false)}
                          >
                            Reject
                          </Button>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </Card>
          </div>
        </div>
      )}

      {/* Tab 2: Rewards Catalog & Redemptions */}
      {tab === 'rewards' && (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <div className="space-y-6 lg:col-span-5">
            <Card title="Add Campus Reward Item" subtitle="Publish new perks to Student & Mentor stores.">
              <form onSubmit={(e) => void handleCreateReward(e)} className="space-y-3">
                <Input
                  label="Reward Title"
                  value={rewardTitle}
                  onChange={(e) => setRewardTitle(e.target.value)}
                  placeholder="e.g. Cloud Sandbox Lab Pass"
                />
                <Input
                  label="Description"
                  value={rewardDesc}
                  onChange={(e) => setRewardDesc(e.target.value)}
                  placeholder="30-day GPU & cloud workstation access"
                />
                <Select
                  label="Category"
                  value={rewardCategory}
                  onChange={(e) => setRewardCategory(e.target.value as RewardCategory)}
                  options={REWARD_CATEGORY_OPTIONS.filter((o) => o.value !== 'ALL').map((o) => ({
                    value: o.value,
                    label: o.label,
                  }))}
                />
                <div className="grid grid-cols-2 gap-3">
                  <Input
                    label="Credit Cost"
                    type="number"
                    value={rewardCost}
                    onChange={(e) => setRewardCost(e.target.value)}
                  />
                  <Input
                    label="Stock"
                    type="number"
                    value={rewardStock}
                    onChange={(e) => setRewardStock(e.target.value)}
                  />
                </div>
                <Button type="submit" className="w-full">
                  Publish Reward
                </Button>
              </form>
            </Card>

            <Card title="Active Catalog" subtitle={`${rewards.length} configured campus rewards.`}>
              <ul className="space-y-2 text-xs">
                {rewards.map((item) => (
                  <li
                    key={item.id}
                    className="flex items-center justify-between rounded-xl border border-mist/30 bg-frost/20 px-3 py-2 dark:border-mist/20 dark:bg-dusk-950/60"
                  >
                    <div>
                      <p className="font-semibold text-navy-900 dark:text-white">{item.title}</p>
                      <p className="font-mono text-[11px] text-mist-dark">
                        {item.category} · {item.creditCost.toFixed(2)} Cr · {item.stockRemaining} left
                      </p>
                    </div>
                    <Badge tone={item.active ? 'success' : 'neutral'}>
                      {item.active ? 'ACTIVE' : 'PAUSED'}
                    </Badge>
                  </li>
                ))}
              </ul>
            </Card>
          </div>

          <div className="lg:col-span-7">
            <Card
              title="Student & Mentor Redemption Approvals"
              subtitle="Approve, fulfill, or reject (automatic refund + inventory restore)."
            >
              {redemptions.length === 0 ? (
                <p className="text-xs text-mist-dark">No reward redemptions submitted yet.</p>
              ) : (
                <div className="space-y-3">
                  {redemptions.map((r) => (
                    <div
                      key={r.id}
                      className="flex flex-col justify-between gap-3 rounded-2xl border border-mist/30 bg-frost/25 p-4 dark:border-mist/20 dark:bg-dusk-950/60 sm:flex-row sm:items-center"
                    >
                      <div className="space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-display text-sm font-bold text-navy-900 dark:text-white">
                            {r.rewardTitle}
                          </span>
                          <Badge tone={r.status === 'FULFILLED' ? 'success' : r.status === 'REJECTED' ? 'danger' : 'terracotta'}>
                            {r.status}
                          </Badge>
                        </div>
                        <p className="font-mono text-[11px] text-mist-dark">
                          {r.userName ?? 'Campus Member'} · {r.creditsSpent.toFixed(2)} Cr · {formatIstDateTime(r.createdAt)}
                        </p>
                      </div>
                      {(r.status === 'REQUESTED' || r.status === 'APPROVED') && (
                        <div className="flex shrink-0 gap-2">
                          <Button
                            size="sm"
                            onClick={() => void handleDecideRedemption(r.id, 'FULFILLED')}
                          >
                            Fulfill
                          </Button>
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={() => void handleDecideRedemption(r.id, 'REJECTED')}
                          >
                            Reject &amp; Refund
                          </Button>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </Card>
          </div>
        </div>
      )}

      {/* Tab 3: Disputes Queue */}
      {tab === 'disputes' && (
        <Card
          title="Credit Settlement Disputes"
          subtitle="Resolve peer settlement disputes with optional compensating wallet adjustments."
        >
          {disputes.length === 0 ? (
            <p className="text-xs text-mist-dark">No credit disputes filed.</p>
          ) : (
            <div className="space-y-4">
              {disputes.map((d) => (
                <div
                  key={d.id}
                  className="rounded-2xl border border-mist/30 bg-frost/25 p-4 dark:border-mist/20 dark:bg-dusk-950/60"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono text-sm font-bold text-navy-900 dark:text-white">
                      Dispute #{d.id} · Session #{d.sessionId}
                    </span>
                    <Badge tone={d.status === 'RESOLVED' ? 'success' : 'terracotta'}>
                      {d.status}
                    </Badge>
                  </div>
                  <p className="mt-1.5 text-sm text-navy-800 dark:text-frost">{d.reason}</p>

                  {d.status === 'OPEN' ? (
                    <div className="mt-3 grid grid-cols-1 gap-3 border-t border-mist/25 pt-3 sm:grid-cols-4">
                      <div className="sm:col-span-2">
                        <Input
                          label={`Resolution Note #${d.id}`}
                          value={resolutionText[d.id] ?? ''}
                          onChange={(e) =>
                            setResolutionText((p) => ({ ...p, [d.id]: e.target.value }))
                          }
                          placeholder="Verified session drop log; refunding 4 Cr"
                        />
                      </div>
                      <Input
                        label="Adjust User ID (optional)"
                        type="number"
                        value={disputeAdjustUser[d.id] ?? String(d.raisedBy)}
                        onChange={(e) =>
                          setDisputeAdjustUser((p) => ({ ...p, [d.id]: e.target.value }))
                        }
                      />
                      <Input
                        label="Credit Delta (optional)"
                        type="number"
                        step="0.5"
                        value={disputeAdjustAmt[d.id] ?? ''}
                        onChange={(e) =>
                          setDisputeAdjustAmt((p) => ({ ...p, [d.id]: e.target.value }))
                        }
                        placeholder="e.g. 4.00"
                      />
                      <div className="sm:col-span-4">
                        <Button size="sm" onClick={() => void handleResolveDispute(d)}>
                          Resolve Dispute #{d.id}
                        </Button>
                      </div>
                    </div>
                  ) : (
                    d.resolution && (
                      <p className="mt-2 rounded-xl bg-champagne/40 px-3 py-2 text-xs font-medium text-navy-900 dark:bg-champagne/10 dark:text-champagne">
                        Resolution: {d.resolution}
                      </p>
                    )
                  )}
                </div>
              ))}
            </div>
          )}
        </Card>
      )}

      {/* Tab 4: Manual Adjustments & Wallet Freeze */}
      {tab === 'adjustments' && (
        <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
          <Card
            title="Manual Credit Adjustment"
            subtitle="Every manual delta is recorded transparently in the student's credit history."
          >
            <form onSubmit={(e) => void handleAdjustWallet(e)} className="space-y-3">
              <Input
                label="Target User ID"
                type="number"
                value={adjUserId}
                onChange={(e) => setAdjUserId(e.target.value)}
                placeholder="e.g. 10"
              />
              <Input
                label="Amount (+ credit or - debit)"
                type="number"
                step="0.5"
                value={adjAmount}
                onChange={(e) => setAdjAmount(e.target.value)}
                placeholder="e.g. 12.00"
              />
              <Input
                label="Audit Reason"
                value={adjReason}
                onChange={(e) => setAdjReason(e.target.value)}
                placeholder="e.g. Hackathon volunteering award"
              />
              <Button type="submit" className="w-full">
                Apply Manual Adjustment
              </Button>
            </form>
          </Card>

          <Card
            title="Wallet Freeze Control"
            subtitle="Temporarily lock or unlock a student/mentor credit wallet."
          >
            <div className="space-y-4">
              <Input
                label="User ID to Freeze / Unfreeze"
                type="number"
                value={freezeUserId}
                onChange={(e) => setFreezeUserId(e.target.value)}
                placeholder="e.g. 10"
              />
              <div className="flex gap-2">
                <Button variant="secondary" onClick={() => void handleFreezeToggle(true)}>
                  Freeze Wallet
                </Button>
                <Button onClick={() => void handleFreezeToggle(false)}>Unfreeze Wallet</Button>
              </div>
            </div>
          </Card>
        </div>
      )}

      {/* Tab 5: Versioned Policy Manager */}
      {tab === 'policies' && (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <div className="lg:col-span-7">
            <Card
              title="Publish New Credit Policy Version"
              subtitle="Creates a new immutable version and marks prior versions inactive."
            >
              <form onSubmit={(e) => void handlePublishPolicy(e)} className="grid grid-cols-2 gap-3 sm:grid-cols-3">
                <Input label="Welcome Bonus" type="number" step="0.5" value={welcomeBonus} onChange={(e) => setWelcomeBonus(e.target.value)} />
                <Input label="Base Rate / Hr" type="number" step="0.5" value={baseRate} onChange={(e) => setBaseRate(e.target.value)} />
                <Input label="Min Rate" type="number" step="0.5" value={minRate} onChange={(e) => setMinRate(e.target.value)} />
                <Input label="Max Rate" type="number" step="0.5" value={maxRate} onChange={(e) => setMaxRate(e.target.value)} />
                <Input label="Verified Bonus %" type="number" step="1" value={verifiedPct} onChange={(e) => setVerifiedPct(e.target.value)} />
                <Input label="Monthly Earn Cap" type="number" step="5" value={monthlyCap} onChange={(e) => setMonthlyCap(e.target.value)} />
                <Input label="Monthly Decay %" type="number" step="1" value={decayPct} onChange={(e) => setDecayPct(e.target.value)} />
                <Input label="Cancel Penalty" type="number" step="0.5" value={cancelPenalty} onChange={(e) => setCancelPenalty(e.target.value)} />
                <Input label="No-Show Penalty" type="number" step="0.5" value={noShowPenalty} onChange={(e) => setNoShowPenalty(e.target.value)} />
                <div className="col-span-2 sm:col-span-3 pt-2">
                  <Button type="submit">Activate New Policy Version</Button>
                </div>
              </form>
            </Card>
          </div>

          <div className="lg:col-span-5">
            <Card title="Policy History" subtitle="Immutable credit policy versions.">
              <ul className="space-y-2 text-xs">
                {policies.map((p) => (
                  <li
                    key={p.id}
                    className="rounded-xl border border-mist/30 bg-frost/25 p-3 dark:border-mist/20 dark:bg-dusk-950/60"
                  >
                    <div className="flex items-center justify-between">
                      <span className="font-mono font-bold text-navy-900 dark:text-white">
                        Policy v{p.version}
                      </span>
                      <Badge tone={p.active ? 'success' : 'neutral'}>
                        {p.active ? 'ACTIVE' : 'ARCHIVED'}
                      </Badge>
                    </div>
                    <p className="mt-1 font-mono text-[11px] text-mist-dark">
                      Welcome {p.welcomeBonus} Cr · Cap {p.monthlyEarnCap} Cr · Decay {p.monthlyDecayPercent}%
                    </p>
                  </li>
                ))}
              </ul>
            </Card>
          </div>
        </div>
      )}
    </AdminShell>
  );
};
