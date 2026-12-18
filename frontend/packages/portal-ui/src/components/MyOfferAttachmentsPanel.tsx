import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type SkillMediaDto,
  type SkillMediaType,
  type SkillOfferDto,
  type SkillProofDto,
  type SkillProofType,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { PROOF_TYPE_OPTIONS } from '@educhain/utils';
import { Alert, Badge, Button, Input, Select } from '@educhain/ui';

export interface MyOfferAttachmentsPanelProps {
  offer: SkillOfferDto;
  onVerificationRequested: (offerId: number) => void;
}

export const MyOfferAttachmentsPanel: React.FC<MyOfferAttachmentsPanelProps> = ({
  offer,
  onVerificationRequested,
}) => {
  const { skillApi, userApi } = useAuth();

  const [media, setMedia] = useState<SkillMediaDto[]>([]);
  const [proofs, setProofs] = useState<SkillProofDto[]>([]);
  const [verificationStatus, setVerificationStatus] = useState<string>('NONE');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);

  const [mediaType, setMediaType] = useState<SkillMediaType>('SCREENSHOT');
  const [mediaCaption, setMediaCaption] = useState('');

  const [proofType, setProofType] = useState<SkillProofType>('LINK');
  const [proofTarget, setProofTarget] = useState('');
  const [proofDesc, setProofDesc] = useState('');

  useEffect(() => {
    let active = true;
    skillApi
      .getOfferDetail(offer.id)
      .then((detail) => {
        if (active) {
          setMedia(detail.media);
          setProofs(detail.proofs);
          setVerificationStatus(detail.verificationStatus);
        }
      })
      .catch((err) => {
        if (active) {
          setError(EduChainApiError.fromAxiosError(err).message);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [offer.id, skillApi]);

  const handleUploadMedia = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (!file) {
      return;
    }
    setBusy(true);
    setError(null);
    setStatusMessage(null);
    try {
      const uploaded = await userApi.uploadFile('skill-media', file);
      const added = await skillApi.addOfferMedia(offer.id, {
        fileId: uploaded.fileId,
        mediaType,
        caption: mediaCaption.trim() || file.name,
        sortOrder: media.length,
      });
      setMedia((prev) => [...prev, added]);
      setMediaCaption('');
      setStatusMessage('Media uploaded and attached to your skill offer.');
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setBusy(false);
      event.target.value = '';
    }
  };

  const handleDeleteMedia = async (mediaId: number) => {
    setBusy(true);
    setError(null);
    try {
      await skillApi.deleteOfferMedia(offer.id, mediaId);
      setMedia((prev) => prev.filter((item) => item.id !== mediaId));
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setBusy(false);
    }
  };

  const handleUploadProofFile = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (!file) {
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const uploaded = await userApi.uploadFile('attachments', file);
      setProofTarget(uploaded.fileId);
      if (proofType === 'LINK' || proofType === 'PROJECT') {
        setProofType('CERTIFICATE');
      }
      setStatusMessage(`Uploaded proof file (${uploaded.originalFilename}). Click Add Proof to attach.`);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setBusy(false);
      event.target.value = '';
    }
  };

  const handleAddProof = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!proofTarget.trim()) {
      setError('Enter a proof URL/ID or upload a proof file first.');
      return;
    }
    setBusy(true);
    setError(null);
    setStatusMessage(null);
    try {
      const created = await skillApi.addProof(offer.id, {
        type: proofType,
        urlOrFileId: proofTarget.trim(),
        description: proofDesc.trim() || undefined,
      });
      setProofs((prev) => [created, ...prev]);
      setProofTarget('');
      setProofDesc('');
      setStatusMessage('Proof attached to skill offer.');
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setBusy(false);
    }
  };

  const handleDeleteProof = async (proofId: number) => {
    setBusy(true);
    setError(null);
    try {
      await skillApi.deleteProof(offer.id, proofId);
      setProofs((prev) => prev.filter((p) => p.id !== proofId));
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setBusy(false);
    }
  };

  const handleRequestVerification = async () => {
    setBusy(true);
    setError(null);
    setStatusMessage(null);
    try {
      const res = await skillApi.requestVerification(offer.id);
      setVerificationStatus(res.status);
      onVerificationRequested(offer.id);
      setStatusMessage('Verification request sent to the Mentor Queue.');
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setBusy(false);
    }
  };

  if (loading) {
    return <p className="text-xs text-slate-500">Loading attachments and proofs...</p>;
  }

  const verificationPendingOrDone =
    verificationStatus === 'REQUESTED' ||
    verificationStatus === 'IN_REVIEW' ||
    verificationStatus === 'VERIFIED' ||
    Boolean(offer.verifiedLevel);

  return (
    <div className="mt-4 space-y-5 border-t border-slate-200 pt-4">
      {statusMessage && <Alert tone="success">{statusMessage}</Alert>}
      {error && <Alert tone="error">{error}</Alert>}

      <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg bg-slate-50 p-3">
        <div className="flex items-center gap-2 text-xs">
          <span className="font-semibold text-slate-700">Mentor Verification:</span>
          <Badge tone={offer.verifiedLevel ? 'success' : 'neutral'}>
            {offer.verifiedLevel ? `VERIFIED (${offer.verifiedLevel})` : verificationStatus}
          </Badge>
        </div>
        <div className="flex items-center gap-2">
          <Link
            to={`/skills/${offer.id}`}
            className="text-xs font-medium text-brand-600 hover:underline"
          >
            Open Public Listing
          </Link>
          {!verificationPendingOrDone && offer.status === 'ACTIVE' && (
            <Button
              type="button"
              variant="secondary"
              disabled={busy}
              onClick={() => void handleRequestVerification()}
            >
              Request Mentor Verification
            </Button>
          )}
        </div>
      </div>

      <div className="space-y-2">
        <h4 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
          Skill Media Gallery ({media.length}/8)
        </h4>
        <div className="grid grid-cols-1 items-end gap-2 sm:grid-cols-3">
          <Select
            label="Media Type"
            value={mediaType}
            onChange={(e) => setMediaType(e.target.value as SkillMediaType)}
            options={[
              { value: 'SCREENSHOT', label: 'Screenshot' },
              { value: 'IMAGE', label: 'Project Image' },
              { value: 'CERTIFICATE', label: 'Certificate' },
            ]}
          />
          <Input
            label="Caption"
            placeholder="Architecture slide or demo screenshot"
            value={mediaCaption}
            onChange={(e) => setMediaCaption(e.target.value)}
          />
          <label className="inline-flex cursor-pointer items-center justify-center rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50">
            <input
              type="file"
              accept="image/png,image/jpeg,image/webp,application/pdf"
              disabled={busy}
              onChange={handleUploadMedia}
              className="sr-only"
            />
            Upload Media File
          </label>
        </div>
        {media.length > 0 && (
          <ul className="space-y-1.5 text-xs">
            {media.map((m) => (
              <li
                key={m.id}
                className="flex items-center justify-between rounded border border-slate-200 px-3 py-1.5"
              >
                <span>
                  <Badge tone="neutral">{m.mediaType}</Badge>{' '}
                  <span className="ml-1.5 font-medium text-slate-800">{m.caption || m.fileId}</span>
                </span>
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => void handleDeleteMedia(m.id)}
                  className="text-red-600 hover:underline"
                >
                  Remove
                </button>
              </li>
            ))}
          </ul>
        )}
      </div>

      <form onSubmit={handleAddProof} className="space-y-2">
        <h4 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
          Verification Proofs ({proofs.length})
        </h4>
        <div className="grid grid-cols-1 items-end gap-2 sm:grid-cols-4">
          <Select
            label="Proof Type"
            value={proofType}
            onChange={(e) => setProofType(e.target.value as SkillProofType)}
            options={PROOF_TYPE_OPTIONS}
          />
          <Input
            label="URL or Uploaded File ID"
            placeholder="https://github.com/..."
            value={proofTarget}
            onChange={(e) => setProofTarget(e.target.value)}
          />
          <Input
            label="Description"
            placeholder="Capstone repo or credential"
            value={proofDesc}
            onChange={(e) => setProofDesc(e.target.value)}
          />
          <div className="flex items-center gap-2">
            <label className="cursor-pointer rounded-lg border border-slate-300 bg-white px-2.5 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50">
              <input
                type="file"
                accept="image/png,image/jpeg,image/webp,application/pdf"
                disabled={busy}
                onChange={handleUploadProofFile}
                className="sr-only"
              />
              File
            </label>
            <Button type="submit" disabled={busy}>
              Add Proof
            </Button>
          </div>
        </div>
        {proofs.length > 0 && (
          <ul className="space-y-1.5 text-xs">
            {proofs.map((p) => (
              <li
                key={p.id}
                className="flex items-center justify-between rounded border border-slate-200 px-3 py-1.5"
              >
                <span>
                  <Badge tone="brand">{p.type}</Badge>{' '}
                  <span className="ml-1.5 text-slate-700">{p.description || p.urlOrFileId}</span>
                </span>
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => void handleDeleteProof(p.id)}
                  className="text-red-600 hover:underline"
                >
                  Delete
                </button>
              </li>
            ))}
          </ul>
        )}
      </form>
    </div>
  );
};
