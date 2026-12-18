import React, { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  EduChainApiError,
  type ReviewDto,
  type ShowcaseResponse,
  type UserReviewsPageDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  AmbientBackdrop,
  AnimatedCounter,
  Badge,
  Button,
  Card,
  Modal,
  SkeletonCard,
} from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import {
  Award,
  Ban,
  ExternalLink,
  FileText,
  Globe,
  MessageSquare,
  Pencil,
  ShieldCheck,
  Star,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';
import { ReviewModal } from '../components/ReviewModal';
import { resolveAchievementRibbon, SkillTagChip } from '../utils/skillVisuals';

export interface ShowcaseProfilePageProps {
  portalName: string;
}

export const ShowcaseProfilePage: React.FC<ShowcaseProfilePageProps> = ({ portalName }) => {
  const { id } = useParams<{ id: string }>();
  const { user, userApi, reviewApi } = useAuth();

  const [showcase, setShowcase] = useState<ShowcaseResponse | null>(null);
  const [reviewsPage, setReviewsPage] = useState<UserReviewsPageDto | null>(null);
  const [editingReview, setEditingReview] = useState<ReviewDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [blockModalOpen, setBlockModalOpen] = useState(false);
  const [blocking, setBlocking] = useState(false);
  const [blockedStatus, setBlockedStatus] = useState<string | null>(null);

  const loadShowcase = useCallback(async () => {
    const parsedId = Number(id);
    if (!id || !Number.isInteger(parsedId) || parsedId <= 0) {
      setError('Invalid user profile ID.');
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [showcaseData, reviewsRes] = await Promise.all([
        userApi.getShowcase(parsedId),
        reviewApi.getUserReviews(parsedId, { page: 0, size: 10 }).catch(() => null),
      ]);
      setShowcase(showcaseData);
      if (
        reviewsRes?.data &&
        reviewsRes.data.reputation &&
        Array.isArray(reviewsRes.data.reviews)
      ) {
        setReviewsPage(reviewsRes.data);
      } else {
        setReviewsPage(null);
      }
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
      setShowcase(null);
    } finally {
      setLoading(false);
    }
  }, [id, reviewApi, userApi]);

  useEffect(() => {
    void loadShowcase();
  }, [loadShowcase]);

  const handleConfirmBlock = async () => {
    if (!showcase) {
      return;
    }
    setBlocking(true);
    setError(null);
    try {
      await userApi.blockUser(showcase.profile.userId);
      setBlockModalOpen(false);
      setBlockedStatus(
        `${showcase.profile.fullName} has been blocked. You can manage blocked users in Settings.`,
      );
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
      setBlockModalOpen(false);
    } finally {
      setBlocking(false);
    }
  };

  const profile = showcase?.profile;
  const isOwnProfile = Boolean(profile && user && profile.userId === user.id);
  const initials = (profile?.fullName || 'EC')
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase())
    .join('');

  return (
    <PortalShell portalName={portalName}>
      {blockedStatus && <Alert tone="warning">{blockedStatus}</Alert>}
      {error && (
        <Alert tone="error" title="Showcase Unavailable">
          {error}
        </Alert>
      )}

      {loading ? (
        <div className="space-y-4">
          <SkeletonCard />
          <div className="grid gap-4 md:grid-cols-2">
            <SkeletonCard />
            <SkeletonCard />
          </div>
        </div>
      ) : (
        profile && (
          <>
            {/* Editorial Deep Slate Navy Hero Banner */}
            <section className="relative overflow-hidden rounded-3xl border border-mist/30 bg-navy-600 p-7 text-white shadow-frost-md dark:bg-dusk-900">
              <AmbientBackdrop variant="navy" />

              <div className="relative z-10 flex flex-col justify-between gap-6 lg:flex-row lg:items-start">
                <div className="flex flex-col gap-5 sm:flex-row sm:items-start">
                  {/* Verified Spotlight Ring */}
                  <div className="relative shrink-0">
                    <div className="rounded-full bg-gradient-to-tr from-terracotta via-champagne to-frost p-1 shadow-terracotta-glow">
                      {showcase?.avatarUrl ? (
                        <img
                          src={showcase.avatarUrl}
                          alt={`${profile.fullName} avatar`}
                          className="h-20 w-20 rounded-full border-2 border-navy-600 object-cover"
                        />
                      ) : (
                        <div className="flex h-20 w-20 items-center justify-center rounded-full bg-dusk-900 font-display text-2xl font-bold text-champagne">
                          {initials}
                        </div>
                      )}
                    </div>
                    <span
                      title="Verified Campus Peer"
                      className="absolute -bottom-1 -right-1 flex h-7 w-7 items-center justify-center rounded-full border-2 border-navy-600 bg-champagne text-navy-900 shadow-frost-sm"
                    >
                      <ShieldCheck className="h-4 w-4 text-terracotta-700" aria-hidden="true" />
                    </span>
                  </div>

                  <div className="space-y-2.5">
                    <div className="flex flex-wrap items-center gap-2.5">
                      <h1 className="font-display text-2xl font-bold tracking-tight text-white sm:text-3xl">
                        {profile.fullName}
                      </h1>
                      {profile.displayName && (
                        <span className="text-sm text-frost/80">({profile.displayName})</span>
                      )}
                      <Badge tone="success">Reliability {profile.reliabilityScore}</Badge>
                    </div>

                    {/* Mono Academic Chip Strip */}
                    <div className="flex flex-wrap items-center gap-2">
                      {profile.departmentCode && (
                        <span className="rounded-lg border border-white/20 bg-white/10 px-2.5 py-0.5 font-mono text-xs text-champagne">
                          {profile.departmentCode}
                        </span>
                      )}
                      {profile.yearOfStudy && (
                        <span className="rounded-lg border border-white/20 bg-white/10 px-2.5 py-0.5 font-mono text-xs text-frost">
                          Year {profile.yearOfStudy}
                          {profile.division ? ` · Div ${profile.division}` : ''}
                        </span>
                      )}
                      {profile.transcriptSlug && (
                        <span className="rounded-lg border border-white/20 bg-white/10 px-2.5 py-0.5 font-mono text-xs text-frost/85">
                          @{profile.transcriptSlug}
                        </span>
                      )}
                      <span className="text-xs text-frost/85">
                        {profile.departmentName ?? 'Campus Member'}
                      </span>
                    </div>

                    {profile.languages && profile.languages.length > 0 && (
                      <p className="text-xs text-frost/80">
                        Languages: {profile.languages.join(' · ')}
                      </p>
                    )}

                    {profile.bio && (
                      <p className="max-w-2xl pt-1 text-sm leading-relaxed text-frost/90">
                        {profile.bio}
                      </p>
                    )}

                    {(profile.githubUrl || profile.linkedinUrl || profile.portfolioUrl) && (
                      <div className="flex flex-wrap gap-2 pt-1 text-xs">
                        {profile.githubUrl && (
                          <a
                            href={profile.githubUrl}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1 rounded-lg border border-white/20 bg-white/10 px-3 py-1.5 font-medium text-white transition hover:bg-white/20"
                          >
                            GitHub
                            <ExternalLink className="h-3 w-3" aria-hidden="true" />
                          </a>
                        )}
                        {profile.linkedinUrl && (
                          <a
                            href={profile.linkedinUrl}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1 rounded-lg border border-white/20 bg-white/10 px-3 py-1.5 font-medium text-white transition hover:bg-white/20"
                          >
                            LinkedIn
                            <ExternalLink className="h-3 w-3" aria-hidden="true" />
                          </a>
                        )}
                        {profile.portfolioUrl && (
                          <a
                            href={profile.portfolioUrl}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1 rounded-lg border border-white/20 bg-white/10 px-3 py-1.5 font-medium text-white transition hover:bg-white/20"
                          >
                            <Globe className="h-3 w-3" aria-hidden="true" />
                            Portfolio
                          </a>
                        )}
                      </div>
                    )}
                  </div>
                </div>

                {/* Stat Counters + Actions */}
                <div className="flex shrink-0 flex-col items-stretch gap-3 lg:items-end">
                  <div className="grid grid-cols-3 gap-2">
                    <div className="rounded-xl border border-white/15 bg-white/10 px-3 py-2 text-center">
                      <AnimatedCounter
                        value={
                          reviewsPage?.reputation?.bayesianScore ??
                          profile.reliabilityScore ??
                          5.0
                        }
                        decimals={2}
                        durationMs={400}
                        className="text-lg font-bold text-champagne"
                      />
                      <p className="text-[11px] text-frost/80">
                        {reviewsPage?.reputation
                          ? `Bayesian ★ (${reviewsPage.reputation.ratingCount})`
                          : 'Rating ★'}
                      </p>
                    </div>
                    <div className="rounded-xl border border-white/15 bg-white/10 px-3 py-2 text-center">
                      <AnimatedCounter
                        value={(showcase?.achievements ?? []).length}
                        durationMs={400}
                        className="text-lg font-bold text-white"
                      />
                      <p className="text-[11px] text-frost/80">Proofs</p>
                    </div>
                    <div className="rounded-xl border border-white/15 bg-white/10 px-3 py-2 text-center">
                      <AnimatedCounter
                        value={(profile.skillsKnownSummary ?? []).length}
                        durationMs={400}
                        className="text-lg font-bold text-frost"
                      />
                      <p className="text-[11px] text-frost/80">Skills</p>
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    {profile.transcriptSlug && (
                      <Link to={`/transcript/${profile.transcriptSlug}`}>
                        <Button variant="champagne" size="sm">
                          <FileText className="h-3.5 w-3.5" aria-hidden="true" />
                          View Public Transcript
                        </Button>
                      </Link>
                    )}
                    {isOwnProfile ? (
                      <Link to="/profile">
                        <Button variant="primary" size="sm">
                          Edit My Profile
                        </Button>
                      </Link>
                    ) : (
                      !blockedStatus && (
                        <>
                          <Link to={`/messages?peerId=${profile.userId}&contextType=GENERAL`}>
                            <Button type="button" variant="primary" size="sm">
                              <MessageSquare className="h-3.5 w-3.5" aria-hidden="true" />
                              Message Peer
                            </Button>
                          </Link>
                          <Button
                            type="button"
                            variant="danger"
                            size="sm"
                            onClick={() => setBlockModalOpen(true)}
                          >
                            <Ban className="h-3.5 w-3.5" aria-hidden="true" />
                            Block User
                          </Button>
                        </>
                      )
                    )}
                  </div>
                </div>
              </div>
            </section>

            {/* Skills Known & Wanted */}
            <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
              <Card
                variant="glass"
                title="Skills Known"
                subtitle="Topics this peer can teach or mentor on campus."
                action={<Star className="h-4 w-4 text-terracotta" aria-hidden="true" />}
              >
                <div className="flex flex-wrap gap-2">
                  {(profile.skillsKnownSummary ?? []).length === 0 ? (
                    <span className="text-sm text-mist-dark dark:text-mist-light">
                      No skills listed yet.
                    </span>
                  ) : (
                    profile.skillsKnownSummary.map((skill) => (
                      <SkillTagChip key={skill} label={skill} variant="known" />
                    ))
                  )}
                </div>
              </Card>

              <Card
                variant="default"
                title="Skills Wanted"
                subtitle="Topics this peer is currently exploring."
              >
                <div className="flex flex-wrap gap-2">
                  {(profile.skillsWantedSummary ?? []).length === 0 ? (
                    <span className="text-sm text-mist-dark dark:text-mist-light">
                      No learning interests listed yet.
                    </span>
                  ) : (
                    profile.skillsWantedSummary.map((skill) => (
                      <SkillTagChip key={skill} label={skill} variant="wanted" />
                    ))
                  )}
                </div>
              </Card>
            </div>

            {/* Achievements Showcase Grid */}
            <Card
              title="Verified Achievements & Certificates"
              subtitle="Credentials, hackathon wins, and verified certificates."
              action={<Award className="h-5 w-5 text-terracotta" aria-hidden="true" />}
            >
              {(showcase?.achievements ?? []).length === 0 ? (
                <p className="text-sm text-mist-dark dark:text-mist-light">
                  No public achievements added yet.
                </p>
              ) : (
                <ul className="grid grid-cols-1 gap-4 md:grid-cols-2">
                  {showcase?.achievements.map((item) => {
                    const ribbon = resolveAchievementRibbon(item.category);
                    const RibbonIcon = ribbon.icon;
                    return (
                      <li
                        key={item.id}
                        className="flex flex-col justify-between overflow-hidden rounded-2xl border border-mist/30 bg-white/85 shadow-frost-sm transition hover:-translate-y-0.5 hover:border-terracotta/45 hover:shadow-frost-md dark:border-mist/20 dark:bg-dusk-950/65"
                      >
                        <div>
                          <div
                            className={`flex items-center justify-between bg-gradient-to-r px-4 py-2.5 ${ribbon.bannerClass}`}
                          >
                            <span className="inline-flex items-center gap-1.5 text-xs font-semibold">
                              <RibbonIcon className="h-4 w-4" aria-hidden="true" />
                              {ribbon.label}
                            </span>
                            <div className="flex items-center gap-2">
                              <Badge tone="terracotta">{item.category}</Badge>
                              {item.achievedDate && (
                                <span className="font-mono text-[11px] text-frost/90">
                                  {item.achievedDate}
                                </span>
                              )}
                            </div>
                          </div>

                          <div className="space-y-2 p-4">
                            <h3 className="font-display text-base font-semibold text-navy-900 dark:text-white">
                              {item.title}
                            </h3>
                            {item.issuer && (
                              <p className="inline-flex items-center gap-1 text-xs font-medium text-navy-700 dark:text-champagne">
                                <ShieldCheck
                                  className="h-3.5 w-3.5 text-terracotta"
                                  aria-hidden="true"
                                />
                                Issued by {item.issuer}
                              </p>
                            )}
                            {item.description && (
                              <p className="text-sm leading-relaxed text-mist-dark dark:text-mist-light">
                                {item.description}
                              </p>
                            )}
                          </div>
                        </div>

                        {item.proofUrl && (
                          <div className="border-t border-mist/20 bg-frost/20 px-4 py-2.5 dark:bg-dusk-900/50">
                            <a
                              href={item.proofUrl}
                              target="_blank"
                              rel="noreferrer"
                              className="inline-flex items-center gap-1.5 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                            >
                              View Certificate / Proof
                              <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                            </a>
                          </div>
                        )}
                      </li>
                    );
                  })}
                </ul>
              )}
            </Card>

            {/* Peer Reviews & Bayesian Reputation */}
            <Card
              title="Peer Reviews & Bayesian Reputation"
              subtitle="Verified ratings and session completion reliability across campus sessions."
              action={
                reviewsPage?.reputation && (
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone="champagne">
                      <Star className="h-3 w-3 fill-terracotta text-terracotta" aria-hidden="true" />
                      {reviewsPage.reputation.bayesianScore.toFixed(2)} ★ (
                      {reviewsPage.reputation.ratingCount} reviews)
                    </Badge>
                    <Badge tone="success">
                      {reviewsPage.reputation.completedSessions} completed ·{' '}
                      {reviewsPage.reputation.reliability}% reliable
                    </Badge>
                  </div>
                )
              }
            >
              {!reviewsPage || reviewsPage.reviews.length === 0 ? (
                <p className="text-sm text-mist-dark dark:text-mist-light">
                  No public session reviews recorded yet.
                </p>
              ) : (
                <ul className="space-y-3">
                  {reviewsPage.reviews.map((rev) => {
                    const canEdit = Boolean(
                      user &&
                        rev.reviewerId === user.id &&
                        rev.editedUntil &&
                        Date.parse(rev.editedUntil) > Date.now(),
                    );
                    return (
                      <li
                        key={rev.id}
                        className="rounded-2xl border border-mist/25 bg-frost/20 p-4 dark:bg-dusk-950/50"
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <div className="flex items-center gap-2">
                            <span className="font-display text-sm font-semibold text-navy-900 dark:text-white">
                              {rev.reviewerName}
                            </span>
                            <span className="inline-flex items-center gap-0.5 font-mono text-xs font-bold text-terracotta-700 dark:text-champagne">
                              {rev.rating}/5 ★
                            </span>
                          </div>
                          <div className="flex items-center gap-2">
                            <span className="font-mono text-[11px] text-mist-dark dark:text-mist-light">
                              {formatIstDateTime(rev.createdAt)}
                            </span>
                            {canEdit && (
                              <Button
                                type="button"
                                size="sm"
                                variant="secondary"
                                onClick={() => setEditingReview(rev)}
                              >
                                <Pencil className="h-3 w-3" aria-hidden="true" />
                                Edit Review
                              </Button>
                            )}
                          </div>
                        </div>

                        {rev.comment && (
                          <p className="mt-2 text-sm text-navy-800 dark:text-frost-soft">
                            {rev.comment}
                          </p>
                        )}

                        {rev.tags && rev.tags.length > 0 && (
                          <div className="mt-2.5 flex flex-wrap gap-1.5">
                            {rev.tags.map((tag) => (
                              <Badge key={tag} tone="frost">
                                {tag}
                              </Badge>
                            ))}
                          </div>
                        )}
                      </li>
                    );
                  })}
                </ul>
              )}
            </Card>
          </>
        )
      )}

      <Modal
        open={blockModalOpen}
        title={`Block ${profile?.fullName ?? 'User'}?`}
        description="Safety & visibility protection"
        onClose={() => setBlockModalOpen(false)}
      >
        <div className="space-y-4">
          <p className="text-sm text-mist-dark dark:text-mist-light">
            Blocking hides your showcase profile from this user and prevents direct exchange
            requests between your accounts. You can unblock them anytime from Settings.
          </p>
          <div className="flex justify-end gap-2">
            <Button
              type="button"
              variant="secondary"
              onClick={() => setBlockModalOpen(false)}
              disabled={blocking}
            >
              Cancel
            </Button>
            <Button
              type="button"
              variant="danger"
              loading={blocking}
              onClick={() => void handleConfirmBlock()}
            >
              Confirm Block
            </Button>
          </div>
        </div>
      </Modal>
      {editingReview && profile && (
        <ReviewModal
          open={Boolean(editingReview)}
          onClose={() => setEditingReview(null)}
          sessionId={editingReview.sessionId}
          peerName={profile.fullName}
          existingReview={editingReview}
          onSubmitted={() => void loadShowcase()}
        />
      )}
    </PortalShell>
  );
};
