import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type RewardCatalogItemDto,
  type RewardCategory,
  type RewardRedemptionDto,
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
  Modal,
  SkeletonCard,
  StaggerGrid,
  StaggerItem,
  useToast,
} from '@educhain/ui';
import { formatIstDateTime, REWARD_CATEGORY_OPTIONS } from '@educhain/utils';
import { ArrowRight, Award, Coins, Gift, Sparkles, Ticket } from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface RewardsStorePageProps {
  portalName: string;
}

const CATEGORY_LABELS: Record<RewardCategory, string> = {
  COLLEGE_CREDIT: 'College Credit',
  EVENT_PASS: 'Event Pass',
  CERTIFICATE: 'Certificate',
  PERK: 'Campus Perk',
};

const REDEMPTION_TONES: Record<
  RewardRedemptionDto['status'],
  'terracotta' | 'brand' | 'success' | 'danger'
> = {
  REQUESTED: 'terracotta',
  APPROVED: 'brand',
  FULFILLED: 'success',
  REJECTED: 'danger',
};

function formatApiError(err: unknown): string {
  if (err instanceof EduChainApiError) return err.message;
  return err instanceof Error ? err.message : 'Unable to redeem reward right now.';
}

export const RewardsStorePage: React.FC<RewardsStorePageProps> = ({ portalName }) => {
  const { creditApi } = useAuth();
  const { toast } = useToast();

  const [wallet, setWallet] = useState<WalletDto | null>(null);
  const [catalog, setCatalog] = useState<RewardCatalogItemDto[]>([]);
  const [redemptions, setRedemptions] = useState<RewardRedemptionDto[]>([]);
  const [categoryFilter, setCategoryFilter] = useState<'ALL' | RewardCategory>('ALL');
  const [confirmItem, setConfirmItem] = useState<RewardCatalogItemDto | null>(null);
  const [redeeming, setRedeeming] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadStore = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [walletData, catalogData, myRedemptions] = await Promise.all([
        creditApi.getWallet(),
        creditApi.listRewards(),
        creditApi.listMyRedemptions(),
      ]);
      setWallet(walletData);
      setCatalog(Array.isArray(catalogData) ? catalogData : []);
      setRedemptions(Array.isArray(myRedemptions) ? myRedemptions : []);
    } catch (err) {
      setError(formatApiError(err));
    } finally {
      setLoading(false);
    }
  }, [creditApi]);

  useEffect(() => {
    void loadStore();
  }, [loadStore]);

  const handleConfirmRedeem = async () => {
    if (!confirmItem) return;
    setRedeeming(true);
    try {
      await creditApi.redeemReward(confirmItem.id);
      toast({
        tone: 'success',
        title: `Redeemed "${confirmItem.title}"`,
        description: `${confirmItem.creditCost.toFixed(2)} Cr debited cleanly. Faculty Admin will fulfill your voucher.`,
      });
      setConfirmItem(null);
      await loadStore();
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Redemption failed',
        description: formatApiError(err),
      });
    } finally {
      setRedeeming(false);
    }
  };

  const filteredCatalog = catalog.filter(
    (item) => categoryFilter === 'ALL' || item.category === categoryFilter,
  );

  const renderCategoryIcon = (category: RewardCategory) => {
    if (category === 'COLLEGE_CREDIT') return <Award className="h-5 w-5" aria-hidden="true" />;
    if (category === 'EVENT_PASS') return <Ticket className="h-5 w-5" aria-hidden="true" />;
    if (category === 'CERTIFICATE') return <Sparkles className="h-5 w-5" aria-hidden="true" />;
    return <Gift className="h-5 w-5" aria-hidden="true" />;
  };

  return (
    <PortalShell portalName={portalName}>
      {error && <Alert tone="error">{error}</Alert>}

      {/* Store Header Banner */}
      <section className="flex flex-col justify-between gap-4 rounded-3xl border border-terracotta/30 bg-gradient-to-r from-navy-700 via-navy-600 to-dusk-900 p-6 text-white shadow-frost-md sm:flex-row sm:items-center sm:p-7">
        <div className="space-y-1.5">
          <Badge tone="champagne">Campus Rewards &amp; Academic Perks</Badge>
          <h2 className="font-display text-2xl font-extrabold tracking-tight sm:text-3xl">
            Turn Teaching Hours into Official Perks
          </h2>
          <p className="max-w-2xl text-sm text-frost/85">
            Redeem earned campus credits for Faculty honors credits, symposium passes, verified
            certificates, and lab vouchers.
          </p>
        </div>
        <Link
          to="/wallet"
          className="shrink-0 rounded-2xl border border-white/20 bg-white/10 px-5 py-3.5 backdrop-blur-md transition hover:bg-white/15"
        >
          <p className="text-[11px] font-semibold uppercase tracking-wider text-champagne">
            Spendable Balance
          </p>
          <p className="mt-0.5 flex items-baseline gap-1.5 font-display text-2xl font-extrabold text-white">
            <Coins className="h-5 w-5 text-champagne" aria-hidden="true" />
            <AnimatedCounter value={wallet?.balance ?? 0} decimals={2} durationMs={450} />
            <span className="font-mono text-sm text-champagne">Cr</span>
          </p>
        </Link>
      </section>

      {/* Category Filter Chips */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-2">
          {REWARD_CATEGORY_OPTIONS.map((opt) => {
            const active = categoryFilter === opt.value;
            return (
              <button
                key={opt.value}
                type="button"
                onClick={() => setCategoryFilter(opt.value)}
                className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${
                  active
                    ? 'bg-terracotta text-white shadow-frost-sm'
                    : 'border border-mist/35 bg-white/90 text-navy-700 hover:bg-frost/50 dark:border-mist/25 dark:bg-dusk-900 dark:text-frost'
                }`}
              >
                {opt.label}
              </button>
            );
          })}
        </div>
        <Link
          to="/leaderboard"
          className="inline-flex items-center gap-1 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne"
        >
          Check Top Contributors
          <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
        </Link>
      </div>

      {/* Reward Catalog Grid */}
      {loading ? (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
          <SkeletonCard />
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : filteredCatalog.length === 0 ? (
        <EmptyState
          variant="search"
          title="No rewards in this category"
          description="Check back soon or switch categories to browse all active campus rewards."
        />
      ) : (
        <StaggerGrid className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
          {filteredCatalog.map((item) => {
            const insufficient = (wallet?.balance ?? 0) < item.creditCost;
            const outOfStock = item.stockRemaining <= 0;
            const frozen = Boolean(wallet?.frozen);
            const disabled = insufficient || outOfStock || frozen;

            return (
              <StaggerItem key={item.id}>
                <div className="flex h-full flex-col justify-between rounded-2xl border border-mist/30 bg-white/95 p-5 shadow-frost-sm transition hover:-translate-y-0.5 hover:border-terracotta/50 hover:shadow-frost-md dark:border-mist/20 dark:bg-dusk-900/90">
                  <div className="space-y-3">
                    <div className="flex items-start justify-between gap-3">
                      <span className="flex h-11 w-11 items-center justify-center rounded-2xl bg-champagne/70 text-navy-900 dark:bg-champagne/15 dark:text-champagne">
                        {renderCategoryIcon(item.category)}
                      </span>
                      <div className="flex flex-col items-end gap-1">
                        <Badge tone="brand">{CATEGORY_LABELS[item.category]}</Badge>
                        <span className="font-mono text-[11px] text-mist-dark dark:text-mist-light">
                          {item.stockRemaining} left
                        </span>
                      </div>
                    </div>

                    <div>
                      <h3 className="font-display text-lg font-bold text-navy-900 dark:text-white">
                        {item.title}
                      </h3>
                      <p className="mt-1 text-xs leading-relaxed text-mist-dark dark:text-mist-light">
                        {item.description}
                      </p>
                    </div>
                  </div>

                  <div className="mt-5 flex items-center justify-between gap-3 border-t border-mist/20 pt-4 dark:border-mist/15">
                    <div>
                      <p className="text-[10px] font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                        Cost
                      </p>
                      <p className="font-mono text-lg font-extrabold text-terracotta-700 dark:text-champagne">
                        {item.creditCost.toFixed(2)} Cr
                      </p>
                    </div>
                    <Button
                      variant="primary"
                      size="sm"
                      disabled={disabled}
                      onClick={() => setConfirmItem(item)}
                    >
                      {outOfStock
                        ? 'Out of Stock'
                        : frozen
                          ? 'Wallet Frozen'
                          : insufficient
                            ? 'Need More Cr'
                            : 'Redeem Now'}
                    </Button>
                  </div>
                </div>
              </StaggerItem>
            );
          })}
        </StaggerGrid>
      )}

      {/* My Redemptions Tracker */}
      <Card
        title="My Reward Redemptions"
        subtitle="Track Faculty approval, fulfillment remarks, and automatic refunds on rejections."
      >
        {redemptions.length === 0 ? (
          <EmptyState
            variant="inbox"
            title="No reward redemptions yet"
            description="Redeem any catalog perk above and track Faculty fulfillment right here."
          />
        ) : (
          <div className="grid gap-3 md:grid-cols-2">
            {redemptions.map((r) => (
              <div
                key={r.id}
                className="rounded-2xl border border-mist/30 bg-frost/25 p-4 dark:border-mist/20 dark:bg-dusk-950/60"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h4 className="font-display text-sm font-bold text-navy-900 dark:text-white">
                      {r.rewardTitle}
                    </h4>
                    <p className="mt-0.5 font-mono text-[11px] text-mist-dark dark:text-mist-light">
                      {formatIstDateTime(r.createdAt)} · {r.creditsSpent.toFixed(2)} Cr
                    </p>
                  </div>
                  <Badge tone={REDEMPTION_TONES[r.status]}>{r.status}</Badge>
                </div>
                {r.remarks && (
                  <p className="mt-2 rounded-xl bg-white/80 px-3 py-2 text-xs text-navy-800 dark:bg-dusk-900 dark:text-frost">
                    Remarks: {r.remarks}
                  </p>
                )}
              </div>
            ))}
          </div>
        )}
      </Card>

      {/* Redeem Confirmation Modal */}
      <Modal
        open={Boolean(confirmItem)}
        onClose={() => setConfirmItem(null)}
        title="Confirm Reward Redemption"
        description="Credits are debited immediately and held until Faculty Admin fulfills your perk."
      >
        {confirmItem && (
          <div className="space-y-4">
            <div className="rounded-2xl border border-terracotta/30 bg-champagne/40 p-4 dark:border-champagne/20 dark:bg-champagne/10">
              <p className="font-display text-base font-bold text-navy-900 dark:text-white">
                {confirmItem.title}
              </p>
              <p className="mt-1 text-xs text-navy-700 dark:text-frost/85">
                {confirmItem.description}
              </p>
              <div className="mt-3 flex items-center justify-between border-t border-mist/30 pt-3 font-mono text-xs">
                <span>Current Balance: {(wallet?.balance ?? 0).toFixed(2)} Cr</span>
                <span className="font-bold text-terracotta-700 dark:text-champagne">
                  After Redeem: {Math.max(0, (wallet?.balance ?? 0) - confirmItem.creditCost).toFixed(2)} Cr
                </span>
              </div>
            </div>

            <div className="flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setConfirmItem(null)}>
                Cancel
              </Button>
              <Button loading={redeeming} onClick={() => void handleConfirmRedeem()}>
                Confirm &amp; Spend {confirmItem.creditCost.toFixed(2)} Cr
              </Button>
            </div>
          </div>
        )}
      </Modal>
    </PortalShell>
  );
};
