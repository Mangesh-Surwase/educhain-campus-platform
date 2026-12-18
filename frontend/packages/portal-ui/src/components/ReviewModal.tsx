import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { EduChainApiError, type ReviewDto } from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Button, Modal, Textarea, useToast } from '@educhain/ui';
import { REVIEW_TAG_PRESETS, reviewFormSchema, type ReviewFormValues } from '@educhain/utils';
import { Star } from 'lucide-react';

export interface ReviewModalProps {
  open: boolean;
  onClose: () => void;
  sessionId: number;
  peerName: string;
  roleLabel?: string;
  existingReview?: ReviewDto | null;
  onSubmitted?: (review: ReviewDto) => void;
}

export const ReviewModal: React.FC<ReviewModalProps> = ({
  open,
  onClose,
  sessionId,
  peerName,
  roleLabel,
  existingReview = null,
  onSubmitted,
}) => {
  const { reviewApi } = useAuth();
  const { toast } = useToast();
  const [submitError, setSubmitError] = useState<string | null>(null);

  const form = useForm<ReviewFormValues>({
    resolver: zodResolver(reviewFormSchema) as never,
    defaultValues: {
      rating: existingReview?.rating ?? 5,
      comment: existingReview?.comment ?? '',
      tags: existingReview?.tags ?? [],
    },
  });

  const rating = Number(form.watch('rating') || 5);
  const selectedTags = form.watch('tags') ?? [];

  useEffect(() => {
    if (!open) {
      return;
    }
    form.reset({
      rating: existingReview?.rating ?? 5,
      comment: existingReview?.comment ?? '',
      tags: existingReview?.tags ?? [],
    });
    setSubmitError(null);
  }, [existingReview, form, open]);

  const toggleTag = (tag: string) => {
    const next = selectedTags.includes(tag)
      ? selectedTags.filter((item) => item !== tag)
      : selectedTags.length < 6
        ? [...selectedTags, tag]
        : selectedTags;
    form.setValue('tags', next, { shouldDirty: true, shouldValidate: true });
  };

  const handleSubmit = async (values: ReviewFormValues) => {
    setSubmitError(null);
    try {
      const saved = existingReview
        ? await reviewApi.updateReview(existingReview.id, {
            rating: values.rating,
            comment: values.comment?.trim() || undefined,
            tags: values.tags,
          })
        : await reviewApi.createReview({
            sessionId,
            rating: values.rating,
            comment: values.comment?.trim() || undefined,
            tags: values.tags,
            isPublic: true,
          });
      toast({
        tone: 'success',
        title: existingReview ? 'Review Updated' : 'Thank You for Reviewing!',
        description: `Rated ${peerName} ${saved.rating}/5 ★ — Bayesian score synced.`,
      });
      onClose();
      onSubmitted?.(saved);
    } catch (err) {
      setSubmitError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="md"
      title={existingReview ? `Edit Review for ${peerName}` : `Rate Session with ${peerName}`}
      description={
        existingReview
          ? 'Revisions are permitted within 24 hours of submission.'
          : `Session #${sessionId}${roleLabel ? ` · Role: ${roleLabel}` : ''}`
      }
    >
      <form onSubmit={form.handleSubmit(handleSubmit)} className="space-y-4" noValidate>
        {submitError && (
          <Alert tone="error" title="Could not save review">
            {submitError}
          </Alert>
        )}

        {/* 1-5 Star Selector */}
        <div className="space-y-2 rounded-2xl border border-terracotta/25 bg-champagne/35 p-4 dark:bg-champagne/10">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wide text-navy-800 dark:text-champagne">
              Session Rating
            </span>
            <span className="font-mono text-sm font-bold text-navy-900 dark:text-white">
              {rating} / 5 ★
            </span>
          </div>
          <div className="flex items-center gap-2">
            {[1, 2, 3, 4, 5].map((star) => {
              const filled = star <= rating;
              return (
                <button
                  key={star}
                  type="button"
                  aria-label={`Rate ${star} ${star === 1 ? 'star' : 'stars'}`}
                  aria-pressed={star === rating}
                  onClick={() => form.setValue('rating', star, { shouldValidate: true })}
                  className="rounded-xl p-1.5 transition hover:scale-110 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-terracotta"
                >
                  <Star
                    className={`h-7 w-7 transition ${
                      filled
                        ? 'fill-terracotta text-terracotta'
                        : 'text-mist dark:text-mist/50'
                    }`}
                    aria-hidden="true"
                  />
                </button>
              );
            })}
          </div>
        </div>

        {/* Review Tags */}
        <div className="space-y-2">
          <p className="text-xs font-semibold uppercase tracking-wide text-navy-700 dark:text-frost">
            Highlights (Up to 6 tags)
          </p>
          <div className="flex flex-wrap gap-1.5">
            {REVIEW_TAG_PRESETS.map((tag) => {
              const active = selectedTags.includes(tag);
              return (
                <button
                  key={tag}
                  type="button"
                  onClick={() => toggleTag(tag)}
                  className={`rounded-full border px-3 py-1 text-xs font-medium transition ${
                    active
                      ? 'border-terracotta bg-terracotta text-white shadow-frost-sm'
                      : 'border-mist/35 bg-white/80 text-navy-700 hover:border-terracotta/50 dark:border-mist/25 dark:bg-dusk-900 dark:text-frost'
                  }`}
                >
                  {tag}
                </button>
              );
            })}
          </div>
        </div>

        <Textarea
          label="Written Feedback (Optional)"
          rows={3}
          placeholder="Share what worked well, preparation quality, or teaching clarity..."
          error={form.formState.errors.comment?.message}
          {...form.register('comment')}
        />

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" loading={form.formState.isSubmitting}>
            {existingReview ? 'Save Updated Review' : 'Submit Review'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
