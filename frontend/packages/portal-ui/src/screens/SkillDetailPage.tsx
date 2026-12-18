import React, { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useParams } from 'react-router-dom';
import {
  EduChainApiError,
  type ExchangeRequestDto,
  type SkillOfferDetailDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  Badge,
  Button,
  Card,
  LikeBurstButton,
  Modal,
  SkeletonCard,
  Textarea,
} from '@educhain/ui';
import {
  commentFormSchema,
  formatIstDateTime,
  type CommentFormValues,
} from '@educhain/utils';
import {
  Bookmark,
  ChevronLeft,
  ChevronRight,
  ExternalLink,
  MessageSquare,
  Send,
  ShieldCheck,
  Sparkles,
  Star,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';
import { RequestSkillModal } from '../components/RequestSkillModal';
import { SkillCoverBanner, SkillTagChip } from '../utils/skillVisuals';

export interface SkillDetailPageProps {
  portalName: string;
}

export const SkillDetailPage: React.FC<SkillDetailPageProps> = ({ portalName }) => {
  const { id } = useParams<{ id: string }>();
  const { user, skillApi } = useAuth();

  const [detail, setDetail] = useState<SkillOfferDetailDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionBusy, setActionBusy] = useState(false);
  const [replyParentId, setReplyParentId] = useState<number | null>(null);
  const [requestModalOpen, setRequestModalOpen] = useState(false);
  const [createdRequest, setCreatedRequest] = useState<ExchangeRequestDto | null>(null);
  const [lightboxIndex, setLightboxIndex] = useState<number | null>(null);

  const loadDetail = useCallback(async () => {
    const offerId = Number(id);
    if (!id || !Number.isInteger(offerId) || offerId <= 0) {
      setError('Invalid skill offer ID.');
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      setDetail(await skillApi.getOfferDetail(offerId));
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
      setDetail(null);
    } finally {
      setLoading(false);
    }
  }, [id, skillApi]);

  useEffect(() => {
    void loadDetail();
  }, [loadDetail]);

  const visualMedia = (detail?.media ?? []).filter((item) => Boolean(item.url));

  useEffect(() => {
    if (lightboxIndex === null || visualMedia.length === 0) {
      return undefined;
    }
    const handleKey = (event: KeyboardEvent) => {
      if (event.key === 'ArrowRight') {
        setLightboxIndex((prev) =>
          prev === null ? null : (prev + 1) % visualMedia.length,
        );
      } else if (event.key === 'ArrowLeft') {
        setLightboxIndex((prev) =>
          prev === null ? null : (prev - 1 + visualMedia.length) % visualMedia.length,
        );
      }
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [lightboxIndex, visualMedia.length]);

  const commentForm = useForm<CommentFormValues>({
    resolver: zodResolver(commentFormSchema),
    defaultValues: { content: '' },
  });

  const handleToggleLike = async () => {
    if (!detail) {
      return;
    }
    setActionBusy(true);
    setError(null);
    try {
      const res = detail.likedByMe
        ? await skillApi.unlikeOffer(detail.offer.id)
        : await skillApi.likeOffer(detail.offer.id);
      setDetail((prev) =>
        prev
          ? {
              ...prev,
              likedByMe: !prev.likedByMe,
              offer: { ...prev.offer, likesCount: res.likesCount },
            }
          : prev,
      );
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleToggleBookmark = async () => {
    if (!detail) {
      return;
    }
    setActionBusy(true);
    setError(null);
    try {
      if (detail.bookmarkedByMe) {
        await skillApi.removeBookmark(detail.offer.id);
      } else {
        await skillApi.bookmarkOffer(detail.offer.id);
      }
      setDetail((prev) => (prev ? { ...prev, bookmarkedByMe: !prev.bookmarkedByMe } : prev));
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleAddComment = async (values: CommentFormValues) => {
    if (!detail) {
      return;
    }
    setError(null);
    try {
      const created = await skillApi.addComment(detail.offer.id, {
        content: values.content.trim(),
        parentCommentId: replyParentId ?? undefined,
      });
      setDetail((prev) =>
        prev
          ? {
              ...prev,
              comments: [...prev.comments, created],
              offer: { ...prev.offer, commentsCount: prev.offer.commentsCount + 1 },
            }
          : prev,
      );
      setReplyParentId(null);
      commentForm.reset({ content: '' });
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleDeleteComment = async (commentId: number) => {
    if (!detail) {
      return;
    }
    setError(null);
    try {
      await skillApi.deleteComment(detail.offer.id, commentId);
      setDetail((prev) =>
        prev
          ? {
              ...prev,
              comments: prev.comments.filter((c) => c.id !== commentId),
              offer: { ...prev.offer, commentsCount: Math.max(0, prev.offer.commentsCount - 1) },
            }
          : prev,
      );
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const offer = detail?.offer;
  const teacher = detail?.teacher;
  const isOwner = Boolean(offer && user && offer.ownerId === user.id);
  const activeLightboxMedia =
    lightboxIndex !== null && visualMedia[lightboxIndex] ? visualMedia[lightboxIndex] : null;

  return (
    <PortalShell portalName={portalName}>
      {error && (
        <Alert tone="error" title="Unable to complete action">
          {error}
        </Alert>
      )}

      {createdRequest && (
        <Alert tone="success" title="Exchange Request Submitted">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>
              Request #{createdRequest.id} ({createdRequest.estimatedMinutes} min ·{' '}
              {createdRequest.type === 'SWAP'
                ? 'Skill Swap'
                : `${createdRequest.creditAmount} credits`}
              ) is now pending response.
            </span>
            <Link
              to="/requests"
              className="rounded-lg bg-emerald-700 px-3 py-1 text-xs font-semibold text-white hover:bg-emerald-800"
            >
              Open Requests Hub →
            </Link>
          </div>
        </Alert>
      )}

      {loading ? (
        <div className="space-y-4">
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : (
        detail &&
        offer && (
          <>
            <Card>
              <div className="mb-5">
                {visualMedia[0]?.url ? (
                  <div className="relative h-48 overflow-hidden rounded-2xl border border-mist/25 sm:h-56">
                    <img
                      src={visualMedia[0].url}
                      alt={visualMedia[0].caption ?? offer.title}
                      className="h-full w-full object-cover"
                    />
                    <div className="pointer-events-none absolute inset-0 bg-gradient-to-t from-dusk-950/70 via-transparent to-transparent" />
                    <span className="absolute bottom-3 left-3 rounded-full bg-white/15 px-3 py-1 text-xs font-semibold text-champagne backdrop-blur-md">
                      {offer.categoryName} · {offer.skillName}
                    </span>
                  </div>
                ) : (
                  <SkillCoverBanner
                    compact
                    categoryName={offer.categoryName}
                    skillName={offer.skillName}
                    mode={offer.mode}
                    level={offer.level}
                  />
                )}
              </div>

              <div className="flex flex-wrap items-start justify-between gap-4">
                <div className="space-y-2.5">
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone="brand">{offer.categoryName}</Badge>
                    <SkillTagChip label={offer.skillName} variant="known" />
                    <Badge tone="frost">{offer.level}</Badge>
                    <Badge tone="neutral">{offer.mode === 'BOTH' ? 'HYBRID' : offer.mode}</Badge>
                    {offer.verifiedLevel && (
                      <Badge tone="success">
                        <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" />
                        Mentor Verified ({offer.verifiedLevel})
                      </Badge>
                    )}
                  </div>
                  <h1 className="font-display text-2xl font-bold text-navy-900 dark:text-white">
                    {offer.title}
                  </h1>
                  <div className="flex flex-wrap items-center gap-3 text-sm text-mist-dark dark:text-mist-light">
                    <span className="rounded-full bg-champagne px-2.5 py-0.5 font-mono text-xs font-semibold text-navy-900 dark:bg-champagne/20 dark:text-champagne">
                      {offer.creditRatePerHour} credits/hour
                    </span>
                    <span>
                      Session options:{' '}
                      <strong className="font-mono text-navy-800 dark:text-frost">
                        {offer.sessionLengthOptions.map((m) => `${m} min`).join(', ')}
                      </strong>
                    </span>
                    <span className="inline-flex items-center gap-1 font-mono text-xs">
                      <Star className="h-3.5 w-3.5 fill-terracotta text-terracotta" aria-hidden="true" />
                      {offer.avgRating} ({offer.sessionsCount} sessions)
                    </span>
                  </div>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <LikeBurstButton
                    liked={detail.likedByMe}
                    count={offer.likesCount}
                    disabled={actionBusy}
                    label={`${detail.likedByMe ? 'Liked' : 'Like'} (${offer.likesCount})`}
                    onToggle={() => void handleToggleLike()}
                  />
                  <Button
                    type="button"
                    variant={detail.bookmarkedByMe ? 'champagne' : 'secondary'}
                    size="sm"
                    disabled={actionBusy}
                    onClick={() => void handleToggleBookmark()}
                  >
                    <Bookmark
                      className={`h-3.5 w-3.5 ${detail.bookmarkedByMe ? 'fill-current' : ''}`}
                      aria-hidden="true"
                    />
                    {detail.bookmarkedByMe ? 'Saved' : 'Save Bookmark'}
                  </Button>
                  {!isOwner && (
                    <>
                      <Link to={`/messages?peerId=${offer.ownerId}&contextType=GENERAL`}>
                        <Button type="button" variant="secondary" size="sm">
                          <MessageSquare className="h-3.5 w-3.5" aria-hidden="true" />
                          Message Peer
                        </Button>
                      </Link>
                      <Button type="button" onClick={() => setRequestModalOpen(true)}>
                        <Sparkles className="h-4 w-4" aria-hidden="true" />
                        Request Skill
                      </Button>
                    </>
                  )}
                </div>
              </div>

              <p className="mt-5 whitespace-pre-line text-sm leading-relaxed text-navy-800 dark:text-frost-soft">
                {offer.description}
              </p>

              {offer.tags.length > 0 && (
                <div className="mt-4 flex flex-wrap gap-1.5">
                  {offer.tags.map((tag) => (
                    <span
                      key={tag}
                      className="rounded-md border border-mist/25 bg-frost/40 px-2.5 py-0.5 font-mono text-xs text-navy-700 dark:bg-dusk-950/70 dark:text-frost"
                    >
                      #{tag}
                    </span>
                  ))}
                </div>
              )}
            </Card>

            <Card title="Instructor">
              <div className="flex flex-wrap items-center justify-between gap-4">
                <div className="flex items-center gap-3">
                  {teacher?.avatarUrl ? (
                    <img
                      src={teacher.avatarUrl}
                      alt={teacher.fullName}
                      className="h-12 w-12 rounded-full border border-mist/40 object-cover"
                    />
                  ) : (
                    <div className="flex h-12 w-12 items-center justify-center rounded-full bg-navy-600 font-display text-sm font-bold text-champagne">
                      {(teacher?.fullName ?? 'P').slice(0, 2).toUpperCase()}
                    </div>
                  )}
                  <div>
                    <p className="font-display font-semibold text-navy-900 dark:text-white">
                      {teacher?.fullName ?? 'Verified Instructor'}
                    </p>
                    <p className="text-xs text-mist-dark dark:text-mist-light">
                      {teacher?.departmentCode ?? 'Campus'}{' '}
                      {teacher?.yearOfStudy ? `· Year ${teacher.yearOfStudy}` : ''}
                      {teacher?.reliabilityScore != null
                        ? ` · Reliability ${teacher.reliabilityScore}`
                        : ''}
                    </p>
                  </div>
                </div>
                <Link
                  to={`/u/${offer.ownerId}`}
                  className="rounded-xl border border-mist/40 px-4 py-2 text-sm font-medium text-navy-800 transition hover:bg-frost/50 dark:border-mist/25 dark:text-frost dark:hover:bg-navy-800"
                >
                  View Showcase Profile →
                </Link>
              </div>
            </Card>

            {detail.media.length > 0 && (
              <Card
                title="Project Media & Visuals"
                subtitle="Click any image or document below to preview."
              >
                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                  {detail.media.map((item) => {
                    const visualIdx = visualMedia.findIndex((v) => v.id === item.id);
                    return (
                      <figure
                        key={item.id}
                        className="overflow-hidden rounded-2xl border border-mist/30 bg-frost/25 dark:border-mist/20 dark:bg-dusk-950/60"
                      >
                        {item.url ? (
                          <button
                            type="button"
                            onClick={() => setLightboxIndex(visualIdx >= 0 ? visualIdx : 0)}
                            className="block w-full overflow-hidden focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-terracotta"
                          >
                            <img
                              src={item.url}
                              alt={item.caption ?? item.mediaType}
                              className="h-52 w-full object-cover transition duration-300 hover:scale-[1.02]"
                            />
                          </button>
                        ) : (
                          <div className="flex h-36 items-center justify-center font-mono text-xs text-mist-dark">
                            File ID: {item.fileId}
                          </div>
                        )}
                        <figcaption className="flex items-center justify-between px-3.5 py-2.5 text-xs text-navy-700 dark:text-frost">
                          <span>{item.caption || item.mediaType}</span>
                          <Badge tone="neutral">{item.mediaType}</Badge>
                        </figcaption>
                      </figure>
                    );
                  })}
                </div>
              </Card>
            )}

            {detail.proofs.length > 0 && (
              <Card title="Submitted Proofs & Credentials">
                <ul className="space-y-2 text-sm">
                  {detail.proofs.map((proof) => (
                    <li
                      key={proof.id}
                      className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-mist/25 bg-frost/20 px-4 py-2.5 dark:bg-dusk-950/50"
                    >
                      <div className="flex flex-wrap items-center gap-2">
                        <Badge tone="brand">{proof.type}</Badge>
                        <span className="text-navy-800 dark:text-frost">
                          {proof.description || proof.urlOrFileId}
                        </span>
                      </div>
                      {proof.resolvedUrl && (
                        <a
                          href={proof.resolvedUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="inline-flex items-center gap-1 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                        >
                          Open Proof
                          <ExternalLink className="h-3 w-3" aria-hidden="true" />
                        </a>
                      )}
                    </li>
                  ))}
                </ul>
              </Card>
            )}

            <Card
              title={`Questions & Discussion (${detail.comments.length})`}
              subtitle="Ask doubts about prerequisites, curriculum, or project scope before requesting."
              action={
                <span className="inline-flex items-center gap-1 text-xs text-mist-dark dark:text-mist-light">
                  <MessageSquare className="h-3.5 w-3.5" aria-hidden="true" />
                  Public Q&A
                </span>
              }
            >
              <form
                onSubmit={commentForm.handleSubmit(handleAddComment)}
                className="mb-6 space-y-3"
                noValidate
              >
                {replyParentId && (
                  <div className="flex items-center justify-between rounded-xl border border-mist/30 bg-frost/50 px-3.5 py-2 text-xs text-navy-800 dark:bg-dusk-950/70 dark:text-frost">
                    <span>Replying to comment #{replyParentId}</span>
                    <button
                      type="button"
                      onClick={() => setReplyParentId(null)}
                      className="font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                    >
                      Cancel reply
                    </button>
                  </div>
                )}
                <Textarea
                  label="Post a Question or Comment"
                  rows={2}
                  placeholder="Ask about syllabus coverage, session pace, or project prerequisites..."
                  error={commentForm.formState.errors.content?.message}
                  {...commentForm.register('content')}
                />
                <div className="flex justify-end">
                  <Button type="submit" loading={commentForm.formState.isSubmitting}>
                    <Send className="h-3.5 w-3.5" aria-hidden="true" />
                    Post Comment
                  </Button>
                </div>
              </form>

              {detail.comments.length === 0 ? (
                <p className="text-sm text-mist-dark dark:text-mist-light">
                  No comments yet. Start the discussion above.
                </p>
              ) : (
                <ul className="space-y-3">
                  {detail.comments.map((comment) => {
                    const canDelete = Boolean(
                      user && (comment.authorId === user.id || isOwner),
                    );
                    return (
                      <li
                        key={comment.id}
                        className={`rounded-xl border border-mist/25 p-4 ${
                          comment.parentCommentId
                            ? 'ml-6 bg-frost/30 dark:bg-dusk-950/50'
                            : 'bg-white/80 dark:bg-dusk-900/70'
                        }`}
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-mist-dark dark:text-mist-light">
                          <span className="font-semibold text-navy-900 dark:text-white">
                            {comment.authorName}
                            {comment.parentCommentId ? ` · reply to #${comment.parentCommentId}` : ''}
                          </span>
                          <span className="font-mono">{formatIstDateTime(comment.createdAt)}</span>
                        </div>
                        <p className="mt-1.5 text-sm text-navy-800 dark:text-frost-soft">
                          {comment.content}
                        </p>
                        <div className="mt-2 flex gap-3 text-xs">
                          <button
                            type="button"
                            onClick={() => setReplyParentId(comment.id)}
                            className="font-medium text-navy-700 hover:text-terracotta-700 hover:underline dark:text-frost dark:hover:text-champagne"
                          >
                            Reply
                          </button>
                          {canDelete && (
                            <button
                              type="button"
                              onClick={() => void handleDeleteComment(comment.id)}
                              className="font-medium text-red-600 hover:underline dark:text-red-400"
                            >
                              Delete
                            </button>
                          )}
                        </div>
                      </li>
                    );
                  })}
                </ul>
              )}
            </Card>

            <RequestSkillModal
              open={requestModalOpen}
              onClose={() => setRequestModalOpen(false)}
              offer={offer}
              teacherName={teacher?.fullName}
              onSuccess={(req) => setCreatedRequest(req)}
            />

            <Modal
              open={Boolean(activeLightboxMedia)}
              onClose={() => setLightboxIndex(null)}
              size="xl"
              title={activeLightboxMedia?.caption ?? activeLightboxMedia?.mediaType ?? 'Media Preview'}
            >
              {activeLightboxMedia && (
                <div className="space-y-4">
                  <div className="overflow-hidden rounded-2xl border border-mist/30 bg-dusk-950">
                    <img
                      src={activeLightboxMedia.url ?? ''}
                      alt={activeLightboxMedia.caption ?? activeLightboxMedia.mediaType}
                      className="mx-auto max-h-[65vh] w-auto object-contain"
                    />
                  </div>
                  {visualMedia.length > 1 && (
                    <div className="flex items-center justify-between">
                      <Button
                        type="button"
                        variant="secondary"
                        size="sm"
                        onClick={() =>
                          setLightboxIndex((prev) =>
                            prev === null ? 0 : (prev - 1 + visualMedia.length) % visualMedia.length,
                          )
                        }
                      >
                        <ChevronLeft className="h-4 w-4" aria-hidden="true" />
                        Previous
                      </Button>
                      <span className="font-mono text-xs text-mist-dark dark:text-mist-light">
                        {(lightboxIndex ?? 0) + 1} / {visualMedia.length}
                      </span>
                      <Button
                        type="button"
                        variant="secondary"
                        size="sm"
                        onClick={() =>
                          setLightboxIndex((prev) =>
                            prev === null ? 0 : (prev + 1) % visualMedia.length,
                          )
                        }
                      >
                        Next
                        <ChevronRight className="h-4 w-4" aria-hidden="true" />
                      </Button>
                    </div>
                  )}
                </div>
              )}
            </Modal>
          </>
        )
      )}
    </PortalShell>
  );
};
