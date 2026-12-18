import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type PendingReviewItemDto,
  type SessionDto,
  type SessionStatus,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  SkeletonCard,
  type BadgeTone,
} from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import {
  Clock,
  RefreshCw,
  ShieldAlert,
  Star,
  Video,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';
import { PendingReviewsSection } from '../components/PendingReviewsSection';
import { ReviewModal } from '../components/ReviewModal';
import { SafetyReportModal } from '../components/SafetyReportModal';

export interface SessionsHubPageProps {
  portalName: string;
}

type SessionTabFilter = 'ACTIVE' | 'AWAITING' | 'COMPLETED' | 'ISSUES' | 'ALL';

const SESSION_STATUS_TONE: Record<SessionStatus, BadgeTone> = {
  SCHEDULED: 'brand',
  LIVE: 'terracotta',
  AWAITING_CONFIRMATION: 'champagne',
  COMPLETED: 'success',
  CANCELLED: 'neutral',
  NO_SHOW_TEACHER: 'warning',
  NO_SHOW_LEARNER: 'warning',
  DISPUTED: 'danger',
  RESOLVED_BY_ADMIN: 'navy',
};

export const SessionsHubPage: React.FC<SessionsHubPageProps> = ({ portalName }) => {
  const { user, sessionApi, reviewApi } = useAuth();

  const [tab, setTab] = useState<SessionTabFilter>('ALL');
  const [sessions, setSessions] = useState<SessionDto[]>([]);
  const [pendingReviews, setPendingReviews] = useState<PendingReviewItemDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [safetyTarget, setSafetyTarget] = useState<SessionDto | null>(null);
  const [reviewTarget, setReviewTarget] = useState<PendingReviewItemDto | null>(null);

  const loadSessions = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [sessionList, pendingList] = await Promise.all([
        sessionApi.listMySessions(),
        reviewApi.listPendingReviews().catch(() => [] as PendingReviewItemDto[]),
      ]);
      setSessions(sessionList);
      setPendingReviews(pendingList);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
      setSessions([]);
    } finally {
      setLoading(false);
    }
  }, [reviewApi, sessionApi]);

  useEffect(() => {
    void loadSessions();
  }, [loadSessions]);

  const filteredSessions = useMemo(() => {
    return sessions.filter((s) => {
      if (tab === 'ACTIVE') {
        return s.status === 'SCHEDULED' || s.status === 'LIVE';
      }
      if (tab === 'AWAITING') {
        return s.status === 'AWAITING_CONFIRMATION';
      }
      if (tab === 'COMPLETED') {
        return s.status === 'COMPLETED';
      }
      if (tab === 'ISSUES') {
        return (
          s.status === 'DISPUTED' ||
          s.status === 'NO_SHOW_TEACHER' ||
          s.status === 'NO_SHOW_LEARNER' ||
          s.status === 'CANCELLED' ||
          s.status === 'RESOLVED_BY_ADMIN'
        );
      }
      return true;
    });
  }, [sessions, tab]);

  const pendingSessionIds = useMemo(
    () => new Set(pendingReviews.map((p) => p.sessionId)),
    [pendingReviews],
  );

  return (
    <PortalShell portalName={portalName}>
      <Card
        title="Live Classrooms & Sessions"
        subtitle="Join scheduled live classrooms 10 minutes before start, manage session notes, or submit safety reports."
        action={
          <div className="flex flex-wrap items-center gap-2">
            {pendingReviews.length > 0 && (
              <Badge tone="champagne">
                <Star className="h-3 w-3 fill-terracotta text-terracotta" aria-hidden="true" />
                {pendingReviews.length} Pending Review(s)
              </Badge>
            )}
            <Button type="button" variant="ghost" size="sm" onClick={() => void loadSessions()}>
              <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
              Refresh
            </Button>
          </div>
        }
      >
        <div className="flex flex-wrap gap-1.5">
          {(
            [
              { id: 'ALL', label: 'All Sessions' },
              { id: 'ACTIVE', label: 'Live & Upcoming' },
              { id: 'AWAITING', label: 'Awaiting Confirmation' },
              { id: 'COMPLETED', label: 'Completed' },
              { id: 'ISSUES', label: 'Disputed / Missed' },
            ] as const
          ).map((filter) => (
            <button
              key={filter.id}
              type="button"
              onClick={() => setTab(filter.id)}
              className={`rounded-full border px-3 py-1 text-xs font-medium transition ${
                tab === filter.id
                  ? 'border-terracotta bg-terracotta text-white shadow-frost-sm'
                  : 'border-mist/30 bg-white/80 text-navy-700 hover:border-terracotta/50 dark:border-mist/20 dark:bg-dusk-900 dark:text-frost'
              }`}
            >
              {filter.label}
            </button>
          ))}
        </div>
      </Card>

      {error && (
        <Alert tone="error" title="Unable to load sessions">
          {error}
        </Alert>
      )}

      {!loading && pendingReviews.length > 0 && (
        <PendingReviewsSection
          items={pendingReviews}
          onRateItem={(item) => setReviewTarget(item)}
        />
      )}

      {loading ? (
        <div className="space-y-4">
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : filteredSessions.length === 0 ? (
        <Card>
          <EmptyState
            variant="calendar"
            title="No sessions in this view yet"
            description="Confirmed bookings automatically create live classrooms here."
            action={
              <Link to="/schedule">
                <Button size="sm" variant="secondary">
                  Open Schedule
                </Button>
              </Link>
            }
          />
        </Card>
      ) : (
        <div className="grid grid-cols-1 gap-4">
          {filteredSessions.map((session) => {
            const isTeacher = user?.id === session.teacherId;
            const peerId = isTeacher ? session.learnerId : session.teacherId;
            const peerName = isTeacher
              ? (session.learnerName ?? 'Participant')
              : session.teacherName;
            const canJoin =
              !session.safetyFlagged &&
              (session.status === 'SCHEDULED' ||
                session.status === 'LIVE' ||
                session.status === 'AWAITING_CONFIRMATION');

            return (
              <Card key={session.id}>
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div className="space-y-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone={SESSION_STATUS_TONE[session.status]}>{session.status}</Badge>
                      <Badge tone="frost">{session.sessionMode}</Badge>
                      <Badge tone={isTeacher ? 'champagne' : 'brand'}>
                        {isTeacher ? 'Teaching' : 'Learning'}
                      </Badge>
                      {session.safetyFlagged && (
                        <Badge tone="danger">
                          <ShieldAlert className="h-3 w-3" aria-hidden="true" />
                          Safety Flagged
                        </Badge>
                      )}
                      {pendingSessionIds.has(session.id) && (
                        <Badge tone="champagne">Review Pending</Badge>
                      )}
                    </div>

                    <h3 className="font-display text-lg font-bold text-navy-900 dark:text-white">
                      Session #{session.id} ·{' '}
                      <span className="font-mono text-sm font-medium text-mist-dark dark:text-mist-light">
                        {session.roomName}
                      </span>
                    </h3>

                    <div className="flex flex-wrap items-center gap-4 text-xs text-mist-dark dark:text-mist-light">
                      <span className="inline-flex items-center gap-1.5 font-mono font-semibold text-navy-900 dark:text-champagne">
                        <Clock className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                        {formatIstDateTime(session.scheduledStart)} →{' '}
                        {formatIstDateTime(session.scheduledEnd)} IST
                      </span>
                      {peerId && (
                        <span>
                          With{' '}
                          <Link
                            to={`/u/${peerId}`}
                            className="font-semibold text-navy-800 hover:underline dark:text-frost"
                          >
                            {peerName}
                          </Link>
                        </span>
                      )}
                      <span className="font-mono">
                        Overlap: {session.effectiveMinutes} min
                      </span>
                    </div>

                    {session.agenda && (
                      <p className="rounded-xl border border-mist/25 bg-frost/25 px-3 py-2 text-xs text-navy-800 dark:bg-dusk-950/50 dark:text-frost">
                        <strong>Agenda:</strong> {session.agenda}
                      </p>
                    )}
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <Link to={`/sessions/${session.id}`}>
                      <Button type="button" size="sm" variant={canJoin ? 'primary' : 'secondary'}>
                        <Video className="h-3.5 w-3.5" aria-hidden="true" />
                        {canJoin ? 'Enter Classroom' : 'View Session Room'}
                      </Button>
                    </Link>
                    {pendingSessionIds.has(session.id) && (
                      <Button
                        type="button"
                        size="sm"
                        variant="champagne"
                        onClick={() => {
                          const match = pendingReviews.find((p) => p.sessionId === session.id);
                          if (match) {
                            setReviewTarget(match);
                          }
                        }}
                      >
                        <Star className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                        Rate Session
                      </Button>
                    )}
                    <Button
                      type="button"
                      size="sm"
                      variant="danger"
                      onClick={() => setSafetyTarget(session)}
                    >
                      <ShieldAlert className="h-3.5 w-3.5" aria-hidden="true" />
                      Report Misconduct
                    </Button>
                  </div>
                </div>
              </Card>
            );
          })}
        </div>
      )}

      {safetyTarget && (
        <SafetyReportModal
          open={Boolean(safetyTarget)}
          onClose={() => setSafetyTarget(null)}
          sessionId={safetyTarget.id}
          reportedUserId={
            user?.id === safetyTarget.teacherId
              ? (safetyTarget.learnerId ?? undefined)
              : safetyTarget.teacherId
          }
          peerName={
            user?.id === safetyTarget.teacherId
              ? (safetyTarget.learnerName ?? undefined)
              : safetyTarget.teacherName
          }
          onReported={() => void loadSessions()}
        />
      )}

      {reviewTarget && (
        <ReviewModal
          open={Boolean(reviewTarget)}
          onClose={() => setReviewTarget(null)}
          sessionId={reviewTarget.sessionId}
          peerName={reviewTarget.revieweeName}
          roleLabel={reviewTarget.roleOfReviewee}
          onSubmitted={() => void loadSessions()}
        />
      )}
    </PortalShell>
  );
};
