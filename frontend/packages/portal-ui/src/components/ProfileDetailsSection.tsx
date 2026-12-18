import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { EduChainApiError } from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  AnimatedCounter,
  Badge,
  Button,
  Card,
  Input,
  Select,
  Textarea,
} from '@educhain/ui';
import {
  ACADEMIC_YEAR_OPTIONS,
  formatTagsAsInput,
  parseCommaSeparatedTags,
  profileUpdateFormSchema,
  type ProfileUpdateFormValues,
} from '@educhain/utils';
import { Camera, Check, Copy, ExternalLink, FileText, Save } from 'lucide-react';
import { useProfile } from '../ProfileContext';

export const ProfileDetailsSection: React.FC = () => {
  const { userApi } = useAuth();
  const { profile, departments, setProfile } = useProfile();

  const [avatarUrl, setAvatarUrl] = useState<string | null>(null);
  const [avatarBusy, setAvatarBusy] = useState(false);
  const [saveMessage, setSaveMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [copiedTranscript, setCopiedTranscript] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<ProfileUpdateFormValues>({
    resolver: zodResolver(profileUpdateFormSchema),
    defaultValues: {
      fullName: profile?.fullName ?? '',
      displayName: profile?.displayName ?? '',
      departmentId: profile?.departmentId ?? departments[0]?.id ?? 1,
      yearOfStudy: profile?.yearOfStudy ?? 2,
      division: profile?.division ?? 'A',
      bio: profile?.bio ?? '',
      skillsKnownText: formatTagsAsInput(profile?.skillsKnownSummary),
      skillsWantedText: formatTagsAsInput(profile?.skillsWantedSummary),
      languagesText: formatTagsAsInput(profile?.languages),
      timezone: profile?.timezone ?? 'Asia/Kolkata',
      githubUrl: profile?.githubUrl ?? '',
      linkedinUrl: profile?.linkedinUrl ?? '',
      portfolioUrl: profile?.portfolioUrl ?? '',
    },
  });

  useEffect(() => {
    if (!profile) {
      return;
    }
    reset({
      fullName: profile.fullName,
      displayName: profile.displayName ?? '',
      departmentId: profile.departmentId ?? departments[0]?.id ?? 1,
      yearOfStudy: profile.yearOfStudy ?? 2,
      division: profile.division ?? 'A',
      bio: profile.bio ?? '',
      skillsKnownText: formatTagsAsInput(profile.skillsKnownSummary),
      skillsWantedText: formatTagsAsInput(profile.skillsWantedSummary),
      languagesText: formatTagsAsInput(profile.languages),
      timezone: profile.timezone ?? 'Asia/Kolkata',
      githubUrl: profile.githubUrl ?? '',
      linkedinUrl: profile.linkedinUrl ?? '',
      portfolioUrl: profile.portfolioUrl ?? '',
    });
  }, [departments, profile, reset]);

  useEffect(() => {
    let active = true;
    if (!profile?.avatarFileId) {
      setAvatarUrl(null);
      return;
    }
    userApi
      .getFileUrl(profile.avatarFileId)
      .then((res) => {
        if (active) {
          setAvatarUrl(res.url);
        }
      })
      .catch(() => {
        if (active) {
          setAvatarUrl(null);
        }
      });
    return () => {
      active = false;
    };
  }, [profile?.avatarFileId, userApi]);

  const handleAvatarChange = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (!file) {
      return;
    }
    setAvatarBusy(true);
    setErrorMessage(null);
    setSaveMessage(null);
    try {
      const updated = await userApi.uploadAvatar(file);
      setProfile(updated);
      setSaveMessage('Profile photo updated.');
    } catch (err) {
      setErrorMessage(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setAvatarBusy(false);
      event.target.value = '';
    }
  };

  const handleCopyTranscript = async () => {
    if (!profile?.transcriptSlug) {
      return;
    }
    const url = `${window.location.origin}/transcript/${profile.transcriptSlug}`;
    try {
      await navigator.clipboard.writeText(url);
      setCopiedTranscript(true);
      window.setTimeout(() => setCopiedTranscript(false), 2500);
    } catch {
      setSaveMessage(`Transcript URL: ${url}`);
    }
  };

  const onSubmit = async (values: ProfileUpdateFormValues) => {
    setErrorMessage(null);
    setSaveMessage(null);
    try {
      const updated = await userApi.updateMyProfile({
        fullName: values.fullName.trim(),
        displayName: values.displayName?.trim() || undefined,
        departmentId: values.departmentId,
        yearOfStudy: values.yearOfStudy,
        division: values.division.trim(),
        bio: values.bio?.trim() ?? '',
        skillsKnownSummary: parseCommaSeparatedTags(values.skillsKnownText ?? ''),
        skillsWantedSummary: parseCommaSeparatedTags(values.skillsWantedText ?? ''),
        languages: parseCommaSeparatedTags(values.languagesText ?? ''),
        timezone: values.timezone?.trim() || 'Asia/Kolkata',
        linkedinUrl: values.linkedinUrl?.trim() ?? '',
        githubUrl: values.githubUrl?.trim() ?? '',
        portfolioUrl: values.portfolioUrl?.trim() ?? '',
      });
      setProfile(updated);
      setSaveMessage('Profile details updated.');
    } catch (err) {
      setErrorMessage(EduChainApiError.fromAxiosError(err).message);
    }
  };

  if (!profile) {
    return null;
  }

  const initials = (profile.fullName || 'EC')
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase())
    .join('');

  return (
    <Card
      title="Campus Profile & Avatar"
      subtitle="Keep your bio, skills, and portfolio links up to date so peers and mentors can discover you."
      action={
        <Badge tone={profile.profileCompleteness >= 80 ? 'success' : 'champagne'}>
          <AnimatedCounter value={profile.profileCompleteness} suffix="% complete" durationMs={350} />
        </Badge>
      }
    >
      <div className="space-y-6">
        {saveMessage && <Alert tone="success">{saveMessage}</Alert>}
        {errorMessage && <Alert tone="error">{errorMessage}</Alert>}

        <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-mist/30 bg-frost/40 p-4 dark:border-mist/20 dark:bg-dusk-950/60">
          <div className="flex items-center gap-4">
            <div className="rounded-full bg-gradient-to-tr from-terracotta via-champagne to-mist p-0.5 shadow-frost-sm">
              {avatarUrl ? (
                <img
                  src={avatarUrl}
                  alt={`${profile.fullName} avatar`}
                  className="h-16 w-16 rounded-full border-2 border-white object-cover dark:border-dusk-900"
                />
              ) : (
                <div className="flex h-16 w-16 items-center justify-center rounded-full bg-navy-600 font-display text-lg font-bold text-champagne">
                  {initials}
                </div>
              )}
            </div>
            <div className="space-y-1">
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-display font-semibold text-navy-900 dark:text-white">
                  {profile.fullName}
                </span>
                {profile.prnNumber && (
                  <Badge tone="champagne" className="font-mono">
                    {profile.prnNumber}
                  </Badge>
                )}
              </div>
              <label className="inline-flex cursor-pointer items-center gap-1.5 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne">
                <Camera className="h-3.5 w-3.5" aria-hidden="true" />
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  onChange={handleAvatarChange}
                  disabled={avatarBusy}
                  className="sr-only"
                />
                {avatarBusy
                  ? 'Uploading avatar...'
                  : 'Upload new avatar (PNG/JPEG/WebP, max 2 MB)'}
              </label>
            </div>
          </div>

          {profile.transcriptSlug && (
            <div className="flex flex-wrap items-center gap-2">
              <Link to={`/u/${profile.userId}`}>
                <Button variant="secondary" size="sm">
                  <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
                  Preview Showcase
                </Button>
              </Link>
              <Link to={`/transcript/${profile.transcriptSlug}`}>
                <Button variant="secondary" size="sm">
                  <FileText className="h-3.5 w-3.5" aria-hidden="true" />
                  Open Transcript
                </Button>
              </Link>
              <Button
                type="button"
                variant="champagne"
                size="sm"
                onClick={() => void handleCopyTranscript()}
              >
                {copiedTranscript ? (
                  <>
                    <Check className="h-3.5 w-3.5" aria-hidden="true" />
                    Copied Transcript URL
                  </>
                ) : (
                  <>
                    <Copy className="h-3.5 w-3.5" aria-hidden="true" />
                    Copy Shareable Transcript URL
                  </>
                )}
              </Button>
            </div>
          )}
        </div>

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Full Name"
              error={errors.fullName?.message}
              {...register('fullName')}
            />
            <Input
              label="Display Name"
              placeholder="Optional nickname"
              error={errors.displayName?.message}
              {...register('displayName')}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Select
              label="Department"
              options={departments.map((d) => ({ value: d.id, label: `${d.code} – ${d.name}` }))}
              error={errors.departmentId?.message}
              {...register('departmentId')}
            />
            <Select
              label="Academic Year"
              options={ACADEMIC_YEAR_OPTIONS}
              error={errors.yearOfStudy?.message}
              {...register('yearOfStudy')}
            />
            <Input label="Division" error={errors.division?.message} {...register('division')} />
          </div>

          <Textarea
            label="Bio"
            hint="Up to 500 characters describing your background and learning goals."
            error={errors.bio?.message}
            {...register('bio')}
          />

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Skills You Know"
              placeholder="Java, Spring Boot, DSA"
              hint="Comma-separated (max 15)"
              error={errors.skillsKnownText?.message}
              {...register('skillsKnownText')}
            />
            <Input
              label="Skills You Want to Learn"
              placeholder="React, TypeScript, Docker"
              hint="Comma-separated (max 15)"
              error={errors.skillsWantedText?.message}
              {...register('skillsWantedText')}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Languages"
              placeholder="English, Hindi, Marathi"
              hint="Comma-separated (max 10)"
              error={errors.languagesText?.message}
              {...register('languagesText')}
            />
            <Input
              label="Timezone"
              mono
              placeholder="Asia/Kolkata"
              error={errors.timezone?.message}
              {...register('timezone')}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <Input
              label="GitHub URL"
              placeholder="https://github.com/username"
              error={errors.githubUrl?.message}
              {...register('githubUrl')}
            />
            <Input
              label="LinkedIn URL"
              placeholder="https://linkedin.com/in/username"
              error={errors.linkedinUrl?.message}
              {...register('linkedinUrl')}
            />
            <Input
              label="Portfolio URL"
              placeholder="https://portfolio.example.com"
              error={errors.portfolioUrl?.message}
              {...register('portfolioUrl')}
            />
          </div>

          <div className="flex justify-end">
            <Button type="submit" loading={isSubmitting}>
              <Save className="h-4 w-4" aria-hidden="true" />
              Save Profile Changes
            </Button>
          </div>
        </form>
      </div>
    </Card>
  );
};
