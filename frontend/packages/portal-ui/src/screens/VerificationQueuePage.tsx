import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type SkillLevel,
  type VerificationDecisionRequest,
  type VerificationRequestDto,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Badge, Button, Card, Select, Textarea } from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import { PortalShell } from '../components/PortalShell';

export interface VerificationQueuePageProps {
  portalName: string;
}

interface DecisionDraft {
  outcome: VerificationDecisionRequest['outcome'];
  level: SkillLevel;
  remarks: string;
}

export const VerificationQueuePage: React.FC<VerificationQueuePageProps> = ({ portalName }) => {
  const { skillApi } = useAuth();

  const [queue, setQueue] = useState<VerificationRequestDto[]>([]);
  const [drafts, setDrafts] = useState<Record<number, DecisionDraft>>({});
  const [loading, setLoading] = useState(true);
  const [submittingId, setSubmittingId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  const loadQueue = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const items = await skillApi.listVerificationQueue();
      setQueue(items);
      const initialDrafts: Record<number, DecisionDraft> = {};
      for (const item of items) {
        initialDrafts[item.id] = {
          outcome: 'VERIFIED',
          level: 'INTERMEDIATE',
          remarks: '',
        };
      }
      setDrafts(initialDrafts);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [skillApi]);

  useEffect(() => {
    void loadQueue();
  }, [loadQueue]);

  const updateDraft = (id: number, patch: Partial<DecisionDraft>) => {
    setDrafts((prev) => ({
      ...prev,
      [id]: {
        ...(prev[id] ?? { outcome: 'VERIFIED', level: 'INTERMEDIATE', remarks: '' }),
        ...patch,
      },
    }));
  };

  const handleSubmitDecision = async (req: VerificationRequestDto) => {
    const draft = drafts[req.id] ?? {
      outcome: 'VERIFIED',
      level: 'INTERMEDIATE',
      remarks: '',
    };
    setSubmittingId(req.id);
    setError(null);
    setStatusMessage(null);
    try {
      const decided = await skillApi.decideVerification(req.id, {
        outcome: draft.outcome,
        level: draft.outcome === 'VERIFIED' ? draft.level : undefined,
        remarks: draft.remarks.trim() || undefined,
      });
      setQueue((prev) => prev.filter((item) => item.id !== req.id));
      setStatusMessage(
        `Decision "${decided.status}" recorded for "${req.offerTitle}"${
          decided.level ? ` (${decided.level})` : ''
        }.`,
      );
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setSubmittingId(null);
    }
  };

  return (
    <PortalShell portalName={portalName}>
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Mentor Skill Verification Queue</h1>
        <p className="text-sm text-slate-600">
          Review student proofs and grant 12-month verified skill badges across campus listings.
        </p>
      </div>

      {statusMessage && <Alert tone="success">{statusMessage}</Alert>}
      {error && <Alert tone="error">{error}</Alert>}

      {loading ? (
        <Card>
          <p className="text-sm text-slate-600">Loading verification queue...</p>
        </Card>
      ) : queue.length === 0 ? (
        <Card title="Queue Clear">
          <p className="text-sm text-slate-600">
            All pending skill verification requests have been reviewed.
          </p>
        </Card>
      ) : (
        <div className="space-y-4">
          {queue.map((req) => {
            const draft = drafts[req.id] ?? {
              outcome: 'VERIFIED',
              level: 'INTERMEDIATE',
              remarks: '',
            };
            return (
              <Card key={req.id}>
                <div className="space-y-4">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div className="space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <Link
                          to={`/skills/${req.offerId}`}
                          className="text-lg font-semibold text-brand-700 hover:underline"
                        >
                          {req.offerTitle}
                        </Link>
                        <Badge tone="brand">{req.skillName}</Badge>
                        <Badge tone="warning">{req.status}</Badge>
                      </div>
                      <p className="text-xs text-slate-500">
                        Submitted by{' '}
                        <Link to={`/u/${req.ownerId}`} className="font-medium text-slate-800 hover:underline">
                          {req.ownerName}
                        </Link>{' '}
                        on {formatIstDateTime(req.requestedAt)}
                      </p>
                    </div>
                  </div>

                  <div className="space-y-2 rounded-lg border border-slate-200 bg-slate-50 p-3">
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                      Attached Proofs ({req.proofs.length})
                    </p>
                    {req.proofs.length === 0 ? (
                      <p className="text-xs text-slate-500">No proof links or files attached yet.</p>
                    ) : (
                      <ul className="space-y-1.5 text-xs">
                        {req.proofs.map((proof) => (
                          <li key={proof.id} className="flex flex-wrap items-center justify-between gap-2">
                            <span>
                              <Badge tone="neutral">{proof.type}</Badge>{' '}
                              <span className="ml-1.5 text-slate-700">
                                {proof.description || proof.urlOrFileId}
                              </span>
                            </span>
                            {proof.resolvedUrl && (
                              <a
                                href={proof.resolvedUrl}
                                target="_blank"
                                rel="noreferrer"
                                className="font-medium text-brand-600 hover:underline"
                              >
                                Inspect Proof →
                              </a>
                            )}
                          </li>
                        ))}
                      </ul>
                    )}
                  </div>

                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                    <Select
                      label="Decision Outcome"
                      value={draft.outcome}
                      onChange={(e) =>
                        updateDraft(req.id, {
                          outcome: e.target.value as DecisionDraft['outcome'],
                        })
                      }
                      options={[
                        { value: 'VERIFIED', label: 'Verify Skill (12 Months)' },
                        { value: 'NEEDS_EVIDENCE', label: 'Request More Evidence' },
                        { value: 'REJECTED', label: 'Reject Verification' },
                      ]}
                    />

                    {draft.outcome === 'VERIFIED' && (
                      <Select
                        label="Verified Level"
                        value={draft.level}
                        onChange={(e) =>
                          updateDraft(req.id, { level: e.target.value as SkillLevel })
                        }
                        options={[
                          { value: 'BEGINNER', label: 'Beginner' },
                          { value: 'INTERMEDIATE', label: 'Intermediate' },
                          { value: 'ADVANCED', label: 'Advanced' },
                        ]}
                      />
                    )}
                  </div>

                  <Textarea
                    label="Reviewer Remarks"
                    rows={2}
                    placeholder="Feedback or rationale visible on verification status..."
                    value={draft.remarks}
                    onChange={(e) => updateDraft(req.id, { remarks: e.target.value })}
                  />

                  <div className="flex justify-end">
                    <Button
                      type="button"
                      loading={submittingId === req.id}
                      onClick={() => void handleSubmitDecision(req)}
                    >
                      Submit Decision
                    </Button>
                  </div>
                </div>
              </Card>
            );
          })}
        </div>
      )}
    </PortalShell>
  );
};
