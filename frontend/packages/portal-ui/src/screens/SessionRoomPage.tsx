import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useParams } from 'react-router-dom';
import {
  EduChainApiError,
  type JoinTokenResponse,
  type NoteVisibility,
  type SessionDetailDto,
  type SessionNoteDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  Badge,
  Button,
  Card,
  Modal,
  SkeletonCard,
  Textarea,
  useToast,
} from '@educhain/ui';
import {
  disputeSessionFormSchema,
  formatIstDateTime,
  sessionNoteFormSchema,
  type DisputeSessionFormValues,
  type SessionNoteFormValues,
} from '@educhain/utils';
import {
  AlertTriangle,
  BookOpen,
  CheckCircle2,
  Clock,
  ExternalLink,
  FileText,
  LogOut,
  PanelRightClose,
  PanelRightOpen,
  Radio,
  Send,
  ShieldAlert,
  Star,
  Video,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';
import { ReviewModal } from '../components/ReviewModal';
import { SafetyReportModal } from '../components/SafetyReportModal';

export interface SessionRoomPageProps {
  portalName: string;
}

const HEARTBEAT_INTERVAL_MS = 30_000;

export const SessionRoomPage: React.FC<SessionRoomPageProps> = ({ portalName }) => {
  const { id } = useParams<{ id: string }>();
  const { user, sessionApi } = useAuth();
  const { toast } = useToast();

  const sessionId = Number(id);

  const [detail, setDetail] = useState<SessionDetailDto | null>(null);
  const [notes, setNotes] = useState<SessionNoteDto[]>([]);
  const [joinToken, setJoinToken] = useState<JoinTokenResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [joinError, setJoinError] = useState<string | null>(null);
  const [joining, setJoining] = useState(false);
  const [actionBusy, setActionBusy] = useState(false);
  const [sidebarOpen, setSidebarOpen] = useState(true);
  const [lastHeartbeatAt, setLastHeartbeatAt] = useState<string | null>(null);

  const [safetyModalOpen, setSafetyModalOpen] = useState(false);
  const [disputeModalOpen, setDisputeModalOpen] = useState(false);
  const [reviewModalOpen, setReviewModalOpen] = useState(false);
  const [reviewSubmitted, setReviewSubmitted] = useState(false);

  const noteForm = useForm<SessionNoteFormValues>({
    resolver: zodResolver(sessionNoteFormSchema),
    defaultValues: { content: '', visibility: 'BOTH' },
  });

  const disputeForm = useForm<DisputeSessionFormValues>({
    resolver: zodResolver(disputeSessionFormSchema),
    defaultValues: { reason: '' },
  });

  const loadRoomState = useCallback(async () => {
    if (!id || !Number.isInteger(sessionId) || sessionId <= 0) {
      setError('Invalid session ID.');
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [roomDetail, noteList] = await Promise.all([
        sessionApi.getSessionDetail(sessionId),
        sessionApi.listNotes(sessionId),
      ]);
      setDetail(roomDetail);
      setNotes(noteList);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
      setDetail(null);
    } finally {
      setLoading(false);
    }
  }, [id, sessionApi, sessionId]);

  useEffect(() => {
    void loadRoomState();
  }, [loadRoomState]);

  const sendHeartbeatPulse = useCallback(async () => {
    if (!Number.isInteger(sessionId) || sessionId <= 0) {
      return;
    }
    try {
      const updated = await sessionApi.sendHeartbeat(sessionId);
      setDetail(updated);
      setLastHeartbeatAt(new Date().toISOString());
    } catch {
      // Transient heartbeat failures do not interrupt the classroom video frame
    }
  }, [sessionApi, sessionId]);

  const isJoined = Boolean(joinToken);
  const sendHeartbeatRef = useRef(sendHeartbeatPulse);
  sendHeartbeatRef.current = sendHeartbeatPulse;

  useEffect(() => {
    if (!isJoined) {
      return undefined;
    }
    const timer = window.setInterval(() => {
      void sendHeartbeatRef.current();
    }, HEARTBEAT_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [isJoined]);

  const handleJoinRoom = async () => {
    if (!detail) {
      return;
    }
    setJoining(true);
    setJoinError(null);
    try {
      const tokenRes = await sessionApi.getJoinToken(detail.session.id);
      setJoinToken(tokenRes);
      const refreshed = await sessionApi.getSessionDetail(detail.session.id);
      setDetail(refreshed);
      toast({
        tone: 'success',
        title: 'Connected to Live Classroom',
        description: tokenRes.moderator
          ? 'Joined as Session Moderator with 30s attendance sync enabled.'
          : 'Joined classroom with 30s attendance sync enabled.',
      });
    } catch (err) {
      setJoinError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setJoining(false);
    }
  };

  const handleLeaveRoom = async () => {
    if (!detail) {
      return;
    }
    setActionBusy(true);
    try {
      const updated = await sessionApi.leaveSession(detail.session.id);
      setJoinToken(null);
      setDetail(updated);
      toast({
        tone: 'info',
        title: 'Left Live Classroom',
        description: `Recorded ${updated.session.effectiveMinutes} min overlap so far.`,
      });
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleConfirmCompletion = async () => {
    if (!detail) {
      return;
    }
    setActionBusy(true);
    setError(null);
    try {
      const updated = await sessionApi.confirmCompletion(detail.session.id);
      setDetail(updated);
      toast({
        tone: 'success',
        title:
          updated.session.status === 'COMPLETED'
            ? 'Session Completed!'
            : 'Completion Confirmed',
        description:
          updated.session.status === 'COMPLETED'
            ? 'Both participants confirmed. Session is ready for post-session review.'
            : 'Waiting for your peer to confirm completion (auto-completes in 24h).',
      });
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleSubmitDispute = async (values: DisputeSessionFormValues) => {
    if (!detail) {
      return;
    }
    setActionBusy(true);
    setError(null);
    try {
      const updated = await sessionApi.disputeSession(detail.session.id, {
        reason: values.reason.trim(),
      });
      setDetail(updated);
      setJoinToken(null);
      setDisputeModalOpen(false);
      disputeForm.reset({ reason: '' });
      toast({
        tone: 'warning',
        title: 'Session Marked Disputed',
        description: 'Dispute recorded for administrative review.',
      });
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleAddNote = async (values: SessionNoteFormValues) => {
    if (!detail) {
      return;
    }
    setError(null);
    try {
      const created = await sessionApi.addNote(detail.session.id, {
        content: values.content.trim(),
        visibility: values.visibility as NoteVisibility,
      });
      setNotes((prev) => [...prev, created]);
      noteForm.reset({ content: '', visibility: values.visibility });
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const session = detail?.session;
  const participants = detail?.participants ?? [];
  const myParticipant = participants.find((p) => p.userId === user?.id);
  const peerParticipant = participants.find((p) => p.userId !== user?.id);

  const canJoinRoom = Boolean(
    session &&
      !session.safetyFlagged &&
      (session.status === 'SCHEDULED' ||
        session.status === 'LIVE' ||
        session.status === 'AWAITING_CONFIRMATION'),
  );
  const canConfirm = Boolean(
    session &&
      !myParticipant?.confirmedAt &&
      (session.status === 'LIVE' || session.status === 'AWAITING_CONFIRMATION'),
  );
  const canDispute = Boolean(
    session &&
      (session.status === 'SCHEDULED' ||
        session.status === 'LIVE' ||
        session.status === 'AWAITING_CONFIRMATION'),
  );

  const jitsiIframeUrl = joinToken
    ? `https://${joinToken.domain}/${encodeURIComponent(joinToken.roomName)}${
        joinToken.jwt ? `?jwt=${encodeURIComponent(joinToken.jwt)}` : ''
      }#config.prejoinPageEnabled=false`
    : null;

  return (
    <PortalShell portalName={portalName}>
      {error && (
        <Alert tone="error" title="Classroom Action Failed">
          {error}
        </Alert>
      )}

      {loading ? (
        <div className="space-y-4">
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : (
        detail &&
        session && (
          <>
            {/* Top Studio Header Bar */}
            <Card
              title={`Classroom · Session #${session.id}`}
              subtitle={`${session.teacherName}${session.learnerName ? ` & ${session.learnerName}` : ''} · ${formatIstDateTime(session.scheduledStart)} IST`}
              action={
                <div className="flex flex-wrap items-center gap-2">
                  <Badge tone={session.status === 'LIVE' ? 'terracotta' : 'brand'}>
                    {session.status}
                  </Badge>
                  <Badge tone="champagne">
                    <Clock className="h-3 w-3" aria-hidden="true" />
                    {session.effectiveMinutes} min overlap
                  </Badge>
                  {isJoined && (
                    <Badge tone="success">
                      <Radio className="h-3 w-3 animate-pulse" aria-hidden="true" />
                      30s Heartbeat Active
                    </Badge>
                  )}
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    onClick={() => setSidebarOpen((prev) => !prev)}
                  >
                    {sidebarOpen ? (
                      <>
                        <PanelRightClose className="h-3.5 w-3.5" aria-hidden="true" />
                        Hide Sidebar
                      </>
                    ) : (
                      <>
                        <PanelRightOpen className="h-3.5 w-3.5" aria-hidden="true" />
                        Show Notes & Brief
                      </>
                    )}
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    variant="danger"
                    onClick={() => setSafetyModalOpen(true)}
                  >
                    <ShieldAlert className="h-3.5 w-3.5" aria-hidden="true" />
                    Report Misconduct / Harassment
                  </Button>
                </div>
              }
            >
              {session.safetyFlagged && (
                <Alert tone="error" title="Room Locked Due to Safety Incident">
                  This session has been flagged for urgent Faculty Admin review. Live video join
                  access is suspended while logs are preserved.
                </Alert>
              )}

              {session.status === 'DISPUTED' && !session.safetyFlagged && session.disputeReason && (
                <Alert tone="warning" title="Session Disputed">
                  Reason: {session.disputeReason}
                </Alert>
              )}
            </Card>

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
              {/* Video Stage Column */}
              <div className={sidebarOpen ? 'space-y-4 lg:col-span-8' : 'space-y-4 lg:col-span-12'}>
                <Card>
                  {joinError && (
                    <div className="mb-4">
                      <Alert tone="warning" title="Join Window Check">
                        {joinError}
                      </Alert>
                    </div>
                  )}

                  {jitsiIframeUrl ? (
                    <div className="space-y-3">
                      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-mist/25 bg-frost/30 px-3.5 py-2 text-xs dark:bg-dusk-950/60">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-mono font-semibold text-navy-900 dark:text-white">
                            {joinToken?.roomName}
                          </span>
                          <Badge tone={joinToken?.moderator ? 'champagne' : 'frost'}>
                            {joinToken?.moderator ? 'Moderator' : 'Participant'}
                          </Badge>
                          {lastHeartbeatAt && (
                            <span className="font-mono text-[11px] text-mist-dark dark:text-mist-light">
                              Last pulse: {formatIstDateTime(lastHeartbeatAt)}
                            </span>
                          )}
                        </div>
                        <div className="flex items-center gap-2">
                          <a
                            href={jitsiIframeUrl}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1 font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                          >
                            Open External
                            <ExternalLink className="h-3 w-3" aria-hidden="true" />
                          </a>
                          <Button
                            type="button"
                            size="sm"
                            variant="secondary"
                            disabled={actionBusy}
                            onClick={() => void handleLeaveRoom()}
                          >
                            <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                            Leave Classroom
                          </Button>
                        </div>
                      </div>

                      <div className="overflow-hidden rounded-2xl border border-mist/30 bg-dusk-950 shadow-frost-md">
                        <iframe
                          title="EduChain Live Classroom"
                          src={jitsiIframeUrl}
                          allow="camera; microphone; fullscreen; display-capture; autoplay"
                          className="h-[460px] w-full border-0"
                        />
                      </div>
                    </div>
                  ) : (
                    <div className="flex flex-col items-center justify-center gap-4 rounded-2xl border border-dashed border-mist/40 bg-frost/25 px-6 py-14 text-center dark:bg-dusk-950/40">
                      <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-navy-600 text-champagne shadow-frost-md">
                        <Video className="h-7 w-7" aria-hidden="true" />
                      </div>
                      <div className="max-w-md space-y-1.5">
                        <h2 className="font-display text-lg font-bold text-navy-900 dark:text-white">
                          {session.safetyFlagged
                            ? 'Classroom Locked'
                            : session.status === 'COMPLETED'
                              ? 'Session Completed'
                              : 'Ready to Enter Live Classroom'}
                        </h2>
                        <p className="text-sm text-mist-dark dark:text-mist-light">
                          {canJoinRoom
                            ? `Room ${session.roomName} opens 10 minutes before scheduled start (${formatIstDateTime(session.scheduledStart)} IST). Attendance heartbeats sync automatically every 30 seconds.`
                            : `Current session status: ${session.status}. Review takeaways, notes, and completion details beside this stage.`}
                        </p>
                      </div>
                      <div className="flex flex-wrap items-center justify-center gap-2">
                        {canJoinRoom && (
                          <Button
                            type="button"
                            loading={joining}
                            onClick={() => void handleJoinRoom()}
                          >
                            <Video className="h-4 w-4" aria-hidden="true" />
                            Join Live Classroom
                          </Button>
                        )}
                        <Link to="/sessions">
                          <Button type="button" variant="secondary">
                            Back to Sessions Hub
                          </Button>
                        </Link>
                      </div>
                    </div>
                  )}
                </Card>

                {/* Attendance & Completion Controls */}
                <Card title="Attendance & Session Completion">
                  <div className="space-y-4">
                    <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                      {participants.map((p) => (
                        <div
                          key={p.userId}
                          className="flex items-center justify-between rounded-xl border border-mist/25 bg-frost/20 px-3.5 py-2.5 text-xs dark:bg-dusk-950/50"
                        >
                          <div>
                            <p className="font-semibold text-navy-900 dark:text-white">
                              {p.fullName}
                            </p>
                            <p className="font-mono text-[11px] text-mist-dark dark:text-mist-light">
                              {p.role} · {Math.round(p.totalSeconds / 60)} min logged
                            </p>
                          </div>
                          {p.confirmedAt ? (
                            <Badge tone="success">
                              <CheckCircle2 className="h-3 w-3" aria-hidden="true" />
                              Confirmed
                            </Badge>
                          ) : p.firstJoinAt ? (
                            <Badge tone="brand">Joined</Badge>
                          ) : (
                            <Badge tone="neutral">Waiting</Badge>
                          )}
                        </div>
                      ))}
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-2 border-t border-mist/20 pt-3">
                      <span className="text-xs text-mist-dark dark:text-mist-light">
                        Both participants confirm completion (or auto-completes 24h after scheduled end).
                      </span>
                      <div className="flex flex-wrap gap-2">
                        {canConfirm && (
                          <Button
                            type="button"
                            size="sm"
                            disabled={actionBusy}
                            onClick={() => void handleConfirmCompletion()}
                          >
                            <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                            Confirm Completion
                          </Button>
                        )}
                        {peerParticipant &&
                          !reviewSubmitted &&
                          (session.status === 'COMPLETED' ||
                            session.status === 'AWAITING_CONFIRMATION') && (
                            <Button
                              type="button"
                              size="sm"
                              variant="champagne"
                              onClick={() => setReviewModalOpen(true)}
                            >
                              <Star className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                              Rate Peer
                            </Button>
                          )}
                        {canDispute && (
                          <Button
                            type="button"
                            size="sm"
                            variant="secondary"
                            disabled={actionBusy}
                            onClick={() => {
                              disputeForm.reset({ reason: '' });
                              setDisputeModalOpen(true);
                            }}
                          >
                            <AlertTriangle className="h-3.5 w-3.5" aria-hidden="true" />
                            Dispute Session
                          </Button>
                        )}
                      </div>
                    </div>
                  </div>
                </Card>
              </div>

              {/* Right Collapsible Sidebar: Prep Brief + Notes */}
              {sidebarOpen && (
                <div className="space-y-4 lg:col-span-4">
                  <Card
                    title="Prep Brief"
                    action={<BookOpen className="h-4 w-4 text-terracotta" aria-hidden="true" />}
                  >
                    {!session.agenda && (!session.prepLinks || session.prepLinks.length === 0) ? (
                      <p className="text-xs text-mist-dark dark:text-mist-light">
                        No pre-session agenda or links were attached to this booking.
                      </p>
                    ) : (
                      <div className="space-y-3 text-xs">
                        {session.agenda && (
                          <p className="whitespace-pre-line leading-relaxed text-navy-800 dark:text-frost">
                            {session.agenda}
                          </p>
                        )}
                        {session.prepLinks && session.prepLinks.length > 0 && (
                          <ul className="space-y-1.5">
                            {session.prepLinks.map((link) => (
                              <li key={link}>
                                <a
                                  href={link}
                                  target="_blank"
                                  rel="noreferrer"
                                  className="inline-flex items-center gap-1 break-all font-medium text-terracotta-700 hover:underline dark:text-champagne"
                                >
                                  {link}
                                  <ExternalLink className="h-3 w-3 shrink-0" aria-hidden="true" />
                                </a>
                              </li>
                            ))}
                          </ul>
                        )}
                      </div>
                    )}
                  </Card>

                  <Card
                    title={`Session Takeaways (${notes.length})`}
                    action={<FileText className="h-4 w-4 text-terracotta" aria-hidden="true" />}
                  >
                    <form onSubmit={noteForm.handleSubmit(handleAddNote)} className="space-y-3" noValidate>
                      <Textarea
                        label="Add Takeaway or Action Item"
                        rows={2}
                        placeholder="Capture key concepts, commands, or follow-up steps..."
                        error={noteForm.formState.errors.content?.message}
                        {...noteForm.register('content')}
                      />
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div className="inline-flex rounded-lg border border-mist/30 p-0.5 text-[11px]">
                          {(['BOTH', 'PRIVATE'] as const).map((vis) => {
                            const selected = noteForm.watch('visibility') === vis;
                            return (
                              <button
                                key={vis}
                                type="button"
                                onClick={() => noteForm.setValue('visibility', vis)}
                                className={`rounded-md px-2.5 py-1 font-semibold transition ${
                                  selected
                                    ? 'bg-navy-600 text-white'
                                    : 'text-navy-700 dark:text-frost'
                                }`}
                              >
                                {vis === 'BOTH' ? 'Shared' : 'Private'}
                              </button>
                            );
                          })}
                        </div>
                        <Button
                          type="submit"
                          size="sm"
                          loading={noteForm.formState.isSubmitting}
                        >
                          <Send className="h-3 w-3" aria-hidden="true" />
                          Save Note
                        </Button>
                      </div>
                    </form>

                    <div className="mt-4 space-y-2">
                      {notes.length === 0 ? (
                        <p className="text-xs text-mist-dark dark:text-mist-light">
                          No notes saved yet.
                        </p>
                      ) : (
                        notes.map((n) => (
                          <div
                            key={n.id}
                            className="rounded-xl border border-mist/25 bg-frost/20 p-3 text-xs dark:bg-dusk-950/50"
                          >
                            <div className="mb-1 flex items-center justify-between gap-2">
                              <span className="font-semibold text-navy-900 dark:text-white">
                                {n.authorName}
                              </span>
                              <Badge tone={n.visibility === 'PRIVATE' ? 'neutral' : 'frost'}>
                                {n.visibility}
                              </Badge>
                            </div>
                            <p className="whitespace-pre-line text-navy-800 dark:text-frost-soft">
                              {n.content}
                            </p>
                          </div>
                        ))
                      )}
                    </div>
                  </Card>
                </div>
              )}
            </div>

            <SafetyReportModal
              open={safetyModalOpen}
              onClose={() => setSafetyModalOpen(false)}
              sessionId={session.id}
              reportedUserId={peerParticipant?.userId}
              peerName={peerParticipant?.fullName}
              onReported={(incident) => {
                if (incident.endSessionImmediately) {
                  setJoinToken(null);
                }
                void loadRoomState();
              }}
            />

            <Modal
              open={disputeModalOpen}
              onClose={() => setDisputeModalOpen(false)}
              title="Dispute Session Outcome"
              description="Flag an unresolved technical or attendance disagreement for review."
            >
              <form
                onSubmit={disputeForm.handleSubmit(handleSubmitDispute)}
                className="space-y-4"
                noValidate
              >
                <Textarea
                  label="Dispute Reason"
                  rows={3}
                  placeholder="Describe why completion could not be confirmed..."
                  error={disputeForm.formState.errors.reason?.message}
                  {...disputeForm.register('reason')}
                />
                <div className="flex justify-end gap-2">
                  <Button
                    type="button"
                    variant="secondary"
                    onClick={() => setDisputeModalOpen(false)}
                  >
                    Cancel
                  </Button>
                  <Button type="submit" variant="danger" loading={actionBusy}>
                    Submit Dispute
                  </Button>
                </div>
              </form>
            </Modal>

            {peerParticipant && (
              <ReviewModal
                open={reviewModalOpen}
                onClose={() => setReviewModalOpen(false)}
                sessionId={session.id}
                peerName={peerParticipant.fullName}
                roleLabel={peerParticipant.role}
                onSubmitted={() => {
                  setReviewSubmitted(true);
                  void loadRoomState();
                }}
              />
            )}
          </>
        )
      )}
    </PortalShell>
  );
};
