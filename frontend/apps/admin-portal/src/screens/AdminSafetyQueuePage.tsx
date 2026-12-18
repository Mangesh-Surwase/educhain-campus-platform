import React, { useCallback, useEffect, useState } from 'react';
import {
  EduChainApiError,
  type AdminReportDto,
  type ModerationActionType,
  type ReportPriority,
  type ReportStatus,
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
import { formatIstDateTime, moderationActionSchema } from '@educhain/utils';
import { AdminShell } from '../components/AdminShell';

export const AdminSafetyQueuePage: React.FC = () => {
  const { adminApi } = useAuth();
  const { toast } = useToast();

  const [reports, setReports] = useState<AdminReportDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [priorityFilter, setPriorityFilter] = useState<string>('');
  const [statusFilter, setStatusFilter] = useState<string>('OPEN');

  const [activeReport, setActiveReport] = useState<AdminReportDto | null>(null);
  const [actionType, setActionType] = useState<ModerationActionType>('SUSPEND_7D');
  const [actionNote, setActionNote] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadReports = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await adminApi.listReports({
        priority: (priorityFilter || undefined) as ReportPriority | undefined,
        status: (statusFilter || undefined) as ReportStatus | undefined,
      });
      setReports(data);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [adminApi, priorityFilter, statusFilter]);

  useEffect(() => {
    void loadReports();
  }, [loadReports]);

  const handleOpenAction = (report: AdminReportDto) => {
    setActiveReport(report);
    setActionType(report.priority === 'URGENT' ? 'SUSPEND_7D' : 'WARN');
    setActionNote('');
  };

  const handleApplyAction = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeReport) return;

    const parsed = moderationActionSchema.safeParse({
      actionType,
      note: actionNote || undefined,
    });
    if (!parsed.success) {
      toast({
        tone: 'error',
        title: 'Invalid moderation input',
        description: parsed.error.issues[0]?.message ?? 'Check action fields.',
      });
      return;
    }

    setSubmitting(true);
    try {
      await adminApi.applyReportAction(activeReport.id, {
        actionType: parsed.data.actionType,
        note: parsed.data.note,
      });
      toast({
        tone: 'success',
        title: 'Moderation action recorded',
        description: `Report #${activeReport.id} updated with ${parsed.data.actionType}.`,
      });
      setActiveReport(null);
      await loadReports();
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to apply moderation action',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AdminShell title="Urgent Safety & Moderation Queue">
      <div className="space-y-6">
        <Card title="Queue Filters" subtitle="Urgent in-meeting harassment incidents are prioritized at the top.">
          <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
            <Select
              label="Priority"
              value={priorityFilter}
              onChange={(e) => setPriorityFilter(e.target.value)}
              options={[
                { value: '', label: 'All Priorities' },
                { value: 'URGENT', label: 'URGENT Only' },
                { value: 'NORMAL', label: 'NORMAL Only' },
              ]}
            />
            <Select
              label="Status"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              options={[
                { value: '', label: 'All Statuses' },
                { value: 'OPEN', label: 'Open' },
                { value: 'IN_REVIEW', label: 'In Review' },
                { value: 'RESOLVED', label: 'Resolved' },
                { value: 'DISMISSED', label: 'Dismissed' },
              ]}
            />
            <div className="flex items-end">
              <Button variant="secondary" size="sm" onClick={() => void loadReports()}>
                Refresh Queue
              </Button>
            </div>
          </div>
        </Card>

        {error && <Alert tone="error">{error}</Alert>}

        {loading ? (
          <Card>
            <Skeleton className="h-24 w-full" />
          </Card>
        ) : reports.length === 0 ? (
          <EmptyState
            title="No matching safety or moderation reports"
            description="All open urgent safety incidents and moderation tickets for the selected filter have been handled."
          />
        ) : (
          <div className="space-y-4">
            {reports.map((report) => (
              <Card key={report.id}>
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div className="space-y-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone={report.priority === 'URGENT' ? 'danger' : 'neutral'}>
                        {report.priority}
                      </Badge>
                      <Badge tone={report.status === 'OPEN' ? 'warning' : 'success'}>
                        {report.status}
                      </Badge>
                      <Badge tone="brand">{report.targetType}</Badge>
                      {report.category && <Badge tone="neutral">{report.category}</Badge>}
                      {report.severity && <Badge tone="danger">{report.severity}</Badge>}
                    </div>

                    <h3 className="text-base font-semibold text-navy-900 dark:text-frost">
                      Report #{report.id} · Target #{report.targetId}
                      {report.sessionId ? ` (Session #${report.sessionId})` : ''}
                    </h3>
                    <p className="text-sm text-navy-700 dark:text-frost/90">{report.reason}</p>

                    <p className="text-xs text-mist-dark dark:text-mist-light">
                      Reporter #{report.reporterId}
                      {report.reportedUserId ? ` · Reported User #${report.reportedUserId}` : ''} ·{' '}
                      {formatIstDateTime(report.createdAt)}
                    </p>

                    {report.incidentSnapshotJson && (
                      <pre className="max-h-36 overflow-auto rounded-xl bg-navy-950/90 p-3 font-mono text-[11px] text-frost">
                        {report.incidentSnapshotJson}
                      </pre>
                    )}

                    {report.resolutionNote && (
                      <p className="text-xs text-emerald-700 dark:text-emerald-300">
                        Resolution: {report.resolutionNote}
                      </p>
                    )}
                  </div>

                  {report.status === 'OPEN' || report.status === 'IN_REVIEW' ? (
                    <Button size="sm" onClick={() => handleOpenAction(report)}>
                      Take Action
                    </Button>
                  ) : null}
                </div>
              </Card>
            ))}
          </div>
        )}
      </div>

      <Modal
        open={Boolean(activeReport)}
        onClose={() => setActiveReport(null)}
        title={activeReport ? `Resolve Report #${activeReport.id}` : 'Moderation Action'}
      >
        <form onSubmit={handleApplyAction} className="space-y-4">
          <Select
            label="Moderation Action"
            value={actionType}
            onChange={(e) => setActionType(e.target.value as ModerationActionType)}
            options={[
              { value: 'WARN', label: 'Issue Formal Warning' },
              { value: 'HIDE_CONTENT', label: 'Hide Reported Content' },
              { value: 'SUSPEND_1D', label: 'Suspend Account (1 Day)' },
              { value: 'SUSPEND_7D', label: 'Suspend Account (7 Days)' },
              { value: 'SUSPEND_30D', label: 'Suspend Account (30 Days)' },
              { value: 'BAN', label: 'Permanent Ban' },
              { value: 'DISMISS', label: 'Dismiss Report' },
            ]}
          />
          <Textarea
            label="Resolution Note"
            value={actionNote}
            onChange={(e) => setActionNote(e.target.value)}
            placeholder="Document investigation findings and rationale for the audit log..."
            rows={4}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="ghost" onClick={() => setActiveReport(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={submitting}>
              {submitting ? 'Applying...' : 'Confirm Action'}
            </Button>
          </div>
        </form>
      </Modal>
    </AdminShell>
  );
};
