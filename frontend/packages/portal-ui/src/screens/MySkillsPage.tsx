import React, { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type LearningNeedDto,
  type SkillCardDto,
  type SkillCategoryTreeDto,
  type SkillOfferDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Badge, Button, Card, EmptyState, Input, Select, Textarea } from '@educhain/ui';
import {
  DELIVERY_MODE_OPTIONS,
  formatTagsAsInput,
  parseCommaSeparatedTags,
  RATE_BANDS,
  SESSION_LENGTH_CHOICES,
  SKILL_LEVEL_OPTIONS,
  skillOfferFormSchema,
  type SkillOfferFormValues,
} from '@educhain/utils';
import { MyOfferAttachmentsPanel } from '../components/MyOfferAttachmentsPanel';
import { PortalShell } from '../components/PortalShell';

export interface MySkillsPageProps {
  portalName: string;
}

export const MySkillsPage: React.FC<MySkillsPageProps> = ({ portalName }) => {
  const { skillApi } = useAuth();

  const [categories, setCategories] = useState<SkillCategoryTreeDto[]>([]);
  const [offers, setOffers] = useState<SkillOfferDto[]>([]);
  const [myNeeds, setMyNeeds] = useState<LearningNeedDto[]>([]);
  const [bookmarks, setBookmarks] = useState<SkillCardDto[]>([]);
  const [editingOfferId, setEditingOfferId] = useState<number | null>(null);
  const [expandedOfferId, setExpandedOfferId] = useState<number | null>(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  const allSkills = categories.flatMap((c) => c.skills);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [cats, myOffersList, needsList, savedBookmarks] = await Promise.all([
        skillApi.getCategories(),
        skillApi.listMyOffers(),
        skillApi.listMyNeeds(),
        skillApi.listBookmarks(),
      ]);
      setCategories(cats);
      setOffers(myOffersList);
      setMyNeeds(needsList);
      setBookmarks(savedBookmarks);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [skillApi]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm<SkillOfferFormValues>({
    resolver: zodResolver(skillOfferFormSchema),
    defaultValues: {
      skillId: 1,
      title: '',
      description: '',
      level: 'INTERMEDIATE',
      mode: 'BOTH',
      creditRatePerHour: 6,
      sessionLengthOptions: [30, 60],
      tagsText: '',
    },
  });

  const selectedLevel = watch('level') ?? 'INTERMEDIATE';
  const selectedDurations = watch('sessionLengthOptions') ?? [];
  const activeBand = RATE_BANDS[selectedLevel];

  const toggleDuration = (minutes: number) => {
    const current = selectedDurations.map(Number);
    const next = current.includes(minutes)
      ? current.filter((m) => m !== minutes)
      : [...current, minutes].sort((a, b) => a - b);
    setValue('sessionLengthOptions', next, { shouldValidate: true });
  };

  const resetForm = () => {
    setEditingOfferId(null);
    reset({
      skillId: allSkills[0]?.id ?? 1,
      title: '',
      description: '',
      level: 'INTERMEDIATE',
      mode: 'BOTH',
      creditRatePerHour: 6,
      sessionLengthOptions: [30, 60],
      tagsText: '',
    });
  };

  const startEditingOffer = (offer: SkillOfferDto) => {
    setEditingOfferId(offer.id);
    reset({
      skillId: offer.skillId,
      title: offer.title,
      description: offer.description,
      level: offer.level as SkillOfferFormValues['level'],
      mode: offer.mode as SkillOfferFormValues['mode'],
      creditRatePerHour: Number(offer.creditRatePerHour),
      sessionLengthOptions: offer.sessionLengthOptions,
      tagsText: formatTagsAsInput(offer.tags),
    });
  };

  const onSubmitOffer = async (values: SkillOfferFormValues) => {
    setError(null);
    setStatusMessage(null);
    const payload = {
      skillId: values.skillId,
      title: values.title.trim(),
      description: values.description.trim(),
      level: values.level,
      mode: values.mode,
      creditRatePerHour: values.creditRatePerHour,
      sessionLengthOptions: values.sessionLengthOptions,
      tags: parseCommaSeparatedTags(values.tagsText ?? ''),
    };

    try {
      if (editingOfferId) {
        const updated = await skillApi.updateOffer(editingOfferId, payload);
        setOffers((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
        setStatusMessage('Skill offer updated.');
      } else {
        const created = await skillApi.createOffer(payload);
        setOffers((prev) => [created, ...prev]);
        setExpandedOfferId(created.id);
        setStatusMessage('Skill offer published! You can now attach media, proofs, or request verification.');
      }
      resetForm();
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleToggleOfferStatus = async (offer: SkillOfferDto) => {
    setError(null);
    setStatusMessage(null);
    try {
      const target = offer.status === 'ACTIVE' ? 'PAUSED' : 'ACTIVE';
      const updated = await skillApi.updateOfferStatus(offer.id, target);
      setOffers((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
      setStatusMessage(`Offer marked ${target}.`);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleDeleteOffer = async (offerId: number) => {
    setError(null);
    setStatusMessage(null);
    try {
      await skillApi.deleteOffer(offerId);
      setOffers((prev) => prev.filter((item) => item.id !== offerId));
      if (editingOfferId === offerId) {
        resetForm();
      }
      setStatusMessage('Skill offer deleted.');
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleMarkNeedFulfilled = async (needId: number) => {
    setError(null);
    try {
      const updated = await skillApi.updateNeedStatus(needId, 'FULFILLED');
      setMyNeeds((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleDeleteNeed = async (needId: number) => {
    setError(null);
    try {
      await skillApi.deleteNeed(needId);
      setMyNeeds((prev) => prev.filter((item) => item.id !== needId));
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleRemoveBookmark = async (offerId: number) => {
    setError(null);
    try {
      await skillApi.removeBookmark(offerId);
      setBookmarks((prev) => prev.filter((item) => item.id !== offerId));
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <PortalShell portalName={portalName}>
      <div>
        <h1 className="text-2xl font-bold text-slate-900">My Skills Studio</h1>
        <p className="text-sm text-slate-600">
          Create and manage your teaching offers, attach project visuals &amp; certificates, request mentor verification, and track bookmarks.
        </p>
      </div>

      {statusMessage && <Alert tone="success">{statusMessage}</Alert>}
      {error && <Alert tone="error">{error}</Alert>}

      <Card
        title={editingOfferId ? `Edit Skill Offer #${editingOfferId}` : 'Publish a New Skill Offer'}
        subtitle={`Max 10 active offers per member · Allowed rate for ${selectedLevel}: ${activeBand.min}–${activeBand.max} credits/hr`}
      >
        <form onSubmit={handleSubmit(onSubmitOffer)} className="space-y-4" noValidate>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Select
              label="Catalog Skill"
              options={
                allSkills.length > 0
                  ? allSkills.map((s) => ({ value: s.id, label: s.name }))
                  : [{ value: 1, label: 'Java' }]
              }
              error={errors.skillId?.message}
              {...register('skillId')}
            />
            <Input
              label="Offer Title"
              placeholder="Java 21 & Spring Boot Microservices"
              error={errors.title?.message}
              {...register('title')}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Select
              label="Skill Level"
              options={SKILL_LEVEL_OPTIONS}
              error={errors.level?.message}
              {...register('level')}
            />
            <Select
              label="Delivery Mode"
              options={DELIVERY_MODE_OPTIONS}
              error={errors.mode?.message}
              {...register('mode')}
            />
            <Input
              label="Credit Rate / Hour"
              type="number"
              min={4}
              max={10}
              step={0.5}
              hint={`Allowed: ${activeBand.min}–${activeBand.max} credits/hr`}
              error={errors.creditRatePerHour?.message}
              {...register('creditRatePerHour')}
            />
          </div>

          <div className="space-y-1">
            <span className="block text-sm font-medium text-slate-700">Session Length Options</span>
            <div className="flex flex-wrap gap-3">
              {SESSION_LENGTH_CHOICES.map((minutes) => {
                const checked = selectedDurations.map(Number).includes(minutes);
                return (
                  <label
                    key={minutes}
                    className={`inline-flex cursor-pointer items-center gap-2 rounded-lg border px-3 py-1.5 text-sm ${
                      checked
                        ? 'border-brand-500 bg-brand-50 text-brand-700'
                        : 'border-slate-300 bg-white text-slate-700'
                    }`}
                  >
                    <input
                      type="checkbox"
                      checked={checked}
                      onChange={() => toggleDuration(minutes)}
                      className="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500"
                    />
                    {minutes} min
                  </label>
                );
              })}
            </div>
            {errors.sessionLengthOptions?.message && (
              <p role="alert" className="text-xs text-red-600">
                {errors.sessionLengthOptions.message}
              </p>
            )}
          </div>

          <Textarea
            label="Offer Description"
            rows={3}
            placeholder="Describe topics covered, hands-on projects, and target audience (min 20 characters)..."
            error={errors.description?.message}
            {...register('description')}
          />

          <Input
            label="Tags (optional)"
            placeholder="spring-boot, rest-api, jpa"
            hint="Comma-separated (max 10)"
            error={errors.tagsText?.message}
            {...register('tagsText')}
          />

          <div className="flex justify-end gap-2">
            {editingOfferId && (
              <Button type="button" variant="secondary" onClick={resetForm}>
                Cancel Edit
              </Button>
            )}
            <Button type="submit" loading={isSubmitting}>
              {editingOfferId ? 'Update Offer' : 'Publish Offer'}
            </Button>
          </div>
        </form>
      </Card>

      <Card title={`My Teaching Offers (${offers.length})`}>
        {loading ? (
          <p className="text-sm text-slate-600">Loading your skill offers...</p>
        ) : offers.length === 0 ? (
          <EmptyState
            variant="inbox"
            title="You have not published any skill offers yet."
            description="Fill out the form above to publish a skill offer with verified credentials."
          />
        ) : (
          <div className="space-y-4">
            {offers.map((offer) => {
              const expanded = expandedOfferId === offer.id;
              return (
                <div key={offer.id} className="rounded-lg border border-slate-200 p-4">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div className="space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-semibold text-slate-900">{offer.title}</span>
                        <Badge tone="brand">{offer.skillName}</Badge>
                        <Badge tone={offer.status === 'ACTIVE' ? 'success' : 'warning'}>
                          {offer.status}
                        </Badge>
                        {offer.verifiedLevel && (
                          <Badge tone="success">Verified {offer.verifiedLevel}</Badge>
                        )}
                      </div>
                      <p className="text-xs text-slate-500">
                        {offer.level} · {offer.mode} · {offer.creditRatePerHour} cr/hr · ★ {offer.avgRating} ·{' '}
                        {offer.likesCount} likes
                      </p>
                    </div>

                    <div className="flex flex-wrap gap-2">
                      <Button
                        type="button"
                        variant="secondary"
                        onClick={() => setExpandedOfferId(expanded ? null : offer.id)}
                      >
                        {expanded ? 'Hide Media & Proofs' : 'Media, Proofs & Verify'}
                      </Button>
                      <Button
                        type="button"
                        variant="secondary"
                        onClick={() => startEditingOffer(offer)}
                      >
                        Edit
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        onClick={() => void handleToggleOfferStatus(offer)}
                      >
                        {offer.status === 'ACTIVE' ? 'Pause' : 'Resume'}
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        onClick={() => void handleDeleteOffer(offer.id)}
                      >
                        Delete
                      </Button>
                    </div>
                  </div>

                  {expanded && (
                    <MyOfferAttachmentsPanel
                      offer={offer}
                      onVerificationRequested={() =>
                        setStatusMessage(`Verification requested for "${offer.title}".`)
                      }
                    />
                  )}
                </div>
              );
            })}
          </div>
        )}
      </Card>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <Card title={`My Learning Needs (${myNeeds.length})`}>
          {myNeeds.length === 0 ? (
            <EmptyState
              variant="search"
              title="No posted needs yet"
              description="Post a learning need or urgent exam bounty to receive peer match suggestions."
              action={
                <Link to="/bounties">
                  <Button variant="secondary" size="sm">
                    Post on Bounty Board
                  </Button>
                </Link>
              }
            />
          ) : (
            <ul className="space-y-3">
              {myNeeds.map((need) => (
                <li
                  key={need.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-slate-200 p-3 text-sm"
                >
                  <div>
                    <p className="font-medium text-slate-900">{need.title}</p>
                    <p className="text-xs text-slate-500">
                      {need.skillName} · {need.status}
                      {need.bountyStatus !== 'NONE' ? ` · Bounty ${need.bountyStatus}` : ''}
                    </p>
                  </div>
                  <div className="flex gap-2">
                    {need.status === 'OPEN' && (
                      <Button
                        type="button"
                        variant="secondary"
                        onClick={() => void handleMarkNeedFulfilled(need.id)}
                      >
                        Mark Fulfilled
                      </Button>
                    )}
                    <Button
                      type="button"
                      variant="ghost"
                      onClick={() => void handleDeleteNeed(need.id)}
                    >
                      Delete
                    </Button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </Card>

        <Card title={`Saved Bookmarks (${bookmarks.length})`}>
          {bookmarks.length === 0 ? (
            <EmptyState
              variant="search"
              title="No bookmarked skill offers yet."
              description="Save interesting workshops from Explore Skills to revisit and book later."
              action={
                <Link to="/explore">
                  <Button variant="secondary" size="sm">
                    Explore Skills
                  </Button>
                </Link>
              }
            />
          ) : (
            <ul className="space-y-3">
              {bookmarks.map((item) => (
                <li
                  key={item.id}
                  className="flex items-center justify-between gap-2 rounded-lg border border-slate-200 p-3 text-sm"
                >
                  <div>
                    <Link
                      to={`/skills/${item.id}`}
                      className="font-medium text-brand-700 hover:underline"
                    >
                      {item.title}
                    </Link>
                    <p className="text-xs text-slate-500">
                      {item.skillName} · {item.creditRatePerHour} cr/hr
                    </p>
                  </div>
                  <Button
                    type="button"
                    variant="ghost"
                    onClick={() => void handleRemoveBookmark(item.id)}
                  >
                    Remove
                  </Button>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>
    </PortalShell>
  );
};
