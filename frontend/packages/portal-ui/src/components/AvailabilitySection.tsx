import React, { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  EduChainApiError,
  type AvailabilityExceptionDto,
  type AvailabilitySlotDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Badge, Button, Card, Input, Select, SkeletonCard } from '@educhain/ui';
import {
  AVAILABILITY_MODE_OPTIONS,
  availabilityExceptionSchema,
  availabilitySlotSchema,
  DAY_OF_WEEK_OPTIONS,
  normalizeOptionalTime,
  type AvailabilityExceptionFormValues,
  type AvailabilitySlotFormValues,
} from '@educhain/utils';
import { CalendarClock, CalendarX2, MapPin, Plus, Sparkles, Trash2, Video } from 'lucide-react';

export const AvailabilitySection: React.FC = () => {
  const { userApi } = useAuth();
  const [slots, setSlots] = useState<AvailabilitySlotDto[]>([]);
  const [exceptions, setExceptions] = useState<AvailabilityExceptionDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [savingSlots, setSavingSlots] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  const loadAvailability = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await userApi.getMyAvailability();
      setSlots(data.weeklySlots);
      setExceptions(data.exceptions);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [userApi]);

  useEffect(() => {
    void loadAvailability();
  }, [loadAvailability]);

  const slotForm = useForm<AvailabilitySlotFormValues>({
    resolver: zodResolver(availabilitySlotSchema),
    defaultValues: {
      dayOfWeek: 1,
      startTime: '17:00',
      endTime: '19:00',
      mode: 'BOTH',
    },
  });

  const exceptionForm = useForm<AvailabilityExceptionFormValues>({
    resolver: zodResolver(availabilityExceptionSchema),
    defaultValues: {
      exceptionDate: '',
      startTime: '10:00',
      endTime: '12:00',
      type: 'BLOCKED',
    },
  });

  const persistWeeklySlots = async (nextSlots: AvailabilitySlotDto[], feedback: string) => {
    setSavingSlots(true);
    setError(null);
    setStatusMessage(null);
    try {
      const payload = nextSlots.map((s) => ({
        dayOfWeek: s.dayOfWeek,
        startTime: normalizeOptionalTime(s.startTime),
        endTime: normalizeOptionalTime(s.endTime),
        mode: s.mode,
      }));
      const updated = await userApi.replaceWeeklySlots(payload);
      setSlots(updated.weeklySlots);
      setExceptions(updated.exceptions);
      setStatusMessage(feedback);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setSavingSlots(false);
    }
  };

  const handleAddSlot = async (values: AvailabilitySlotFormValues) => {
    const nextSlots: AvailabilitySlotDto[] = [
      ...slots,
      {
        dayOfWeek: values.dayOfWeek,
        startTime: values.startTime,
        endTime: values.endTime,
        mode: values.mode,
      },
    ];
    await persistWeeklySlots(nextSlots, 'Weekly availability slot added.');
  };

  const handleRemoveSlot = async (indexToRemove: number) => {
    const nextSlots = slots.filter((_, idx) => idx !== indexToRemove);
    await persistWeeklySlots(nextSlots, 'Weekly availability slot removed.');
  };

  const handleAddException = async (values: AvailabilityExceptionFormValues) => {
    setError(null);
    setStatusMessage(null);
    try {
      const created = await userApi.addAvailabilityException(values);
      setExceptions((prev) => [...prev, created]);
      setStatusMessage('Date exception added.');
      exceptionForm.reset({
        exceptionDate: '',
        startTime: '10:00',
        endTime: '12:00',
        type: 'BLOCKED',
      });
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleDeleteException = async (id?: number) => {
    if (!id) {
      return;
    }
    setError(null);
    setStatusMessage(null);
    try {
      await userApi.deleteAvailabilityException(id);
      setExceptions((prev) => prev.filter((item) => item.id !== id));
      setStatusMessage('Date exception removed.');
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <Card
      title="Weekly Availability & Date Exceptions"
      subtitle="Set your weekly Monday–Sunday availability windows (15-min slots; overlaps prevented automatically)."
      action={
        <Badge tone="champagne">
          <CalendarClock className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
          India Standard Time
        </Badge>
      }
    >
      <div className="space-y-6">
        {statusMessage && <Alert tone="success">{statusMessage}</Alert>}
        {error && <Alert tone="error">{error}</Alert>}

        {loading ? (
          <SkeletonCard />
        ) : (
          <>
            {/* Interactive 7-Day Weekly Calendar Matrix */}
            <div className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="font-display text-sm font-semibold text-navy-900 dark:text-white">
                  Weekly Teaching & Learning Schedule
                </h3>
                <span className="font-mono text-xs text-mist-dark dark:text-mist-light">
                  {slots.length} active {slots.length === 1 ? 'window' : 'windows'}
                </span>
              </div>

              <div
                aria-label="Weekly availability matrix"
                className="grid grid-cols-1 gap-2.5 sm:grid-cols-2 lg:grid-cols-7"
              >
                {DAY_OF_WEEK_OPTIONS.map((day) => {
                  const daySlots = slots
                    .map((slot, index) => ({ slot, index }))
                    .filter((entry) => entry.slot.dayOfWeek === day.value);

                  return (
                    <div
                      key={day.value}
                      className={`flex min-h-[132px] flex-col justify-between rounded-2xl border p-3 transition ${
                        daySlots.length > 0
                          ? 'border-terracotta/35 bg-champagne/25 dark:border-champagne/25 dark:bg-dusk-950/75'
                          : 'border-mist/25 bg-frost/20 dark:border-mist/20 dark:bg-dusk-950/40'
                      }`}
                    >
                      <div className="space-y-2">
                        <div className="flex items-center justify-between gap-1 border-b border-mist/20 pb-1.5">
                          <span className="font-display text-xs font-bold uppercase tracking-wide text-navy-800 dark:text-frost">
                            {day.label.slice(0, 3)}
                          </span>
                          <button
                            type="button"
                            aria-label={`Select ${day.label} in slot builder`}
                            onClick={() =>
                              slotForm.setValue('dayOfWeek', day.value, { shouldDirty: true })
                            }
                            className="rounded-md p-0.5 text-mist-dark transition hover:bg-white hover:text-terracotta dark:text-mist-light dark:hover:bg-navy-800"
                          >
                            <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                          </button>
                        </div>

                        {daySlots.length === 0 ? (
                          <p className="py-2 text-[11px] text-mist-dark/75 dark:text-mist-light/70">
                            Open / None set
                          </p>
                        ) : (
                          <ul className="space-y-1.5">
                            {daySlots.map(({ slot, index }) => (
                              <li
                                key={`${slot.dayOfWeek}-${slot.startTime}-${index}`}
                                className="rounded-xl border border-mist/30 bg-white/95 p-2 text-xs shadow-frost-sm dark:border-mist/25 dark:bg-dusk-900"
                              >
                                <p className="font-mono font-semibold text-navy-900 dark:text-white">
                                  {normalizeOptionalTime(slot.startTime)} –{' '}
                                  {normalizeOptionalTime(slot.endTime)}
                                </p>
                                <div className="mt-1.5 flex items-center justify-between gap-1">
                                  <Badge
                                    tone={
                                      slot.mode === 'ONLINE'
                                        ? 'brand'
                                        : slot.mode === 'CAMPUS'
                                          ? 'champagne'
                                          : 'terracotta'
                                    }
                                    className="text-[10px]"
                                  >
                                    {slot.mode === 'ONLINE' ? (
                                      <Video className="h-2.5 w-2.5" aria-hidden="true" />
                                    ) : slot.mode === 'CAMPUS' ? (
                                      <MapPin className="h-2.5 w-2.5" aria-hidden="true" />
                                    ) : (
                                      <Sparkles className="h-2.5 w-2.5" aria-hidden="true" />
                                    )}
                                    {slot.mode}
                                  </Badge>
                                  <button
                                    type="button"
                                    disabled={savingSlots}
                                    aria-label={`Remove ${day.label} slot`}
                                    onClick={() => void handleRemoveSlot(index)}
                                    className="rounded p-0.5 text-mist-dark transition hover:bg-red-50 hover:text-red-600 dark:text-mist-light dark:hover:bg-red-950/40"
                                  >
                                    <Trash2 className="h-3 w-3" aria-hidden="true" />
                                  </button>
                                </div>
                              </li>
                            ))}
                          </ul>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>

              {/* Quick Slot Presets & Custom Slot Composer */}
              <form
                onSubmit={slotForm.handleSubmit(handleAddSlot)}
                className="space-y-3 rounded-2xl border border-mist/25 bg-frost/30 p-4 dark:border-mist/20 dark:bg-dusk-950/55"
                noValidate
              >
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                  <span className="font-semibold text-navy-800 dark:text-frost">
                    Add Weekly Window
                  </span>
                  <div className="flex flex-wrap gap-1.5">
                    <button
                      type="button"
                      onClick={() => {
                        slotForm.setValue('startTime', '10:00');
                        slotForm.setValue('endTime', '12:00');
                      }}
                      className="rounded-lg border border-mist/35 bg-white/80 px-2 py-0.5 font-mono text-[11px] text-navy-700 hover:bg-white dark:bg-dusk-900 dark:text-frost"
                    >
                      Morning 10:00–12:00
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        slotForm.setValue('startTime', '17:00');
                        slotForm.setValue('endTime', '19:00');
                      }}
                      className="rounded-lg border border-mist/35 bg-white/80 px-2 py-0.5 font-mono text-[11px] text-navy-700 hover:bg-white dark:bg-dusk-900 dark:text-frost"
                    >
                      Evening 17:00–19:00
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-1 items-end gap-3 sm:grid-cols-5">
                  <Select
                    label="Day"
                    options={DAY_OF_WEEK_OPTIONS}
                    error={slotForm.formState.errors.dayOfWeek?.message}
                    {...slotForm.register('dayOfWeek')}
                  />
                  <Input
                    label="Start (HH:MM)"
                    type="time"
                    step={900}
                    mono
                    error={slotForm.formState.errors.startTime?.message}
                    {...slotForm.register('startTime')}
                  />
                  <Input
                    label="End (HH:MM)"
                    type="time"
                    step={900}
                    mono
                    error={slotForm.formState.errors.endTime?.message}
                    {...slotForm.register('endTime')}
                  />
                  <Select
                    label="Mode"
                    options={AVAILABILITY_MODE_OPTIONS}
                    error={slotForm.formState.errors.mode?.message}
                    {...slotForm.register('mode')}
                  />
                  <Button type="submit" loading={savingSlots}>
                    <Plus className="h-4 w-4" aria-hidden="true" />
                    Add Slot
                  </Button>
                </div>
              </form>
            </div>

            {/* Date-Specific Exceptions */}
            <div className="space-y-3 border-t border-mist/20 pt-5">
              <h3 className="flex items-center gap-1.5 font-display text-sm font-semibold text-navy-900 dark:text-white">
                <CalendarX2 className="h-4 w-4 text-terracotta" aria-hidden="true" />
                Date-Specific Exceptions
              </h3>
              {exceptions.length === 0 ? (
                <p className="text-sm text-mist-dark dark:text-mist-light">
                  No blocked dates or extra session windows added.
                </p>
              ) : (
                <ul className="divide-y divide-mist/20 rounded-2xl border border-mist/25 bg-white/75 dark:bg-dusk-900/75">
                  {exceptions.map((ex, idx) => (
                    <li
                      key={ex.id ?? `${ex.exceptionDate}-${idx}`}
                      className="flex flex-wrap items-center justify-between gap-2 px-4 py-2.5 text-sm"
                    >
                      <div className="flex flex-wrap items-center gap-3">
                        <span className="font-mono font-semibold text-navy-900 dark:text-white">
                          {ex.exceptionDate}
                        </span>
                        <span className="font-mono text-xs text-mist-dark dark:text-mist-light">
                          {normalizeOptionalTime(ex.startTime)} –{' '}
                          {normalizeOptionalTime(ex.endTime)}
                        </span>
                        <Badge tone={ex.type === 'BLOCKED' ? 'warning' : 'success'}>
                          {ex.type}
                        </Badge>
                      </div>
                      {ex.id && (
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          onClick={() => void handleDeleteException(ex.id)}
                        >
                          <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                          Delete
                        </Button>
                      )}
                    </li>
                  ))}
                </ul>
              )}

              <form
                onSubmit={exceptionForm.handleSubmit(handleAddException)}
                className="grid grid-cols-1 items-end gap-3 rounded-2xl border border-mist/25 bg-frost/30 p-4 dark:border-mist/20 dark:bg-dusk-950/55 sm:grid-cols-5"
                noValidate
              >
                <Input
                  label="Exception Date"
                  type="date"
                  error={exceptionForm.formState.errors.exceptionDate?.message}
                  {...exceptionForm.register('exceptionDate')}
                />
                <Input
                  label="Start Time"
                  type="time"
                  step={900}
                  mono
                  error={exceptionForm.formState.errors.startTime?.message}
                  {...exceptionForm.register('startTime')}
                />
                <Input
                  label="End Time"
                  type="time"
                  step={900}
                  mono
                  error={exceptionForm.formState.errors.endTime?.message}
                  {...exceptionForm.register('endTime')}
                />
                <Select
                  label="Exception Type"
                  options={[
                    { value: 'BLOCKED', label: 'Blocked (Unavailable)' },
                    { value: 'EXTRA', label: 'Extra Window' },
                  ]}
                  error={exceptionForm.formState.errors.type?.message}
                  {...exceptionForm.register('type')}
                />
                <Button type="submit" loading={exceptionForm.formState.isSubmitting}>
                  Add Exception
                </Button>
              </form>
            </div>
          </>
        )}
      </div>
    </Card>
  );
};
