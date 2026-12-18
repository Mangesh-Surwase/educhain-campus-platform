import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import type {
  BookingDto,
  ExchangeRequestDto,
  PendingReviewItemDto,
  SkillCardDto,
  SkillOfferDto,
  WalletDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  AmbientBackdrop,
  AnimatedCounter,
  Badge,
  Button,
  Card,
  CollaborationHeroSvg,
  ProgressRing,
  Skeleton,
  StaggerGrid,
  StaggerItem,
} from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import {
  ArrowRight,
  ArrowUpRight,
  Award,
  Calendar,
  Check,
  Compass,
  Copy,
  FileText,
  Flame,
  Gift,
  Inbox,
  Plus,
  Settings as SettingsIcon,
  ShieldCheck,
  Sparkles,
  Star,
  Trophy,
  UserCheck,
  Video,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';
import { PendingReviewsSection } from '../components/PendingReviewsSection';
import { ReviewModal } from '../components/ReviewModal';
import { useProfile } from '../ProfileContext';
import { SkillCoverBanner, SkillTagChip } from '../utils/skillVisuals';

export interface PortalHomePageProps {
  portalName: string;
  nextPhaseSummary?: string;
}

export const PortalHomePage: React.FC<PortalHomePageProps> = ({
  portalName,
  nextPhaseSummary,
}) => {
  const { user, portal, skillApi, exchangeApi, reviewApi, creditApi } = useAuth();
  const { profile } = useProfile();

  const [copiedTranscript, setCopiedTranscript] = useState(false);
  const [loadingStats, setLoadingStats] = useState(true);
  const [myOffers, setMyOffers] = useState<SkillOfferDto[]>([]);
  const [requests, setRequests] = useState<ExchangeRequestDto[]>([]);
  const [bookings, setBookings] = useState<BookingDto[]>([]);
  const [trending, setTrending] = useState<SkillCardDto[]>([]);
  const [pendingReviews, setPendingReviews] = useState<PendingReviewItemDto[]>([]);
  const [wallet, setWallet] = useState<WalletDto | null>(null);
  const [reviewTarget, setReviewTarget] = useState<PendingReviewItemDto | null>(null);

  const loadDashboardData = useCallback(async () => {
    setLoadingStats(true);
    const [offersRes, reqsRes, bookingsRes, trendingRes, pendingRes, walletRes] =
      await Promise.allSettled([
        skillApi.listMyOffers(),
        exchangeApi.listRequests({ size: 20 }),
        exchangeApi.listMyBookings(),
        skillApi.getTrending(3),
        reviewApi.listPendingReviews(),
        creditApi.getWallet(),
      ]);

    if (offersRes.status === 'fulfilled' && Array.isArray(offersRes.value)) {
      setMyOffers(offersRes.value);
    } else {
      setMyOffers([]);
    }

    if (reqsRes.status === 'fulfilled' && Array.isArray(reqsRes.value?.items)) {
      setRequests(reqsRes.value.items);
    } else {
      setRequests([]);
    }

    if (bookingsRes.status === 'fulfilled' && Array.isArray(bookingsRes.value)) {
      setBookings(bookingsRes.value);
    } else {
      setBookings([]);
    }

    if (trendingRes.status === 'fulfilled' && Array.isArray(trendingRes.value)) {
      setTrending(trendingRes.value.slice(0, 3));
    } else {
      setTrending([]);
    }

    if (pendingRes.status === 'fulfilled' && Array.isArray(pendingRes.value)) {
      setPendingReviews(pendingRes.value);
    } else {
      setPendingReviews([]);
    }

    if (walletRes.status === 'fulfilled' && walletRes.value) {
      setWallet(walletRes.value);
    } else {
      setWallet(null);
    }

    setLoadingStats(false);
  }, [creditApi, exchangeApi, reviewApi, skillApi]);

  useEffect(() => {
    void loadDashboardData();
  }, [loadDashboardData]);

  const handleCopyTranscript = async () => {
    if (!profile?.transcriptSlug) {
      return;
    }
    const url = `${window.location.origin}/transcript/${profile.transcriptSlug}`;
    try {
      await navigator.clipboard.writeText(url);
      setCopiedTranscript(true);
      window.setTimeout(() => setCopiedTranscript(false), 2500);
    } catch {
      setCopiedTranscript(false);
    }
  };

  const isMentor = portal === 'mentor';
  const exploreRoute = isMentor ? '/learn' : '/explore';
  const fullName = profile?.fullName ?? user?.fullName ?? 'Sneha Kulkarni';
  const completeness = profile?.profileCompleteness ?? 0;
  const reliability = profile?.reliabilityScore ?? 5.0;

  const activeRequestsCount = requests.filter(
    (r) => r.status === 'PENDING' || r.status === 'ACCEPTED' || r.status === 'SCHEDULED',
  ).length;
  const upcomingBookings = bookings
    .filter((b) => b.status === 'CONFIRMED')
    .sort((a, b) => Date.parse(a.startAt) - Date.parse(b.startAt));
  const verifiedOffersCount = myOffers.filter((o) => Boolean(o.verifiedLevel)).length;

  return (
    <PortalShell portalName={portalName}>
      {/* 2-Column Executive Hero Banner */}
      <section
        className={`relative overflow-hidden rounded-3xl border p-6 shadow-frost-md sm:p-8 ${isMentor
          ? 'border-mist/30 bg-gradient-to-br from-navy-700 via-navy-600 to-dusk-900 text-white'
          : 'border-mist/30 bg-gradient-to-br from-white via-frost-soft to-champagne/35 text-navy-900 dark:border-mist/25 dark:from-dusk-900 dark:via-navy-800 dark:to-dusk-950 dark:text-white'
          }`}
      >
        {isMentor && <AmbientBackdrop variant="navy" />}

        <div className="relative z-10 grid items-center gap-7 lg:grid-cols-12">
          {/* Left Greeting, Skills Known & Primary CTAs */}
          <div className="space-y-5 lg:col-span-7">
            <div className="flex flex-wrap items-center gap-2">
              <Badge tone={isMentor ? 'champagne' : 'brand'}>{portalName}</Badge>
              <span
                className={`rounded-full px-2.5 py-0.5 font-mono text-[11px] font-medium ${isMentor
                  ? 'bg-white/12 text-frost'
                  : 'bg-white/85 text-navy-700 ring-1 ring-mist/30 dark:bg-dusk-950/70 dark:text-frost'
                  }`}
              >
                {profile?.departmentCode ? `${profile.departmentCode} · ` : ''}
                {profile?.yearOfStudy ? `Year ${profile.yearOfStudy}` : 'Campus Track'}
                {profile?.division ? ` (${profile.division})` : ''}
              </span>
              {profile?.prnNumber && (
                <span
                  className={`rounded-full px-2.5 py-0.5 font-mono text-[11px] ${isMentor
                    ? 'bg-white/10 text-champagne'
                    : 'bg-champagne/60 text-navy-900 dark:bg-champagne/15 dark:text-champagne'
                    }`}
                >
                  PRN {profile.prnNumber}
                </span>
              )}
            </div>

            <div className="space-y-1.5">
              <h2 className="font-display text-2xl font-extrabold tracking-tight sm:text-3xl">
                Welcome back, {fullName}
              </h2>
              <p
                className={`max-w-2xl text-sm leading-relaxed ${isMentor ? 'text-frost/85' : 'text-navy-700 dark:text-frost/85'
                  }`}
              >
                {profile?.bio ||
                  'Discover peer-led workshops, manage IST conflict-locked sessions, and build your verified campus skill transcript.'}
              </p>
            </div>

            {(profile?.skillsKnownSummary ?? []).length > 0 && (
              <div className="flex flex-wrap gap-1.5">
                {profile?.skillsKnownSummary.slice(0, 6).map((skill) => (
                  <SkillTagChip
                    key={skill}
                    label={skill}
                    variant={isMentor ? 'navy' : 'known'}
                  />
                ))}
              </div>
            )}

            <div className="flex flex-wrap items-center gap-2.5 pt-1">
              <Link to={exploreRoute}>
                <Button variant="primary" size="md">
                  <Compass className="h-4 w-4" aria-hidden="true" />
                  {isMentor ? 'Learn Skills' : 'Explore Marketplace'}
                  <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                </Button>
              </Link>
              <Link to="/my-skills">
                <Button variant={isMentor ? 'champagne' : 'secondary'} size="md">
                  <Plus className="h-4 w-4" aria-hidden="true" />
                  Publish a Skill
                </Button>
              </Link>
              {isMentor && (
                <Link to="/verifications">
                  <Button variant="secondary" size="md">
                    <ShieldCheck className="h-4 w-4 text-terracotta" aria-hidden="true" />
                    Verification Queue
                  </Button>
                </Link>
              )}
              {profile?.transcriptSlug && (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className={isMentor ? 'text-champagne hover:bg-white/10' : ''}
                  onClick={() => void handleCopyTranscript()}
                >
                  {copiedTranscript ? (
                    <>
                      <Check className="h-3.5 w-3.5 text-emerald-500" aria-hidden="true" />
                      Transcript URL Copied
                    </>
                  ) : (
                    <>
                      <Copy className="h-3.5 w-3.5" aria-hidden="true" />
                      Copy Transcript URL
                    </>
                  )}
                </Button>
              )}
            </div>
          </div>

          {/* Right Animated Progress Ring + Illustration Spotlight */}
          <div className="lg:col-span-5">
            <div
              className={`flex flex-col items-center justify-between gap-4 rounded-2xl border p-5 sm:flex-row lg:flex-col xl:flex-row ${isMentor
                ? 'border-white/20 bg-white/10 backdrop-blur-md'
                : 'border-mist/35 bg-white/85 shadow-frost-sm backdrop-blur-md dark:border-mist/20 dark:bg-dusk-950/75'
                }`}
            >
              <ProgressRing
                value={completeness}
                size={112}
                strokeWidth={9}
                label="Profile"
                sublabel={completeness >= 80 ? 'Discovery Ready' : 'Keep Building'}
                tone={isMentor ? 'navy' : 'light'}
              />

              <div className="flex flex-1 flex-col items-center space-y-2.5 text-center sm:items-start sm:text-left">
                <CollaborationHeroSvg className="h-24 w-full max-w-[190px]" />
                <div className="flex flex-wrap items-center justify-center gap-2 sm:justify-start">
                  <Badge tone={completeness >= 80 ? 'success' : 'terracotta'}>
                    {completeness >= 80 ? 'Discovery Ready' : 'Complete Onboarding'}
                  </Badge>
                  <span
                    className={`inline-flex items-center gap-1 font-mono text-xs font-semibold ${isMentor ? 'text-champagne' : 'text-navy-900 dark:text-champagne'
                      }`}
                  >
                    <Star className="h-3.5 w-3.5 fill-terracotta text-terracotta" aria-hidden="true" />
                    {reliability.toFixed(1)} ★
                  </span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 4-Card KPI Stat Strip */}
      <StaggerGrid className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StaggerItem>
          <Link
            to="/my-skills"
            className="block h-full rounded-2xl border border-mist/30 bg-white/90 p-5 shadow-frost-sm transition hover:-translate-y-0.5 hover:border-terracotta/50 hover:shadow-frost-md dark:border-mist/20 dark:bg-dusk-900/85"
          >
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                Skills Offered
              </span>
              <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-frost/60 text-terracotta dark:bg-dusk-950">
                <Sparkles className="h-4 w-4" aria-hidden="true" />
              </span>
            </div>
            {loadingStats ? (
              <Skeleton className="mt-3 h-8 w-16" />
            ) : (
              <p className="mt-2 font-display text-3xl font-extrabold text-navy-900 dark:text-white">
                <AnimatedCounter value={myOffers.length} durationMs={400} />
              </p>
            )}
            <p className="mt-1 text-xs text-mist-dark dark:text-mist-light">
              {verifiedOffersCount} senior verified offer{verifiedOffersCount === 1 ? '' : 's'}
            </p>
          </Link>
        </StaggerItem>

        <StaggerItem>
          <Link
            to="/requests"
            className="block h-full rounded-2xl border border-mist/30 bg-white/90 p-5 shadow-frost-sm transition hover:-translate-y-0.5 hover:border-terracotta/50 hover:shadow-frost-md dark:border-mist/20 dark:bg-dusk-900/85"
          >
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                Active Requests
              </span>
              <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-champagne/65 text-navy-900 dark:bg-champagne/15 dark:text-champagne">
                <Inbox className="h-4 w-4" aria-hidden="true" />
              </span>
            </div>
            {loadingStats ? (
              <Skeleton className="mt-3 h-8 w-16" />
            ) : (
              <p className="mt-2 font-display text-3xl font-extrabold text-navy-900 dark:text-white">
                <AnimatedCounter value={activeRequestsCount} durationMs={400} />
              </p>
            )}
            <p className="mt-1 text-xs text-mist-dark dark:text-mist-light">
              Pending counter-offers &amp; slot proposals
            </p>
          </Link>
        </StaggerItem>

        <StaggerItem>
          <Link
            to="/schedule"
            className="block h-full rounded-2xl border border-mist/30 bg-white/90 p-5 shadow-frost-sm transition hover:-translate-y-0.5 hover:border-terracotta/50 hover:shadow-frost-md dark:border-mist/20 dark:bg-dusk-900/85"
          >
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                Upcoming Sessions
              </span>
              <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-frost/60 text-navy-700 dark:bg-dusk-950 dark:text-frost">
                <Calendar className="h-4 w-4" aria-hidden="true" />
              </span>
            </div>
            {loadingStats ? (
              <Skeleton className="mt-3 h-8 w-16" />
            ) : (
              <p className="mt-2 font-display text-3xl font-extrabold text-navy-900 dark:text-white">
                <AnimatedCounter value={upcomingBookings.length} durationMs={400} />
              </p>
            )}
            <p className="mt-1 truncate text-xs text-mist-dark dark:text-mist-light">
              {upcomingBookings[0]
                ? `Next: ${formatIstDateTime(upcomingBookings[0].startAt)}`
                : 'No scheduled sessions yet'}
            </p>
          </Link>
        </StaggerItem>

        <StaggerItem>
          <Link
            to="/profile"
            className="block h-full rounded-2xl border border-terracotta/30 bg-gradient-to-br from-champagne/45 to-white p-5 shadow-frost-sm transition hover:-translate-y-0.5 hover:border-terracotta/60 hover:shadow-frost-md dark:border-champagne/25 dark:from-champagne/15 dark:to-dusk-900"
          >
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold uppercase tracking-wider text-navy-700 dark:text-champagne">
                Reliability Score
              </span>
              <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-navy-600 text-champagne">
                <Award className="h-4 w-4" aria-hidden="true" />
              </span>
            </div>
            <p className="mt-2 font-display text-3xl font-extrabold text-navy-900 dark:text-champagne">
              <AnimatedCounter value={Number(reliability.toFixed(1))} suffix=" ★" durationMs={450} />
            </p>
            <p className="mt-1 text-xs text-navy-700 dark:text-frost/85">
              Drives search rank &amp; future credit bonus
            </p>
          </Link>
        </StaggerItem>
      </StaggerGrid>

      {/* 2-Column Bento Workspace */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Left: Trending Campus Skills Showcase */}
        <div className="space-y-4 lg:col-span-7">
          <Card
            title="Trending on Campus"
            subtitle="Popular verified & peer-taught workshops happening this week."
            action={
              <Link
                to={exploreRoute}
                className="inline-flex items-center gap-1 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne"
              >
                Explore All
                <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
            }
          >
            {loadingStats ? (
              <div className="grid gap-4 sm:grid-cols-2">
                <Skeleton className="h-48 w-full rounded-2xl" />
                <Skeleton className="h-48 w-full rounded-2xl" />
              </div>
            ) : trending.length === 0 ? (
              <div className="flex flex-col items-start justify-between gap-4 rounded-2xl border border-dashed border-mist/40 bg-frost/25 p-5 dark:bg-dusk-950/50 sm:flex-row sm:items-center">
                <div className="space-y-1">
                  <p className="font-display text-sm font-bold text-navy-900 dark:text-white">
                    Campus marketplace is ready for your skills
                  </p>
                  <p className="text-xs text-mist-dark dark:text-mist-light">
                    Explore peer offers, answer urgent bounties, or publish your first workshop.
                  </p>
                </div>
                <Link to={exploreRoute} className="shrink-0">
                  <Button variant="primary" size="sm">
                    Browse Marketplace
                  </Button>
                </Link>
              </div>
            ) : (
              <div className="grid gap-4 sm:grid-cols-2">
                {trending.map((card) => (
                  <Link
                    key={card.id}
                    to={`/skills/${card.id}`}
                    className="group flex flex-col justify-between rounded-2xl border border-mist/25 bg-white/80 p-3.5 transition hover:-translate-y-0.5 hover:border-terracotta/50 hover:shadow-frost-sm dark:border-mist/20 dark:bg-dusk-950/65"
                  >
                    <div className="space-y-2.5">
                      {card.thumbnailUrl ? (
                        <div className="relative overflow-hidden rounded-xl border border-mist/25">
                          <img
                            src={card.thumbnailUrl}
                            alt={card.title}
                            className="h-28 w-full object-cover transition duration-300 group-hover:scale-[1.03]"
                          />
                        </div>
                      ) : (
                        <SkillCoverBanner
                          compact
                          categoryName={card.categoryName}
                          skillName={card.skillName}
                          mode={card.mode}
                          level={card.level}
                        />
                      )}
                      <div>
                        <p className="line-clamp-1 font-display text-sm font-bold text-navy-900 group-hover:text-terracotta-700 dark:text-white dark:group-hover:text-champagne">
                          {card.title}
                        </p>
                        <p className="mt-0.5 truncate text-xs text-mist-dark dark:text-mist-light">
                          {card.teacher?.fullName ?? 'Verified Mentor'}
                        </p>
                      </div>
                    </div>

                    <div className="mt-3 flex items-center justify-between border-t border-mist/20 pt-2.5 text-xs">
                      <span className="inline-flex items-center gap-1 font-mono font-semibold text-navy-800 dark:text-champagne">
                        <Star
                          className="h-3.5 w-3.5 fill-terracotta text-terracotta"
                          aria-hidden="true"
                        />
                        {card.avgRating} ({card.sessionsCount})
                      </span>
                      <span className="rounded-lg bg-champagne/65 px-2 py-0.5 font-mono text-[11px] font-semibold text-navy-900 dark:bg-champagne/20 dark:text-champagne">
                        {card.creditRatePerHour} cr/hr
                      </span>
                    </div>
                  </Link>
                ))}
              </div>
            )}
          </Card>

          {/* Skills Wanted / Quick Actions Strip */}
          <Card title="Profile & Learning Shortcuts" subtitle="Quick jumps across your workspace.">
            <div className="space-y-4">
              {(profile?.skillsWantedSummary ?? []).length > 0 && (
                <div className="space-y-1.5">
                  <p className="text-[11px] font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                    Skills You Want to Learn
                  </p>
                  <div className="flex flex-wrap gap-1.5">
                    {profile?.skillsWantedSummary.map((skill) => (
                      <SkillTagChip key={skill} label={skill} variant="wanted" />
                    ))}
                  </div>
                </div>
              )}

              <div className="flex flex-wrap gap-2">
                <Link to="/bounties">
                  <Button variant="secondary" size="sm">
                    <Flame className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                    Urgent Bounties
                  </Button>
                </Link>
                <Link to="/profile">
                  <Button variant="secondary" size="sm">
                    <UserCheck className="h-3.5 w-3.5" aria-hidden="true" />
                    Edit Profile &amp; Availability
                  </Button>
                </Link>
                {profile?.userId && (
                  <Link to={`/u/${profile.userId}`}>
                    <Button variant="secondary" size="sm">
                      <Award className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                      View Showcase
                    </Button>
                  </Link>
                )}
                <Link to="/settings">
                  <Button variant="secondary" size="sm">
                    <SettingsIcon className="h-3.5 w-3.5" aria-hidden="true" />
                    Privacy &amp; Settings
                  </Button>
                </Link>
                {profile?.transcriptSlug && (
                  <Link to={`/transcript/${profile.transcriptSlug}`}>
                    <Button variant="champagne" size="sm">
                      <FileText className="h-3.5 w-3.5" aria-hidden="true" />
                      Open Transcript
                    </Button>
                  </Link>
                )}
              </div>
            </div>
          </Card>
        </div>

        {/* Right: Upcoming Bookings + Pending Reviews */}
        <div className="space-y-6 lg:col-span-5">
          <Card
            title="Upcoming Classrooms"
            subtitle="Confirmed sessions ready to join."
            action={
              <Link
                to="/sessions"
                className="inline-flex items-center gap-1 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne"
              >
                All Rooms
                <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
            }
          >
            {upcomingBookings.length === 0 ? (
              <div className="space-y-3 rounded-2xl border border-dashed border-mist/40 bg-frost/25 p-4 dark:bg-dusk-950/50">
                <p className="text-xs text-mist-dark dark:text-mist-light">
                  No confirmed classrooms scheduled yet. Propose or accept a slot in Requests Hub.
                </p>
                <Link to="/requests">
                  <Button variant="secondary" size="sm">
                    Go to Requests Hub
                  </Button>
                </Link>
              </div>
            ) : (
              <ul className="space-y-2.5">
                {upcomingBookings.slice(0, 3).map((b) => (
                  <li
                    key={b.id}
                    className="flex items-center justify-between gap-3 rounded-2xl border border-mist/25 bg-frost/30 p-3 dark:border-mist/20 dark:bg-dusk-950/60"
                  >
                    <div className="min-w-0">
                      <p className="truncate font-display text-sm font-semibold text-navy-900 dark:text-white">
                        {b.offerTitle}
                      </p>
                      <p className="mt-0.5 font-mono text-[11px] text-mist-dark dark:text-mist-light">
                        {formatIstDateTime(b.startAt)} · {b.mode}
                      </p>
                    </div>
                    <Link to="/sessions" className="shrink-0">
                      <Button variant="primary" size="sm">
                        <Video className="h-3.5 w-3.5" aria-hidden="true" />
                        Rooms
                      </Button>
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </Card>

          <PendingReviewsSection
            items={pendingReviews}
            onRateItem={(item) => setReviewTarget(item)}
          />

          {/* Campus Credit Wallet & Rewards Spotlight */}
          <Card
            title="Credit Wallet & Perks"
            subtitle="Teach verified skills, protect session credits, and redeem campus perks."
            className="border-terracotta/30 bg-gradient-to-br from-champagne/40 via-white to-frost/30 dark:border-champagne/20 dark:from-champagne/10 dark:via-dusk-900 dark:to-dusk-950"
            action={
              <Link
                to="/wallet"
                className="inline-flex items-center gap-1 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne"
              >
                Open Wallet
                <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
            }
          >
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div>
                <p className="text-[11px] font-semibold uppercase tracking-wider text-navy-700 dark:text-champagne">
                  Available Credits
                </p>
                <p className="mt-1 font-display text-3xl font-extrabold text-navy-900 dark:text-white">
                  {wallet ? (
                    <>
                      <AnimatedCounter value={wallet.balance} decimals={2} durationMs={450} />{' '}
                      <span className="font-mono text-base font-bold text-terracotta">Cr</span>
                    </>
                  ) : (
                    <span className="font-mono text-xl text-mist-dark">20.00 Cr</span>
                  )}
                </p>
                <p className="mt-0.5 font-mono text-[11px] text-mist-dark dark:text-mist-light">
                  {wallet
                    ? `${(wallet.escrowHeld ?? 0).toFixed(2)} Cr reserved · ${(wallet.earnedThisMonth ?? 0).toFixed(1)}/${(wallet.monthlyEarnCap ?? 120).toFixed(0)} monthly limit`
                    : 'View transactions & monthly limit'}
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                <Link to="/rewards">
                  <Button variant="primary" size="sm">
                    <Gift className="h-3.5 w-3.5" aria-hidden="true" />
                    Rewards Store
                  </Button>
                </Link>
                <Link to="/leaderboard">
                  <Button variant="secondary" size="sm">
                    <Trophy className="h-3.5 w-3.5" aria-hidden="true" />
                    Leaderboard
                  </Button>
                </Link>
              </div>
            </div>
          </Card>
        </div>
      </div>

      {nextPhaseSummary && (
        <div className="rounded-2xl border border-mist/25 bg-white/75 px-4 py-3 text-xs text-mist-dark dark:border-mist/20 dark:bg-dusk-900/60 dark:text-mist-light">
          <strong className="font-semibold text-navy-800 dark:text-champagne">
            Roadmap Note:{' '}
          </strong>
          {nextPhaseSummary}
        </div>
      )}

      {reviewTarget && (
        <ReviewModal
          open={Boolean(reviewTarget)}
          onClose={() => setReviewTarget(null)}
          sessionId={reviewTarget.sessionId}
          peerName={reviewTarget.revieweeName}
          roleLabel={reviewTarget.roleOfReviewee}
          onSubmitted={() => void loadDashboardData()}
        />
      )}
    </PortalShell>
  );
};
