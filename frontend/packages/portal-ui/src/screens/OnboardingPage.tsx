import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import { Navigate, useNavigate } from 'react-router-dom';
import {
  EduChainApiError,
  type AvailabilityMode,
  type AvailabilitySlotDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Badge, Button, Card, Input, Select, Textarea } from '@educhain/ui';
import {
  ACADEMIC_YEAR_OPTIONS,
  AVAILABILITY_MODE_OPTIONS,
  DAY_OF_WEEK_OPTIONS,
  formatTagsAsInput,
  onboardingFormSchema,
  parseCommaSeparatedTags,
  type OnboardingFormValues,
} from '@educhain/utils';
import { ArrowLeft, ArrowRight, CalendarClock, Check, Plus, Sparkles, Trash2 } from 'lucide-react';
import { PortalShell } from '../components/PortalShell';
import { useProfile } from '../ProfileContext';

export interface OnboardingPageProps {
  portalName: string;
}

const SUGGESTED_SKILL_TAGS = [
  'Java',
  'Spring Boot',
  'React',
  'TypeScript',
  'DSA',
  'Python',
  'System Design',
  'Docker',
  'SQL',
  'UI/UX',
];

const STEPS = [
  { id: 1 as const, title: 'Bio & Academic Details' },
  { id: 2 as const, title: 'Skills to Teach & Learn' },
  { id: 3 as const, title: 'Weekly Availability' },
];

const DAY_LABELS = new Map(DAY_OF_WEEK_OPTIONS.map((opt) => [opt.value, opt.label]));

export const OnboardingPage: React.FC<OnboardingPageProps> = ({ portalName }) => {
  const { user, userApi } = useAuth();
  const { profile, departments, setProfile } = useProfile();
  const navigate = useNavigate();
  const prefersReducedMotion = useReducedMotion();

  const [step, setStep] = useState<1 | 2 | 3>(1);
  const [serverError, setServerError] = useState<string | null>(null);
  const [stagedSlots, setStagedSlots] = useState<AvailabilitySlotDto[]>([
    { dayOfWeek: 1, startTime: '17:00', endTime: '19:00', mode: 'BOTH' },
  ]);
  const [draftDay, setDraftDay] = useState<number>(3);
  const [draftStart, setDraftStart] = useState<string>('18:00');
  const [draftEnd, setDraftEnd] = useState<string>('20:00');
  const [draftMode, setDraftMode] = useState<AvailabilityMode>('ONLINE');

  const {
    register,
    handleSubmit,
    reset,
    watch,
    setValue,
    trigger,
    formState: { errors, isSubmitting },
  } = useForm<OnboardingFormValues>({
    resolver: zodResolver(onboardingFormSchema),
    mode: 'onTouched',
    defaultValues: {
      fullName: profile?.fullName || user?.fullName || '',
      displayName: profile?.displayName ?? '',
      prnNumber: profile?.prnNumber || user?.prnNumber || '',
      departmentId: profile?.departmentId ?? user?.departmentId ?? departments[0]?.id ?? 1,
      yearOfStudy: profile?.yearOfStudy ?? user?.yearOfStudy ?? 2,
      division: profile?.division || user?.division || 'A',
      bio: profile?.bio ?? '',
      skillsKnownText: formatTagsAsInput(profile?.skillsKnownSummary),
      skillsWantedText: formatTagsAsInput(profile?.skillsWantedSummary),
      languagesText: formatTagsAsInput(
        profile?.languages && profile.languages.length > 0 ? profile.languages : ['English'],
      ),
      githubUrl: profile?.githubUrl ?? '',
      linkedinUrl: profile?.linkedinUrl ?? '',
      portfolioUrl: profile?.portfolioUrl ?? '',
    },
  });

  useEffect(() => {
    if (!profile) {
      return;
    }
    reset({
      fullName: profile.fullName || user?.fullName || '',
      displayName: profile.displayName ?? '',
      prnNumber: profile.prnNumber || user?.prnNumber || '',
      departmentId: profile.departmentId ?? user?.departmentId ?? departments[0]?.id ?? 1,
      yearOfStudy: profile.yearOfStudy ?? user?.yearOfStudy ?? 2,
      division: profile.division || user?.division || 'A',
      bio: profile.bio ?? '',
      skillsKnownText: formatTagsAsInput(profile.skillsKnownSummary),
      skillsWantedText: formatTagsAsInput(profile.skillsWantedSummary),
      languagesText: formatTagsAsInput(
        profile.languages && profile.languages.length > 0 ? profile.languages : ['English'],
      ),
      githubUrl: profile.githubUrl ?? '',
      linkedinUrl: profile.linkedinUrl ?? '',
      portfolioUrl: profile.portfolioUrl ?? '',
    });
  }, [departments, profile, reset, user]);

  if (profile?.onboardingCompleted) {
    return <Navigate to="/" replace />;
  }

  const bioLength = (watch('bio') ?? '').trim().length;
  const knownTags = parseCommaSeparatedTags(watch('skillsKnownText') ?? '');
  const wantedTags = parseCommaSeparatedTags(watch('skillsWantedText') ?? '');

  const toggleChip = (field: 'skillsKnownText' | 'skillsWantedText', tag: string) => {
    const current = parseCommaSeparatedTags(watch(field) ?? '');
    const exists = current.some((item) => item.toLowerCase() === tag.toLowerCase());
    const next = exists
      ? current.filter((item) => item.toLowerCase() !== tag.toLowerCase())
      : [...current, tag];
    setValue(field, next.join(', '), { shouldValidate: true, shouldDirty: true });
  };

  const handleAddStagedSlot = () => {
    setServerError(null);
    if (draftStart >= draftEnd) {
      setServerError('Availability end time must be after start time.');
      return;
    }
    setStagedSlots((prev) => [
      ...prev,
      { dayOfWeek: draftDay, startTime: draftStart, endTime: draftEnd, mode: draftMode },
    ]);
  };

  const handleRemoveStagedSlot = (indexToRemove: number) => {
    setStagedSlots((prev) => prev.filter((_, idx) => idx !== indexToRemove));
  };

  const goNextStep = async () => {
    setServerError(null);
    if (step === 1) {
      const valid = await trigger([
        'fullName',
        'displayName',
        'prnNumber',
        'departmentId',
        'yearOfStudy',
        'division',
        'bio',
      ]);
      if (valid) {
        setStep(2);
      }
    } else if (step === 2) {
      const valid = await trigger([
        'skillsKnownText',
        'skillsWantedText',
        'languagesText',
        'githubUrl',
        'linkedinUrl',
        'portfolioUrl',
      ]);
      if (valid) {
        setStep(3);
      }
    }
  };

  const onSubmit = async (values: OnboardingFormValues) => {
    setServerError(null);
    try {
      const updated = await userApi.completeOnboarding({
        fullName: values.fullName.trim(),
        displayName: values.displayName?.trim() || undefined,
        prnNumber: values.prnNumber.trim(),
        departmentId: values.departmentId,
        yearOfStudy: values.yearOfStudy,
        division: values.division.trim(),
        bio: values.bio.trim(),
        skillsKnownSummary: parseCommaSeparatedTags(values.skillsKnownText),
        skillsWantedSummary: parseCommaSeparatedTags(values.skillsWantedText),
        languages: parseCommaSeparatedTags(values.languagesText ?? 'English'),
        linkedinUrl: values.linkedinUrl?.trim() ?? '',
        githubUrl: values.githubUrl?.trim() ?? '',
        portfolioUrl: values.portfolioUrl?.trim() ?? '',
      });
      if (stagedSlots.length > 0) {
        await userApi.replaceWeeklySlots(stagedSlots).catch(() => undefined);
      }
      setProfile(updated);
      navigate('/', { replace: true });
    } catch (err) {
      setServerError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <PortalShell portalName={portalName} hideNavigation>
      <div className="mx-auto max-w-3xl space-y-5">
        {/* 3-Step Onboarding Progress Header */}
        <Card variant="glass">
          <div className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h1 className="font-display text-2xl font-bold text-navy-900 dark:text-white">
                  Complete Campus Onboarding
                </h1>
                <p className="text-sm text-mist-dark dark:text-mist-light">
                  Finish 3 quick steps to unlock EduChain peer swaps and broadcasts.
                </p>
              </div>
              <Badge tone="terracotta">Step {step} of 3</Badge>
            </div>

            <nav aria-label="Onboarding steps" className="grid gap-2 sm:grid-cols-3">
              {STEPS.map((item) => {
                const isActive = step === item.id;
                const isCompleted = step > item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    disabled={item.id > step}
                    onClick={() => item.id < step && setStep(item.id)}
                    aria-current={isActive ? 'step' : undefined}
                    className={`flex items-center gap-2.5 rounded-xl border px-3 py-2.5 text-left text-xs font-semibold transition ${
                      isActive
                        ? 'border-terracotta bg-terracotta text-white shadow-terracotta-glow'
                        : isCompleted
                          ? 'border-terracotta/35 bg-champagne text-navy-900 hover:bg-champagne-deep'
                          : 'border-mist/25 bg-white/70 text-mist-dark dark:bg-dusk-900/60 dark:text-mist-light'
                    }`}
                  >
                    <span
                      className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-full font-mono text-xs ${
                        isActive
                          ? 'bg-white/20 text-white'
                          : isCompleted
                            ? 'bg-navy-600 text-white'
                            : 'bg-frost text-navy-700 dark:bg-dusk-800 dark:text-frost'
                      }`}
                    >
                      {isCompleted ? <Check className="h-3.5 w-3.5" aria-hidden="true" /> : item.id}
                    </span>
                    <span>{item.title}</span>
                  </button>
                );
              })}
            </nav>
          </div>
        </Card>

        <Card>
          <form onSubmit={handleSubmit(onSubmit)} className="space-y-5" noValidate>
            {serverError && <Alert tone="error">{serverError}</Alert>}

            <AnimatePresence mode="wait">
              {step === 1 && (
                <motion.div
                  key="onboarding-step-1"
                  initial={prefersReducedMotion ? false : { opacity: 0, x: -8 }}
                  animate={{ opacity: 1, x: 0 }}
                  exit={prefersReducedMotion ? undefined : { opacity: 0, x: 8 }}
                  transition={{ duration: 0.16 }}
                  className="space-y-4"
                >
                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <Input
                      label="Full Name"
                      error={errors.fullName?.message}
                      {...register('fullName')}
                    />
                    <Input
                      label="Display Name"
                      placeholder="Optional short name"
                      error={errors.displayName?.message}
                      {...register('displayName')}
                    />
                  </div>

                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
                    <Input
                      label="PRN / Roll Number"
                      mono
                      placeholder="PRN2026101"
                      error={errors.prnNumber?.message}
                      {...register('prnNumber')}
                    />
                    <Select
                      label="Department"
                      options={departments.map((d) => ({
                        value: d.id,
                        label: `${d.code} – ${d.name}`,
                      }))}
                      error={errors.departmentId?.message}
                      {...register('departmentId')}
                    />
                    <Select
                      label="Academic Year"
                      options={ACADEMIC_YEAR_OPTIONS}
                      error={errors.yearOfStudy?.message}
                      {...register('yearOfStudy')}
                    />
                    <Input
                      label="Division"
                      error={errors.division?.message}
                      {...register('division')}
                    />
                  </div>

                  <Textarea
                    label="About / Bio"
                    placeholder="Share what you build, teach, or want to learn on campus (20-500 characters)..."
                    hint={`${bioLength}/500 characters (minimum 20)`}
                    error={errors.bio?.message}
                    {...register('bio')}
                  />
                </motion.div>
              )}

              {step === 2 && (
                <motion.div
                  key="onboarding-step-2"
                  initial={prefersReducedMotion ? false : { opacity: 0, x: 8 }}
                  animate={{ opacity: 1, x: 0 }}
                  exit={prefersReducedMotion ? undefined : { opacity: 0, x: -8 }}
                  transition={{ duration: 0.16 }}
                  className="space-y-5"
                >
                  <div className="space-y-3">
                    <Input
                      label="Skills You Know"
                      placeholder="Java, Spring Boot, DSA"
                      hint="Tap quick chips below or type comma-separated skills (at least 1)"
                      error={errors.skillsKnownText?.message}
                      {...register('skillsKnownText')}
                    />
                    <div className="flex flex-wrap gap-1.5" aria-label="Quick known skills">
                      {SUGGESTED_SKILL_TAGS.map((tag) => {
                        const selected = knownTags.some(
                          (item) => item.toLowerCase() === tag.toLowerCase(),
                        );
                        return (
                          <button
                            key={`known-${tag}`}
                            type="button"
                            onClick={() => toggleChip('skillsKnownText', tag)}
                            aria-pressed={selected}
                            className={`rounded-full border px-2.5 py-1 text-xs font-medium transition ${
                              selected
                                ? 'border-terracotta bg-champagne text-navy-900'
                                : 'border-mist/35 bg-frost/45 text-navy-700 hover:bg-frost dark:bg-dusk-800 dark:text-frost'
                            }`}
                          >
                            {selected ? '✓ ' : '+ '}
                            {tag}
                          </button>
                        );
                      })}
                    </div>
                  </div>

                  <div className="space-y-3">
                    <Input
                      label="Skills You Want to Learn"
                      placeholder="React, Docker, System Design"
                      hint="Tap quick chips below or type comma-separated goals (at least 1)"
                      error={errors.skillsWantedText?.message}
                      {...register('skillsWantedText')}
                    />
                    <div className="flex flex-wrap gap-1.5" aria-label="Quick wanted skills">
                      {SUGGESTED_SKILL_TAGS.map((tag) => {
                        const selected = wantedTags.some(
                          (item) => item.toLowerCase() === tag.toLowerCase(),
                        );
                        return (
                          <button
                            key={`wanted-${tag}`}
                            type="button"
                            onClick={() => toggleChip('skillsWantedText', tag)}
                            aria-pressed={selected}
                            className={`rounded-full border px-2.5 py-1 text-xs font-medium transition ${
                              selected
                                ? 'border-navy-600 bg-navy-600 text-white'
                                : 'border-mist/35 bg-frost/45 text-navy-700 hover:bg-frost dark:bg-dusk-800 dark:text-frost'
                            }`}
                          >
                            {selected ? '✓ ' : '+ '}
                            {tag}
                          </button>
                        );
                      })}
                    </div>
                  </div>

                  <Input
                    label="Spoken Languages"
                    placeholder="English, Hindi, Marathi"
                    hint="Comma-separated"
                    error={errors.languagesText?.message}
                    {...register('languagesText')}
                  />

                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
                    <Input
                      label="GitHub URL"
                      placeholder="https://github.com/username"
                      error={errors.githubUrl?.message}
                      {...register('githubUrl')}
                    />
                    <Input
                      label="LinkedIn URL"
                      placeholder="https://linkedin.com/in/username"
                      error={errors.linkedinUrl?.message}
                      {...register('linkedinUrl')}
                    />
                    <Input
                      label="Portfolio URL"
                      placeholder="https://portfolio.example.com"
                      error={errors.portfolioUrl?.message}
                      {...register('portfolioUrl')}
                    />
                  </div>
                </motion.div>
              )}

              {step === 3 && (
                <motion.div
                  key="onboarding-step-3"
                  initial={prefersReducedMotion ? false : { opacity: 0, x: 8 }}
                  animate={{ opacity: 1, x: 0 }}
                  exit={prefersReducedMotion ? undefined : { opacity: 0, x: -8 }}
                  transition={{ duration: 0.16 }}
                  className="space-y-4"
                >
                  <div className="rounded-xl border border-terracotta/30 bg-champagne/40 p-4 text-xs text-navy-900 dark:border-champagne/25 dark:bg-champagne/10 dark:text-champagne">
                    <div className="flex items-center gap-2 font-semibold">
                      <CalendarClock className="h-4 w-4 text-terracotta" aria-hidden="true" />
                      <span>Set Starter Weekly IST Windows (Optional — Editable Later)</span>
                    </div>
                    <p className="mt-1 opacity-90">
                      Add one or more weekly teaching/learning blocks so peers can book conflict-free
                      sessions immediately.
                    </p>
                  </div>

                  <div className="grid grid-cols-1 items-end gap-3 rounded-xl border border-mist/25 bg-frost/30 p-4 dark:bg-dusk-950/50 sm:grid-cols-5">
                    <Select
                      label="Quick Day"
                      value={draftDay}
                      onChange={(e) => setDraftDay(Number(e.target.value))}
                      options={DAY_OF_WEEK_OPTIONS}
                    />
                    <Input
                      label="Quick Start"
                      type="time"
                      step={900}
                      value={draftStart}
                      onChange={(e) => setDraftStart(e.target.value)}
                    />
                    <Input
                      label="Quick End"
                      type="time"
                      step={900}
                      value={draftEnd}
                      onChange={(e) => setDraftEnd(e.target.value)}
                    />
                    <Select
                      label="Quick Mode"
                      value={draftMode}
                      onChange={(e) => setDraftMode(e.target.value as AvailabilityMode)}
                      options={AVAILABILITY_MODE_OPTIONS}
                    />
                    <Button type="button" variant="secondary" onClick={handleAddStagedSlot}>
                      <Plus className="h-4 w-4" aria-hidden="true" />
                      Add Window
                    </Button>
                  </div>

                  {stagedSlots.length === 0 ? (
                    <p className="text-sm text-mist-dark dark:text-mist-light">
                      No initial availability windows selected — you can add them anytime under
                      Profile & Availability.
                    </p>
                  ) : (
                    <ul className="space-y-2">
                      {stagedSlots.map((slot, idx) => (
                        <li
                          key={`${slot.dayOfWeek}-${slot.startTime}-${idx}`}
                          className="flex items-center justify-between rounded-xl border border-mist/25 bg-white/80 px-4 py-2.5 text-sm dark:bg-dusk-900/80"
                        >
                          <div className="flex flex-wrap items-center gap-2.5">
                            <span className="font-semibold text-navy-900 dark:text-white">
                              {DAY_LABELS.get(slot.dayOfWeek) ?? `Day ${slot.dayOfWeek}`}
                            </span>
                            <span className="font-mono text-xs text-mist-dark dark:text-mist-light">
                              {slot.startTime} – {slot.endTime} IST
                            </span>
                            <Badge tone="brand">{slot.mode}</Badge>
                          </div>
                          <Button
                            type="button"
                            variant="ghost"
                            size="sm"
                            aria-label={`Remove window ${idx + 1}`}
                            onClick={() => handleRemoveStagedSlot(idx)}
                          >
                            <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                          </Button>
                        </li>
                      ))}
                    </ul>
                  )}
                </motion.div>
              )}
            </AnimatePresence>

            <div className="flex flex-wrap items-center justify-between gap-3 border-t border-mist/20 pt-4">
              {step > 1 ? (
                <Button
                  type="button"
                  variant="secondary"
                  onClick={() => setStep((s) => (s === 3 ? 2 : 1))}
                >
                  <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                  Back
                </Button>
              ) : (
                <span className="inline-flex items-center gap-1.5 text-xs text-mist-dark dark:text-mist-light">
                  <Sparkles className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                  Step 1 of 3 · Campus Profile
                </span>
              )}

              {step < 3 ? (
                <Button type="button" onClick={() => void goNextStep()}>
                  {step === 1 ? 'Continue to Skills' : 'Continue to Availability'}
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Button>
              ) : (
                <Button type="submit" loading={isSubmitting}>
                  <Check className="h-4 w-4" aria-hidden="true" />
                  Complete Onboarding & Continue
                </Button>
              )}
            </div>
          </form>
        </Card>
      </div>
    </PortalShell>
  );
};
