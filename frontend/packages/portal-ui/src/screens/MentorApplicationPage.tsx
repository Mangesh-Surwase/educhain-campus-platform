import React, { useEffect, useState } from 'react';
import { Award, CheckCircle2, Clock, FileCheck2, Send, ShieldCheck, XCircle } from 'lucide-react';
import {
  EduChainApiError,
  type MentorApplicationDto,
  type MentorType,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { mentorApplicationSchema } from '@educhain/utils';
import {
  Alert,
  Badge,
  Button,
  Card,
  Input,
  PageTransition,
  Select,
  SkeletonCard,
  Textarea,
  useToast,
} from '@educhain/ui';

export interface MentorApplicationPageProps {
  portalName?: string;
}

const MENTOR_TYPE_LABELS: Record<MentorType, string> = {
  SENIOR_STUDENT: 'Final / Pre-Final Year Senior',
  ALUMNI: 'Campus Alumni',
  FACULTY: 'Faculty Advisor',
  TA: 'Teaching Assistant (TA)',
  CLUB_LEAD: 'Technical / Club Lead',
};

export const MentorApplicationPage: React.FC<MentorApplicationPageProps> = () => {
  const { mentorshipApi, user } = useAuth();
  const { toast } = useToast();
  const [application, setApplication] = useState<MentorApplicationDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [type, setType] = useState<MentorType>('SENIOR_STUDENT');
  const [yearOrDesignation, setYearOrDesignation] = useState('');
  const [expertiseText, setExpertiseText] = useState('');
  const [achievements, setAchievements] = useState('');
  const [motivation, setMotivation] = useState('');

  const loadApplication = async () => {
    setLoading(true);
    setError(null);
    try {
      const existing = await mentorshipApi.getMyApplication();
      setApplication(existing);
    } catch {
      setApplication(null);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadApplication();
  }, []);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    const expertiseAreas = expertiseText
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);

    const parsed = mentorApplicationSchema.safeParse({
      type,
      yearOrDesignation,
      expertiseAreas,
      achievements,
      motivation,
    });
    if (!parsed.success) {
      setError(parsed.error.issues[0]?.message ?? 'Please check the highlighted fields.');
      return;
    }

    setSubmitting(true);
    try {
      const created = await mentorshipApi.submitApplication(parsed.data);
      setApplication(created);
      toast({
        title: 'Application submitted',
        description: 'Your mentor application is now with the Faculty Admin review team.',
        tone: 'success',
      });
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setSubmitting(false);
    }
  };

  const isAlreadyApproved =
    user?.roles?.includes('MENTOR') || application?.status === 'APPROVED';

  return (
    <PageTransition className="space-y-6">
      <div className="rounded-3xl bg-gradient-to-br from-[#3D4E6D] via-[#2C3B57] to-[#1E2738] p-6 text-white shadow-lg">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-2">
            <Badge tone="champagne" className="w-fit">
              <ShieldCheck className="mr-1.5 h-3.5 w-3.5" />
              Senior &amp; Mentor Verification
            </Badge>
            <h1 className="font-display text-2xl font-bold tracking-tight sm:text-3xl">
              {isAlreadyApproved ? 'Verified Campus Mentor' : 'Apply to Become a Campus Mentor'}
            </h1>
            <p className="max-w-2xl text-sm text-[#D8E2F3]">
              Guide juniors through 1:1 mentorship, host placement experience webinars, and verify peer skills across your department.
            </p>
          </div>
          {application && (
            <div className="rounded-2xl border border-white/15 bg-white/10 px-4 py-3 backdrop-blur-sm">
              <p className="text-xs uppercase tracking-wider text-[#D8E2F3]">Application Status</p>
              <div className="mt-1 flex items-center gap-2 font-semibold">
                {application.status === 'APPROVED' ? (
                  <>
                    <CheckCircle2 className="h-4 w-4 text-emerald-300" />
                    <span className="text-emerald-200">Approved</span>
                  </>
                ) : application.status === 'REJECTED' ? (
                  <>
                    <XCircle className="h-4 w-4 text-rose-300" />
                    <span className="text-rose-200">Needs Revision</span>
                  </>
                ) : (
                  <>
                    <Clock className="h-4 w-4 text-[#FDE4BC]" />
                    <span className="text-[#FDE4BC]">{application.status.replace('_', ' ')}</span>
                  </>
                )}
              </div>
            </div>
          )}
        </div>
      </div>

      {loading ? (
        <div className="grid gap-4 md:grid-cols-2">
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : application && application.status !== 'REJECTED' ? (
        <Card className="space-y-4 p-6">
          <div className="flex flex-wrap items-start justify-between gap-3 border-b border-mist/20 pb-4">
            <div>
              <p className="text-xs font-medium uppercase tracking-wider text-mist">Submitted Profile</p>
              <h2 className="mt-1 font-display text-xl font-semibold text-navy dark:text-frost">
                {MENTOR_TYPE_LABELS[application.type]} — {application.yearOrDesignation}
              </h2>
            </div>
            <Badge tone={application.status === 'APPROVED' ? 'success' : 'champagne'}>
              {application.status}
            </Badge>
          </div>

          <div className="grid gap-4 md:grid-cols-2">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-mist">Expertise Areas</p>
              <div className="mt-2 flex flex-wrap gap-2">
                {application.expertiseAreas.map((area) => (
                  <Badge key={area} tone="frost">
                    {area}
                  </Badge>
                ))}
              </div>
            </div>
            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-mist">Submitted On</p>
              <p className="mt-2 text-sm text-navy dark:text-frost">
                {new Date(application.createdAt).toLocaleDateString('en-IN', {
                  day: 'numeric',
                  month: 'short',
                  year: 'numeric',
                })}
              </p>
            </div>
          </div>

          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-mist">Key Achievements</p>
            <p className="mt-1 text-sm leading-relaxed text-navy/90 dark:text-frost/90">
              {application.achievements}
            </p>
          </div>

          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-mist">Mentoring Motivation</p>
            <p className="mt-1 text-sm leading-relaxed text-navy/90 dark:text-frost/90">
              {application.motivation}
            </p>
          </div>

          {application.reviewNote && (
            <Alert tone={application.status === 'APPROVED' ? 'success' : 'info'}>
              <strong>Faculty Review Note:</strong> {application.reviewNote}
            </Alert>
          )}
        </Card>
      ) : (
        <Card className="p-6">
          {application?.status === 'REJECTED' && (
            <Alert tone="error" className="mb-5">
              Previous application feedback: {application.reviewNote || 'Please add stronger placement or project details and resubmit.'}
            </Alert>
          )}
          {error && (
            <Alert tone="error" className="mb-4">
              {error}
            </Alert>
          )}

          <form onSubmit={handleSubmit} className="space-y-5">
            <div className="grid gap-4 md:grid-cols-2">
              <Select
                label="Mentor Category"
                value={type}
                onChange={(e) => setType(e.target.value as MentorType)}
                options={Object.entries(MENTOR_TYPE_LABELS).map(([value, label]) => ({
                  value,
                  label,
                }))}
              />
              <Input
                label="Year / Placement or Designation"
                placeholder="e.g. Final Year CSE • Placed at TCS Digital"
                value={yearOrDesignation}
                onChange={(e) => setYearOrDesignation(e.target.value)}
                required
              />
            </div>

            <Input
              label="Expertise Areas (comma-separated)"
              placeholder="e.g. DSA, System Design, Spring Boot, TCS Digital Prep"
              value={expertiseText}
              onChange={(e) => setExpertiseText(e.target.value)}
              required
            />

            <Textarea
              label="Notable Achievements & Credentials"
              placeholder="Hackathon wins, internships, placements, CGPA, or open-source projects..."
              rows={3}
              value={achievements}
              onChange={(e) => setAchievements(e.target.value)}
              required
            />

            <Textarea
              label="How would you like to help campus peers?"
              placeholder="Share the topics, interview prep formats, or weekly office hours you plan to run..."
              rows={3}
              value={motivation}
              onChange={(e) => setMotivation(e.target.value)}
              required
            />

            <div className="flex flex-wrap items-center justify-between gap-3 pt-2">
              <div className="flex items-center gap-2 text-xs text-mist">
                <Award className="h-4 w-4 text-[#CB8B59]" />
                <span>Approved mentors unlock Broadcast Webinars, 1:1 Mentorships &amp; Skill Verification.</span>
              </div>
              <Button type="submit" disabled={submitting}>
                <Send className="mr-2 h-4 w-4" />
                {submitting ? 'Submitting...' : 'Submit Mentor Application'}
              </Button>
            </div>
          </form>
        </Card>
      )}

      {!loading && application && (
        <Card className="flex flex-wrap items-center justify-between gap-4 bg-[#FDE4BC]/35 p-5 dark:bg-[#3D4E6D]/30">
          <div className="flex items-center gap-3">
            <FileCheck2 className="h-5 w-5 text-[#CB8B59]" />
            <div>
              <p className="text-sm font-semibold text-navy dark:text-frost">
                {application.status === 'APPROVED'
                  ? 'You are approved! Head to Broadcast Webinars, Office Hours, or Mentorships.'
                  : 'Faculty review typically completes within 24 hours.'}
              </p>
              <p className="text-xs text-mist">
                Once approved, sign out and back in if your new mentor badges do not appear immediately.
              </p>
            </div>
          </div>
          <Button variant="secondary" size="sm" onClick={() => void loadApplication()}>
            Refresh Status
          </Button>
        </Card>
      )}
    </PageTransition>
  );
};
