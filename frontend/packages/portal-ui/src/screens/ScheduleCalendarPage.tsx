import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type BookingDto,
  type BookingStatus,
  type DeliveryMode,
  type FreeSlotDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  Modal,
  Select,
  SkeletonCard,
  Textarea,
  useToast,
  type BadgeTone,
} from '@educhain/ui';
import { formatIstDateTime, rescheduleBookingFormSchema } from '@educhain/utils';
import {
  AlertTriangle,
  CalendarClock,
  CalendarPlus,
  Clock,
  Download,
  RefreshCw,
  Video,
  XCircle,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface ScheduleCalendarPageProps {
  portalName: string;
}

const BOOKING_STATUS_TONE: Record<BookingStatus, BadgeTone> = {
  CONFIRMED: 'success',
  COMPLETED: 'brand',
  CANCELLED: 'warning',
};

function formatIstWeekLabel(isoUtc: string): string {
  const date = new Date(isoUtc);
  if (Number.isNaN(date.getTime())) {
    return 'Scheduled Sessions';
  }
  const istDay = new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    weekday: 'short',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(date);
  return istDay;
}

function getDurationMinutes(startAt: string, endAt: string): number {
  const diffMin = Math.round((Date.parse(endAt) - Date.parse(startAt)) / 60_000);
  return [30, 45, 60, 90].includes(diffMin) ? diffMin : 60;
}

export const ScheduleCalendarPage: React.FC<ScheduleCalendarPageProps> = ({ portalName }) => {
  const { user, exchangeApi } = useAuth();
  const { toast } = useToast();

  const [viewFilter, setViewFilter] = useState<'upcoming' | 'past' | 'all'>('upcoming');
  const [bookings, setBookings] = useState<BookingDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [downloadingId, setDownloadingId] = useState<number | null>(null);
  const [actionBusy, setActionBusy] = useState(false);

  // Reschedule modal state
  const [rescheduleTarget, setRescheduleTarget] = useState<BookingDto | null>(null);
  const [freeSlots, setFreeSlots] = useState<FreeSlotDto[]>([]);
  const [slotsLoading, setSlotsLoading] = useState(false);
  const [selectedSlotKey, setSelectedSlotKey] = useState<string>('');
  const [customStartLocal, setCustomStartLocal] = useState('');
  const [customMode, setCustomMode] = useState<DeliveryMode>('ONLINE');
  const [rescheduleReason, setRescheduleReason] = useState('');
  const [rescheduleError, setRescheduleError] = useState<string | null>(null);

  // Cancel modal state
  const [cancelTarget, setCancelTarget] = useState<BookingDto | null>(null);
  const [cancelReason, setCancelReason] = useState('');

  const loadBookings = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await exchangeApi.listMyBookings();
      setBookings(list);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
      setBookings([]);
    } finally {
      setLoading(false);
    }
  }, [exchangeApi]);

  useEffect(() => {
    void loadBookings();
  }, [loadBookings]);

  const filteredBookings = useMemo(() => {
    const nowMs = Date.now();
    return [...bookings]
      .filter((b) => {
        const startMs = Date.parse(b.startAt);
        if (viewFilter === 'upcoming') {
          return b.status === 'CONFIRMED' && startMs >= nowMs - 30 * 60_000;
        }
        if (viewFilter === 'past') {
          return b.status !== 'CONFIRMED' || startMs < nowMs - 30 * 60_000;
        }
        return true;
      })
      .sort((a, b) => Date.parse(a.startAt) - Date.parse(b.startAt));
  }, [bookings, viewFilter]);

  const groupedByIstDay = useMemo(() => {
    const map = new Map<string, BookingDto[]>();
    for (const booking of filteredBookings) {
      const key = formatIstWeekLabel(booking.startAt);
      const existing = map.get(key) ?? [];
      existing.push(booking);
      map.set(key, existing);
    }
    return Array.from(map.entries());
  }, [filteredBookings]);

  const counts = useMemo(() => {
    const nowMs = Date.now();
    const upcoming = bookings.filter(
      (b) => b.status === 'CONFIRMED' && Date.parse(b.startAt) >= nowMs - 30 * 60_000,
    ).length;
    const cancelled = bookings.filter((b) => b.status === 'CANCELLED').length;
    return {
      total: bookings.length,
      upcoming,
      cancelled,
    };
  }, [bookings]);

  const handleDownloadIcs = async (booking: BookingDto) => {
    setDownloadingId(booking.id);
    setError(null);
    try {
      const blob = await exchangeApi.downloadBookingIcs(booking.id);
      const url = window.URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = `educhain-session-${booking.id}.ics`;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      window.URL.revokeObjectURL(url);
      toast({
        tone: 'success',
        title: 'Calendar invite downloaded',
        description: `Saved educhain-session-${booking.id}.ics`,
      });
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setDownloadingId(null);
    }
  };

  const openRescheduleModal = async (booking: BookingDto) => {
    setRescheduleTarget(booking);
    setSelectedSlotKey('');
    setCustomStartLocal('');
    setCustomMode(booking.mode);
    setRescheduleReason('');
    setRescheduleError(null);
    setSlotsLoading(true);
    try {
      const from = new Date(Date.now() + 65 * 60_000).toISOString();
      const to = new Date(Date.now() + 14 * 24 * 60 * 60_000).toISOString();
      const durationMin = getDurationMinutes(booking.startAt, booking.endAt);
      const slots = await exchangeApi.getFreeSlots({
        userId: booking.teacherId,
        from,
        to,
        durationMin,
      });
      setFreeSlots(slots.slice(0, 10));
    } catch {
      setFreeSlots([]);
    } finally {
      setSlotsLoading(false);
    }
  };

  const handleSubmitReschedule = async () => {
    if (!rescheduleTarget) {
      return;
    }
    const durationMin = getDurationMinutes(rescheduleTarget.startAt, rescheduleTarget.endAt);
    let startAt = '';
    let endAt = '';
    let mode: DeliveryMode = customMode;

    if (selectedSlotKey) {
      const match = freeSlots.find((s) => `${s.startAt}|${s.mode}` === selectedSlotKey);
      if (match) {
        startAt = match.startAt;
        endAt = match.endAt;
        mode = match.mode;
      }
    } else if (customStartLocal.trim()) {
      const parsed = new Date(customStartLocal);
      if (Number.isNaN(parsed.getTime())) {
        setRescheduleError('Enter a valid custom date/time.');
        return;
      }
      startAt = parsed.toISOString();
      endAt = new Date(parsed.getTime() + durationMin * 60_000).toISOString();
    }

    const validation = rescheduleBookingFormSchema.safeParse({
      startAt,
      endAt,
      mode,
      reason: rescheduleReason.trim() || undefined,
    });
    if (!validation.success) {
      setRescheduleError(
        validation.error.issues[0]?.message ?? 'Select a free IST slot or custom time.',
      );
      return;
    }

    setActionBusy(true);
    setRescheduleError(null);
    try {
      const updated = await exchangeApi.rescheduleBooking(rescheduleTarget.id, validation.data);
      toast({
        tone: 'success',
        title: 'Session Rescheduled',
        description: `Moved to ${formatIstDateTime(updated.startAt)} IST (${updated.rescheduleCount} of 2 reschedules used).`,
      });
      setRescheduleTarget(null);
      await loadBookings();
    } catch (err) {
      setRescheduleError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleConfirmCancelBooking = async () => {
    if (!cancelTarget) {
      return;
    }
    setActionBusy(true);
    setError(null);
    try {
      await exchangeApi.cancelBooking(cancelTarget.id, {
        reason: cancelReason.trim() || undefined,
      });
      toast({
        tone: 'warning',
        title: 'Booking Cancelled',
        description: `Session #${cancelTarget.id} has been cancelled and notifications updated.`,
      });
      setCancelTarget(null);
      setCancelReason('');
      await loadBookings();
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const cancelHoursAhead = cancelTarget
    ? (Date.parse(cancelTarget.startAt) - Date.now()) / 3_600_000
    : 0;
  const isLateCancel = cancelTarget !== null && cancelHoursAhead < 2;

  return (
    <PortalShell portalName={portalName}>
      <Card
        title="Schedule & Calendar"
        subtitle="Confirmed IST sessions, conflict-free rescheduling (up to 2 per booking), and RFC 5545 .ics calendar exports."
        action={
          <div className="flex flex-wrap items-center gap-2">
            <Badge tone="champagne">{counts.upcoming} Upcoming</Badge>
            <Badge tone="neutral">{counts.total} Total</Badge>
          </div>
        }
      >
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="inline-flex rounded-xl border border-mist/35 bg-frost/40 p-1 dark:bg-dusk-950/70">
            {(
              [
                { id: 'upcoming', label: 'Upcoming' },
                { id: 'past', label: 'Past & Cancelled' },
                { id: 'all', label: 'All Bookings' },
              ] as const
            ).map((tab) => (
              <button
                key={tab.id}
                type="button"
                onClick={() => setViewFilter(tab.id)}
                className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold transition ${
                  viewFilter === tab.id
                    ? 'bg-navy-600 text-white shadow-frost-sm'
                    : 'text-navy-700 hover:bg-white/70 dark:text-frost dark:hover:bg-navy-800/60'
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>

          <div className="flex items-center gap-2">
            <Link to="/requests">
              <Button variant="secondary" size="sm">
                <CalendarPlus className="h-3.5 w-3.5" aria-hidden="true" />
                Requests Hub
              </Button>
            </Link>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              onClick={() => void loadBookings()}
            >
              <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
              Refresh
            </Button>
          </div>
        </div>
      </Card>

      {error && (
        <Alert tone="error" title="Schedule Update Failed">
          {error}
        </Alert>
      )}

      {loading ? (
        <div className="space-y-4">
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : groupedByIstDay.length === 0 ? (
        <Card>
          <EmptyState
            variant="calendar"
            title={`No ${viewFilter === 'upcoming' ? 'upcoming ' : viewFilter === 'past' ? 'past ' : ''}bookings found`}
            description="Confirm a proposed meeting slot inside Requests Hub or explore new skills to schedule your next session."
            action={
              <>
                <Link to="/requests">
                  <Button size="sm" variant="secondary">
                    Open Requests Hub
                  </Button>
                </Link>
                <Link to="/explore">
                  <Button size="sm">Explore Skills</Button>
                </Link>
              </>
            }
          />
        </Card>
      ) : (
        <div className="space-y-6">
          {groupedByIstDay.map(([dayLabel, dayBookings]) => (
            <section key={dayLabel} className="space-y-3">
              <div className="flex items-center gap-2">
                <CalendarClock className="h-4 w-4 text-terracotta" aria-hidden="true" />
                <h2 className="font-display text-sm font-bold uppercase tracking-wider text-navy-800 dark:text-champagne">
                  {dayLabel} (IST)
                </h2>
              </div>

              <div className="grid grid-cols-1 gap-4">
                {dayBookings.map((booking) => {
                  const isTeacher = user?.id === booking.teacherId;
                  const counterpartyId = isTeacher ? booking.learnerId : booking.teacherId;
                  const counterpartyName = isTeacher ? booking.learnerName : booking.teacherName;
                  const isConfirmed = booking.status === 'CONFIRMED';
                  const reschedulesExhausted = booking.rescheduleCount >= 2;

                  return (
                    <Card key={booking.id}>
                      <div className="flex flex-wrap items-start justify-between gap-4">
                        <div className="space-y-2">
                          <div className="flex flex-wrap items-center gap-2">
                            <Badge tone={BOOKING_STATUS_TONE[booking.status]}>{booking.status}</Badge>
                            <Badge tone="brand">{booking.skillName}</Badge>
                            <Badge tone={isTeacher ? 'champagne' : 'frost'}>
                              {isTeacher ? 'Teaching' : 'Learning'}
                            </Badge>
                            <Badge tone="neutral">
                              {booking.mode === 'BOTH' ? 'HYBRID' : booking.mode}
                            </Badge>
                            <span className="font-mono text-xs text-mist-dark dark:text-mist-light">
                              #{booking.id} · {booking.rescheduleCount} of 2 reschedules used
                            </span>
                          </div>

                          <h3 className="font-display text-lg font-bold text-navy-900 dark:text-white">
                            {booking.offerTitle}
                          </h3>

                          <div className="flex flex-wrap items-center gap-4 text-xs text-mist-dark dark:text-mist-light">
                            <span className="inline-flex items-center gap-1.5 font-mono font-semibold text-navy-900 dark:text-champagne">
                              <Clock className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                              {formatIstDateTime(booking.startAt)} → {formatIstDateTime(booking.endAt)} IST
                            </span>
                            <span>
                              With{' '}
                              <Link
                                to={`/u/${counterpartyId}`}
                                className="font-semibold text-navy-800 hover:underline dark:text-frost"
                              >
                                {counterpartyName}
                              </Link>
                            </span>
                          </div>

                          {booking.agenda && (
                            <p className="rounded-xl border border-mist/25 bg-frost/25 px-3 py-2 text-xs text-navy-800 dark:bg-dusk-950/50 dark:text-frost">
                              <strong>Agenda:</strong> {booking.agenda}
                            </p>
                          )}
                        </div>

                        {isConfirmed && (
                          <div className="flex flex-wrap items-center gap-2">
                            <Link to="/sessions">
                              <Button type="button" size="sm">
                                <Video className="h-3.5 w-3.5" aria-hidden="true" />
                                Live Room
                              </Button>
                            </Link>
                            <Button
                              type="button"
                              variant="secondary"
                              size="sm"
                              loading={downloadingId === booking.id}
                              onClick={() => void handleDownloadIcs(booking)}
                            >
                              <Download className="h-3.5 w-3.5" aria-hidden="true" />
                              Download .ics
                            </Button>
                            <Button
                              type="button"
                              variant="secondary"
                              size="sm"
                              disabled={reschedulesExhausted || actionBusy}
                              onClick={() => void openRescheduleModal(booking)}
                            >
                              {reschedulesExhausted ? 'Max Reschedules Reached' : 'Reschedule'}
                            </Button>
                            <Button
                              type="button"
                              variant="danger"
                              size="sm"
                              disabled={actionBusy}
                              onClick={() => {
                                setCancelReason('');
                                setCancelTarget(booking);
                              }}
                            >
                              <XCircle className="h-3.5 w-3.5" aria-hidden="true" />
                              Cancel
                            </Button>
                          </div>
                        )}
                      </div>
                    </Card>
                  );
                })}
              </div>
            </section>
          ))}
        </div>
      )}

      {/* Reschedule Booking Modal */}
      <Modal
        open={Boolean(rescheduleTarget)}
        onClose={() => setRescheduleTarget(null)}
        size="lg"
        title="Reschedule Booking"
        description={
          rescheduleTarget
            ? `${rescheduleTarget.offerTitle} · ${rescheduleTarget.rescheduleCount} of 2 reschedules used`
            : undefined
        }
      >
        <div className="space-y-4">
          {rescheduleError && (
            <Alert tone="error" title="Could not reschedule">
              {rescheduleError}
            </Alert>
          )}

          <div className="space-y-2">
            <p className="text-xs font-semibold uppercase tracking-wide text-navy-700 dark:text-frost">
              Conflict-Free IST Free Slots
            </p>
            {slotsLoading ? (
              <SkeletonCard />
            ) : freeSlots.length === 0 ? (
              <p className="text-xs text-mist-dark dark:text-mist-light">
                No automatic IST free slots detected over the next 14 days. Choose a custom start date/time below.
              </p>
            ) : (
              <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                {freeSlots.map((slot) => {
                  const key = `${slot.startAt}|${slot.mode}`;
                  const active = selectedSlotKey === key;
                  return (
                    <button
                      key={key}
                      type="button"
                      onClick={() => setSelectedSlotKey(active ? '' : key)}
                      className={`rounded-xl border px-3 py-2 text-left text-xs transition ${
                        active
                          ? 'border-terracotta bg-champagne/65 font-semibold text-navy-900 dark:bg-terracotta/25 dark:text-champagne'
                          : 'border-mist/30 bg-white/80 text-navy-800 hover:border-terracotta/50 dark:border-mist/20 dark:bg-dusk-900 dark:text-frost'
                      }`}
                    >
                      <span className="font-mono">{slot.istDate}</span>{' '}
                      <span>
                        {slot.istStartTime}–{slot.istEndTime} IST
                      </span>{' '}
                      <span className="opacity-75">({slot.mode})</span>
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label
                htmlFor="reschedule-custom-start"
                className="mb-1 block text-xs font-medium text-navy-800 dark:text-frost"
              >
                Or Custom New Start Time
              </label>
              <input
                id="reschedule-custom-start"
                type="datetime-local"
                value={customStartLocal}
                onChange={(e) => {
                  setCustomStartLocal(e.target.value);
                  setSelectedSlotKey('');
                }}
                className="w-full rounded-xl border border-mist/40 bg-white px-3 py-2 text-sm text-navy-900 dark:border-mist/25 dark:bg-dusk-950 dark:text-frost"
              />
            </div>
            <Select
              label="Delivery Mode"
              value={customMode}
              onChange={(e) => setCustomMode(e.target.value as DeliveryMode)}
              options={[
                { value: 'ONLINE', label: 'Online (Video)' },
                { value: 'CAMPUS', label: 'On-Campus' },
                { value: 'BOTH', label: 'Hybrid (Online & Campus)' },
              ]}
            />
          </div>

          <Textarea
            label="Reason for Rescheduling (Optional)"
            rows={2}
            value={rescheduleReason}
            onChange={(e) => setRescheduleReason(e.target.value)}
            placeholder="Lab practical moved to evening slot."
          />

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setRescheduleTarget(null)}>
              Keep Current Time
            </Button>
            <Button type="button" loading={actionBusy} onClick={() => void handleSubmitReschedule()}>
              Confirm Reschedule
            </Button>
          </div>
        </div>
      </Modal>

      {/* Cancel Booking Modal with >2h / <2h Policy Indicator */}
      <Modal
        open={Boolean(cancelTarget)}
        onClose={() => setCancelTarget(null)}
        title="Cancel Scheduled Session"
        description={cancelTarget ? cancelTarget.offerTitle : undefined}
      >
        <div className="space-y-4">
          {cancelTarget && (
            <Alert
              tone={isLateCancel ? 'warning' : 'info'}
              title={
                isLateCancel
                  ? 'Late Cancellation Notice (< 2 hours before start)'
                  : 'Free Cancellation Window (> 2 hours before start)'
              }
            >
              <div className="flex items-start gap-2">
                {isLateCancel && (
                  <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                )}
                <span>
                  {isLateCancel
                    ? 'This session starts in under 2 hours. Cancelling now records a late cancellation notice and clears reminders.'
                    : 'More than 2 hours remain before this session starts, so you can cancel freely without a late-cancel penalty.'}
                </span>
              </div>
            </Alert>
          )}

          <Textarea
            label="Cancellation Reason (Optional)"
            rows={3}
            value={cancelReason}
            onChange={(e) => setCancelReason(e.target.value)}
            placeholder="Unexpected assignment deadline or health reason."
          />

          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setCancelTarget(null)}>
              Keep Booking
            </Button>
            <Button
              type="button"
              variant="danger"
              loading={actionBusy}
              onClick={() => void handleConfirmCancelBooking()}
            >
              Confirm Cancellation
            </Button>
          </div>
        </div>
      </Modal>
    </PortalShell>
  );
};
