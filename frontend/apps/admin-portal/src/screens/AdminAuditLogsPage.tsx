import React, { useCallback, useEffect, useState } from 'react';
import { EduChainApiError, type AuditLogDto } from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Skeleton,
} from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import { AdminShell } from '../components/AdminShell';

export const AdminAuditLogsPage: React.FC = () => {
  const { adminApi } = useAuth();

  const [logs, setLogs] = useState<AuditLogDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [actorId, setActorId] = useState('');
  const [action, setAction] = useState('');
  const [entityType, setEntityType] = useState('');

  const loadLogs = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const items = await adminApi.listAuditLogs({
        actorId: actorId.trim() ? Number(actorId.trim()) : undefined,
        action: action.trim() || undefined,
        entityType: entityType.trim() || undefined,
      });
      setLogs(items);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [adminApi, actorId, action, entityType]);

  useEffect(() => {
    void loadLogs();
  }, [loadLogs]);

  return (
    <AdminShell title="Immutable Audit Logs">
      <div className="space-y-6">
        <Card
          title="Audit Trail Filters"
          subtitle="Every safety escalation, suspension, mentor approval, and announcement is permanently logged."
        >
          <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
            <Input
              label="Actor User ID"
              value={actorId}
              onChange={(e) => setActorId(e.target.value)}
              placeholder="e.g., 1"
            />
            <Input
              label="Action"
              value={action}
              onChange={(e) => setAction(e.target.value)}
              placeholder="e.g., MODERATION_SUSPEND_7D"
            />
            <Input
              label="Entity Type"
              value={entityType}
              onChange={(e) => setEntityType(e.target.value)}
              placeholder="e.g., Report, MentorApplication"
            />
            <div className="flex items-end">
              <Button variant="secondary" size="sm" onClick={() => void loadLogs()}>
                Apply Filters
              </Button>
            </div>
          </div>
        </Card>

        {error && <Alert tone="error">{error}</Alert>}

        {loading ? (
          <Card>
            <Skeleton className="h-24 w-full" />
          </Card>
        ) : logs.length === 0 ? (
          <EmptyState
            title="No audit records found"
            description="Adjust your actor, action, or entity type filters to inspect historical entries."
          />
        ) : (
          <div className="space-y-3">
            {logs.map((entry) => (
              <Card key={entry.id}>
                <div className="space-y-1.5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone="brand">{entry.action}</Badge>
                      <Badge tone="neutral">
                        {entry.entityType} #{entry.entityId}
                      </Badge>
                    </div>
                    <span className="text-xs text-mist-dark dark:text-mist-light">
                      Actor #{entry.actorId} · {formatIstDateTime(entry.createdAt)}
                    </span>
                  </div>
                  {entry.detailsJson && (
                    <pre className="max-h-28 overflow-auto rounded-lg bg-navy-950/90 p-2.5 font-mono text-[11px] text-frost">
                      {entry.detailsJson}
                    </pre>
                  )}
                </div>
              </Card>
            ))}
          </div>
        )}
      </div>
    </AdminShell>
  );
};
