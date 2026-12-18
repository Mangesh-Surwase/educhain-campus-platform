import React, { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type LearningNeedDto,
  type SkillCategoryTreeDto,
  type SuggestedTeacherDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Badge, Button, Card, EmptyState, Input, Select, Textarea } from '@educhain/ui';
import {
  formatIstDateTime,
  learningNeedFormSchema,
  NEED_URGENCY_OPTIONS,
  SKILL_LEVEL_OPTIONS,
  type LearningNeedFormValues,
} from '@educhain/utils';
import { Flame, Sparkles } from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface BountyBoardPageProps {
  portalName: string;
}

export const BountyBoardPage: React.FC<BountyBoardPageProps> = ({ portalName }) => {
  const { skillApi } = useAuth();

  const [categories, setCategories] = useState<SkillCategoryTreeDto[]>([]);
  const [needs, setNeeds] = useState<LearningNeedDto[]>([]);
  const [onlyBounties, setOnlyBounties] = useState(false);
  const [selectedSkillId, setSelectedSkillId] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [suggestionsByNeed, setSuggestionsByNeed] = useState<Record<number, SuggestedTeacherDto[]>>({});
  const [loadingSuggestionsId, setLoadingSuggestionsId] = useState<number | null>(null);

  const allSkills = categories.flatMap((c) => c.skills);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [cats, list] = await Promise.all([
        categories.length > 0 ? Promise.resolve(categories) : skillApi.getCategories(),
        skillApi.listNeeds({
          skillId: selectedSkillId ? Number(selectedSkillId) : undefined,
          onlyBounties,
        }),
      ]);
      if (categories.length === 0) {
        setCategories(cats);
      }
      setNeeds(list);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [categories, onlyBounties, selectedSkillId, skillApi]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<LearningNeedFormValues>({
    resolver: zodResolver(learningNeedFormSchema),
    defaultValues: {
      skillId: 1,
      title: '',
      description: '',
      desiredLevel: 'INTERMEDIATE',
      urgency: 'HIGH',
      budgetCredits: 8,
      bountyOpen: true,
    },
  });

  const handleCreateNeed = async (values: LearningNeedFormValues) => {
    setError(null);
    setStatusMessage(null);
    try {
      const created = await skillApi.createNeed({
        skillId: values.skillId,
        title: values.title.trim(),
        description: values.description.trim(),
        desiredLevel: values.desiredLevel,
        urgency: values.urgency,
        budgetCredits: values.budgetCredits,
        bountyOpen: values.bountyOpen,
      });
      setNeeds((prev) => [created, ...prev]);
      reset({
        skillId: allSkills[0]?.id ?? 1,
        title: '',
        description: '',
        desiredLevel: 'INTERMEDIATE',
        urgency: 'HIGH',
        budgetCredits: 8,
        bountyOpen: true,
      });
      setStatusMessage(
        created.bountyStatus === 'OPEN'
          ? 'Urgent Skill Bounty posted (72h active window).'
          : 'Learning need posted to campus board.',
      );
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleLoadSuggestions = async (needId: number) => {
    setLoadingSuggestionsId(needId);
    setError(null);
    try {
      const list = await skillApi.getSuggestedTeachers(needId);
      setSuggestionsByNeed((prev) => ({ ...prev, [needId]: list }));
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoadingSuggestionsId(null);
    }
  };

  return (
    <PortalShell portalName={portalName}>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="space-y-1">
          <h1 className="font-display text-2xl font-bold tracking-tight text-navy-900 dark:text-white sm:text-3xl">
            Learning Needs &amp; Urgent Bounty Board
          </h1>
          <p className="text-sm text-mist-dark dark:text-mist-light">
            Post what you want to learn or publish an urgent exam/project bounty with matching teachers.
          </p>
        </div>
        <Badge tone="champagne">
          <Flame className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
          72h Bounty Window
        </Badge>
      </div>

      {statusMessage && <Alert tone="success">{statusMessage}</Alert>}
      {error && <Alert tone="error">{error}</Alert>}

      <Card
        title="Post a Learning Need or Urgent Bounty"
        subtitle="Peers teaching this skill can see your request, and we compute explainable teacher matches."
      >
        <form onSubmit={handleSubmit(handleCreateNeed)} className="space-y-4" noValidate>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Select
              label="Target Skill"
              options={
                allSkills.length > 0
                  ? allSkills.map((s) => ({ value: s.id, label: s.name }))
                  : [{ value: 1, label: 'Java' }]
              }
              error={errors.skillId?.message}
              {...register('skillId')}
            />
            <Select
              label="Desired Level"
              options={SKILL_LEVEL_OPTIONS.map((o) => ({ value: o.value, label: o.value }))}
              error={errors.desiredLevel?.message}
              {...register('desiredLevel')}
            />
            <Select
              label="Urgency"
              options={NEED_URGENCY_OPTIONS}
              error={errors.urgency?.message}
              {...register('urgency')}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
            <div className="sm:col-span-3">
              <Input
                label="Headline"
                placeholder="Need urgent DBMS Normalization & SQL joins help"
                error={errors.title?.message}
                {...register('title')}
              />
            </div>
            <Input
              label="Budget Credits"
              type="number"
              min={4}
              max={20}
              step={1}
              error={errors.budgetCredits?.message}
              {...register('budgetCredits')}
            />
          </div>

          <Textarea
            label="Details"
            rows={2}
            placeholder="Mention specific topics, assignment goals, or exam timing..."
            error={errors.description?.message}
            {...register('description')}
          />

          <div className="flex flex-wrap items-center justify-between gap-3">
            <label className="inline-flex cursor-pointer items-center gap-2 text-sm text-slate-700">
              <input
                type="checkbox"
                className="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500"
                {...register('bountyOpen')}
              />
              Mark as Urgent 72h Skill Bounty
            </label>
            <Button type="submit" loading={isSubmitting}>
              Post to Board
            </Button>
          </div>
        </form>
      </Card>

      <Card>
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div className="w-64">
            <Select
              label="Filter by Skill"
              placeholder="All Skills"
              value={selectedSkillId}
              onChange={(e) => setSelectedSkillId(e.target.value)}
              options={allSkills.map((s) => ({ value: s.id, label: s.name }))}
            />
          </div>
          <label className="inline-flex cursor-pointer items-center gap-2 text-sm font-medium text-slate-700">
            <input
              type="checkbox"
              checked={onlyBounties}
              onChange={(e) => setOnlyBounties(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500"
            />
            Urgent Bounties Only
          </label>
        </div>
      </Card>

      {loading ? (
        <Card>
          <p className="text-sm text-mist-dark dark:text-mist-light">Loading learning needs...</p>
        </Card>
      ) : needs.length === 0 ? (
        <Card>
          <EmptyState
            variant="inbox"
            title="No learning needs match this filter yet."
            description="Post a new learning request or toggle Urgent Bounties Only to see all open campus topics."
          />
        </Card>
      ) : (
        <div className="space-y-4">
          {needs.map((need) => {
            const suggestions = suggestionsByNeed[need.id];
            const isUrgentBounty = need.bountyStatus === 'OPEN' || need.urgency === 'HIGH';
            return (
              <Card
                key={need.id}
                variant={isUrgentBounty ? 'champagne' : 'default'}
                hoverable
              >
                {isUrgentBounty && (
                  <div className="-mx-6 -mt-6 mb-4 flex items-center justify-between border-b border-terracotta/25 bg-gradient-to-r from-navy-700 via-navy-600 to-terracotta-700 px-6 py-2 text-xs font-semibold text-champagne rounded-t-2xl">
                    <span className="inline-flex items-center gap-1.5">
                      <Flame className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                      Urgent Bounty Spotlight
                    </span>
                    <span className="font-mono text-[11px] text-white">
                      {need.budgetCredits} credits reward
                    </span>
                  </div>
                )}

                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div className="space-y-1.5">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone="brand">{need.skillName}</Badge>
                      <Badge tone="neutral">{need.desiredLevel}</Badge>
                      <Badge tone={need.urgency === 'HIGH' ? 'terracotta' : 'neutral'}>
                        {need.urgency} URGENCY
                      </Badge>
                      {need.bountyStatus !== 'NONE' && (
                        <Badge tone="success">BOUNTY: {need.bountyStatus}</Badge>
                      )}
                      <span className="font-mono text-xs font-semibold text-navy-800 dark:text-champagne">
                        {need.budgetCredits} credits
                      </span>
                    </div>
                    <h2 className="font-display text-lg font-bold text-navy-900 dark:text-white">
                      {need.title}
                    </h2>
                    <p className="text-sm text-navy-700 dark:text-frost/90">{need.description}</p>
                    <p className="text-xs text-mist-dark dark:text-mist-light">
                      Posted by{' '}
                      <Link
                        to={`/u/${need.ownerId}`}
                        className="font-semibold text-navy-900 hover:underline dark:text-champagne"
                      >
                        {need.ownerName}
                      </Link>
                      {need.expiresAt && ` · Expires ${formatIstDateTime(need.expiresAt)}`}
                    </p>
                  </div>

                  <Button
                    type="button"
                    variant="primary"
                    loading={loadingSuggestionsId === need.id}
                    onClick={() => void handleLoadSuggestions(need.id)}
                  >
                    <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
                    Find Suggested Teachers
                  </Button>
                </div>

                {suggestions && (
                  <div className="mt-4 space-y-2 border-t border-mist/25 pt-4">
                    <p className="text-xs font-semibold uppercase tracking-wider text-navy-700 dark:text-champagne">
                      Explainable Teacher Matches
                    </p>
                    {suggestions.length === 0 ? (
                      <p className="text-sm text-mist-dark dark:text-mist-light">
                        No active matching offers available yet for {need.skillName}.
                      </p>
                    ) : (
                      <ul className="space-y-2">
                        {suggestions.map((match) => (
                          <li
                            key={match.offer.id}
                            className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-mist/30 bg-white/85 px-4 py-3 text-sm shadow-frost-sm dark:border-mist/20 dark:bg-dusk-900/80"
                          >
                            <div>
                              <Link
                                to={`/skills/${match.offer.id}`}
                                className="font-display font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                              >
                                {match.offer.title}
                              </Link>
                              <p className="text-xs text-mist-dark dark:text-mist-light">
                                {match.reason}
                              </p>
                            </div>
                            <div className="flex items-center gap-2">
                              <span className="font-mono text-[11px] text-navy-700 dark:text-frost">
                                {match.sharedWeeklySlots} shared slots/wk
                              </span>
                              <Badge tone="brand">Score {match.score}</Badge>
                            </div>
                          </li>
                        ))}
                      </ul>
                    )}
                  </div>
                )}
              </Card>
            );
          })}
        </div>
      )}
    </PortalShell>
  );
};
