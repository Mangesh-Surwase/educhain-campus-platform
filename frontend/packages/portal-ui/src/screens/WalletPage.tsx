import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  EduChainApiError,
  type CreditDisputeDto,
  type LedgerEntryDto,
  type LedgerEntryType,
  type PageMeta,
  type WalletDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  AnimatedCounter,
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  ProgressRing,
  Skeleton,
  Textarea,
  useToast,
} from '@educhain/ui';
import {
  creditDisputeSchema,
  formatIstDateTime,
  LEDGER_FILTER_OPTIONS,
  type CreditDisputeFormValues,
} from '@educhain/utils';
import {
  AlertTriangle,
  ArrowDownLeft,
  ArrowUpRight,
  Coins,
  Gift,
  Lock,
  Scale,
  ShieldAlert,
  Trophy,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface WalletPageProps {
  portalName: string;
}

const ENTRY_TYPE_LABELS: Record<LedgerEntryType, string> = {
  WELCOME_BONUS: 'Welcome Bonus',
  ESCROW_HOLD: 'Reserved Credits',
  ESCROW_RELEASE: 'Released Credits',
  TEACH_EARN: 'Teaching Earn',
  LEARN_SPEND: 'Session Spend',
  QUALITY_BONUS: 'Quality Bonus',
  PENALTY: 'Policy Penalty',
  DECAY: 'Monthly Decay',
  ADMIN_ADJUST: 'Admin Adjustment',
  REFUND: 'Refund',
  FACULTY_CREDIT_GRANT: 'Faculty Grant',
  REWARD_REDEEM: 'Reward Redeem',
};

function formatApiError(err: unknown): string {
  if (err instanceof EduChainApiError) {
    return err.message;
  }
  return err instanceof Error ? err.message : 'Unable to process credit request.';
}

export const WalletPage: React.FC<WalletPageProps> = ({ portalName }) => {
  const { creditApi } = useAuth();
  const { toast } = useToast();

  const [wallet, setWallet] = useState<WalletDto | null>(null);
  const [ledger, setLedger] = useState<LedgerEntryDto[]>([]);
  const [meta, setMeta] = useState<PageMeta>({
    page: 0,
    size: 12,
    totalElements: 0,
    totalPages: 0,
  });
  const [entryFilter, setEntryFilter] = useState<'ALL' | LedgerEntryType>('ALL');
  const [disputes, setDisputes] = useState<CreditDisputeDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [disputeOpen, setDisputeOpen] = useState(false);

  const disputeForm = useForm<CreditDisputeFormValues>({
    resolver: zodResolver(creditDisputeSchema),
    defaultValues: { sessionId: 0, reason: '' },
  });

  const loadWalletAndDisputes = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [walletData, disputesData] = await Promise.all([
        creditApi.getWallet(),
        creditApi.listMyDisputes(),
      ]);
      setWallet(walletData);
      setDisputes(Array.isArray(disputesData) ? disputesData : []);
    } catch (err) {
      setError(formatApiError(err));
    } finally {
      setLoading(false);
    }
  }, [creditApi]);

  const loadLedger = useCallback(
    async (page = 0, filter: 'ALL' | LedgerEntryType = entryFilter) => {
      try {
        const res = await creditApi.getLedger({
          page,
          size: 12,
          ...(filter !== 'ALL' ? { entryType: filter } : {}),
        });
        setLedger(res.items);
        setMeta(res.meta);
      } catch (err) {
        setError(formatApiError(err));
      }
    },
    [creditApi, entryFilter],
  );

  useEffect(() => {
    void loadWalletAndDisputes();
  }, [loadWalletAndDisputes]);

  useEffect(() => {
    void loadLedger(0, entryFilter);
  }, [entryFilter, loadLedger]);

  const onSubmitDispute = disputeForm.handleSubmit(async (values) => {
    try {
      await creditApi.openDispute({
        sessionId: values.sessionId,
        reason: values.reason,
      });
      toast({
        tone: 'success',
        title: 'Credit dispute submitted',
        description: 'Faculty Admin will review session logs and respond here.',
      });
      disputeForm.reset({ sessionId: 0, reason: '' });
      setDisputeOpen(false);
      await loadWalletAndDisputes();
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Unable to submit dispute',
        description: formatApiError(err),
      });
    }
  });

  const capPct =
    wallet && wallet.monthlyEarnCap > 0
      ? Math.min(100, Math.round((wallet.earnedThisMonth / wallet.monthlyEarnCap) * 100))
      : 0;

  return (
    <PortalShell portalName={portalName}>
      {error && <Alert tone="error">{error}</Alert>}

      {wallet?.frozen && (
        <Alert tone="warning">
          Your credit wallet is currently frozen pending Faculty Admin review. Existing escrows are
          preserved, but new paid requests or reward redemptions are paused.
        </Alert>
      )}

      {/* Champagne & Deep Slate Credit Balance Hero */}
      <section className="relative overflow-hidden rounded-3xl border border-terracotta/30 bg-gradient-to-br from-champagne/70 via-white to-frost/55 p-6 shadow-frost-md dark:border-champagne/25 dark:from-navy-800 dark:via-dusk-900 dark:to-dusk-950 sm:p-8">
        {loading && !wallet ? (
          <div className="grid gap-6 lg:grid-cols-12">
            <Skeleton className="h-36 lg:col-span-8" />
            <Skeleton className="h-36 lg:col-span-4" />
          </div>
        ) : (
          <div className="grid items-center gap-6 lg:grid-cols-12">
            <div className="space-y-4 lg:col-span-8">
              <div className="flex flex-wrap items-center gap-2">
                <Badge tone="terracotta">Campus Credit History</Badge>
                {wallet?.frozen ? (
                  <Badge tone="danger">
                    <Lock className="mr-1 h-3 w-3" aria-hidden="true" />
                    Frozen
                  </Badge>
                ) : (
                  <Badge tone="success">Active &amp; Reconciled</Badge>
                )}
              </div>

              <div>
                <p className="text-xs font-semibold uppercase tracking-wider text-navy-700 dark:text-champagne">
                  Spendable Credit Balance
                </p>
                <div className="mt-1 flex items-baseline gap-2">
                  <span className="font-display text-4xl font-extrabold tracking-tight text-navy-900 dark:text-white sm:text-5xl">
                    <AnimatedCounter value={wallet?.balance ?? 0} decimals={2} durationMs={500} />
                  </span>
                  <span className="font-mono text-lg font-bold text-terracotta">Cr</span>
                </div>
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <div className="rounded-2xl border border-mist/30 bg-white/85 px-4 py-3 dark:border-mist/20 dark:bg-dusk-950/60">
                  <p className="text-[11px] font-medium text-mist-dark dark:text-mist-light">
                    Reserved for Sessions
                  </p>
                  <p className="mt-0.5 font-mono text-lg font-bold text-navy-900 dark:text-frost">
                    {(wallet?.escrowHeld ?? 0).toFixed(2)} Cr
                  </p>
                </div>
                <div className="rounded-2xl border border-mist/30 bg-white/85 px-4 py-3 dark:border-mist/20 dark:bg-dusk-950/60">
                  <p className="text-[11px] font-medium text-mist-dark dark:text-mist-light">
                    Lifetime Earned
                  </p>
                  <p className="mt-0.5 font-mono text-lg font-bold text-emerald-700 dark:text-emerald-300">
                    +{(wallet?.lifetimeEarned ?? 0).toFixed(2)} Cr
                  </p>
                </div>
                <div className="rounded-2xl border border-mist/30 bg-white/85 px-4 py-3 dark:border-mist/20 dark:bg-dusk-950/60">
                  <p className="text-[11px] font-medium text-mist-dark dark:text-mist-light">
                    Lifetime Spent
                  </p>
                  <p className="mt-0.5 font-mono text-lg font-bold text-terracotta-700 dark:text-champagne">
                    {(wallet?.lifetimeSpent ?? 0).toFixed(2)} Cr
                  </p>
                </div>
              </div>

              <div className="flex flex-wrap gap-2.5 pt-1">
                <Link to="/rewards">
                  <Button variant="primary" size="sm">
                    <Gift className="h-4 w-4" aria-hidden="true" />
                    Redeem Perks
                  </Button>
                </Link>
                <Link to="/leaderboard">
                  <Button variant="secondary" size="sm">
                    <Trophy className="h-4 w-4" aria-hidden="true" />
                    View Leaderboard
                  </Button>
                </Link>
                <Button variant="ghost" size="sm" onClick={() => setDisputeOpen(true)}>
                  <Scale className="h-4 w-4" aria-hidden="true" />
                  Dispute Settlement
                </Button>
              </div>
            </div>

            {/* Monthly Earn Cap Ring */}
            <div className="lg:col-span-4">
              <div className="flex flex-col items-center rounded-2xl border border-mist/30 bg-white/85 p-5 text-center shadow-frost-sm backdrop-blur-md dark:border-mist/20 dark:bg-dusk-950/75">
                <ProgressRing
                  value={capPct}
                  size={120}
                  strokeWidth={10}
                  label="Month Cap"
                  sublabel={`${(wallet?.earnedThisMonth ?? 0).toFixed(1)} / ${(wallet?.monthlyEarnCap ?? 120).toFixed(0)} Cr`}
                />
                <p className="mt-3 text-xs leading-relaxed text-mist-dark dark:text-mist-light">
                  Teaching &amp; quality bonuses count toward the monthly{' '}
                  <span className="font-mono font-semibold text-navy-900 dark:text-champagne">
                    {(wallet?.monthlyEarnCap ?? 120).toFixed(0)} Cr
                  </span>{' '}
                  anti-inflation cap.
                </p>
              </div>
            </div>
          </div>
        )}
      </section>

      {/* Immutable Ledger + My Disputes Split */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="space-y-4 lg:col-span-8">
          <Card
            title="Transaction History"
            subtitle="Every welcome bonus, session credit hold, completion payout, and reward redemption."
          >
            {/* Entry Type Filter Chips */}
            <div className="mb-4 flex flex-wrap gap-1.5">
              {LEDGER_FILTER_OPTIONS.slice(0, 8).map((opt) => {
                const selected = entryFilter === opt.value;
                return (
                  <button
                    key={opt.value}
                    type="button"
                    onClick={() => setEntryFilter(opt.value)}
                    className={`rounded-full px-3 py-1 text-xs font-medium transition ${
                      selected
                        ? 'bg-navy-600 text-white shadow-frost-sm dark:bg-terracotta'
                        : 'bg-frost/55 text-navy-700 hover:bg-frost dark:bg-dusk-950 dark:text-mist-light dark:hover:bg-dusk-800'
                    }`}
                  >
                    {opt.label}
                  </button>
                );
              })}
            </div>

            {ledger.length === 0 ? (
              <EmptyState
                variant="inbox"
                title="No transactions match this filter"
                description="Completed sessions, reserved credits, and reward redemptions will appear here automatically."
              />
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[540px] border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-mist/30 text-[11px] font-semibold uppercase tracking-wider text-mist-dark dark:border-mist/20 dark:text-mist-light">
                      <th className="py-2.5 pr-3">Event</th>
                      <th className="py-2.5 pr-3">Details</th>
                      <th className="py-2.5 pr-3 text-right">Amount</th>
                      <th className="py-2.5 text-right">Balance After</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-mist/20 dark:divide-mist/15">
                    {ledger.map((row) => {
                      const isPositive = row.amount > 0;
                      const isNegative = row.amount < 0;
                      return (
                        <tr
                          key={row.id}
                          className="transition hover:bg-frost/25 dark:hover:bg-dusk-950/50"
                        >
                          <td className="py-3 pr-3 align-top">
                            <Badge
                              tone={
                                isPositive ? 'success' : isNegative ? 'terracotta' : 'neutral'
                              }
                            >
                              {ENTRY_TYPE_LABELS[row.entryType] ?? row.entryType}
                            </Badge>
                            <p className="mt-1 font-mono text-[11px] text-mist-dark dark:text-mist-light">
                              {formatIstDateTime(row.createdAt)}
                            </p>
                          </td>
                          <td className="py-3 pr-3 align-top">
                            <p className="font-medium text-navy-900 dark:text-white">
                              {row.description}
                            </p>
                            {row.relatedType && row.relatedId != null && (
                              <p className="mt-0.5 font-mono text-[11px] text-mist-dark dark:text-mist-light">
                                {row.relatedType} #{row.relatedId}
                              </p>
                            )}
                          </td>
                          <td className="py-3 pr-3 text-right align-top font-mono font-bold">
                            <span
                              className={`inline-flex items-center gap-0.5 ${
                                isPositive
                                  ? 'text-emerald-700 dark:text-emerald-300'
                                  : isNegative
                                    ? 'text-terracotta-700 dark:text-champagne'
                                    : 'text-navy-700 dark:text-frost'
                              }`}
                            >
                              {isPositive ? (
                                <ArrowDownLeft className="h-3.5 w-3.5" aria-hidden="true" />
                              ) : isNegative ? (
                                <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
                              ) : (
                                <Coins className="h-3.5 w-3.5" aria-hidden="true" />
                              )}
                              {isPositive ? '+' : ''}
                              {row.amount.toFixed(2)} Cr
                            </span>
                          </td>
                          <td className="py-3 text-right align-top font-mono text-xs text-navy-800 dark:text-frost">
                            <div>{row.balanceAfter.toFixed(2)} Cr</div>
                            {row.escrowAfter > 0 && (
                              <div className="text-[11px] text-mist-dark dark:text-mist-light">
                                ({row.escrowAfter.toFixed(2)} reserved)
                              </div>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}

            {meta.totalPages > 1 && (
              <div className="mt-4 flex items-center justify-between border-t border-mist/25 pt-3 text-xs">
                <span className="font-mono text-mist-dark dark:text-mist-light">
                  Page {meta.page + 1} of {meta.totalPages} ({meta.totalElements} entries)
                </span>
                <div className="flex gap-2">
                  <Button
                    variant="secondary"
                    size="sm"
                    disabled={meta.page <= 0}
                    onClick={() => void loadLedger(meta.page - 1)}
                  >
                    Previous
                  </Button>
                  <Button
                    variant="secondary"
                    size="sm"
                    disabled={meta.page + 1 >= meta.totalPages}
                    onClick={() => void loadLedger(meta.page + 1)}
                  >
                    Next
                  </Button>
                </div>
              </div>
            )}
          </Card>
        </div>

        {/* Right Sidebar: Disputes & Credit Policy Tips */}
        <div className="space-y-4 lg:col-span-4">
          <Card
            title="Settlement Disputes"
            subtitle="Track Faculty Admin review of session settlement or penalty adjustments."
            action={
              <Button variant="secondary" size="sm" onClick={() => setDisputeOpen(true)}>
                New Dispute
              </Button>
            }
          >
            {disputes.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-mist/35 bg-frost/20 p-4 text-xs text-mist-dark dark:border-mist/20 dark:bg-dusk-950/50 dark:text-mist-light">
                No credit disputes filed. If a classroom settled unfairly due to technical drops,
                open a dispute with the Session ID.
              </div>
            ) : (
              <ul className="space-y-2.5">
                {disputes.map((d) => (
                  <li
                    key={d.id}
                    className="rounded-2xl border border-mist/30 bg-frost/25 p-3 text-xs dark:border-mist/20 dark:bg-dusk-950/60"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-mono font-semibold text-navy-900 dark:text-white">
                        Session #{d.sessionId}
                      </span>
                      <Badge tone={d.status === 'RESOLVED' ? 'success' : 'terracotta'}>
                        {d.status}
                      </Badge>
                    </div>
                    <p className="mt-1.5 text-navy-800 dark:text-frost/90">{d.reason}</p>
                    {d.resolution && (
                      <p className="mt-2 rounded-xl bg-champagne/45 p-2 text-[11px] font-medium text-navy-900 dark:bg-champagne/10 dark:text-champagne">
                        Resolution: {d.resolution}
                      </p>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </Card>

          <Card title="How Credits Work">
            <ul className="space-y-2 text-xs text-navy-700 dark:text-frost/85">
              <li className="flex items-start gap-2">
                <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-terracotta" aria-hidden="true" />
                <span>
                  Mutual skill swaps settle at <strong>0.00 Cr</strong> with full transcript
                  tracking.
                </span>
              </li>
              <li className="flex items-start gap-2">
                <Coins className="mt-0.5 h-4 w-4 shrink-0 text-terracotta" aria-hidden="true" />
                <span>
                  Verified skills &amp; 4.5+ ratings earn up to <strong>+21% bonus credits</strong>.
                </span>
              </li>
              <li className="flex items-start gap-2">
                <AlertTriangle
                  className="mt-0.5 h-4 w-4 shrink-0 text-terracotta"
                  aria-hidden="true"
                />
                <span>
                  Balances above <strong>100 Cr</strong> decay 5% monthly on excess balance to keep
                  campus credits circulating.
                </span>
              </li>
            </ul>
          </Card>
        </div>
      </div>

      {/* Dispute Settlement Modal */}
      <Modal
        open={disputeOpen}
        onClose={() => setDisputeOpen(false)}
        title="Open Credit Settlement Dispute"
        description="Submit the Session ID and context for Faculty Admin review."
      >
        <form onSubmit={onSubmitDispute} className="space-y-4">
          <Input
            label="Session ID"
            type="number"
            placeholder="e.g. 104"
            error={disputeForm.formState.errors.sessionId?.message}
            {...disputeForm.register('sessionId')}
          />
          <Textarea
            label="What happened?"
            rows={4}
            placeholder="Describe why the credit settlement or late-cancellation penalty should be reviewed..."
            error={disputeForm.formState.errors.reason?.message}
            {...disputeForm.register('reason')}
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setDisputeOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={disputeForm.formState.isSubmitting}>
              Submit Dispute
            </Button>
          </div>
        </form>
      </Modal>
    </PortalShell>
  );
};
