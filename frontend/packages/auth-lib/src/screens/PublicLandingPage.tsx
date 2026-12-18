import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import type { PortalAudience } from '@educhain/api-client';
import {
  AmbientBackdrop,
  AnimatedCounter,
  Badge,
  Button,
  Card,
  CollaborationHeroSvg,
  EduChainLogo,
  LikeBurstButton,
  LiveBroadcastSvg,
  PageTransition,
  StaggerGrid,
  StaggerItem,
  ThemeToggle,
  VerifiedTranscriptSvg,
} from '@educhain/ui';
import {
  ArrowRight,
  Award,
  CalendarClock,
  CheckCircle2,
  Compass,
  Radio,
  ShieldCheck,
  Sparkles,
  Star,
  Users,
  Video,
} from 'lucide-react';
import { getPortalDescriptor, getPortalDescriptors } from '../portalMeta';

export interface PublicLandingPageProps {
  portal: PortalAudience;
}

export const PublicLandingPage: React.FC<PublicLandingPageProps> = ({ portal }) => {
  const activePortal = getPortalDescriptor(portal);
  const allPortals = getPortalDescriptors();

  const [previewLiked, setPreviewLiked] = useState(false);
  const [previewLikeCount, setPreviewLikeCount] = useState(38);
  const [simulatedBonus, setSimulatedBonus] = useState(0);

  const togglePreviewLike = () => {
    setPreviewLiked((prev) => {
      const next = !prev;
      setPreviewLikeCount((count) => (next ? count + 1 : count - 1));
      return next;
    });
  };

  return (
    <div className="relative min-h-screen overflow-hidden bg-frost-soft text-navy-900 dark:bg-dusk-950 dark:text-frost-soft">
      <AmbientBackdrop variant={portal === 'mentor' ? 'navy' : 'frost'} />

      {/* Top Navigation & Portal Switcher */}
      <header className="sticky top-0 z-30 border-b border-mist/25 bg-white/85 backdrop-blur-xl dark:border-mist/20 dark:bg-dusk-950/85">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-3 px-4 py-3 sm:px-6 lg:px-8">
          <div className="flex items-center gap-3">
            <Link to="/" className="shrink-0">
              <EduChainLogo size="md" showTagline />
            </Link>
            <Badge tone={portal === 'mentor' ? 'navy' : portal === 'admin' ? 'frost' : 'champagne'}>
              {activePortal.label}
            </Badge>
          </div>

          <nav
            aria-label="Portal switcher"
            className="hidden items-center gap-1 rounded-2xl border border-mist/30 bg-frost/50 p-1 dark:border-mist/25 dark:bg-dusk-900/80 md:flex"
          >
            {allPortals.map((item) => {
              const isCurrent = item.id === portal;
              return (
                <a
                  key={item.id}
                  href={item.defaultUrl}
                  aria-current={isCurrent ? 'page' : undefined}
                  className={`whitespace-nowrap rounded-xl px-3 py-1.5 text-xs font-medium transition ${
                    isCurrent
                      ? 'bg-navy-600 text-white shadow-frost-sm'
                      : 'text-navy-700 hover:bg-white/75 dark:text-frost dark:hover:bg-navy-700/60'
                  }`}
                >
                  {item.shortLabel}
                </a>
              );
            })}
          </nav>

          <div className="flex shrink-0 items-center gap-2">
            <ThemeToggle />
            <Link to="/login">
              <Button variant="secondary" size="sm">
                Sign In
              </Button>
            </Link>
            {activePortal.allowRegistration && (
              <Link to="/register">
                <Button variant="primary" size="sm">
                  Get Started
                </Button>
              </Link>
            )}
          </div>
        </div>
      </header>

      <PageTransition>
        <main className="relative z-10 mx-auto max-w-7xl px-4 pb-16 pt-10 sm:px-6 lg:px-8 lg:pt-14">
          {/* Editorial Hero Split */}
          <div className="grid items-center gap-10 lg:grid-cols-12 lg:gap-12">
            <div className="space-y-6 lg:col-span-6">
              <div className="inline-flex items-center gap-2 rounded-full border border-terracotta/30 bg-champagne/70 px-3.5 py-1 text-xs font-semibold text-navy-900 shadow-frost-sm dark:border-champagne/25 dark:bg-champagne/15 dark:text-champagne">
                <Sparkles className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                <span>{activePortal.eyebrow}</span>
              </div>

              <h1 className="font-display text-4xl font-extrabold leading-[1.12] tracking-tight text-navy-900 dark:text-white sm:text-5xl">
                Learn faster from campus peers &amp; placed seniors.
              </h1>

              <p className="max-w-xl text-base leading-relaxed text-navy-700 dark:text-frost/90 sm:text-lg">
                EduChain unites{' '}
                <strong className="font-semibold text-navy-900 dark:text-white">
                  Campus Skill Exchange
                </strong>
                , live{' '}
                <strong className="font-semibold text-navy-900 dark:text-white">
                  Senior Broadcast Webinars
                </strong>{' '}
                (like TCS Digital interview prep), and{' '}
                <strong className="font-semibold text-navy-900 dark:text-white">
                  Rating-Driven College Credits
                </strong>{' '}
                inside one PRN-verified academic network.
              </p>

              <div className="flex flex-wrap items-center gap-3 pt-1">
                {activePortal.allowRegistration ? (
                  <Link to="/register">
                    <Button variant="primary" size="lg">
                      {portal === 'mentor' ? 'Join as Senior / Mentor' : 'Create Student Account'}
                      <ArrowRight className="h-4 w-4" aria-hidden="true" />
                    </Button>
                  </Link>
                ) : (
                  <Link to="/login">
                    <Button variant="primary" size="lg">
                      Faculty Sign In
                      <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                    </Button>
                  </Link>
                )}

                <Link to="/login">
                  <Button variant="navy" size="lg">
                    Sign In to {activePortal.shortLabel}
                  </Button>
                </Link>
              </div>

              {/* Trust Strip */}
              <div className="grid grid-cols-1 gap-3 pt-2 sm:grid-cols-3">
                <div className="rounded-2xl border border-mist/25 bg-white/80 px-3.5 py-3 shadow-frost-sm backdrop-blur-sm dark:bg-dusk-900/75">
                  <p className="font-mono text-xs font-semibold text-terracotta">PRN + EDU.IN</p>
                  <p className="mt-0.5 text-xs text-mist-dark dark:text-mist-light">
                    Verified campus identity only
                  </p>
                </div>
                <div className="rounded-2xl border border-mist/25 bg-white/80 px-3.5 py-3 shadow-frost-sm backdrop-blur-sm dark:bg-dusk-900/75">
                  <p className="font-mono text-xs font-semibold text-navy-700 dark:text-champagne">
                    SMART SCHEDULING
                  </p>
                  <p className="mt-0.5 text-xs text-mist-dark dark:text-mist-light">
                    Conflict-free live classrooms
                  </p>
                </div>
                <div className="rounded-2xl border border-mist/25 bg-white/80 px-3.5 py-3 shadow-frost-sm backdrop-blur-sm dark:bg-dusk-900/75">
                  <p className="font-mono text-xs font-semibold text-navy-700 dark:text-frost">
                    SAFETY FIRST
                  </p>
                  <p className="mt-0.5 text-xs text-mist-dark dark:text-mist-light">
                    In-session misconduct reporting
                  </p>
                </div>
              </div>
            </div>

            {/* Right Interactive Product Showcase Frame */}
            <div className="relative lg:col-span-6">
              <div className="rounded-3xl border border-mist/35 bg-white/65 p-4 shadow-frost-lg backdrop-blur-xl dark:border-mist/25 dark:bg-dusk-900/75 sm:p-5">
                {/* Browser Chrome Header + Custom Illustration Accent */}
                <div className="mb-4 flex items-center justify-between gap-3 rounded-2xl border border-mist/25 bg-navy-600/95 px-4 py-2.5 text-white">
                  <div className="flex items-center gap-2">
                    <span className="h-2.5 w-2.5 rounded-full bg-terracotta" />
                    <span className="h-2.5 w-2.5 rounded-full bg-champagne" />
                    <span className="h-2.5 w-2.5 rounded-full bg-frost/60" />
                    <span className="ml-2 font-mono text-[11px] text-frost/85">
                      campus.educhain.in/explore
                    </span>
                  </div>
                  <Badge tone="champagne">Live Interactive Preview</Badge>
                </div>

                {/* Embedded Custom Collaboration Illustration Header */}
                <div className="mb-4 overflow-hidden rounded-2xl border border-mist/25 bg-gradient-to-br from-navy-700 via-navy-600 to-dusk-900 p-3">
                  <div className="grid items-center gap-3 sm:grid-cols-12">
                    <div className="space-y-1.5 px-2 sm:col-span-5">
                      <span className="inline-flex items-center gap-1 rounded-full bg-white/10 px-2.5 py-0.5 font-mono text-[10px] font-semibold text-champagne">
                        <CheckCircle2 className="h-3 w-3 text-terracotta" aria-hidden="true" />
                        Peer-Matched IST Slots
                      </span>
                      <p className="font-display text-sm font-bold text-white">
                        Skill Exchange Graph
                      </p>
                      <p className="text-[11px] leading-relaxed text-frost/80">
                        Swap frontend workshops for placed senior architecture &amp; DSA mentoring.
                      </p>
                    </div>
                    <div className="sm:col-span-7">
                      <CollaborationHeroSvg className="h-32 w-full" />
                    </div>
                  </div>
                </div>

                <div className="space-y-4">
                  <div className="grid gap-4 sm:grid-cols-2">
                    {/* Preview 1: Verified Skill Offer + LikeBurstButton */}
                    <Card variant="glass" hoverable className="flex flex-col justify-between">
                      <div className="space-y-3">
                        <div className="flex items-center justify-between gap-2">
                          <Badge tone="brand">Backend Engineering</Badge>
                          <Badge tone="champagne">
                            <Award className="h-3 w-3 text-terracotta" aria-hidden="true" />
                            Senior Verified
                          </Badge>
                        </div>
                        <div>
                          <h2 className="font-display text-base font-bold text-navy-900 dark:text-white">
                            Backend Architecture &amp; System Design
                          </h2>
                          <p className="mt-1 text-xs leading-relaxed text-mist-dark dark:text-mist-light">
                            1-on-1 architecture review with Riya Deshmukh · TE Computer Engineering
                          </p>
                        </div>
                      </div>
                      <div className="mt-4 flex items-center justify-between border-t border-mist/20 pt-3">
                        <span className="inline-flex items-center gap-1 text-xs font-medium text-navy-700 dark:text-frost">
                          <Star
                            className="h-3.5 w-3.5 fill-terracotta text-terracotta"
                            aria-hidden="true"
                          />
                          4.9 (24 sessions)
                        </span>
                        <LikeBurstButton
                          liked={previewLiked}
                          count={previewLikeCount}
                          onToggle={togglePreviewLike}
                          label="Like preview skill"
                        />
                      </div>
                    </Card>

                    {/* Preview 2: Champagne Credit Wallet Counter */}
                    <Card variant="champagne" hoverable className="flex flex-col justify-between">
                      <div className="space-y-2.5">
                        <div className="flex items-center justify-between">
                          <span className="text-xs font-semibold uppercase tracking-wider text-navy-700 dark:text-champagne">
                            Campus Credit Wallet
                          </span>
                          <Badge tone="terracotta">4.9 ★ Avg</Badge>
                        </div>
                        <div className="pt-1">
                          <AnimatedCounter
                            value={180 + simulatedBonus}
                            suffix=" Cr"
                            className="text-3xl font-bold text-navy-900 dark:text-champagne"
                          />
                          <p className="mt-1 text-xs text-navy-700 dark:text-frost/90">
                            Rating-driven credits unlocked from verified teaching &amp; Q&amp;A feedback.
                          </p>
                        </div>
                      </div>
                      <div className="mt-4 pt-2">
                        <button
                          type="button"
                          onClick={() => setSimulatedBonus((b) => (b === 0 ? 25 : 0))}
                          className="inline-flex w-full items-center justify-center gap-1.5 rounded-xl border border-terracotta/40 bg-white/85 px-3 py-1.5 text-xs font-semibold text-navy-900 transition hover:bg-white dark:bg-dusk-900/85 dark:text-champagne dark:hover:bg-dusk-900"
                        >
                          <Sparkles className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                          {simulatedBonus === 0
                            ? 'Preview 5★ Session Reward (+25 Cr)'
                            : 'Reset Credit Preview'}
                        </button>
                      </div>
                    </Card>
                  </div>

                  {/* Preview 3: Executive Navy Senior Broadcast Card */}
                  <Card variant="navy" hoverable>
                    <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
                      <div className="space-y-2">
                        <div className="flex flex-wrap items-center gap-2">
                          <Badge tone="terracotta">
                            <Radio className="h-3 w-3" aria-hidden="true" />
                            Live Senior Broadcast
                          </Badge>
                          <span className="inline-flex items-center gap-1 font-mono text-xs text-champagne">
                            <CalendarClock className="h-3.5 w-3.5" aria-hidden="true" />
                            Thu 19:00 IST
                          </span>
                        </div>
                        <h2 className="font-display text-lg font-bold text-white">
                          TCS Digital &amp; Ninja Interview Prep + Live Coding Q&amp;A
                        </h2>
                        <p className="text-xs text-frost/85">
                          Hosted by Aarav Kulkarni (BE CSE · Placed @ TCS Digital) · 48 / 60 seats
                          reserved
                        </p>
                      </div>
                      <Link
                        to={activePortal.allowRegistration ? '/register' : '/login'}
                        className="shrink-0"
                      >
                        <Button variant="primary" size="md">
                          <Video className="h-4 w-4" aria-hidden="true" />
                          Join Live Broadcast
                        </Button>
                      </Link>
                    </div>
                  </Card>
                </div>
              </div>
            </div>
          </div>

          {/* Campus Metrics Strip */}
          <section
            aria-label="Campus platform metrics"
            className="mt-12 grid gap-4 sm:grid-cols-2 lg:grid-cols-4"
          >
            <div className="rounded-2xl border border-mist/30 bg-white/85 p-5 shadow-frost-sm transition hover:border-terracotta/45 dark:border-mist/20 dark:bg-dusk-900/80">
              <p className="font-mono text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                Curated Tech Taxonomy
              </p>
              <p className="mt-2 font-display text-3xl font-extrabold text-navy-900 dark:text-white">
                <AnimatedCounter value={57} suffix="+" />
              </p>
              <p className="mt-1 text-xs text-navy-700 dark:text-frost/85">
                Skills across 10 campus engineering tracks
              </p>
            </div>
            <div className="rounded-2xl border border-mist/30 bg-white/85 p-5 shadow-frost-sm transition hover:border-terracotta/45 dark:border-mist/20 dark:bg-dusk-900/80">
              <p className="font-mono text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                PRN Identity Gate
              </p>
              <p className="mt-2 font-display text-3xl font-extrabold text-terracotta">
                <AnimatedCounter value={100} suffix="%" />
              </p>
              <p className="mt-1 text-xs text-navy-700 dark:text-frost/85">
                Official college email OTP &amp; role-protected access
              </p>
            </div>
            <div className="rounded-2xl border border-mist/30 bg-white/85 p-5 shadow-frost-sm transition hover:border-terracotta/45 dark:border-mist/20 dark:bg-dusk-900/80">
              <p className="font-mono text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                Buffer Protection
              </p>
              <p className="mt-2 font-display text-3xl font-extrabold text-navy-900 dark:text-champagne">
                <AnimatedCounter value={10} suffix=" min" />
              </p>
              <p className="mt-1 text-xs text-navy-700 dark:text-frost/85">
                Automatic 10-minute gap between booked sessions
              </p>
            </div>
            <div className="rounded-2xl border border-mist/30 bg-white/85 p-5 shadow-frost-sm transition hover:border-terracotta/45 dark:border-mist/20 dark:bg-dusk-900/80">
              <p className="font-mono text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                Harassment Escalation
              </p>
              <p className="mt-2 font-display text-3xl font-extrabold text-navy-900 dark:text-white">
                Instant
              </p>
              <p className="mt-1 text-xs text-navy-700 dark:text-frost/85">
                In-meeting lockdown &amp; Faculty audit log
              </p>
            </div>
          </section>

          {/* 4-Card Visual Bento Breakdown */}
          <StaggerGrid className="mt-12 grid gap-5 md:grid-cols-2 lg:grid-cols-4">
            <StaggerItem>
              <Card variant="default" hoverable className="flex h-full flex-col justify-between">
                <div className="space-y-3">
                  <div className="flex h-16 items-center justify-between rounded-xl bg-frost/45 px-3 dark:bg-dusk-950/70">
                    <Compass className="h-6 w-6 text-terracotta" aria-hidden="true" />
                    <Badge tone="brand">Marketplace</Badge>
                  </div>
                  <h3 className="font-display text-base font-bold text-navy-900 dark:text-white">
                    1. Campus Skill Exchange
                  </h3>
                  <p className="text-sm leading-relaxed text-mist-dark dark:text-mist-light">
                    Post skills you teach or urgent academic requests you need help with, backed by
                    verified project portfolios and senior endorsements.
                  </p>
                </div>
              </Card>
            </StaggerItem>

            <StaggerItem>
              <Card variant="default" hoverable className="flex h-full flex-col justify-between">
                <div className="space-y-3">
                  <div className="flex h-16 items-center justify-between overflow-hidden rounded-xl bg-navy-600/95 px-3">
                    <LiveBroadcastSvg className="h-14 w-24" />
                    <Badge tone="terracotta">Webinars</Badge>
                  </div>
                  <h3 className="font-display text-base font-bold text-navy-900 dark:text-white">
                    2. Senior Broadcast Webinars
                  </h3>
                  <p className="text-sm leading-relaxed text-mist-dark dark:text-mist-light">
                    Placed seniors host live interactive classrooms for TCS interviews, GATE prep, and
                    hackathon sprints with verified attendance tracking.
                  </p>
                </div>
              </Card>
            </StaggerItem>

            <StaggerItem>
              <Card variant="default" hoverable className="flex h-full flex-col justify-between">
                <div className="space-y-3">
                  <div className="flex h-16 items-center justify-between rounded-xl bg-champagne/55 px-3 dark:bg-champagne/15">
                    <ShieldCheck className="h-6 w-6 text-navy-800 dark:text-champagne" aria-hidden="true" />
                    <Badge tone="champagne">Trust &amp; Credits</Badge>
                  </div>
                  <h3 className="font-display text-base font-bold text-navy-900 dark:text-white">
                    3. Rating-Driven Credits &amp; Safety
                  </h3>
                  <p className="text-sm leading-relaxed text-mist-dark dark:text-mist-light">
                    Every completed session drives Bayesian reputation and college rewards, while
                    instant safety reporting locks disputed rooms.
                  </p>
                </div>
              </Card>
            </StaggerItem>

            <StaggerItem>
              <Card variant="default" hoverable className="flex h-full flex-col justify-between">
                <div className="space-y-3">
                  <div className="flex h-16 items-center justify-between overflow-hidden rounded-xl bg-frost/45 px-3 dark:bg-dusk-950/70">
                    <VerifiedTranscriptSvg className="h-14 w-24" />
                    <Badge tone="success">Resume Ready</Badge>
                  </div>
                  <h3 className="font-display text-base font-bold text-navy-900 dark:text-white">
                    4. Verified Skill Transcripts
                  </h3>
                  <p className="text-sm leading-relaxed text-mist-dark dark:text-mist-light">
                    Share a printable, faculty-auditable skill &amp; achievement transcript URL right on
                    your placement resume or LinkedIn.
                  </p>
                </div>
              </Card>
            </StaggerItem>
          </StaggerGrid>

          {/* Portal Switcher Showcase Cards */}
          <section aria-labelledby="portal-switcher-heading" className="mt-14">
            <div className="mb-5 flex flex-wrap items-end justify-between gap-3">
              <div>
                <h2
                  id="portal-switcher-heading"
                  className="font-display text-2xl font-bold text-navy-900 dark:text-white"
                >
                  Choose Your EduChain Portal
                </h2>
                <p className="text-sm text-mist-dark dark:text-mist-light">
                  Each campus role operates inside a dedicated, role-protected workspace.
                </p>
              </div>
              <span className="inline-flex items-center gap-1.5 text-xs font-medium text-mist-dark dark:text-mist-light">
                <Users className="h-4 w-4 text-terracotta" aria-hidden="true" />
                Three dedicated workspaces for every campus role
              </span>
            </div>

            <div className="grid gap-4 md:grid-cols-3">
              {allPortals.map((item) => {
                const isCurrent = item.id === portal;
                return (
                  <Card
                    key={item.id}
                    variant={isCurrent ? 'champagne' : 'default'}
                    hoverable
                    className="flex flex-col justify-between"
                  >
                    <div className="space-y-2">
                      <div className="flex items-center justify-between">
                        <Badge tone={isCurrent ? 'terracotta' : 'brand'}>{item.label}</Badge>
                        <span className="text-xs font-medium text-mist-dark dark:text-mist-light">
                          {item.eyebrow}
                        </span>
                      </div>
                      <p className="font-display text-base font-semibold text-navy-900 dark:text-white">
                        {item.headline}
                      </p>
                      <p className="text-xs leading-relaxed text-mist-dark dark:text-mist-light">
                        {item.description}
                      </p>
                    </div>
                    <div className="mt-4 pt-2">
                      {isCurrent ? (
                        <Link to="/login">
                          <Button variant="primary" size="sm" fullWidth>
                            Continue on {item.shortLabel}
                          </Button>
                        </Link>
                      ) : (
                        <a href={item.defaultUrl} className="block">
                          <Button variant="secondary" size="sm" fullWidth>
                            Switch to {item.shortLabel}
                          </Button>
                        </a>
                      )}
                    </div>
                  </Card>
                );
              })}
            </div>
          </section>
        </main>
      </PageTransition>
    </div>
  );
};
