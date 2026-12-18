import React, { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '@educhain/auth-lib';
import {
  EduChainApiError,
  type ActionItemStatus,
  type MentorNoteVisibility,
  type MentorshipRequestDto,
  type MentorshipSummaryDto,
  type MentorshipWorkspaceDto,
  type NoteType,
} from '@educhain/api-client';
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  Select,
  Skeleton,
  Textarea,
  useToast,
} from '@educhain/ui';
import {
  CheckCircle2,
  ClipboardList,
  FileText,
  Flag,
  MessageSquareHeart,
  Plus,
  Target,
} from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface MentorshipsWorkspacePageProps {
  portalName: string;
}

const MOCK_INTERVIEW_TEMPLATE = [
  'Mock Interview Rubric:',
  '- Problem Solving & Algorithms: /5',
  '- Code Quality & Edge Cases: /5',
  '- System / Architecture Thinking: /5',
  '- Communication & Clarity: /5',
  '- Next Focus Areas:',
].join('\n');

export const MentorshipsWorkspacePage: React.FC<MentorshipsWorkspacePageProps> = ({
  portalName,
}) => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { mentorshipApi, user } = useAuth();
  const { toast } = useToast();

  const [mentorships, setMentorships] = useState<MentorshipSummaryDto[]>([]);
  const [incomingRequests, setIncomingRequests] = useState<MentorshipRequestDto[]>([]);
  const [outgoingRequests, setOutgoingRequests] = useState<MentorshipRequestDto[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(id ? Number(id) : null);
  const [workspace, setWorkspace] = useState<MentorshipWorkspaceDto | null>(null);

  const [loadingList, setLoadingList] = useState(true);
  const [loadingWorkspace, setLoadingWorkspace] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Forms inside workspace
  const [goalTitle, setGoalTitle] = useState('');
  const [goalDescription, setGoalDescription] = useState('');
  const [milestoneInputs, setMilestoneInputs] = useState<Record<number, string>>({});

  const [weekNo, setWeekNo] = useState('1');
  const [mood, setMood] = useState('4');
  const [progressText, setProgressText] = useState('');
  const [blockers, setBlockers] = useState('');
  const [mentorFeedback, setMentorFeedback] = useState('');

  const [actionTitle, setActionTitle] = useState('');
  const [actionDueDate, setActionDueDate] = useState('');

  const [noteContent, setNoteContent] = useState('');
  const [noteType, setNoteType] = useState<NoteType>('GENERAL');
  const [noteVisibility, setNoteVisibility] = useState<MentorNoteVisibility>('SHARED');

  const [completeOpen, setCompleteOpen] = useState(false);
  const [outcomeSummary, setOutcomeSummary] = useState('');
  const [submittingComplete, setSubmittingComplete] = useState(false);

  const loadOverview = useCallback(async () => {
    setLoadingList(true);
    setError(null);
    try {
      const [myMentorships, outgoing, incoming] = await Promise.all([
        mentorshipApi.listMyMentorships(),
        mentorshipApi.listOutgoingRequests(),
        mentorshipApi.listIncomingRequests().catch(() => [] as MentorshipRequestDto[]),
      ]);
      setMentorships(myMentorships);
      setOutgoingRequests(outgoing);
      setIncomingRequests(incoming);

      if (id) {
        setSelectedId(Number(id));
      } else if (myMentorships.length > 0) {
        setSelectedId((prev) => prev ?? myMentorships[0].id);
      }
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoadingList(false);
    }
  }, [mentorshipApi, id]);

  const loadWorkspace = useCallback(
    async (mentorshipId: number) => {
      setLoadingWorkspace(true);
      try {
        const data = await mentorshipApi.getWorkspace(mentorshipId);
        setWorkspace(data);
        setWeekNo(String(data.checkIns.length + 1));
      } catch (err) {
        toast({
          tone: 'error',
          title: 'Failed to load workspace',
          description: EduChainApiError.fromAxiosError(err).message,
        });
      } finally {
        setLoadingWorkspace(false);
      }
    },
    [mentorshipApi, toast],
  );

  useEffect(() => {
    void loadOverview();
  }, [loadOverview]);

  useEffect(() => {
    if (selectedId) {
      void loadWorkspace(selectedId);
    } else {
      setWorkspace(null);
    }
  }, [selectedId, loadWorkspace]);

  const handleSelectMentorship = (mentorshipId: number) => {
    setSelectedId(mentorshipId);
    navigate(`/mentorships/${mentorshipId}`);
  };

  const handleAcceptRequest = async (reqId: number) => {
    try {
      const created = await mentorshipApi.acceptRequest(reqId);
      toast({ tone: 'success', title: 'Mentorship started' });
      await loadOverview();
      handleSelectMentorship(created.id);
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Could not accept request',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  const handleDeclineRequest = async (reqId: number) => {
    try {
      await mentorshipApi.declineRequest(reqId, 'Capacity currently focused on existing mentees.');
      toast({ tone: 'info', title: 'Request declined' });
      await loadOverview();
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Could not decline request',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  const handleAddGoal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !goalTitle.trim()) return;
    try {
      await mentorshipApi.addGoal(workspace.mentorship.id, {
        title: goalTitle.trim(),
        description: goalDescription.trim() || undefined,
      });
      setGoalTitle('');
      setGoalDescription('');
      toast({ tone: 'success', title: 'Goal added' });
      await loadWorkspace(workspace.mentorship.id);
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to add goal',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  const handleAddMilestone = async (goalId: number) => {
    if (!workspace) return;
    const title = (milestoneInputs[goalId] ?? '').trim();
    if (!title) return;
    try {
      await mentorshipApi.addMilestone(workspace.mentorship.id, { goalId, title });
      setMilestoneInputs((prev) => ({ ...prev, [goalId]: '' }));
      await loadWorkspace(workspace.mentorship.id);
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to add milestone',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  const handleCompleteMilestone = async (milestoneId: number) => {
    if (!workspace) return;
    try {
      await mentorshipApi.completeMilestone(milestoneId);
      await loadWorkspace(workspace.mentorship.id);
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Could not complete milestone',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  const handleAddCheckIn = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !progressText.trim()) return;
    try {
      await mentorshipApi.addCheckIn(workspace.mentorship.id, {
        weekNo: Number(weekNo) || 1,
        mood: Number(mood) || 4,
        progressText: progressText.trim(),
        blockers: blockers.trim() || undefined,
        mentorFeedback: mentorFeedback.trim() || undefined,
      });
      setProgressText('');
      setBlockers('');
      setMentorFeedback('');
      toast({ tone: 'success', title: 'Weekly check-in logged' });
      await loadWorkspace(workspace.mentorship.id);
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to log check-in',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  const handleAddActionItem = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !actionTitle.trim()) return;
    try {
      await mentorshipApi.addActionItem(workspace.mentorship.id, {
        title: actionTitle.trim(),
        assignedTo: workspace.mentorship.menteeId,
        dueDate: actionDueDate || undefined,
      });
      setActionTitle('');
      setActionDueDate('');
      toast({ tone: 'success', title: 'Action item added' });
      await loadWorkspace(workspace.mentorship.id);
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to add action item',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  const handleToggleActionItem = async (itemId: number, currentStatus: ActionItemStatus) => {
    if (!workspace) return;
    const nextStatus: ActionItemStatus = currentStatus === 'DONE' ? 'OPEN' : 'DONE';
    try {
      await mentorshipApi.updateActionItemStatus(itemId, nextStatus);
      await loadWorkspace(workspace.mentorship.id);
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to update action item',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  const handleAddNote = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !noteContent.trim()) return;
    try {
      await mentorshipApi.addNote(workspace.mentorship.id, {
        content: noteContent.trim(),
        noteType,
        visibility: noteVisibility,
      });
      setNoteContent('');
      toast({ tone: 'success', title: 'Note saved' });
      await loadWorkspace(workspace.mentorship.id);
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to save note',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  const handleCompleteMentorship = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!workspace || !outcomeSummary.trim()) return;
    setSubmittingComplete(true);
    try {
      await mentorshipApi.completeMentorship(workspace.mentorship.id, outcomeSummary.trim());
      setCompleteOpen(false);
      setOutcomeSummary('');
      toast({ tone: 'success', title: 'Mentorship marked completed' });
      await loadOverview();
      await loadWorkspace(workspace.mentorship.id);
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Could not complete mentorship',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    } finally {
      setSubmittingComplete(false);
    }
  };

  const isMentorParticipant = workspace && user?.id === workspace.mentorship.mentorId;

  return (
    <PortalShell portalName={portalName}>
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-50">
              1:1 Mentorship Workspace
            </h1>
            <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
              Track goals, weekly check-ins, action items, and mock interview rubrics with your mentor or mentees.
            </p>
          </div>
          <Link to="/mentors">
            <Button variant="secondary" size="sm">
              Browse Mentors
            </Button>
          </Link>
        </div>

        {error && <Alert tone="error">{error}</Alert>}

        {(incomingRequests.length > 0 || outgoingRequests.length > 0) && (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            {incomingRequests.length > 0 && (
              <Card className="space-y-3 p-4">
                <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                  Incoming Mentorship Requests
                </h2>
                {incomingRequests.map((req) => (
                  <div
                    key={req.id}
                    className="flex flex-wrap items-start justify-between gap-3 rounded-lg border border-slate-200 p-3 dark:border-slate-700"
                  >
                    <div className="space-y-1">
                      <div className="flex items-center gap-2">
                        <span className="font-medium text-slate-900 dark:text-slate-100">
                          {req.menteeName}
                        </span>
                        <Badge tone={req.status === 'PENDING' ? 'warning' : 'neutral'}>
                          {req.status}
                        </Badge>
                      </div>
                      <p className="text-sm font-medium text-slate-700 dark:text-slate-200">
                        {req.goalTitle}
                      </p>
                      <p className="text-xs text-slate-500 dark:text-slate-400">
                        {req.goalDescription}
                      </p>
                    </div>
                    {req.status === 'PENDING' && (
                      <div className="flex gap-2">
                        <Button size="sm" onClick={() => handleAcceptRequest(req.id)}>
                          Accept
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => handleDeclineRequest(req.id)}
                        >
                          Decline
                        </Button>
                      </div>
                    )}
                  </div>
                ))}
              </Card>
            )}

            {outgoingRequests.length > 0 && (
              <Card className="space-y-3 p-4">
                <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                  My Outgoing Requests
                </h2>
                {outgoingRequests.map((req) => (
                  <div
                    key={req.id}
                    className="flex items-start justify-between gap-3 rounded-lg border border-slate-200 p-3 dark:border-slate-700"
                  >
                    <div className="space-y-1">
                      <div className="flex items-center gap-2">
                        <span className="font-medium text-slate-900 dark:text-slate-100">
                          {req.mentorName}
                        </span>
                        <Badge
                          tone={
                            req.status === 'ACCEPTED'
                              ? 'success'
                              : req.status === 'DECLINED'
                                ? 'danger'
                                : 'warning'
                          }
                        >
                          {req.status}
                        </Badge>
                      </div>
                      <p className="text-sm text-slate-700 dark:text-slate-200">{req.goalTitle}</p>
                    </div>
                  </div>
                ))}
              </Card>
            )}
          </div>
        )}

        {loadingList ? (
          <Card className="p-6">
            <Skeleton className="h-8 w-64" />
          </Card>
        ) : mentorships.length === 0 ? (
          <EmptyState
            title="No active mentorships yet"
            description="Request a mentor from the Mentor Directory or accept an incoming mentee request to launch your 1:1 workspace."
            action={
              <Link to="/mentors">
                <Button size="sm">Explore Mentors</Button>
              </Link>
            }
          />
        ) : (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <div className="space-y-2 lg:col-span-3">
              <h2 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                Your Mentorships
              </h2>
              {mentorships.map((m) => (
                <button
                  key={m.id}
                  type="button"
                  onClick={() => handleSelectMentorship(m.id)}
                  className={`w-full rounded-xl border p-3 text-left transition ${
                    selectedId === m.id
                      ? 'border-indigo-500 bg-indigo-50/70 dark:border-indigo-400 dark:bg-indigo-950/30'
                      : 'border-slate-200 bg-white hover:bg-slate-50 dark:border-slate-800 dark:bg-slate-900 dark:hover:bg-slate-800/60'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-sm font-semibold text-slate-900 dark:text-slate-100">
                      {user?.id === m.mentorId ? m.menteeName : m.mentorName}
                    </span>
                    <Badge tone={m.status === 'ACTIVE' ? 'success' : 'neutral'}>{m.status}</Badge>
                  </div>
                  <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                    {user?.id === m.mentorId ? 'Mentee' : 'Mentor'}
                  </p>
                </button>
              ))}
            </div>

            <div className="space-y-6 lg:col-span-9">
              {loadingWorkspace || !workspace ? (
                <Card className="space-y-3 p-6">
                  <Skeleton className="h-6 w-1/2" />
                  <Skeleton className="h-24 w-full" />
                </Card>
              ) : (
                <>
                  <Card className="flex flex-wrap items-center justify-between gap-4 p-5">
                    <div>
                      <div className="flex items-center gap-2">
                        <h2 className="text-xl font-semibold text-slate-900 dark:text-slate-50">
                          {workspace.mentorship.mentorName} ↔ {workspace.mentorship.menteeName}
                        </h2>
                        <Badge
                          tone={workspace.mentorship.status === 'ACTIVE' ? 'success' : 'neutral'}
                        >
                          {workspace.mentorship.status}
                        </Badge>
                      </div>
                      {workspace.mentorship.outcomeSummary && (
                        <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
                          Outcome: {workspace.mentorship.outcomeSummary}
                        </p>
                      )}
                    </div>
                    {isMentorParticipant && workspace.mentorship.status === 'ACTIVE' && (
                      <Button size="sm" variant="secondary" onClick={() => setCompleteOpen(true)}>
                        <Flag className="mr-1.5 h-4 w-4" />
                        Complete Mentorship
                      </Button>
                    )}
                  </Card>

                  {/* Goals & Milestones */}
                  <Card className="space-y-4 p-5">
                    <div className="flex items-center gap-2">
                      <Target className="h-5 w-5 text-indigo-500" />
                      <h3 className="text-lg font-semibold text-slate-900 dark:text-slate-50">
                        Goals & Milestones
                      </h3>
                    </div>

                    <div className="space-y-4">
                      {workspace.goals.map((goal) => (
                        <div
                          key={goal.id}
                          className="space-y-3 rounded-lg border border-slate-200 p-4 dark:border-slate-700"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <div>
                              <h4 className="font-semibold text-slate-900 dark:text-slate-100">
                                {goal.title}
                              </h4>
                              {goal.description && (
                                <p className="text-xs text-slate-500 dark:text-slate-400">
                                  {goal.description}
                                </p>
                              )}
                            </div>
                            <Badge tone="brand">{goal.status}</Badge>
                          </div>

                          <div className="space-y-2">
                            {goal.milestones.map((m) => (
                              <div
                                key={m.id}
                                className="flex items-center justify-between rounded-md bg-slate-50 px-3 py-2 text-sm dark:bg-slate-800/60"
                              >
                                <span
                                  className={
                                    m.completedAt ? 'line-through text-slate-400' : 'text-slate-800 dark:text-slate-100'
                                  }
                                >
                                  {m.title}
                                </span>
                                {m.completedAt ? (
                                  <Badge tone="success">Completed</Badge>
                                ) : (
                                  <Button
                                    size="sm"
                                    variant="ghost"
                                    onClick={() => handleCompleteMilestone(m.id)}
                                  >
                                    <CheckCircle2 className="mr-1 h-4 w-4" />
                                    Mark Done
                                  </Button>
                                )}
                              </div>
                            ))}
                          </div>

                          <div className="flex items-end gap-2">
                            <Input
                              label="New Milestone"
                              placeholder="Add a milestone..."
                              value={milestoneInputs[goal.id] ?? ''}
                              onChange={(e) =>
                                setMilestoneInputs((prev) => ({
                                  ...prev,
                                  [goal.id]: e.target.value,
                                }))
                              }
                            />
                            <Button
                              size="sm"
                              variant="secondary"
                              aria-label={`Add milestone for ${goal.title}`}
                              onClick={() => handleAddMilestone(goal.id)}
                            >
                              <Plus className="h-4 w-4" />
                            </Button>
                          </div>
                        </div>
                      ))}
                    </div>

                    <form onSubmit={handleAddGoal} className="grid grid-cols-1 items-end gap-2 pt-2 md:grid-cols-3">
                      <Input
                        label="Goal Title"
                        placeholder="New goal title"
                        value={goalTitle}
                        onChange={(e) => setGoalTitle(e.target.value)}
                      />
                      <Input
                        label="Description"
                        placeholder="Short description (optional)"
                        value={goalDescription}
                        onChange={(e) => setGoalDescription(e.target.value)}
                      />
                      <Button type="submit" size="sm">
                        Add Goal
                      </Button>
                    </form>
                  </Card>

                  {/* Weekly Check-ins & Action Items */}
                  <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
                    <Card className="space-y-4 p-5">
                      <div className="flex items-center gap-2">
                        <MessageSquareHeart className="h-5 w-5 text-emerald-500" />
                        <h3 className="text-lg font-semibold text-slate-900 dark:text-slate-50">
                          Weekly Check-Ins
                        </h3>
                      </div>

                      <div className="space-y-3">
                        {workspace.checkIns.length === 0 ? (
                          <p className="text-sm text-slate-500">No check-ins logged yet.</p>
                        ) : (
                          workspace.checkIns.map((ci) => (
                            <div
                              key={ci.id}
                              className="rounded-lg border border-slate-200 p-3 text-sm dark:border-slate-700"
                            >
                              <div className="flex items-center justify-between">
                                <span className="font-semibold">Week {ci.weekNo}</span>
                                <Badge tone="brand">Mood {ci.mood}/5</Badge>
                              </div>
                              <p className="mt-1 text-slate-700 dark:text-slate-200">
                                {ci.progressText}
                              </p>
                              {ci.blockers && (
                                <p className="mt-1 text-xs text-amber-600 dark:text-amber-400">
                                  Blockers: {ci.blockers}
                                </p>
                              )}
                              {ci.mentorFeedback && (
                                <p className="mt-1 text-xs text-indigo-600 dark:text-indigo-300">
                                  Mentor feedback: {ci.mentorFeedback}
                                </p>
                              )}
                            </div>
                          ))
                        )}
                      </div>

                      <form onSubmit={handleAddCheckIn} className="space-y-2 border-t pt-3 dark:border-slate-800">
                        <div className="grid grid-cols-2 gap-2">
                          <Input
                            label="Week #"
                            type="number"
                            min={1}
                            value={weekNo}
                            onChange={(e) => setWeekNo(e.target.value)}
                          />
                          <Select
                            label="Mood (1-5)"
                            value={mood}
                            onChange={(e) => setMood(e.target.value)}
                            options={[
                              { value: '5', label: '5 - Thriving' },
                              { value: '4', label: '4 - Good' },
                              { value: '3', label: '3 - Steady' },
                              { value: '2', label: '2 - Struggling' },
                              { value: '1', label: '1 - Blocked' },
                            ]}
                          />
                        </div>
                        <Textarea
                          label="Progress"
                          placeholder="What progress did you make this week?"
                          value={progressText}
                          onChange={(e) => setProgressText(e.target.value)}
                          rows={2}
                          required
                        />
                        <Input
                          label="Blockers"
                          placeholder="Blockers (optional)"
                          value={blockers}
                          onChange={(e) => setBlockers(e.target.value)}
                        />
                        {isMentorParticipant && (
                          <Input
                            label="Mentor Feedback"
                            placeholder="Mentor feedback (optional)"
                            value={mentorFeedback}
                            onChange={(e) => setMentorFeedback(e.target.value)}
                          />
                        )}
                        <Button type="submit" size="sm">
                          Log Check-In
                        </Button>
                      </form>
                    </Card>

                    <Card className="space-y-4 p-5">
                      <div className="flex items-center gap-2">
                        <ClipboardList className="h-5 w-5 text-amber-500" />
                        <h3 className="text-lg font-semibold text-slate-900 dark:text-slate-50">
                          Action Items
                        </h3>
                      </div>

                      <div className="space-y-2">
                        {workspace.actionItems.length === 0 ? (
                          <p className="text-sm text-slate-500">No action items assigned yet.</p>
                        ) : (
                          workspace.actionItems.map((item) => (
                            <div
                              key={item.id}
                              className="flex items-center justify-between gap-2 rounded-lg border border-slate-200 px-3 py-2 text-sm dark:border-slate-700"
                            >
                              <span
                                className={
                                  item.status === 'DONE'
                                    ? 'line-through text-slate-400'
                                    : 'text-slate-800 dark:text-slate-100'
                                }
                              >
                                {item.title}
                              </span>
                              <Button
                                size="sm"
                                variant="ghost"
                                onClick={() => handleToggleActionItem(item.id, item.status)}
                              >
                                <Badge tone={item.status === 'DONE' ? 'success' : 'warning'}>
                                  {item.status}
                                </Badge>
                              </Button>
                            </div>
                          ))
                        )}
                      </div>

                      <form onSubmit={handleAddActionItem} className="space-y-2 border-t pt-3 dark:border-slate-800">
                        <Input
                          label="Action Item"
                          placeholder="Next concrete action item..."
                          value={actionTitle}
                          onChange={(e) => setActionTitle(e.target.value)}
                          required
                        />
                        <div className="flex items-end gap-2">
                          <Input
                            label="Due Date"
                            type="date"
                            value={actionDueDate}
                            onChange={(e) => setActionDueDate(e.target.value)}
                          />
                          <Button type="submit" size="sm">
                            Add Task
                          </Button>
                        </div>
                      </form>
                    </Card>
                  </div>

                  {/* Mentor Notes & Mock Interview Rubric */}
                  <Card className="space-y-4 p-5">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <FileText className="h-5 w-5 text-sky-500" />
                        <h3 className="text-lg font-semibold text-slate-900 dark:text-slate-50">
                          Mentor Notes & Mock Interview Rubrics
                        </h3>
                      </div>
                      <Button
                        type="button"
                        size="sm"
                        variant="secondary"
                        onClick={() => {
                          setNoteType('MOCK_INTERVIEW_RUBRIC');
                          setNoteContent(MOCK_INTERVIEW_TEMPLATE);
                        }}
                      >
                        Load Mock Interview Rubric
                      </Button>
                    </div>

                    <div className="space-y-2">
                      {workspace.notes.length === 0 ? (
                        <p className="text-sm text-slate-500">No mentorship notes yet.</p>
                      ) : (
                        workspace.notes.map((note) => (
                          <div
                            key={note.id}
                            className="rounded-lg border border-slate-200 p-3 text-sm dark:border-slate-700"
                          >
                            <div className="mb-1 flex items-center gap-2">
                              <Badge tone="brand">{note.noteType}</Badge>
                              <Badge tone={note.visibility === 'SHARED' ? 'success' : 'neutral'}>
                                {note.visibility}
                              </Badge>
                            </div>
                            <p className="whitespace-pre-wrap text-slate-700 dark:text-slate-200">
                              {note.content}
                            </p>
                          </div>
                        ))
                      )}
                    </div>

                    <form onSubmit={handleAddNote} className="space-y-2 border-t pt-3 dark:border-slate-800">
                      <div className="grid grid-cols-1 gap-2 md:grid-cols-2">
                        <Select
                          label="Note Type"
                          value={noteType}
                          onChange={(e) => setNoteType(e.target.value as NoteType)}
                          options={[
                            { value: 'GENERAL', label: 'General Note' },
                            { value: 'MOCK_INTERVIEW_RUBRIC', label: 'Mock Interview Rubric' },
                          ]}
                        />
                        <Select
                          label="Visibility"
                          value={noteVisibility}
                          onChange={(e) => setNoteVisibility(e.target.value as MentorNoteVisibility)}
                          options={[
                            { value: 'SHARED', label: 'Shared with Mentee' },
                            { value: 'MENTOR_PRIVATE', label: 'Mentor Private' },
                          ]}
                        />
                      </div>
                      <Textarea
                        label="Note Content"
                        placeholder="Write mentorship feedback or interview rubric notes..."
                        value={noteContent}
                        onChange={(e) => setNoteContent(e.target.value)}
                        rows={4}
                        required
                      />
                      <Button type="submit" size="sm">
                        Save Note
                      </Button>
                    </form>
                  </Card>
                </>
              )}
            </div>
          </div>
        )}
      </div>

      <Modal
        open={completeOpen}
        onClose={() => setCompleteOpen(false)}
        title="Complete Mentorship"
      >
        <form onSubmit={handleCompleteMentorship} className="space-y-4">
          <Textarea
            label="Outcome Summary"
            value={outcomeSummary}
            onChange={(e) => setOutcomeSummary(e.target.value)}
            placeholder="Summarize milestones achieved and outcomes for this mentorship..."
            rows={4}
            required
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="ghost" onClick={() => setCompleteOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={submittingComplete}>
              {submittingComplete ? 'Completing...' : 'Confirm Completion'}
            </Button>
          </div>
        </form>
      </Modal>
    </PortalShell>
  );
};
