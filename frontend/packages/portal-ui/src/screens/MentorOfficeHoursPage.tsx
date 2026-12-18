import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Calendar, Clock, Plus, Trash2, Users, Video } from 'lucide-react';
import {
  EduChainApiError,
  type OfficeHourBookingDto,
  type OfficeHourSlotDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { createOfficeHourSchema } from '@educhain/utils';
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
  useToast,
} from '@educhain/ui';

export interface MentorOfficeHoursPageProps {
  portalName?: string;
}

export const MentorOfficeHoursPage: React.FC<MentorOfficeHoursPageProps> = () => {
  const { mentorshipApi, user, portal } = useAuth();
  const { toast } = useToast();
  const navigate = useNavigate();

  const [slots, setSlots] = useState<OfficeHourSlotDto[]>([]);
  const [bookings, setBookings] = useState<OfficeHourBookingDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [weekday, setWeekday] = useState('FRIDAY');
  const [specificDate, setSpecificDate] = useState('');
  const [startTime, setStartTime] = useState('17:00');
  const [endTime, setEndTime] = useState('17:30');
  const [capacity, setCapacity] = useState(2);
  const [mode, setMode] = useState<'ONLINE' | 'CAMPUS' | 'HYBRID'>('ONLINE');
  const [topic, setTopic] = useState('');
  const [recurring, setRecurring] = useState(true);

  const [bookingSlot, setBookingSlot] = useState<OfficeHourSlotDto | null>(null);
  const [topicNote, setTopicNote] = useState('');
  const [bookingBusy, setBookingBusy] = useState(false);

  const isMentor = portal === 'mentor' && user?.roles?.includes('MENTOR');

  const loadData = async () => {
    setLoading(true);
    setError(null);
    try {
      const [slotList, myBookingList] = await Promise.all([
        mentorshipApi.listOfficeHours(),
        mentorshipApi.listMyOfficeHourBookings(),
      ]);
      setSlots(slotList);
      setBookings(myBookingList);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadData();
  }, []);

  const handleCreateSlot = async (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = createOfficeHourSchema.safeParse({
      weekday: weekday || undefined,
      specificDate: specificDate || undefined,
      startTime,
      endTime,
      capacity: Number(capacity),
      mode,
      topic,
      recurring,
    });
    if (!parsed.success) {
      toast({
        title: 'Check slot fields',
        description: parsed.error.issues[0]?.message ?? 'Invalid office hour slot',
        tone: 'error',
      });
      return;
    }

    setSaving(true);
    try {
      await mentorshipApi.createOfficeHour(parsed.data);
      toast({ title: 'Office hour slot added', tone: 'success' });
      setCreateOpen(false);
      setTopic('');
      await loadData();
    } catch (err) {
      toast({ title: 'Failed to create slot', description: EduChainApiError.fromAxiosError(err).message, tone: 'error' });
    } finally {
      setSaving(false);
    }
  };

  const handleDeleteSlot = async (slotId: number) => {
    try {
      await mentorshipApi.deleteOfficeHour(slotId);
      toast({ title: 'Office hour slot removed', tone: 'info' });
      await loadData();
    } catch (err) {
      toast({ title: 'Could not remove slot', description: EduChainApiError.fromAxiosError(err).message, tone: 'error' });
    }
  };

  const handleBookSlot = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!bookingSlot) return;
    setBookingBusy(true);
    try {
      await mentorshipApi.bookOfficeHour(bookingSlot.id, {
        bookingDate: bookingSlot.specificDate ?? undefined,
        topicNote: topicNote.trim() || undefined,
      });
      toast({
        title: 'Office hour booked!',
        description: `Zero-credit mentoring session reserved with ${bookingSlot.mentorName}.`,
        tone: 'success',
      });
      setBookingSlot(null);
      setTopicNote('');
      await loadData();
    } catch (err) {
      toast({ title: 'Booking failed', description: EduChainApiError.fromAxiosError(err).message, tone: 'error' });
    } finally {
      setBookingBusy(false);
    }
  };

  return (
    <PageTransition className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-navy dark:text-frost">
            Mentor Office Hours
          </h1>
          <p className="text-sm text-mist">
            Zero-credit drop-in mentoring slots for resume reviews, career guidance, and quick technical doubts.
          </p>
        </div>
        {isMentor && (
          <Button onClick={() => setCreateOpen(true)}>
            <Plus className="mr-2 h-4 w-4" />
            Add Office Hour Slot
          </Button>
        )}
      </div>

      {error && <Alert tone="error">{error}</Alert>}

      {loading ? (
        <div className="grid gap-4 md:grid-cols-2">
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-4 lg:col-span-2">
            <h2 className="font-display text-lg font-semibold text-navy dark:text-frost">
              Available Office Hour Slots
            </h2>
            {slots.length === 0 ? (
              <Card className="p-8 text-center text-sm text-mist">
                No office hour slots are currently published.
              </Card>
            ) : (
              <div className="grid gap-4 sm:grid-cols-2">
                {slots.map((slot) => {
                  const isOwner = user?.id === slot.mentorId;
                  const isFull = slot.bookedCount >= slot.capacity;

                  return (
                    <Card key={slot.id} className="flex flex-col justify-between gap-3 p-5">
                      <div className="space-y-2">
                        <div className="flex items-center justify-between gap-2">
                          <Badge tone="frost">{slot.mode}</Badge>
                          <Badge tone="champagne">Free • 0 Credits</Badge>
                        </div>
                        <h3 className="font-display text-base font-semibold text-navy dark:text-frost">
                          {slot.topic}
                        </h3>
                        <p className="text-xs font-medium text-mist">Mentor: {slot.mentorName}</p>
                        <div className="flex flex-wrap items-center gap-3 pt-1 text-xs text-mist">
                          <span className="inline-flex items-center gap-1">
                            <Calendar className="h-3.5 w-3.5 text-[#CB8B59]" />
                            {slot.specificDate || slot.weekday}
                          </span>
                          <span className="inline-flex items-center gap-1">
                            <Clock className="h-3.5 w-3.5" />
                            {slot.startTime.slice(0, 5)} – {slot.endTime.slice(0, 5)}
                          </span>
                          <span className="inline-flex items-center gap-1">
                            <Users className="h-3.5 w-3.5" />
                            {slot.bookedCount}/{slot.capacity}
                          </span>
                        </div>
                      </div>

                      {isOwner ? (
                        <Button
                          size="sm"
                          variant="secondary"
                          onClick={() => void handleDeleteSlot(slot.id)}
                        >
                          <Trash2 className="mr-1.5 h-3.5 w-3.5" />
                          Remove Slot
                        </Button>
                      ) : (
                        <Button
                          size="sm"
                          disabled={isFull}
                          onClick={() => setBookingSlot(slot)}
                        >
                          {isFull ? 'Slot Full' : 'Book Office Hour'}
                        </Button>
                      )}
                    </Card>
                  );
                })}
              </div>
            )}
          </div>

          <div className="space-y-4">
            <h2 className="font-display text-lg font-semibold text-navy dark:text-frost">
              My Booked Slots
            </h2>
            {bookings.length === 0 ? (
              <Card className="p-6 text-sm text-mist">
                You have not booked any mentor office hours yet.
              </Card>
            ) : (
              <div className="space-y-3">
                {bookings.map((b) => (
                  <Card key={b.id} className="space-y-2 p-4">
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-sm font-semibold text-navy dark:text-frost">
                        {b.mentorName}
                      </span>
                      <Badge tone="success">{b.status}</Badge>
                    </div>
                    <p className="text-xs text-mist">{b.bookingDate}</p>
                    {b.topicNote && <p className="text-xs text-navy/85 dark:text-frost/85">{b.topicNote}</p>}
                    {b.sessionId && (
                      <Button
                        size="sm"
                        className="w-full"
                        onClick={() => navigate(`/sessions/${b.sessionId}`)}
                      >
                        <Video className="mr-1.5 h-3.5 w-3.5" />
                        Open Session Room
                      </Button>
                    )}
                  </Card>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Create Office Hour Slot">
        <form onSubmit={handleCreateSlot} className="space-y-4">
          <Input
            label="Topic"
            placeholder="e.g. Resume & Backend Project Review"
            value={topic}
            onChange={(e) => setTopic(e.target.value)}
            required
          />
          <div className="grid gap-3 sm:grid-cols-2">
            <Select
              label="Weekday"
              value={weekday}
              onChange={(e) => setWeekday(e.target.value)}
              options={['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'].map((d) => ({
                value: d,
                label: d,
              }))}
            />
            <Input
              label="Specific Date (Optional)"
              type="date"
              value={specificDate}
              onChange={(e) => setSpecificDate(e.target.value)}
            />
          </div>
          <div className="grid gap-3 sm:grid-cols-3">
            <Input label="Start Time" type="time" value={startTime} onChange={(e) => setStartTime(e.target.value)} required />
            <Input label="End Time" type="time" value={endTime} onChange={(e) => setEndTime(e.target.value)} required />
            <Input
              label="Capacity"
              type="number"
              min={1}
              max={20}
              value={capacity}
              onChange={(e) => setCapacity(Number(e.target.value))}
              required
            />
          </div>
          <div className="grid gap-3 sm:grid-cols-2">
            <Select
              label="Mode"
              value={mode}
              onChange={(e) => setMode(e.target.value as 'ONLINE' | 'CAMPUS' | 'HYBRID')}
              options={[
                { value: 'ONLINE', label: 'Online' },
                { value: 'CAMPUS', label: 'On Campus' },
                { value: 'HYBRID', label: 'Hybrid' },
              ]}
            />
            <label className="flex items-center gap-2 pt-6 text-sm text-navy dark:text-frost">
              <input
                type="checkbox"
                checked={recurring}
                onChange={(e) => setRecurring(e.target.checked)}
              />
              Recurring weekly slot
            </label>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? 'Saving...' : 'Publish Slot'}
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(bookingSlot)}
        onClose={() => setBookingSlot(null)}
        title={bookingSlot ? `Book Office Hour with ${bookingSlot.mentorName}` : 'Book Office Hour'}
      >
        <form onSubmit={handleBookSlot} className="space-y-4">
          <Input
            label="What would you like to discuss?"
            placeholder="e.g. Resume feedback for internship applications"
            value={topicNote}
            onChange={(e) => setTopicNote(e.target.value)}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setBookingSlot(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={bookingBusy}>
              {bookingBusy ? 'Booking...' : 'Confirm Free Booking'}
            </Button>
          </div>
        </form>
      </Modal>
    </PageTransition>
  );
};
