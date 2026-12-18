import React, { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type DeliveryMode,
  type ExchangeRequestDetailDto,
  type ExchangeRequestDto,
  type ExchangeStatus,
  type FreeSlotDto,
  type ProposedSlotInput,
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
import {
  counterProposeFormSchema,
  EXCHANGE_DURATION_OPTIONS,
  formatIstDateTime,
  reasonFormSchema,
  type CounterProposeFormValues,
  type ReasonFormValues,
} from '@educhain/utils';
import {
  ArrowLeftRight,
  CalendarCheck,
  CheckCircle2,
  Clock,
  ExternalLink,
  Inbox,
  MessageSquare,
  Send,
  XCircle,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface RequestsHubPageProps {
  portalName: string;
}

const STATUS_FILTERS: Array<{ value: 'ALL' | ExchangeStatus; label: string }> = [
  { value: 'ALL', label: 'All' },
  { value: 'PENDING', label: 'Pending' },
  { value: 'ACCEPTED', label: 'Accepted' },
  { value: 'SCHEDULED', label: 'Scheduled' },
  { value: 'DECLINED', label: 'Declined' },
  { value: 'CANCELLED', label: 'Cancelled' },
  { value: 'EXPIRED', label: 'Expired' },
];

const STATUS_BADGE_TONE: Record<ExchangeStatus, BadgeTone> = {
  DRAFT: 'neutral',
  PENDING: 'champagne',
  ACCEPTED: 'brand',
  SCHEDULED: 'success',
  COMPLETED: 'success',
  DECLINED: 'danger',
  CANCELLED: 'warning',
  EXPIRED: 'neutral',
};

const PIPELINE_STEPS: ExchangeStatus[] = ['PENDING', 'ACCEPTED', 'SCHEDULED', 'COMPLETED'];

function getStepState(
  step: ExchangeStatus,
  currentStatus: ExchangeStatus,
): 'done' | 'active' | 'terminal' | 'upcoming' {
  if (
    currentStatus === 'DECLINED' ||
    currentStatus === 'CANCELLED' ||
    currentStatus === 'EXPIRED'
  ) {
    if (step === 'PENDING') {
      return 'done';
    }
    return step === 'ACCEPTED' ? 'terminal' : 'upcoming';
  }
  const currentIdx = PIPELINE_STEPS.indexOf(currentStatus);
  const stepIdx = PIPELINE_STEPS.indexOf(step);
  if (stepIdx < currentIdx) {
    return 'done';
  }
  if (stepIdx === currentIdx) {
    return 'active';
  }
  return 'upcoming';
}

export const RequestsHubPage: React.FC<RequestsHubPageProps> = ({ portalName }) => {
  const { user, exchangeApi } = useAuth();
  const { toast } = useToast();

  const [role, setRole] = useState<'received' | 'sent'>('received');
  const [statusFilter, setStatusFilter] = useState<'ALL' | ExchangeStatus>('ALL');
  const [requests, setRequests] = useState<ExchangeRequestDto[]>([]);
  const [loadingList, setLoadingList] = useState(true);
  const [listError, setListError] = useState<string | null>(null);

  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [detail, setDetail] = useState<ExchangeRequestDetailDto | null>(null);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [actionBusy, setActionBusy] = useState(false);

  // Modal states
  const [slotModalMode, setSlotModalMode] = useState<'accept' | 'propose' | null>(null);
  const [slotCandidates, setSlotCandidates] = useState<FreeSlotDto[]>([]);
  const [selectedSlotKeys, setSelectedSlotKeys] = useState<string[]>([]);
  const [slotModeNote, setSlotModeNote] = useState('');
  const [customDateTime, setCustomDateTime] = useState('');
  const [customDeliveryMode, setCustomDeliveryMode] = useState<DeliveryMode>('ONLINE');
  const [slotsLoading, setSlotsLoading] = useState(false);
  const [slotModalError, setSlotModalError] = useState<string | null>(null);

  const [counterModalOpen, setCounterModalOpen] = useState(false);
  const [reasonModalAction, setReasonModalAction] = useState<'decline' | 'cancel' | null>(null);

  const counterForm = useForm<CounterProposeFormValues>({
    resolver: zodResolver(counterProposeFormSchema) as never,
    defaultValues: { proposedMinutes: 60, note: '' },
  });

  const reasonForm = useForm<ReasonFormValues>({
    resolver: zodResolver(reasonFormSchema),
    defaultValues: { reason: '' },
  });

  const loadDetail = useCallback(
    async (requestId: number) => {
      setLoadingDetail(true);
      try {
        const res = await exchangeApi.getRequestDetail(requestId);
        setDetail(res);
      } catch (err) {
        setListError(EduChainApiError.fromAxiosError(err).message);
      } finally {
        setLoadingDetail(false);
      }
    },
    [exchangeApi],
  );

  const loadRequests = useCallback(
    async (preferredId?: number | null) => {
      setLoadingList(true);
      setListError(null);
      try {
        const res = await exchangeApi.listRequests({
          role,
          status: statusFilter === 'ALL' ? undefined : statusFilter,
          page: 0,
          size: 30,
        });
        setRequests(res.items);
        const nextId =
          preferredId && res.items.some((item) => item.id === preferredId)
            ? preferredId
            : (res.items[0]?.id ?? null);
        setSelectedId(nextId);
        if (nextId !== null) {
          await loadDetail(nextId);
        } else {
          setDetail(null);
        }
      } catch (err) {
        setListError(EduChainApiError.fromAxiosError(err).message);
        setRequests([]);
        setDetail(null);
      } finally {
        setLoadingList(false);
      }
    },
    [exchangeApi, loadDetail, role, statusFilter],
  );

  useEffect(() => {
    void loadRequests();
  }, [loadRequests]);

  const handleSelectRequest = (id: number) => {
    setSelectedId(id);
    void loadDetail(id);
  };

  const openSlotModal = async (mode: 'accept' | 'propose', req: ExchangeRequestDto) => {
    setSlotModalMode(mode);
    setSelectedSlotKeys([]);
    setSlotModeNote('');
    setCustomDateTime('');
    setCustomDeliveryMode('ONLINE');
    setSlotModalError(null);
    setSlotsLoading(true);
    try {
      const from = new Date(Date.now() + 65 * 60 * 1000).toISOString();
      const to = new Date(Date.now() + 14 * 24 * 60 * 60 * 1000).toISOString();
      const slots = await exchangeApi.getFreeSlots({
        userId: req.providerId,
        from,
        to,
        durationMin: req.estimatedMinutes,
      });
      setSlotCandidates(slots.slice(0, 12));
    } catch {
      setSlotCandidates([]);
    } finally {
      setSlotsLoading(false);
    }
  };

  const toggleSlotSelection = (key: string) => {
    setSelectedSlotKeys((prev) => {
      if (prev.includes(key)) {
        return prev.filter((item) => item !== key);
      }
      if (prev.length >= 5) {
        return prev;
      }
      return [...prev, key];
    });
  };

  const handleSubmitSlotModal = async () => {
    if (!detail) {
      return;
    }
    const req = detail.request;
    const chosen: ProposedSlotInput[] = slotCandidates
      .filter((s) => selectedSlotKeys.includes(`${s.startAt}|${s.mode}`))
      .map((s) => ({
        startAt: s.startAt,
        endAt: s.endAt,
        mode: s.mode,
      }));

    if (customDateTime.trim()) {
      const parsedStart = new Date(customDateTime);
      if (Number.isNaN(parsedStart.getTime())) {
        setSlotModalError('Invalid custom date/time.');
        return;
      }
      const parsedEnd = new Date(parsedStart.getTime() + req.estimatedMinutes * 60 * 1000);
      chosen.push({
        startAt: parsedStart.toISOString(),
        endAt: parsedEnd.toISOString(),
        mode: customDeliveryMode,
      });
    }

    if (slotModalMode === 'propose' && chosen.length === 0) {
      setSlotModalError('Select at least 1 slot or enter a custom IST window.');
      return;
    }
    if (chosen.length > 5) {
      setSlotModalError('Maximum 5 slots can be proposed at once.');
      return;
    }

    setActionBusy(true);
    setSlotModalError(null);
    try {
      if (slotModalMode === 'accept') {
        await exchangeApi.acceptRequest(req.id, {
          proposedSlots: chosen.length > 0 ? chosen : undefined,
          note: slotModeNote.trim() || undefined,
        });
        toast({
          tone: 'success',
          title: 'Request accepted!',
          description:
            chosen.length > 0
              ? `Proposed ${chosen.length} slot(s) for ${req.requesterName} to confirm.`
              : 'Request accepted cleanly.',
        });
      } else {
        await exchangeApi.proposeSlots({
          requestId: req.id,
          slots: chosen,
        });
        toast({
          tone: 'success',
          title: 'Slots proposed!',
          description: `${chosen.length} meeting window(s) shared with your peer.`,
        });
      }
      setSlotModalMode(null);
      await loadRequests(req.id);
    } catch (err) {
      setSlotModalError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleConfirmProposal = async (proposalId: number, requestId: number) => {
    setActionBusy(true);
    setListError(null);
    try {
      const booking = await exchangeApi.acceptSlotProposal(proposalId);
      toast({
        tone: 'success',
        title: 'Session Confirmed & Locked!',
        description: `Booking #${booking.id} scheduled for ${formatIstDateTime(booking.startAt)} IST.`,
      });
      await loadRequests(requestId);
    } catch (err) {
      setListError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleSubmitCounter = async (values: CounterProposeFormValues) => {
    if (!detail) {
      return;
    }
    setActionBusy(true);
    setListError(null);
    try {
      await exchangeApi.counterPropose(detail.request.id, {
        proposedMinutes: values.proposedMinutes,
        note: values.note?.trim() || undefined,
      });
      toast({
        tone: 'info',
        title: 'Counter-proposal sent',
        description: `Suggested ${values.proposedMinutes} minutes.`,
      });
      setCounterModalOpen(false);
      counterForm.reset({ proposedMinutes: 60, note: '' });
      await loadRequests(detail.request.id);
    } catch (err) {
      setListError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleSubmitReasonAction = async (values: ReasonFormValues) => {
    if (!detail || !reasonModalAction) {
      return;
    }
    const req = detail.request;
    setActionBusy(true);
    setListError(null);
    try {
      if (reasonModalAction === 'decline') {
        await exchangeApi.declineRequest(req.id, {
          reason: values.reason?.trim() || undefined,
        });
        toast({
          tone: 'info',
          title: 'Request declined',
        });
      } else {
        await exchangeApi.cancelRequest(req.id, {
          reason: values.reason?.trim() || undefined,
        });
        toast({
          tone: 'warning',
          title: 'Request cancelled',
        });
      }
      setReasonModalAction(null);
      reasonForm.reset({ reason: '' });
      await loadRequests(req.id);
    } catch (err) {
      setListError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const activeReq = detail?.request;
  const isProvider = Boolean(activeReq && user && activeReq.providerId === user.id);
  const isRequester = Boolean(activeReq && user && activeReq.requesterId === user.id);

  return (
    <PortalShell portalName={portalName}>
      <Card
        title="Requests Hub"
        subtitle="Track incoming and outgoing skill exchange requests, negotiate durations, and lock IST booking slots."
        action={
          <div className="inline-flex rounded-xl border border-mist/35 bg-frost/40 p-1 dark:bg-dusk-950/70">
            <button
              type="button"
              onClick={() => setRole('received')}
              className={`inline-flex items-center gap-1.5 rounded-lg px-3.5 py-1.5 text-xs font-semibold transition ${
                role === 'received'
                  ? 'bg-navy-600 text-white shadow-frost-sm'
                  : 'text-navy-700 hover:bg-white/70 dark:text-frost dark:hover:bg-navy-800/60'
              }`}
            >
              <Inbox className="h-3.5 w-3.5" aria-hidden="true" />
              Received
            </button>
            <button
              type="button"
              onClick={() => setRole('sent')}
              className={`inline-flex items-center gap-1.5 rounded-lg px-3.5 py-1.5 text-xs font-semibold transition ${
                role === 'sent'
                  ? 'bg-navy-600 text-white shadow-frost-sm'
                  : 'text-navy-700 hover:bg-white/70 dark:text-frost dark:hover:bg-navy-800/60'
              }`}
            >
              <Send className="h-3.5 w-3.5" aria-hidden="true" />
              Sent
            </button>
          </div>
        }
      >
        <div className="flex flex-wrap gap-1.5">
          {STATUS_FILTERS.map((filter) => {
            const active = statusFilter === filter.value;
            return (
              <button
                key={filter.value}
                type="button"
                onClick={() => setStatusFilter(filter.value)}
                className={`rounded-full border px-3 py-1 text-xs font-medium transition ${
                  active
                    ? 'border-terracotta bg-terracotta text-white shadow-frost-sm'
                    : 'border-mist/30 bg-white/80 text-navy-700 hover:border-terracotta/50 dark:border-mist/20 dark:bg-dusk-900 dark:text-frost'
                }`}
              >
                {filter.label}
              </button>
            );
          })}
        </div>
      </Card>

      {listError && (
        <Alert tone="error" title="Exchange Request Notice">
          {listError}
        </Alert>
      )}

      {loadingList ? (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
          <div className="space-y-3 lg:col-span-5">
            <SkeletonCard />
            <SkeletonCard />
          </div>
          <div className="lg:col-span-7">
            <SkeletonCard />
          </div>
        </div>
      ) : requests.length === 0 ? (
        <Card>
          <EmptyState
            variant="inbox"
            title={`No ${statusFilter === 'ALL' ? '' : `${statusFilter.toLowerCase()} `}${role} requests yet`}
            description={
              role === 'sent'
                ? 'Explore campus skill offers and request a session or mutual swap.'
                : 'Incoming student requests for your published skills will appear here.'
            }
            action={
              <Link to="/explore">
                <Button size="sm">Browse Skills</Button>
              </Link>
            }
          />
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          {/* Request List Column */}
          <div className="space-y-3 lg:col-span-5">
            {requests.map((item) => {
              const selected = item.id === selectedId;
              const counterpartyName = role === 'received' ? item.requesterName : item.providerName;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => handleSelectRequest(item.id)}
                  className={`w-full rounded-2xl border p-4 text-left transition ${
                    selected
                      ? 'border-terracotta bg-white shadow-frost-md ring-1 ring-terracotta/30 dark:border-terracotta dark:bg-dusk-900'
                      : 'border-mist/30 bg-white/85 hover:border-mist dark:border-mist/20 dark:bg-dusk-900/75'
                  }`}
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <Badge tone={STATUS_BADGE_TONE[item.status]}>{item.status}</Badge>
                    <span className="font-mono text-xs text-mist-dark dark:text-mist-light">
                      #{item.id} · {item.estimatedMinutes} min
                    </span>
                  </div>
                  <h3 className="mt-2 font-display text-sm font-bold text-navy-900 dark:text-white">
                    {item.offerTitle}
                  </h3>
                  <p className="mt-0.5 text-xs text-mist-dark dark:text-mist-light">
                    {role === 'received' ? 'From' : 'To'}{' '}
                    <span className="font-semibold text-navy-800 dark:text-frost">
                      {counterpartyName ?? 'Campus Member'}
                    </span>{' '}
                    · {item.skillName}
                  </p>
                  <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2 text-xs">
                    <span className="rounded-full bg-champagne/75 px-2 py-0.5 font-mono font-semibold text-navy-900 dark:bg-champagne/20 dark:text-champagne">
                      {item.type === 'SWAP' ? 'Skill Swap' : `${item.creditAmount} cr`}
                    </span>
                    <span className="font-mono text-[11px] text-mist-dark dark:text-mist-light">
                      {formatIstDateTime(item.createdAt)}
                    </span>
                  </div>
                </button>
              );
            })}
          </div>

          {/* Detail & Actions Column */}
          <div className="lg:col-span-7">
            {loadingDetail || !detail || !activeReq ? (
              <SkeletonCard />
            ) : (
              <Card
                title={activeReq.offerTitle}
                subtitle={`${activeReq.skillName} · Request #${activeReq.id}`}
                action={
                  <div className="flex flex-wrap items-center gap-2">
                    <Link
                      to={`/messages?peerId=${
                        user?.id === activeReq.requesterId
                          ? activeReq.providerId
                          : activeReq.requesterId
                      }&contextType=REQUEST&contextId=${activeReq.id}`}
                    >
                      <Button type="button" variant="secondary" size="sm">
                        <MessageSquare className="h-3.5 w-3.5" aria-hidden="true" />
                        Message Peer
                      </Button>
                    </Link>
                    <Badge tone={STATUS_BADGE_TONE[activeReq.status]}>{activeReq.status}</Badge>
                  </div>
                }
              >
                <div className="space-y-5">
                  {/* State Timeline */}
                  <div className="rounded-2xl border border-mist/25 bg-frost/25 p-3.5 dark:bg-dusk-950/50">
                    <p className="mb-2.5 text-[11px] font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light">
                      Request Lifecycle
                    </p>
                    <div className="grid grid-cols-4 gap-2">
                      {PIPELINE_STEPS.map((step) => {
                        const state = getStepState(step, activeReq.status);
                        return (
                          <div key={step} className="space-y-1 text-center">
                            <div
                              className={`mx-auto flex h-7 w-7 items-center justify-center rounded-full border text-xs font-bold ${
                                state === 'done'
                                  ? 'border-emerald-500 bg-emerald-500 text-white'
                                  : state === 'active'
                                    ? 'border-terracotta bg-terracotta text-white'
                                    : state === 'terminal'
                                      ? 'border-red-400 bg-red-500 text-white'
                                      : 'border-mist/40 bg-white text-mist-dark dark:bg-dusk-900'
                              }`}
                            >
                              {state === 'done' ? (
                                <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
                              ) : state === 'terminal' ? (
                                <XCircle className="h-4 w-4" aria-hidden="true" />
                              ) : (
                                PIPELINE_STEPS.indexOf(step) + 1
                              )}
                            </div>
                            <p className="font-mono text-[10px] font-semibold text-navy-800 dark:text-frost">
                              {state === 'terminal' ? activeReq.status : step}
                            </p>
                          </div>
                        );
                      })}
                    </div>
                  </div>

                  {/* Summary Meta & Prep Brief */}
                  <div className="grid grid-cols-1 gap-3 rounded-2xl border border-mist/25 p-4 text-sm sm:grid-cols-2">
                    <div>
                      <p className="text-xs text-mist-dark dark:text-mist-light">Requester</p>
                      <Link
                        to={`/u/${activeReq.requesterId}`}
                        className="font-semibold text-navy-900 hover:underline dark:text-white"
                      >
                        {activeReq.requesterName}
                      </Link>
                    </div>
                    <div>
                      <p className="text-xs text-mist-dark dark:text-mist-light">Teacher / Provider</p>
                      <Link
                        to={`/u/${activeReq.providerId}`}
                        className="font-semibold text-navy-900 hover:underline dark:text-white"
                      >
                        {activeReq.providerName}
                      </Link>
                    </div>
                    <div>
                      <p className="text-xs text-mist-dark dark:text-mist-light">Duration & Credits</p>
                      <p className="font-mono font-semibold text-navy-900 dark:text-champagne">
                        {activeReq.estimatedMinutes} min ·{' '}
                        {activeReq.type === 'SWAP'
                          ? 'Mutual Skill Swap (0 cr)'
                          : `${activeReq.creditAmount} credits`}
                      </p>
                    </div>
                    <div>
                      <p className="text-xs text-mist-dark dark:text-mist-light">Expires At (IST)</p>
                      <p className="font-mono text-xs text-navy-800 dark:text-frost">
                        {activeReq.expiresAt ? formatIstDateTime(activeReq.expiresAt) : '—'}
                      </p>
                    </div>
                  </div>

                  <div className="space-y-2 rounded-2xl border border-mist/25 bg-white/70 p-4 text-sm dark:bg-dusk-950/40">
                    <p className="text-xs font-semibold uppercase tracking-wide text-mist-dark dark:text-mist-light">
                      Request Message & Prep Brief
                    </p>
                    <p className="text-navy-900 dark:text-frost-soft">{activeReq.message}</p>
                    {activeReq.agenda && (
                      <div className="mt-2 rounded-xl border border-mist/20 bg-frost/25 p-3 text-xs dark:bg-dusk-900/60">
                        <p className="font-semibold text-navy-800 dark:text-champagne">Agenda</p>
                        <p className="mt-1 whitespace-pre-line text-navy-700 dark:text-frost">
                          {activeReq.agenda}
                        </p>
                      </div>
                    )}
                    {activeReq.prepLinks && activeReq.prepLinks.length > 0 && (
                      <div className="flex flex-wrap gap-2 pt-1">
                        {activeReq.prepLinks.map((link) => (
                          <a
                            key={link}
                            href={link}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1 rounded-full border border-mist/35 px-2.5 py-0.5 text-xs font-medium text-terracotta-700 hover:underline dark:text-champagne"
                          >
                            {link}
                            <ExternalLink className="h-3 w-3" aria-hidden="true" />
                          </a>
                        ))}
                      </div>
                    )}
                    {activeReq.swapOfferId && (
                      <div className="inline-flex items-center gap-1.5 text-xs font-medium text-navy-700 dark:text-champagne">
                        <ArrowLeftRight className="h-3.5 w-3.5" aria-hidden="true" />
                        Linked Swap Offer:{' '}
                        <Link to={`/skills/${activeReq.swapOfferId}`} className="underline">
                          Offer #{activeReq.swapOfferId}
                        </Link>
                      </div>
                    )}
                  </div>

                  {/* Counter Proposals */}
                  {detail.counterProposals.length > 0 && (
                    <div className="space-y-2">
                      <p className="text-xs font-semibold uppercase tracking-wide text-mist-dark dark:text-mist-light">
                        Counter-Proposals
                      </p>
                      <ul className="space-y-2">
                        {detail.counterProposals.map((cp) => (
                          <li
                            key={cp.id}
                            className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-mist/25 bg-champagne/25 px-3.5 py-2 text-xs dark:bg-champagne/10"
                          >
                            <span>
                              <strong className="font-mono">{cp.proposedMinutes} min</strong> ·{' '}
                              <span className="font-mono">{cp.proposedCredit} cr</span>
                              {cp.note ? ` — "${cp.note}"` : ''}
                            </span>
                            <Badge tone="neutral">{cp.status}</Badge>
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}

                  {/* Proposed Meeting Slots */}
                  <div className="space-y-2">
                    <div className="flex items-center justify-between">
                      <p className="text-xs font-semibold uppercase tracking-wide text-mist-dark dark:text-mist-light">
                        Proposed Meeting Windows ({detail.slotProposals.length})
                      </p>
                      {activeReq.status === 'ACCEPTED' && (isProvider || isRequester) && (
                        <Button
                          type="button"
                          size="sm"
                          variant="secondary"
                          onClick={() => void openSlotModal('propose', activeReq)}
                        >
                          <Clock className="h-3.5 w-3.5" aria-hidden="true" />
                          Propose Slots
                        </Button>
                      )}
                    </div>
                    {detail.slotProposals.length === 0 ? (
                      <p className="text-xs text-mist-dark dark:text-mist-light">
                        No meeting slots proposed yet.
                      </p>
                    ) : (
                      <ul className="space-y-2">
                        {detail.slotProposals.map((slot) => {
                          const canConfirmSlot =
                            activeReq.status === 'ACCEPTED' &&
                            slot.status === 'PROPOSED' &&
                            user &&
                            slot.proposerId !== user.id;
                          return (
                            <li
                              key={slot.id}
                              className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-mist/30 bg-frost/20 px-3.5 py-2.5 text-xs dark:bg-dusk-950/60"
                            >
                              <div className="space-y-0.5">
                                <p className="font-mono font-semibold text-navy-900 dark:text-white">
                                  {formatIstDateTime(slot.startAt)} → {formatIstDateTime(slot.endAt)} IST
                                </p>
                                <p className="text-mist-dark dark:text-mist-light">
                                  Mode: {slot.mode} · Proposed by{' '}
                                  {slot.proposerId === user?.id ? 'You' : 'Partner'}
                                </p>
                              </div>
                              <div className="flex items-center gap-2">
                                <Badge
                                  tone={
                                    slot.status === 'ACCEPTED'
                                      ? 'success'
                                      : slot.status === 'PROPOSED'
                                        ? 'champagne'
                                        : 'neutral'
                                  }
                                >
                                  {slot.status}
                                </Badge>
                                {canConfirmSlot && (
                                  <Button
                                    type="button"
                                    size="sm"
                                    disabled={actionBusy}
                                    onClick={() =>
                                      void handleConfirmProposal(slot.id, activeReq.id)
                                    }
                                  >
                                    <CalendarCheck className="h-3.5 w-3.5" aria-hidden="true" />
                                    Confirm Slot
                                  </Button>
                                )}
                              </div>
                            </li>
                          );
                        })}
                      </ul>
                    )}
                  </div>

                  {/* Primary Action Bar */}
                  <div className="flex flex-wrap gap-2 border-t border-mist/20 pt-4">
                    {activeReq.status === 'SCHEDULED' && (
                      <Link to="/schedule">
                        <Button type="button" size="sm">
                          <CalendarCheck className="h-3.5 w-3.5" aria-hidden="true" />
                          View in Schedule →
                        </Button>
                      </Link>
                    )}
                    {isProvider && activeReq.status === 'PENDING' && (
                      <>
                        <Button
                          type="button"
                          disabled={actionBusy}
                          onClick={() => void openSlotModal('accept', activeReq)}
                        >
                          Accept & Propose Slots
                        </Button>
                        <Button
                          type="button"
                          variant="secondary"
                          disabled={actionBusy}
                          onClick={() => {
                            counterForm.reset({
                              proposedMinutes: activeReq.estimatedMinutes,
                              note: '',
                            });
                            setCounterModalOpen(true);
                          }}
                        >
                          Counter-Propose
                        </Button>
                        <Button
                          type="button"
                          variant="danger"
                          disabled={actionBusy}
                          onClick={() => {
                            reasonForm.reset({ reason: '' });
                            setReasonModalAction('decline');
                          }}
                        >
                          Decline
                        </Button>
                      </>
                    )}

                    {(isProvider || isRequester) &&
                      (activeReq.status === 'PENDING' ||
                        activeReq.status === 'ACCEPTED' ||
                        activeReq.status === 'SCHEDULED') && (
                        <Button
                          type="button"
                          variant="ghost"
                          disabled={actionBusy}
                          onClick={() => {
                            reasonForm.reset({ reason: '' });
                            setReasonModalAction('cancel');
                          }}
                        >
                          Cancel Request
                        </Button>
                      )}
                  </div>
                </div>
              </Card>
            )}
          </div>
        </div>
      )}

      {/* Accept & Propose / Propose Additional Slots Modal */}
      <Modal
        open={Boolean(slotModalMode && activeReq)}
        onClose={() => setSlotModalMode(null)}
        size="lg"
        title={
          slotModalMode === 'accept'
            ? 'Accept Request & Propose IST Slots'
            : 'Propose Conflict-Free IST Slots'
        }
        description={
          activeReq
            ? `Offer: ${activeReq.offerTitle} (${activeReq.estimatedMinutes} min)`
            : undefined
        }
      >
        <div className="space-y-4">
          {slotModalError && (
            <Alert tone="error" title="Slot proposal issue">
              {slotModalError}
            </Alert>
          )}

          <div className="space-y-2">
            <p className="text-xs font-semibold uppercase tracking-wide text-navy-700 dark:text-frost">
              Teacher Free IST Slots ({selectedSlotKeys.length}/5 selected)
            </p>
            {slotsLoading ? (
              <SkeletonCard />
            ) : slotCandidates.length === 0 ? (
              <p className="text-xs text-mist-dark dark:text-mist-light">
                No automatic IST free slots found in the next 14 days. You can enter a custom start time below or accept without slots first.
              </p>
            ) : (
              <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                {slotCandidates.map((slot) => {
                  const key = `${slot.startAt}|${slot.mode}`;
                  const checked = selectedSlotKeys.includes(key);
                  return (
                    <button
                      key={key}
                      type="button"
                      onClick={() => toggleSlotSelection(key)}
                      className={`rounded-xl border px-3 py-2 text-left text-xs transition ${
                        checked
                          ? 'border-terracotta bg-champagne/60 font-semibold text-navy-900 dark:bg-terracotta/25 dark:text-champagne'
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
                htmlFor="custom-slot-datetime"
                className="mb-1 block text-xs font-medium text-navy-800 dark:text-frost"
              >
                Or Custom Slot Start (Local/IST)
              </label>
              <input
                id="custom-slot-datetime"
                type="datetime-local"
                value={customDateTime}
                onChange={(e) => setCustomDateTime(e.target.value)}
                className="w-full rounded-xl border border-mist/40 bg-white px-3 py-2 text-sm text-navy-900 dark:border-mist/25 dark:bg-dusk-950 dark:text-frost"
              />
            </div>
            <Select
              label="Custom Slot Delivery Mode"
              value={customDeliveryMode}
              onChange={(e) => setCustomDeliveryMode(e.target.value as DeliveryMode)}
              options={[
                { value: 'ONLINE', label: 'Online (Video)' },
                { value: 'CAMPUS', label: 'On-Campus' },
                { value: 'BOTH', label: 'Hybrid (Both)' },
              ]}
            />
          </div>

          {slotModalMode === 'accept' && (
            <Textarea
              label="Acceptance Note (Optional)"
              rows={2}
              value={slotModeNote}
              onChange={(e) => setSlotModeNote(e.target.value)}
              placeholder="Happy to help! Pick whichever IST slot works best for you."
            />
          )}

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setSlotModalMode(null)}>
              Cancel
            </Button>
            <Button type="button" loading={actionBusy} onClick={() => void handleSubmitSlotModal()}>
              {slotModalMode === 'accept' ? 'Confirm Acceptance' : 'Send Proposed Slots'}
            </Button>
          </div>
        </div>
      </Modal>

      {/* Counter-Propose Modal */}
      <Modal
        open={counterModalOpen}
        onClose={() => setCounterModalOpen(false)}
        title="Counter-Propose Session Duration"
        description="Suggest an adjusted session length before accepting."
      >
        <form onSubmit={counterForm.handleSubmit(handleSubmitCounter)} className="space-y-4" noValidate>
          <Select
            label="Proposed Duration"
            options={EXCHANGE_DURATION_OPTIONS.map((o) => ({
              value: String(o.value),
              label: o.label,
            }))}
            error={counterForm.formState.errors.proposedMinutes?.message}
            {...counterForm.register('proposedMinutes')}
          />
          <Textarea
            label="Note for Learner (Optional)"
            rows={3}
            placeholder="Let's allocate 90 minutes so we can debug your repository end-to-end."
            error={counterForm.formState.errors.note?.message}
            {...counterForm.register('note')}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setCounterModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={actionBusy}>
              Send Counter-Proposal
            </Button>
          </div>
        </form>
      </Modal>

      {/* Decline / Cancel Reason Modal */}
      <Modal
        open={Boolean(reasonModalAction)}
        onClose={() => setReasonModalAction(null)}
        title={reasonModalAction === 'decline' ? 'Decline Exchange Request' : 'Cancel Exchange Request'}
        description={
          reasonModalAction === 'cancel' && activeReq?.status === 'SCHEDULED'
            ? 'Cancelling a scheduled session within 2 hours of start time flags a late cancellation on reliability tracking.'
            : 'Provide a short, polite note for your campus peer.'
        }
      >
        <form
          onSubmit={reasonForm.handleSubmit(handleSubmitReasonAction)}
          className="space-y-4"
          noValidate
        >
          <Textarea
            label="Reason (Optional)"
            rows={3}
            placeholder={
              reasonModalAction === 'decline'
                ? 'Busy with end-semester lab evaluations this week.'
                : 'Rescheduling around internal assessment viva.'
            }
            error={reasonForm.formState.errors.reason?.message}
            {...reasonForm.register('reason')}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setReasonModalAction(null)}>
              Keep Request
            </Button>
            <Button
              type="submit"
              variant={reasonModalAction === 'decline' ? 'danger' : 'primary'}
              loading={actionBusy}
            >
              {reasonModalAction === 'decline' ? 'Decline Request' : 'Confirm Cancel'}
            </Button>
          </div>
        </form>
      </Modal>
    </PortalShell>
  );
};
