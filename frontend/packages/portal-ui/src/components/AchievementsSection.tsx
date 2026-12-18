import React, { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { EduChainApiError, type AchievementDto } from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  Badge,
  Button,
  Card,
  Input,
  Select,
  SkeletonCard,
  Textarea,
} from '@educhain/ui';
import {
  ACHIEVEMENT_CATEGORY_OPTIONS,
  achievementSchema,
  type AchievementFormValues,
} from '@educhain/utils';
import { Award, ExternalLink, FileUp, ShieldCheck, Trash2 } from 'lucide-react';
import { resolveAchievementRibbon } from '../utils/skillVisuals';

export const AchievementsSection: React.FC = () => {
  const { userApi } = useAuth();
  const [achievements, setAchievements] = useState<AchievementDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [uploadingProof, setUploadingProof] = useState(false);
  const [uploadedProofName, setUploadedProofName] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [status, setStatus] = useState<string | null>(null);

  const loadAchievements = useCallback(async () => {
    setLoading(true);
    try {
      setAchievements(await userApi.listMyAchievements());
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [userApi]);

  useEffect(() => {
    void loadAchievements();
  }, [loadAchievements]);

  const {
    register,
    handleSubmit,
    setValue,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<AchievementFormValues>({
    resolver: zodResolver(achievementSchema),
    defaultValues: {
      title: '',
      category: 'HACKATHON',
      issuer: '',
      achievedDate: '',
      description: '',
      proofFileId: '',
    },
  });

  const handleProofFileChange = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (!file) {
      return;
    }
    setUploadingProof(true);
    setError(null);
    try {
      const uploaded = await userApi.uploadFile('attachments', file);
      setValue('proofFileId', uploaded.fileId);
      setUploadedProofName(uploaded.originalFilename);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setUploadingProof(false);
      event.target.value = '';
    }
  };

  const onSubmit = async (values: AchievementFormValues) => {
    setError(null);
    setStatus(null);
    try {
      const created = await userApi.addAchievement({
        title: values.title.trim(),
        category: values.category,
        issuer: values.issuer?.trim() || undefined,
        achievedDate: values.achievedDate?.trim() || undefined,
        description: values.description?.trim() || undefined,
        proofFileId: values.proofFileId?.trim() || undefined,
      });
      setAchievements((prev) => [created, ...prev]);
      setUploadedProofName(null);
      reset({
        title: '',
        category: 'HACKATHON',
        issuer: '',
        achievedDate: '',
        description: '',
        proofFileId: '',
      });
      setStatus('Achievement added to your campus showcase.');
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  const handleDelete = async (id: number) => {
    setError(null);
    setStatus(null);
    try {
      await userApi.deleteAchievement(id);
      setAchievements((prev) => prev.filter((item) => item.id !== id));
      setStatus('Achievement deleted.');
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    }
  };

  return (
    <Card
      title="Achievements & Certificates"
      subtitle="Add hackathon wins, placements, or certifications with optional certificate proof."
      action={<Award className="h-5 w-5 text-terracotta" aria-hidden="true" />}
    >
      <div className="space-y-6">
        {status && <Alert tone="success">{status}</Alert>}
        {error && <Alert tone="error">{error}</Alert>}

        <form
          onSubmit={handleSubmit(onSubmit)}
          className="space-y-4 rounded-2xl border border-mist/25 bg-frost/30 p-5 dark:border-mist/20 dark:bg-dusk-950/55"
          noValidate
        >
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Achievement Title"
              placeholder="Smart India Hackathon Winner"
              error={errors.title?.message}
              {...register('title')}
            />
            <Select
              label="Category"
              options={ACHIEVEMENT_CATEGORY_OPTIONS}
              error={errors.category?.message}
              {...register('category')}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Issuer / Organization"
              placeholder="Ministry of Education / AWS"
              error={errors.issuer?.message}
              {...register('issuer')}
            />
            <Input
              label="Achieved Date"
              type="date"
              error={errors.achievedDate?.message}
              {...register('achievedDate')}
            />
          </div>

          <Textarea
            label="Description"
            rows={2}
            placeholder="Describe your contribution, rank, or credential."
            error={errors.description?.message}
            {...register('description')}
          />

          <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-dashed border-mist/45 bg-white/75 px-4 py-3 dark:bg-dusk-900/75">
            <div className="space-y-1">
              <label className="inline-flex items-center gap-1.5 text-xs font-semibold text-navy-700 dark:text-frost">
                <FileUp className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                Proof Document (optional PDF/PNG/JPEG, max 5 MB)
              </label>
              <input
                type="file"
                accept="application/pdf,image/png,image/jpeg,image/webp"
                onChange={handleProofFileChange}
                disabled={uploadingProof}
                className="block text-xs text-mist-dark dark:text-mist-light"
              />
              {uploadedProofName && (
                <p className="text-xs font-medium text-emerald-700 dark:text-emerald-300">
                  Attached: {uploadedProofName}
                </p>
              )}
            </div>
            <Button type="submit" loading={isSubmitting || uploadingProof}>
              Add Achievement
            </Button>
          </div>
        </form>

        {loading ? (
          <div className="grid gap-4 md:grid-cols-2">
            <SkeletonCard />
            <SkeletonCard />
          </div>
        ) : achievements.length === 0 ? (
          <p className="text-sm text-mist-dark dark:text-mist-light">No achievements added yet.</p>
        ) : (
          <ul className="grid grid-cols-1 gap-4 md:grid-cols-2">
            {achievements.map((item) => {
              const ribbon = resolveAchievementRibbon(item.category);
              const RibbonIcon = ribbon.icon;
              return (
                <li
                  key={item.id}
                  className="flex flex-col justify-between overflow-hidden rounded-2xl border border-mist/30 bg-white/90 shadow-frost-sm transition hover:border-terracotta/45 dark:border-mist/20 dark:bg-dusk-900/85"
                >
                  <div>
                    <div
                      className={`flex items-center justify-between bg-gradient-to-r px-4 py-2 ${ribbon.bannerClass}`}
                    >
                      <span className="inline-flex items-center gap-1.5 text-xs font-semibold">
                        <RibbonIcon className="h-3.5 w-3.5" aria-hidden="true" />
                        {ribbon.label}
                      </span>
                      <div className="flex items-center gap-2">
                        <Badge tone="terracotta">{item.category}</Badge>
                        {item.achievedDate && (
                          <span className="font-mono text-[11px] text-frost/90">
                            {item.achievedDate}
                          </span>
                        )}
                      </div>
                    </div>

                    <div className="space-y-2 p-4">
                      <div className="flex items-start justify-between gap-2">
                        <h3 className="font-display text-base font-semibold text-navy-900 dark:text-white">
                          {item.title}
                        </h3>
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          onClick={() => void handleDelete(item.id)}
                        >
                          <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                          Delete
                        </Button>
                      </div>

                      {item.issuer && (
                        <p className="inline-flex items-center gap-1 text-xs font-medium text-navy-700 dark:text-champagne">
                          <ShieldCheck className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
                          Issued by {item.issuer}
                        </p>
                      )}
                      {item.description && (
                        <p className="text-sm text-mist-dark dark:text-mist-light">
                          {item.description}
                        </p>
                      )}
                    </div>
                  </div>

                  {item.proofUrl && (
                    <div className="border-t border-mist/20 bg-frost/20 px-4 py-2.5 dark:bg-dusk-950/40">
                      <a
                        href={item.proofUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="inline-flex items-center gap-1.5 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                      >
                        View Certificate / Proof
                        <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                      </a>
                    </div>
                  )}
                </li>
              );
            })}
          </ul>
        )}
      </div>
    </Card>
  );
};
