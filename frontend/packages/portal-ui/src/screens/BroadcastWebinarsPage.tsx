import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  CalendarClock,
  CheckCircle2,
  Plus,
  Radio,
  Search,
  Users,
  Video,
  XCircle,
} from 'lucide-react';
import {
  EduChainApiError,
  type BroadcastCategory,
  type BroadcastSessionDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { createBroadcastSchema } from '@educhain/utils';
import {
  Alert,
  Badge,
  Button,
  Card,
  Input,
  Modal,
  PageTransition,
  Select,
  SkeletonCard,
  StaggerGrid,
  StaggerItem,
  Textarea,
  useToast,
} from '@educhain/ui';

export interface BroadcastWebinarsPageProps {
  portalName?: string;
}

const CATEGORY_LABELS: Record<BroadcastCategory, string> = {
  PLACEMENT_EXPERIENCE: 'Placement Experience',
  TECH_TALK: 'Tech Talk',
  RESUME_CLINIC: 'Resume Clinic',
  WORKSHOP_QNA: 'Workshop & Q&A',
};

export const BroadcastWebinarsPage: React.FC<BroadcastWebinarsPageProps> = () => {
  const { mentorshipApi, user, portal } = useAuth();
  const { toast } = useToast();
  const navigate = useNavigate();

  const [broadcasts, setBroadcasts] = useState<BroadcastSessionDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [categoryFilter, setCategoryFilter] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  const [hostOpen, setHostOpen] = useState(false);
  const [creating, setCreating] = useState(false);
  const [title, setTitle] = useState('');
  const [topicCategory, setTopicCategory] = useState<BroadcastCategory>('PLACEMENT_EXPERIENCE');
  const [companyOrTag, setCompanyOrTag] = useState('');
  const [description, setDescription] = useState('');
  const [scheduledStart, setScheduledStart] = useState('');
  const [durationMinutes, setDurationMinutes] = useState(60);
  const [maxCapacity, setMaxCapacity] = useState(100);

  const [registerTarget, setRegisterTarget] = useState<BroadcastSessionDto | null>(null);
  const [questionPrompt, setQuestionPrompt] = useState('');
  const [registering, setRegistering] = useState(false);

  const isMentor = portal === 'mentor' && user?.roles?.includes('MENTOR');

  const loadBroadcasts = async () => {
    setLoading(true);
    setError(null);
    try {
      const items = await mentorshipApi.listBroadcasts({
        topicCategory: categoryFilter !== 'ALL' ? (categoryFilter as BroadcastCategory) : undefined,
        q: searchQuery.trim() || undefined,
      });
      setBroadcasts(items);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadBroadcasts();
  }, [categoryFilter]);

  const handleHostSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const isoStart = scheduledStart ? new Date(scheduledStart).toISOString() : '';
    const parsed = createBroadcastSchema.safeParse({
      title,
      topicCategory,
      companyOrTag,
      description,
      scheduledStart: isoStart,
      durationMinutes: Number(durationMinutes),
      maxCapacity: Number(maxCapacity),
    });
    if (!parsed.success) {
      toast({
        title: 'Check webinar details',
        description: parsed.error.issues[0]?.message ?? 'Invalid fields',
        tone: 'error',
      });
      return;
    }

    setCreating(true);
    try {
      await mentorshipApi.createBroadcast(parsed.data);
      toast({
        title: 'Webinar published!',
        description: 'Campus students can now register and join your live broadcast room.',
        tone: 'success',
      });
      setHostOpen(false);
      setTitle('');
      setCompanyOrTag('');
      setDescription('');
      setScheduledStart('');
      await loadBroadcasts();
    } catch (err) {
      toast({ title: 'Could not publish webinar', description: EduChainApiError.fromAxiosError(err).message, tone: 'error' });
    } finally {
      setCreating(false);
    }
  };

  const handleConfirmRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!registerTarget) return;
    setRegistering(true);
    try {
      await mentorshipApi.registerBroadcast(registerTarget.id, questionPrompt.trim() || undefined);
      toast({
        title: 'Seat reserved!',
        description: `You are registered for "${registerTarget.title}".`,
        tone: 'success',
      });
      setRegisterTarget(null);
      setQuestionPrompt('');
      await loadBroadcasts();
    } catch (err) {
      toast({ title: 'Registration failed', description: EduChainApiError.fromAxiosError(err).message, tone: 'error' });
    } finally {
      setRegistering(false);
    }
  };

  const handleUnregister = async (item: BroadcastSessionDto) => {
    try {
      await mentorshipApi.unregisterBroadcast(item.id);
      toast({ title: 'Registration cancelled', tone: 'info' });
      await loadBroadcasts();
    } catch (err) {
      toast({ title: 'Action failed', description: EduChainApiError.fromAxiosError(err).message, tone: 'error' });
    }
  };

  const handleCancelBroadcast = async (item: BroadcastSessionDto) => {
    try {
      await mentorshipApi.cancelBroadcast(item.id);
      toast({ title: 'Webinar cancelled', tone: 'info' });
      await loadBroadcasts();
    } catch (err) {
      toast({ title: 'Could not cancel webinar', description: EduChainApiError.fromAxiosError(err).message, tone: 'error' });
    }
  };

  return (
    <PageTransition className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4 rounded-3xl bg-gradient-to-br from-[#3D4E6D] via-[#2B3954] to-[#1B2436] p-6 text-white shadow-lg">
        <div className="space-y-1.5">
          <Badge tone="champagne" className="w-fit">
            <Radio className="mr-1.5 h-3.5 w-3.5" />
            1-to-Many Campus Broadcasts
          </Badge>
          <h1 className="font-display text-2xl font-bold tracking-tight sm:text-3xl">
            Senior Broadcast Webinars &amp; Placement Talks
          </h1>
          <p className="max-w-2xl text-sm text-[#D8E2F3]">
            Join live placement experience sessions, resume clinics, and technical Q&amp;As hosted by placed seniors and campus mentors.
          </p>
        </div>

        {isMentor && (
          <Button onClick={() => setHostOpen(true)}>
            <Plus className="mr-2 h-4 w-4" />
            Host Live Webinar
          </Button>
        )}
      </div>

      <Card className="flex flex-wrap items-center gap-3 p-4">
        <div className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-mist" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') void loadBroadcasts();
            }}
            placeholder="Search TCS Digital, DSA, System Design, Resume..."
            className="w-full rounded-xl border border-mist/30 bg-white/80 py-2 pl-9 pr-3 text-sm text-navy outline-none focus:border-[#CB8B59] dark:bg-navy-900/60 dark:text-frost"
          />
        </div>
        <div className="flex flex-wrap gap-2">
          {(['ALL', 'PLACEMENT_EXPERIENCE', 'TECH_TALK', 'RESUME_CLINIC', 'WORKSHOP_QNA'] as const).map((cat) => (
            <Button
              key={cat}
              size="sm"
              variant={categoryFilter === cat ? 'primary' : 'secondary'}
              onClick={() => setCategoryFilter(cat)}
            >
              {cat === 'ALL' ? 'All Topics' : CATEGORY_LABELS[cat]}
            </Button>
          ))}
        </div>
        <Button size="sm" variant="secondary" onClick={() => void loadBroadcasts()}>
          Search
        </Button>
      </Card>

      {error && <Alert tone="error">{error}</Alert>}

      {loading ? (
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          <SkeletonCard />
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : broadcasts.length === 0 ? (
        <Card className="p-10 text-center">
          <Radio className="mx-auto h-10 w-10 text-[#CB8B59]" />
          <h2 className="mt-3 font-display text-lg font-semibold text-navy dark:text-frost">
            No upcoming webinars match this filter
          </h2>
          <p className="mt-1 text-sm text-mist">
            {isMentor
              ? 'Publish a placement experience or tech talk to kick off live campus learning.'
              : 'Check back soon or clear your search filter to explore upcoming talks.'}
          </p>
        </Card>
      ) : (
        <StaggerGrid className="grid gap-5 md:grid-cols-2 lg:grid-cols-3">
          {broadcasts.map((item) => {
            const isHost = user?.id === item.hostId;
            const isFull = item.registeredCount >= item.maxCapacity;
            const isCancelled = item.status === 'CANCELLED';

            return (
              <StaggerItem key={item.id}>
                <Card className="flex h-full flex-col justify-between gap-4 p-5 transition hover:border-[#CB8B59]/50">
                  <div className="space-y-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <Badge tone="frost">{CATEGORY_LABELS[item.topicCategory]}</Badge>
                      {item.companyOrTag && <Badge tone="champagne">{item.companyOrTag}</Badge>}
                    </div>

                    <div>
                      <h3 className="font-display text-lg font-semibold text-navy dark:text-frost">
                        {item.title}
                      </h3>
                      <p className="mt-1 text-xs font-medium text-mist">Hosted by {item.hostName}</p>
                    </div>

                    <p className="line-clamp-3 text-sm text-navy/85 dark:text-frost/85">
                      {item.description}
                    </p>
                  </div>

                  <div className="space-y-3 border-t border-mist/20 pt-3">
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-mist">
                      <span className="inline-flex items-center gap-1.5">
                        <CalendarClock className="h-3.5 w-3.5 text-[#CB8B59]" />
                        {new Date(item.scheduledStart).toLocaleString('en-IN', {
                          day: 'numeric',
                          month: 'short',
                          hour: '2-digit',
                          minute: '2-digit',
                        })}{' '}
                        ({item.durationMinutes}m)
                      </span>
                      <span className="inline-flex items-center gap-1">
                        <Users className="h-3.5 w-3.5" />
                        {item.registeredCount}/{item.maxCapacity}
                      </span>
                    </div>

                    <div className="flex flex-wrap items-center gap-2">
                      {isCancelled ? (
                        <Badge tone="danger">Cancelled</Badge>
                      ) : isHost ? (
                        <>
                          {item.sessionId && (
                            <Button
                              size="sm"
                              className="flex-1"
                              onClick={() => navigate(`/sessions/${item.sessionId}`)}
                            >
                              <Video className="mr-1.5 h-3.5 w-3.5" />
                              Start Broadcast Room
                            </Button>
                          )}
                          <Button
                            size="sm"
                            variant="secondary"
                            onClick={() => void handleCancelBroadcast(item)}
                          >
                            <XCircle className="mr-1 h-3.5 w-3.5" />
                            Cancel
                          </Button>
                        </>
                      ) : item.registeredByMe ? (
                        <>
                          {item.sessionId && (
                            <Button
                              size="sm"
                              className="flex-1"
                              onClick={() => navigate(`/sessions/${item.sessionId}`)}
                            >
                              <Video className="mr-1.5 h-3.5 w-3.5" />
                              Join Live Broadcast
                            </Button>
                          )}
                          <Button
                            size="sm"
                            variant="secondary"
                            onClick={() => void handleUnregister(item)}
                          >
                            <CheckCircle2 className="mr-1 h-3.5 w-3.5 text-emerald-500" />
                            Leave
                          </Button>
                        </>
                      ) : (
                        <Button
                          size="sm"
                          className="w-full"
                          disabled={isFull}
                          onClick={() => setRegisterTarget(item)}
                        >
                          {isFull ? 'Webinar Full' : 'Reserve Seat'}
                        </Button>
                      )}
                    </div>
                  </div>
                </Card>
              </StaggerItem>
            );
          })}
        </StaggerGrid>
      )}

      <Modal open={hostOpen} onClose={() => setHostOpen(false)} title="Host a 1-to-Many Broadcast Webinar">
        <form onSubmit={handleHostSubmit} className="space-y-4">
          <Input
            label="Webinar Title"
            placeholder="e.g. How I Cracked TCS Digital & Live Q&A"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
          />
          <div className="grid gap-3 sm:grid-cols-2">
            <Select
              label="Category"
              value={topicCategory}
              onChange={(e) => setTopicCategory(e.target.value as BroadcastCategory)}
              options={Object.entries(CATEGORY_LABELS).map(([value, label]) => ({
                value,
                label,
              }))}
            />
            <Input
              label="Company / Topic Tag"
              placeholder="e.g. TCS Digital"
              value={companyOrTag}
              onChange={(e) => setCompanyOrTag(e.target.value)}
            />
          </div>
          <Textarea
            label="Agenda & Takeaways"
            placeholder="Outline what students will learn and what questions you will answer live..."
            rows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            required
          />
          <div className="grid gap-3 sm:grid-cols-3">
            <Input
              label="Start Date & Time"
              type="datetime-local"
              value={scheduledStart}
              onChange={(e) => setScheduledStart(e.target.value)}
              required
            />
            <Input
              label="Duration (mins)"
              type="number"
              min={15}
              max={240}
              value={durationMinutes}
              onChange={(e) => setDurationMinutes(Number(e.target.value))}
              required
            />
            <Input
              label="Max Seats"
              type="number"
              min={5}
              max={500}
              value={maxCapacity}
              onChange={(e) => setMaxCapacity(Number(e.target.value))}
              required
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setHostOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={creating}>
              {creating ? 'Publishing...' : 'Publish Webinar'}
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(registerTarget)}
        onClose={() => setRegisterTarget(null)}
        title={registerTarget ? `Register: ${registerTarget.title}` : 'Register'}
      >
        <form onSubmit={handleConfirmRegister} className="space-y-4">
          <p className="text-sm text-mist">
            Reserve your seat for this free campus webinar. Optionally submit a question in advance for the speaker.
          </p>
          <Textarea
            label="Question for the Speaker (Optional)"
            placeholder="e.g. How did you prepare for the technical coding interview?"
            rows={3}
            value={questionPrompt}
            onChange={(e) => setQuestionPrompt(e.target.value)}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setRegisterTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={registering}>
              {registering ? 'Reserving...' : 'Confirm Registration'}
            </Button>
          </div>
        </form>
      </Modal>
    </PageTransition>
  );
};
