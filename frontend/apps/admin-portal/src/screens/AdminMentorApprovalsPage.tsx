import React, { useCallback, useEffect, useState } from 'react';
import {
  EduChainApiError,
  type MentorApplicationDto,
  type MentorApplicationStatus,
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
  Skeleton,
  Textarea,
  useToast,
} from '@educhain/ui';
import { formatIstDateTime, mentorDecisionSchema } from '@educhain/utils';
import { AdminShell } from '../components/AdminShell';

export const AdminMentorApprovalsPage: React.FC = () => {
  const { adminApi } = useAuth();
  const { toast } = useToast();

  const [applications, setApplications] = useState<MentorApplicationDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<string>('SUBMITTED');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [selectedApp, setSelectedApp] = useState<MentorApplicationDto | null>(null);
  const [decisionApproved, setDecisionApproved] = useState(true);
  const [reviewNote, setReviewNote] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadApplications = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const items = await adminApi.listMentorApplications(
        (statusFilter || undefined) as MentorApplicationStatus | undefined,
      );
      setApplications(items);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [adminApi, statusFilter]);

  useEffect(() => {
    void loadApplications();
  }, [loadApplications]);

  const openDecisionModal = (app: MentorApplicationDto, approved: boolean) => {
    setSelectedApp(app);
    setDecisionApproved(approved);
    setReviewNote('');
  };

  const handleSubmitDecision = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedApp) return;

    const parsed = mentorDecisionSchema.safeParse({
      approved: decisionApproved,
      reviewNote: reviewNote || undefined,
    });
    if (!parsed.success) {
      toast({
        tone: 'error',
        title: 'Invalid review note',
        description: parsed.error.issues[0]?.message ?? 'Check review note.',
      });
      return;
    }

    setSubmitting(true);
    try {
      await adminApi.decideMentorApplication(selectedApp.id, {
        approved: parsed.data.approved,
        reviewNote: parsed.data.reviewNote,
      });
      toast({
        tone: 'success',
        title: parsed.data.approved ? 'Mentor application approved' : 'Mentor application rejected',
        description: `${selectedApp.applicantName} has been updated.`,
      });
      setSelectedApp(null);
      await loadApplications();
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to submit decision',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AdminShell title="Mentor & Senior Approvals">
      <div className="space-y-6">
        <Card
          title="Filter Applications"
          subtitle="Approved applicants automatically receive the MENTOR role and appear in the campus Mentor Directory."
        >
          <div className="flex flex-wrap items-end gap-3">
            <div className="w-64">
              <Select
                label="Application Status"
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value)}
                options={[
                  { value: 'SUBMITTED', label: 'Pending Review (SUBMITTED)' },
                  { value: 'APPROVED', label: 'Approved' },
                  { value: 'REJECTED', label: 'Rejected' },
                  { value: '', label: 'All Applications' },
                ]}
              />
            </div>
            <Button variant="secondary" size="sm" onClick={() => void loadApplications()}>
              Refresh
            </Button>
          </div>
        </Card>

        {error && <Alert tone="error">{error}</Alert>}

        {loading ? (
          <Card>
            <Skeleton className="h-24 w-full" />
          </Card>
        ) : applications.length === 0 ? (
          <EmptyState
            title="No mentor applications in this queue"
            description="Switch the status filter or check back when seniors, alumni, or TAs submit new applications."
          />
        ) : (
          <div className="space-y-4">
            {applications.map((app) => (
              <Card key={app.id}>
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div className="space-y-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone="brand">{app.type}</Badge>
                      <Badge
                        tone={
                          app.status === 'APPROVED'
                            ? 'success'
                            : app.status === 'REJECTED'
                              ? 'danger'
                              : 'warning'
                        }
                      >
                        {app.status}
                      </Badge>
                    </div>
                    <h3 className="text-lg font-semibold text-navy-900 dark:text-frost">
                      {app.applicantName} · {app.yearOrDesignation}
                    </h3>
                    <div className="flex flex-wrap gap-1.5">
                      {app.expertiseAreas.map((area) => (
                        <Badge key={area} tone="neutral">
                          {area}
                        </Badge>
                      ))}
                    </div>
                    <p className="text-sm text-navy-700 dark:text-frost/90">
                      <strong>Achievements:</strong> {app.achievements}
                    </p>
                    <p className="text-sm text-navy-700 dark:text-frost/85">
                      <strong>Motivation:</strong> {app.motivation}
                    </p>
                    <p className="text-xs text-mist-dark dark:text-mist-light">
                      Submitted {formatIstDateTime(app.createdAt)}
                      {app.reviewNote ? ` · Review Note: ${app.reviewNote}` : ''}
                    </p>
                  </div>

                  {app.status === 'SUBMITTED' || app.status === 'UNDER_REVIEW' ? (
                    <div className="flex gap-2">
                      <Button size="sm" onClick={() => openDecisionModal(app, true)}>
                        Approve
                      </Button>
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => openDecisionModal(app, false)}
                      >
                        Reject
                      </Button>
                    </div>
                  ) : null}
                </div>
              </Card>
            ))}
          </div>
        )}
      </div>

      <Modal
        open={Boolean(selectedApp)}
        onClose={() => setSelectedApp(null)}
        title={
          selectedApp
            ? `${decisionApproved ? 'Approve' : 'Reject'} ${selectedApp.applicantName}`
            : 'Mentor Application Decision'
        }
      >
        <form onSubmit={handleSubmitDecision} className="space-y-4">
          <Textarea
            label="Review Note"
            value={reviewNote}
            onChange={(e) => setReviewNote(e.target.value)}
            placeholder={
              decisionApproved
                ? 'Verified placement/academic credentials.'
                : 'Explain what additional proof or experience is needed.'
            }
            rows={4}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="ghost" onClick={() => setSelectedApp(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={submitting}>
              {submitting ? 'Submitting...' : decisionApproved ? 'Confirm Approval' : 'Confirm Rejection'}
            </Button>
          </div>
        </form>
      </Modal>
    </AdminShell>
  );
};
