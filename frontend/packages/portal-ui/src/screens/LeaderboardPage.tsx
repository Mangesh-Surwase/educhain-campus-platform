import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type LeaderboardEntryDto,
  type LeaderboardPeriod,
  type LeaderboardScope,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  AnimatedCounter,
  Badge,
  Card,
  EmptyState,
  Select,
  Skeleton,
  StaggerGrid,
  StaggerItem,
} from '@educhain/ui';
import { DEFAULT_DEPARTMENTS } from '@educhain/utils';
import { ArrowUpRight, Crown, Medal, Trophy } from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface LeaderboardPageProps {
  portalName: string;
}

export const LeaderboardPage: React.FC<LeaderboardPageProps> = ({ portalName }) => {
  const { creditApi, user } = useAuth();

  const [scope, setScope] = useState<LeaderboardScope>('global');
  const [period, setPeriod] = useState<LeaderboardPeriod>('month');
  const [deptId, setDeptId] = useState<string>('1');
  const [entries, setEntries] = useState<LeaderboardEntryDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadLeaderboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await creditApi.getLeaderboard({
        scope,
        scopeId: scope === 'dept' ? Number(deptId) : undefined,
        period,
        limit: 50,
      });
      setEntries(Array.isArray(data) ? data : []);
    } catch (err) {
      const msg =
        err instanceof EduChainApiError
          ? err.message
          : 'Unable to load campus leaderboard right now.';
      setError(msg);
    } finally {
      setLoading(false);
    }
  }, [creditApi, deptId, period, scope]);

  useEffect(() => {
    void loadLeaderboard();
  }, [loadLeaderboard]);

  const topThree = entries.slice(0, 3);
  const restEntries = entries.slice(3);

  const podiumTone = (rank: number) => {
    if (rank === 1) {
      return 'border-terracotta/50 bg-gradient-to-br from-champagne/80 via-white to-champagne/40 dark:border-champagne/40 dark:from-champagne/20 dark:via-dusk-900 dark:to-dusk-950';
    }
    if (rank === 2) {
      return 'border-mist/45 bg-gradient-to-br from-frost/75 to-white dark:border-mist/30 dark:from-navy-800/70 dark:to-dusk-900';
    }
    return 'border-mist/35 bg-white/95 dark:border-mist/25 dark:bg-dusk-900/90';
  };

  return (
    <PortalShell portalName={portalName}>
      {error && <Alert tone="error">{error}</Alert>}

      {/* Header + Scope/Period Filter Strip */}
      <section className="rounded-3xl border border-mist/30 bg-white/90 p-6 shadow-frost-sm dark:border-mist/20 dark:bg-dusk-900/90 sm:p-7">
        <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-center">
          <div className="space-y-1">
            <Badge tone="champagne">Campus Recognition</Badge>
            <h2 className="font-display text-2xl font-extrabold text-navy-900 dark:text-white sm:text-3xl">
              Top Peer Teachers &amp; Mentors
            </h2>
            <p className="text-sm text-mist-dark dark:text-mist-light">
              Ranked by verified session earnings, 5-star quality bonuses, and Faculty academic
              grants.
            </p>
          </div>

          <div className="flex flex-wrap items-end gap-3">
            <div className="flex rounded-2xl border border-mist/35 bg-frost/40 p-1 dark:border-mist/20 dark:bg-dusk-950">
              {(['global', 'dept'] as LeaderboardScope[]).map((s) => (
                <button
                  key={s}
                  type="button"
                  onClick={() => setScope(s)}
                  className={`rounded-xl px-3.5 py-1.5 text-xs font-semibold transition ${
                    scope === s
                      ? 'bg-navy-600 text-white shadow-frost-sm dark:bg-terracotta'
                      : 'text-navy-700 hover:text-navy-900 dark:text-frost'
                  }`}
                >
                  {s === 'global' ? 'Global Campus' : 'Department'}
                </button>
              ))}
            </div>

            {scope === 'dept' && (
              <div className="w-48">
                <Select
                  label="Department"
                  value={deptId}
                  onChange={(e) => setDeptId(e.target.value)}
                  options={DEFAULT_DEPARTMENTS.map((d) => ({
                    value: String(d.id),
                    label: `${d.code} — ${d.name}`,
                  }))}
                />
              </div>
            )}

            <div className="flex rounded-2xl border border-mist/35 bg-frost/40 p-1 dark:border-mist/20 dark:bg-dusk-950">
              {(['month', 'all'] as LeaderboardPeriod[]).map((p) => (
                <button
                  key={p}
                  type="button"
                  onClick={() => setPeriod(p)}
                  className={`rounded-xl px-3.5 py-1.5 text-xs font-semibold transition ${
                    period === p
                      ? 'bg-terracotta text-white shadow-frost-sm'
                      : 'text-navy-700 hover:text-navy-900 dark:text-frost'
                  }`}
                >
                  {p === 'month' ? 'This Month' : 'All Time'}
                </button>
              ))}
            </div>
          </div>
        </div>
      </section>

      {loading ? (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
          <Skeleton className="h-44 rounded-2xl" />
          <Skeleton className="h-44 rounded-2xl" />
          <Skeleton className="h-44 rounded-2xl" />
        </div>
      ) : entries.length === 0 ? (
        <EmptyState
          variant="search"
          title="No credit rankings recorded yet"
          description="Teach a verified peer session or earn a Faculty credit grant to claim the #1 campus spot."
        />
      ) : (
        <>
          {/* Top-3 Champagne / Frost Podium */}
          <StaggerGrid className="grid grid-cols-1 gap-4 md:grid-cols-3">
            {topThree.map((entry) => {
              const isSelf = entry.userId === user?.id;
              return (
                <StaggerItem key={entry.userId}>
                  <Link
                    to={`/u/${entry.userId}`}
                    className={`block h-full rounded-2xl border p-5 shadow-frost-sm transition hover:-translate-y-0.5 hover:shadow-frost-md ${podiumTone(
                      entry.rank,
                    )}`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <span className="inline-flex h-10 w-10 items-center justify-center rounded-2xl bg-navy-600 font-display text-base font-extrabold text-champagne">
                        {entry.rank === 1 ? (
                          <Crown className="h-5 w-5" aria-hidden="true" />
                        ) : (
                          <Medal className="h-5 w-5" aria-hidden="true" />
                        )}
                      </span>
                      <div className="flex items-center gap-1.5">
                        {entry.departmentCode && <Badge tone="brand">{entry.departmentCode}</Badge>}
                        {isSelf && <Badge tone="terracotta">You</Badge>}
                      </div>
                    </div>

                    <p className="mt-4 font-mono text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                      Rank #{entry.rank}
                    </p>
                    <h3 className="mt-0.5 truncate font-display text-lg font-extrabold text-navy-900 dark:text-white">
                      {entry.fullName}
                    </h3>

                    <div className="mt-4 flex items-center justify-between border-t border-mist/25 pt-3">
                      <span className="font-mono text-xl font-extrabold text-terracotta-700 dark:text-champagne">
                        <AnimatedCounter value={entry.scoreCredits} decimals={2} durationMs={450} /> Cr
                      </span>
                      <span className="inline-flex items-center gap-1 text-xs font-semibold text-navy-700 dark:text-frost">
                        Showcase
                        <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
                      </span>
                    </div>
                  </Link>
                </StaggerItem>
              );
            })}
          </StaggerGrid>

          {/* Ranked Table (#4+) */}
          {restEntries.length > 0 && (
            <Card title="Full Rankings" subtitle="Verified contributors ranked #4 and beyond.">
              <div className="divide-y divide-mist/20 dark:divide-mist/15">
                {restEntries.map((entry) => (
                  <Link
                    key={entry.userId}
                    to={`/u/${entry.userId}`}
                    className="flex items-center justify-between gap-4 py-3 transition hover:bg-frost/25 dark:hover:bg-dusk-950/50"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <span className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-frost/65 font-mono text-xs font-bold text-navy-800 dark:bg-dusk-950 dark:text-frost">
                        #{entry.rank}
                      </span>
                      <div className="min-w-0">
                        <p className="truncate font-display text-sm font-bold text-navy-900 dark:text-white">
                          {entry.fullName}
                        </p>
                        {entry.departmentCode && (
                          <p className="font-mono text-[11px] text-mist-dark dark:text-mist-light">
                            {entry.departmentCode}
                          </p>
                        )}
                      </div>
                    </div>
                    <span className="inline-flex shrink-0 items-center gap-1.5 font-mono text-sm font-bold text-navy-900 dark:text-champagne">
                      <Trophy className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                      {entry.scoreCredits.toFixed(2)} Cr
                    </span>
                  </Link>
                ))}
              </div>
            </Card>
          )}
        </>
      )}
    </PortalShell>
  );
};
