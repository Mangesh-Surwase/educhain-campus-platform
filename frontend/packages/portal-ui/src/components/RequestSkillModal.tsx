import React, { useEffect, useMemo, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type ExchangeRequestDto,
  type FreeSlotDto,
  type SkillOfferDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Badge, Button, Modal, Select, Skeleton, Textarea, useToast } from '@educhain/ui';
import {
  createExchangeRequestFormSchema,
  estimateExchangeCredits,
  parsePrepLinksInput,
  type CreateExchangeRequestFormValues,
} from '@educhain/utils';
import { ArrowLeftRight, CalendarClock, Clock, Sparkles } from 'lucide-react';

export interface RequestSkillModalProps {
  open: boolean;
  onClose: () => void;
  offer: SkillOfferDto;
  teacherName?: string;
  onSuccess?: (created: ExchangeRequestDto) => void;
}

export const RequestSkillModal: React.FC<RequestSkillModalProps> = ({
  open,
  onClose,
  offer,
  teacherName,
  onSuccess,
}) => {
  const { skillApi, exchangeApi } = useAuth();
  const { toast } = useToast();

  const durationChoices = useMemo(
    () =>
      offer.sessionLengthOptions && offer.sessionLengthOptions.length > 0
        ? offer.sessionLengthOptions
        : [30, 45, 60],
    [offer.sessionLengthOptions],
  );

  const defaultDuration = durationChoices.includes(60) ? 60 : durationChoices[0];

  const [myOffers, setMyOffers] = useState<SkillOfferDto[]>([]);
  const [freeSlots, setFreeSlots] = useState<FreeSlotDto[]>([]);
  const [slotsLoading, setSlotsLoading] = useState(false);
  const [slotsError, setSlotsError] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const form = useForm<CreateExchangeRequestFormValues>({
    resolver: zodResolver(createExchangeRequestFormSchema) as never,
    defaultValues: {
      type: 'LEARN',
      estimatedMinutes: defaultDuration,
      message: '',
      swapOfferId: undefined,
      agenda: '',
      prepLinksText: '',
    },
  });

  const selectedType = form.watch('type');
  const selectedMinutes = Number(form.watch('estimatedMinutes') || defaultDuration);
  const estimatedCredits = estimateExchangeCredits(
    Number(offer.creditRatePerHour),
    selectedMinutes,
    selectedType,
  );

  useEffect(() => {
    if (!open) {
      return;
    }
    form.reset({
      type: 'LEARN',
      estimatedMinutes: defaultDuration,
      message: '',
      swapOfferId: undefined,
      agenda: '',
      prepLinksText: '',
    });
    setSubmitError(null);
  }, [defaultDuration, form, open]);

  useEffect(() => {
    if (!open) {
      return;
    }
    let active = true;
    const from = new Date(Date.now() + 65 * 60 * 1000).toISOString();
    const to = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000).toISOString();
    setSlotsLoading(true);
    setSlotsError(null);

    exchangeApi
      .getFreeSlots({
        userId: offer.ownerId,
        from,
        to,
        durationMin: selectedMinutes,
      })
      .then((slots) => {
        if (active) {
          setFreeSlots(slots.slice(0, 6));
        }
      })
      .catch((err) => {
        if (active) {
          setFreeSlots([]);
          setSlotsError(EduChainApiError.fromAxiosError(err).message);
        }
      })
      .finally(() => {
        if (active) {
          setSlotsLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [exchangeApi, offer.ownerId, open, selectedMinutes]);

  useEffect(() => {
    if (!open || selectedType !== 'SWAP' || myOffers.length > 0) {
      return;
    }
    let active = true;
    skillApi
      .listMyOffers()
      .then((offers) => {
        if (active) {
          setMyOffers(offers.filter((o) => o.status === 'ACTIVE' && o.id !== offer.id));
        }
      })
      .catch(() => {
        if (active) {
          setMyOffers([]);
        }
      });
    return () => {
      active = false;
    };
  }, [myOffers.length, offer.id, open, selectedType, skillApi]);

  const handleSelectPreferredSlot = (slot: FreeSlotDto) => {
    const note = `Preferred IST slot: ${slot.istDate} ${slot.istStartTime}-${slot.istEndTime} (${slot.mode})`;
    const current = form.getValues('agenda') ?? '';
    if (!current.includes(note)) {
      form.setValue('agenda', current ? `${current}\n${note}` : note, {
        shouldDirty: true,
        shouldValidate: true,
      });
    }
  };

  const handleSubmit = async (values: CreateExchangeRequestFormValues) => {
    setSubmitError(null);
    const prepLinks = parsePrepLinksInput(values.prepLinksText);
    try {
      const created = await exchangeApi.createRequest({
        offerId: offer.id,
        type: values.type,
        estimatedMinutes: values.estimatedMinutes,
        message: values.message.trim(),
        swapOfferId: values.type === 'SWAP' ? values.swapOfferId : undefined,
        agenda: values.agenda?.trim() || undefined,
        prepLinks: prepLinks.length > 0 ? prepLinks : undefined,
      });
      toast({
        tone: 'success',
        title: 'Skill request sent!',
        description: `${offer.title} (${values.estimatedMinutes} min) queued in your Requests Hub.`,
      });
      onClose();
      onSuccess?.(created);
    } catch (err) {
      setSubmitError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="lg"
      title={`Request Session: ${offer.title}`}
      description={`with ${teacherName ?? 'Verified Instructor'} · ${offer.skillName} (${offer.creditRatePerHour} cr/hr)`}
    >
      <form
        onSubmit={form.handleSubmit(handleSubmit)}
        className="max-h-[75vh] space-y-4 overflow-y-auto pr-1"
        noValidate
      >
        {submitError && (
          <Alert tone="error" title="Could not send exchange request">
            {submitError}
          </Alert>
        )}

        {/* Exchange Type + Live Credit Estimate */}
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-mist/30 bg-frost/35 p-3.5 dark:bg-dusk-950/60">
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => form.setValue('type', 'LEARN', { shouldValidate: true })}
              className={`inline-flex items-center gap-1.5 rounded-xl px-3 py-1.5 text-xs font-semibold transition ${
                selectedType === 'LEARN'
                  ? 'bg-navy-600 text-white shadow-frost-sm'
                  : 'bg-white/80 text-navy-700 hover:bg-frost dark:bg-dusk-900 dark:text-frost'
              }`}
            >
              <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
              Learn with Credits
            </button>
            <button
              type="button"
              onClick={() => form.setValue('type', 'SWAP', { shouldValidate: true })}
              className={`inline-flex items-center gap-1.5 rounded-xl px-3 py-1.5 text-xs font-semibold transition ${
                selectedType === 'SWAP'
                  ? 'bg-navy-600 text-white shadow-frost-sm'
                  : 'bg-white/80 text-navy-700 hover:bg-frost dark:bg-dusk-900 dark:text-frost'
              }`}
            >
              <ArrowLeftRight className="h-3.5 w-3.5" aria-hidden="true" />
              Skill Swap
            </button>
          </div>

          <div
            data-testid="credit-estimate-pill"
            className="inline-flex items-center gap-2 rounded-full border border-terracotta/35 bg-champagne px-3.5 py-1 text-xs font-semibold text-navy-900 dark:bg-champagne/20 dark:text-champagne"
          >
            <span>Estimated:</span>
            <span className="font-mono text-sm">
              {selectedType === 'SWAP' ? '0.00 credits (Swap)' : `${estimatedCredits.toFixed(2)} credits`}
            </span>
          </div>
        </div>

        {/* Duration Pills */}
        <div className="space-y-1.5">
          <p className="text-xs font-semibold uppercase tracking-wide text-navy-700 dark:text-frost">
            Session Duration
          </p>
          <div className="flex flex-wrap gap-2">
            {durationChoices.map((mins) => {
              const active = selectedMinutes === mins;
              return (
                <button
                  key={mins}
                  type="button"
                  onClick={() =>
                    form.setValue('estimatedMinutes', mins, { shouldValidate: true })
                  }
                  className={`inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-1.5 font-mono text-xs font-semibold transition ${
                    active
                      ? 'border-terracotta bg-terracotta text-white shadow-frost-sm'
                      : 'border-mist/35 bg-white/80 text-navy-700 hover:border-terracotta/50 dark:border-mist/25 dark:bg-dusk-900 dark:text-frost'
                  }`}
                >
                  <Clock className="h-3 w-3" aria-hidden="true" />
                  {mins} min
                </button>
              );
            })}
          </div>
          {form.formState.errors.estimatedMinutes && (
            <p className="text-xs text-red-600 dark:text-red-400">
              {form.formState.errors.estimatedMinutes.message}
            </p>
          )}
        </div>

        {/* Optional Mutual Skill Swap Selector */}
        {selectedType === 'SWAP' && (
          <div className="space-y-1.5">
            {myOffers.length === 0 ? (
              <Alert tone="warning" title="No active offers to swap">
                Create and publish an offer in{' '}
                <Link to="/my-skills" className="font-semibold underline">
                  My Skills Studio
                </Link>{' '}
                to propose a mutual credit-free swap.
              </Alert>
            ) : (
              <Select
                label="Select Your Offer to Swap"
                error={form.formState.errors.swapOfferId?.message}
                options={[
                  { value: '', label: '-- Choose one of your active offers --' },
                  ...myOffers.map((myOffer) => ({
                    value: String(myOffer.id),
                    label: `${myOffer.title} (${myOffer.skillName} · ${myOffer.creditRatePerHour} cr/hr)`,
                  })),
                ]}
                {...form.register('swapOfferId')}
              />
            )}
          </div>
        )}

        {/* Live Conflict-Free IST Free Slots Preview */}
        <div className="space-y-2 rounded-2xl border border-mist/25 bg-frost/25 p-3.5 dark:bg-dusk-950/40">
          <div className="flex items-center justify-between gap-2">
            <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-navy-800 dark:text-frost">
              <CalendarClock className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
              Available IST Slots (Next 7 Days)
            </span>
            <Badge tone="frost">{selectedMinutes} min windows</Badge>
          </div>
          {slotsLoading ? (
            <div className="grid grid-cols-2 gap-2">
              <Skeleton className="h-9 w-full" />
              <Skeleton className="h-9 w-full" />
            </div>
          ) : slotsError ? (
            <p className="text-xs text-mist-dark dark:text-mist-light">
              Live availability preview unavailable right now ({slotsError}). You can still send your request.
            </p>
          ) : freeSlots.length === 0 ? (
            <p className="text-xs text-mist-dark dark:text-mist-light">
              No free {selectedMinutes}-minute IST slots found in the next 7 days. Send a request to coordinate custom times.
            </p>
          ) : (
            <div className="flex flex-wrap gap-2">
              {freeSlots.map((slot) => (
                <button
                  key={`${slot.startAt}-${slot.mode}`}
                  type="button"
                  onClick={() => handleSelectPreferredSlot(slot)}
                  className="rounded-xl border border-mist/35 bg-white/90 px-2.5 py-1.5 text-left text-[11px] text-navy-800 transition hover:border-terracotta dark:border-mist/20 dark:bg-dusk-900 dark:text-frost"
                >
                  <span className="font-mono font-semibold">{slot.istDate}</span>{' '}
                  <span>
                    {slot.istStartTime}–{slot.istEndTime} IST
                  </span>{' '}
                  <span className="text-mist-dark dark:text-mist-light">({slot.mode})</span>
                </button>
              ))}
            </div>
          )}
        </div>

        {/* Message & Pre-Session Prep Brief */}
        <Textarea
          label="Introduction & Learning Goal"
          rows={3}
          placeholder="Tell the mentor/peer your current familiarity and what problem or concept you want to focus on..."
          error={form.formState.errors.message?.message}
          {...form.register('message')}
        />

        <Textarea
          label="Session Agenda (Optional)"
          rows={2}
          placeholder="1. Review backend architecture  2. Walk through API & testing best practices"
          error={form.formState.errors.agenda?.message}
          {...form.register('agenda')}
        />

        <Textarea
          label="Prep Links / Repos (Optional, comma or newline separated)"
          rows={2}
          placeholder="https://github.com/my-handle/capstone-api"
          error={form.formState.errors.prepLinksText?.message}
          {...form.register('prepLinksText')}
        />

        <div className="flex flex-wrap justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" loading={form.formState.isSubmitting}>
            Send Exchange Request
          </Button>
        </div>
      </form>
    </Modal>
  );
};
