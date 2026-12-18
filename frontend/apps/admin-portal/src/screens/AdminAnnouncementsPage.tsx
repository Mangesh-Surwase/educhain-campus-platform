import React, { useCallback, useEffect, useState } from 'react';
import {
  EduChainApiError,
  type AnnouncementDto,
  type AnnouncementPortal,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Select,
  Skeleton,
  Textarea,
  useToast,
} from '@educhain/ui';
import { createAnnouncementSchema, formatIstDateTime } from '@educhain/utils';
import { AdminShell } from '../components/AdminShell';

export const AdminAnnouncementsPage: React.FC = () => {
  const { adminApi } = useAuth();
  const { toast } = useToast();

  const [announcements, setAnnouncements] = useState<AnnouncementDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [title, setTitle] = useState('');
  const [message, setMessage] = useState('');
  const [targetPortal, setTargetPortal] = useState<AnnouncementPortal>('ALL');
  const [submitting, setSubmitting] = useState(false);

  const loadAnnouncements = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setAnnouncements(await adminApi.listAnnouncements());
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [adminApi]);

  useEffect(() => {
    void loadAnnouncements();
  }, [loadAnnouncements]);

  const handlePublish = async (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = createAnnouncementSchema.safeParse({
      title,
      message,
      targetPortal,
    });
    if (!parsed.success) {
      toast({
        tone: 'error',
        title: 'Invalid announcement',
        description: parsed.error.issues[0]?.message ?? 'Check title and message.',
      });
      return;
    }

    setSubmitting(true);
    try {
      await adminApi.createAnnouncement(parsed.data);
      setTitle('');
      setMessage('');
      setTargetPortal('ALL');
      toast({
        tone: 'success',
        title: 'Announcement published',
        description: 'Broadcasted to target campus portals.',
      });
      await loadAnnouncements();
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to publish announcement',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    } finally {
      setSubmitting(false);
    }
  };

  const handleDeactivate = async (id: number) => {
    try {
      await adminApi.deleteAnnouncement(id);
      toast({ tone: 'info', title: 'Announcement deactivated' });
      await loadAnnouncements();
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Could not deactivate announcement',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    }
  };

  return (
    <AdminShell title="Campus Announcements">
      <div className="space-y-6">
        <Card
          title="Publish Campus Announcement"
          subtitle="Broadcast important placement drives, safety advisories, or schedule updates."
        >
          <form onSubmit={handlePublish} className="space-y-4">
            <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
              <div className="md:col-span-2">
                <Input
                  label="Announcement Title"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="e.g., Placement Mock Interviews Open"
                  required
                />
              </div>
              <Select
                label="Target Audience"
                value={targetPortal}
                onChange={(e) => setTargetPortal(e.target.value as AnnouncementPortal)}
                options={[
                  { value: 'ALL', label: 'All Portals (Students & Mentors)' },
                  { value: 'STUDENT', label: 'Student Portal Only' },
                  { value: 'MENTOR', label: 'Mentor / Senior Portal Only' },
                ]}
              />
            </div>
            <Textarea
              label="Message"
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              placeholder="Write clear instructions or deadlines for students and mentors..."
              rows={3}
              required
            />
            <Button type="submit" disabled={submitting}>
              {submitting ? 'Publishing...' : 'Publish Announcement'}
            </Button>
          </form>
        </Card>

        {error && <Alert tone="error">{error}</Alert>}

        {loading ? (
          <Card>
            <Skeleton className="h-24 w-full" />
          </Card>
        ) : announcements.length === 0 ? (
          <EmptyState
            title="No active announcements"
            description="Published announcements will appear here and remain visible until deactivated."
          />
        ) : (
          <div className="space-y-4">
            {announcements.map((item) => (
              <Card key={item.id}>
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div className="space-y-1.5">
                    <div className="flex items-center gap-2">
                      <Badge tone="brand">{item.targetPortal}</Badge>
                      <Badge tone="success">ACTIVE</Badge>
                    </div>
                    <h3 className="text-base font-semibold text-navy-900 dark:text-frost">
                      {item.title}
                    </h3>
                    <p className="text-sm text-navy-700 dark:text-frost/90">{item.message}</p>
                    <p className="text-xs text-mist-dark dark:text-mist-light">
                      Published {formatIstDateTime(item.createdAt)} · Admin #{item.adminId}
                    </p>
                  </div>
                  <Button
                    size="sm"
                    variant="secondary"
                    onClick={() => void handleDeactivate(item.id)}
                  >
                    Deactivate
                  </Button>
                </div>
              </Card>
            ))}
          </div>
        )}
      </div>
    </AdminShell>
  );
};
