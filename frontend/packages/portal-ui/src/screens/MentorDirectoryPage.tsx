import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '@educhain/auth-lib';
import { EduChainApiError, type MentorProfileDto } from '@educhain/api-client';
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  Select,
  Skeleton,
  Textarea,
  useToast,
} from '@educhain/ui';
import { createMentorshipRequestSchema } from '@educhain/utils';
import { Award, Radio, Search, ShieldCheck, Star, Users } from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface MentorDirectoryPageProps {
  portalName: string;
}

export const MentorDirectoryPage: React.FC<MentorDirectoryPageProps> = ({ portalName }) => {
  const { mentorshipApi, user } = useAuth();
  const { toast } = useToast();

  const [mentors, setMentors] = useState<MentorProfileDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [q, setQ] = useState('');
  const [expertise, setExpertise] = useState('');
  const [minRating, setMinRating] = useState('');
  const [acceptingOnly, setAcceptingOnly] = useState(false);

  const [requestTarget, setRequestTarget] = useState<MentorProfileDto | null>(null);
  const [goalTitle, setGoalTitle] = useState('');
  const [goalDescription, setGoalDescription] = useState('');
  const [targetDate, setTargetDate] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const loadMentors = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const items = await mentorshipApi.browseMentors({
        q: q.trim() || undefined,
        expertise: expertise.trim() || undefined,
        minRating: minRating ? Number(minRating) : undefined,
        acceptingMentees: acceptingOnly ? true : undefined,
      });
      setMentors(items);
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [mentorshipApi, q, expertise, minRating, acceptingOnly]);

  useEffect(() => {
    void loadMentors();
  }, [loadMentors]);

  const handleOpenRequest = (mentor: MentorProfileDto) => {
    setRequestTarget(mentor);
    setGoalTitle('');
    setGoalDescription('');
    setTargetDate('');
    setFormError(null);
  };

  const handleSubmitRequest = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!requestTarget) return;

    const parsed = createMentorshipRequestSchema.safeParse({
      goalTitle,
      goalDescription,
      targetDate: targetDate || undefined,
    });
    if (!parsed.success) {
      setFormError(parsed.error.issues[0]?.message ?? 'Please check the mentorship request fields.');
      return;
    }

    setSubmitting(true);
    setFormError(null);
    try {
      await mentorshipApi.createRequest({
        mentorId: requestTarget.userId,
        goalTitle: parsed.data.goalTitle,
        goalDescription: parsed.data.goalDescription,
        targetDate: parsed.data.targetDate,
      });
      toast({
        tone: 'success',
        title: 'Mentorship request sent',
        description: `Your goal brief was sent to ${requestTarget.fullName}.`,
      });
      setRequestTarget(null);
    } catch (err) {
      setFormError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <PortalShell portalName={portalName}>
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-50">
              Mentor Directory
            </h1>
            <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
              Connect with verified seniors, alumni, and faculty mentors for structured 1:1 guidance.
            </p>
          </div>
          <Link to="/mentorships">
            <Button variant="secondary" size="sm">
              My Mentorships
            </Button>
          </Link>
        </div>

        <Card className="p-4">
          <div className="grid grid-cols-1 items-end gap-3 md:grid-cols-4">
            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-9 h-4 w-4 text-slate-400" />
              <Input
                label="Search Mentors"
                value={q}
                onChange={(e) => setQ(e.target.value)}
                placeholder="Search mentors by name or headline..."
                className="pl-9"
                aria-label="Search mentors"
              />
            </div>
            <Input
              label="Expertise"
              value={expertise}
              onChange={(e) => setExpertise(e.target.value)}
              placeholder="Filter by expertise (e.g., Java, System Design)"
              aria-label="Filter by expertise"
            />
            <Select
              label="Minimum Rating"
              value={minRating}
              onChange={(e) => setMinRating(e.target.value)}
              aria-label="Minimum rating"
              options={[
                { value: '', label: 'Any rating' },
                { value: '4.5', label: '4.5+ stars' },
                { value: '4', label: '4.0+ stars' },
                { value: '3.5', label: '3.5+ stars' },
              ]}
            />
            <label className="flex cursor-pointer items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 text-sm text-slate-700 dark:border-slate-700 dark:text-slate-200">
              <input
                type="checkbox"
                checked={acceptingOnly}
                onChange={(e) => setAcceptingOnly(e.target.checked)}
                className="h-4 w-4 rounded border-slate-300"
              />
              Accepting mentees only
            </label>
          </div>
        </Card>

        {error && <Alert tone="error">{error}</Alert>}

        {loading ? (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
            {[1, 2, 3].map((item) => (
              <Card key={item} className="space-y-3 p-5">
                <Skeleton className="h-6 w-2/3" />
                <Skeleton className="h-4 w-full" />
                <Skeleton className="h-4 w-1/2" />
              </Card>
            ))}
          </div>
        ) : mentors.length === 0 ? (
          <EmptyState
            title="No matching mentors found"
            description="Try clearing your expertise or rating filters to browse all approved campus mentors."
            action={
              <Button
                variant="secondary"
                size="sm"
                onClick={() => {
                  setQ('');
                  setExpertise('');
                  setMinRating('');
                  setAcceptingOnly(false);
                }}
              >
                Reset Filters
              </Button>
            }
          />
        ) : (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
            {mentors.map((mentor) => {
              const hasCapacity =
                mentor.acceptingMentees && mentor.activeMenteesCount < mentor.maxActiveMentees;
              const isSelf = user?.id === mentor.userId;

              return (
                <Card key={mentor.userId} className="flex flex-col justify-between gap-4 p-5">
                  <div className="space-y-3">
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <h2 className="text-lg font-semibold text-slate-900 dark:text-slate-50">
                          {mentor.fullName}
                        </h2>
                        <p className="text-xs text-slate-500 dark:text-slate-400">
                          {[mentor.departmentCode, mentor.yearOfStudy ? `Year ${mentor.yearOfStudy}` : null]
                            .filter(Boolean)
                            .join(' · ') || 'Campus Mentor'}
                        </p>
                      </div>
                      <Badge tone={hasCapacity ? 'success' : 'neutral'}>
                        {hasCapacity ? 'Accepting Mentees' : 'At Capacity'}
                      </Badge>
                    </div>

                    <p className="text-sm text-slate-700 dark:text-slate-200">{mentor.headline}</p>

                    {mentor.mentoringStyle && (
                      <p className="text-xs text-slate-500 dark:text-slate-400">
                        Style: {mentor.mentoringStyle}
                      </p>
                    )}

                    <div className="flex flex-wrap gap-1.5">
                      {mentor.expertiseAreas.map((area) => (
                        <Badge key={area} tone="brand">
                          {area}
                        </Badge>
                      ))}
                    </div>

                    <div className="grid grid-cols-2 gap-2 rounded-lg bg-slate-50 p-2.5 text-xs text-slate-600 dark:bg-slate-800/60 dark:text-slate-300">
                      <div className="flex items-center gap-1.5">
                        <Star className="h-3.5 w-3.5 text-amber-500" />
                        <span>{mentor.rating.toFixed(1)} rating</span>
                      </div>
                      <div className="flex items-center gap-1.5">
                        <Award className="h-3.5 w-3.5 text-indigo-500" />
                        <span>{mentor.mentorPoints} pts</span>
                      </div>
                      <div className="flex items-center gap-1.5">
                        <Users className="h-3.5 w-3.5 text-emerald-500" />
                        <span>
                          {mentor.activeMenteesCount}/{mentor.maxActiveMentees} mentees
                        </span>
                      </div>
                      <div className="flex items-center gap-1.5">
                        <Radio className="h-3.5 w-3.5 text-sky-500" />
                        <span>{mentor.broadcastsHosted} webinars</span>
                      </div>
                    </div>

                    {mentor.languages.length > 0 && (
                      <div className="flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400">
                        <ShieldCheck className="h-3.5 w-3.5" />
                        <span>Languages: {mentor.languages.join(', ')}</span>
                      </div>
                    )}
                  </div>

                  <div className="flex items-center justify-between gap-2 border-t border-slate-100 pt-3 dark:border-slate-800">
                    <Link to={`/u/${mentor.userId}`}>
                      <Button variant="ghost" size="sm">
                        View Profile
                      </Button>
                    </Link>
                    <Button
                      size="sm"
                      disabled={!hasCapacity || isSelf}
                      onClick={() => handleOpenRequest(mentor)}
                    >
                      {isSelf ? 'Your Profile' : 'Request Mentorship'}
                    </Button>
                  </div>
                </Card>
              );
            })}
          </div>
        )}
      </div>

      <Modal
        open={Boolean(requestTarget)}
        onClose={() => setRequestTarget(null)}
        title={requestTarget ? `Request Mentorship from ${requestTarget.fullName}` : 'Request Mentorship'}
      >
        <form onSubmit={handleSubmitRequest} className="space-y-4">
          {formError && <Alert tone="error">{formError}</Alert>}
          <Input
            label="Primary Goal Title"
            value={goalTitle}
            onChange={(e) => setGoalTitle(e.target.value)}
            placeholder="e.g., Prepare for Backend SWE Internships"
            required
          />
          <Textarea
            label="Goal Brief & Current Context"
            value={goalDescription}
            onChange={(e) => setGoalDescription(e.target.value)}
            placeholder="Share your current level, what you want to achieve, and where you need guidance."
            rows={4}
            required
          />
          <Input
            label="Target Date (optional)"
            type="date"
            value={targetDate}
            onChange={(e) => setTargetDate(e.target.value)}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="ghost" onClick={() => setRequestTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={submitting}>
              {submitting ? 'Sending...' : 'Send Request'}
            </Button>
          </div>
        </form>
      </Modal>
    </PortalShell>
  );
};
