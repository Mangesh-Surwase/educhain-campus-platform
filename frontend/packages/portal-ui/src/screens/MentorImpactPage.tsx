import React, { useCallback, useEffect, useState } from 'react';
import { useAuth } from '@educhain/auth-lib';
import { EduChainApiError, type MentorImpactDto } from '@educhain/api-client';
import {
  Alert,
  Badge,
  Button,
  Card,
  Input,
  Skeleton,
  useToast,
} from '@educhain/ui';
import { Award, CheckCircle2, Clock, Radio, ShieldCheck, Star, Users } from 'lucide-react';
import { PortalShell } from '../components/PortalShell';

export interface MentorImpactPageProps {
  portalName: string;
}

export const MentorImpactPage: React.FC<MentorImpactPageProps> = ({ portalName }) => {
  const { mentorshipApi, user } = useAuth();
  const { toast } = useToast();

  const [impact, setImpact] = useState<MentorImpactDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [headline, setHeadline] = useState('');
  const [expertiseText, setExpertiseText] = useState('');
  const [mentoringStyle, setMentoringStyle] = useState('');
  const [languagesText, setLanguagesText] = useState('English');
  const [maxActiveMentees, setMaxActiveMentees] = useState('5');
  const [acceptingMentees, setAcceptingMentees] = useState(true);
  const [saving, setSaving] = useState(false);

  const loadImpact = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const impactDto = await mentorshipApi.getMyImpact();
      setImpact(impactDto);
      setMaxActiveMentees(String(impactDto.maxActiveMentees));

      if (user?.id) {
        try {
          const profile = await mentorshipApi.getMentor(user.id);
          setHeadline(profile.headline ?? '');
          setExpertiseText(profile.expertiseAreas.join(', '));
          setMentoringStyle(profile.mentoringStyle ?? '');
          setLanguagesText(profile.languages.join(', ') || 'English');
          setMaxActiveMentees(String(profile.maxActiveMentees));
          setAcceptingMentees(profile.acceptingMentees);
        } catch {
          // Profile may still be initializing; keep defaults
        }
      }
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [mentorshipApi, user?.id]);

  useEffect(() => {
    void loadImpact();
  }, [loadImpact]);

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    const expertiseAreas = expertiseText
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    const languages = languagesText
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);

    setSaving(true);
    try {
      await mentorshipApi.updateMyProfile({
        headline: headline.trim() || 'Campus Mentor',
        expertiseAreas: expertiseAreas.length > 0 ? expertiseAreas : ['General Mentorship'],
        mentoringStyle: mentoringStyle.trim() || undefined,
        languages: languages.length > 0 ? languages : ['English'],
        maxActiveMentees: Math.max(1, Math.min(10, Number(maxActiveMentees) || 5)),
        acceptingMentees,
      });
      toast({ tone: 'success', title: 'Mentor profile updated' });
      await loadImpact();
    } catch (err) {
      toast({
        tone: 'error',
        title: 'Failed to update mentor profile',
        description: EduChainApiError.fromAxiosError(err).message,
      });
    } finally {
      setSaving(false);
    }
  };

  const capacityRatio =
    impact && impact.maxActiveMentees > 0
      ? Math.min(100, Math.round((impact.activeMenteesCount / impact.maxActiveMentees) * 100))
      : 0;

  return (
    <PortalShell portalName={portalName}>
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-50">
            Mentor Impact & Capacity
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
            Track your mentoring hours, active mentee load, broadcast webinars, and skill verifications.
          </p>
        </div>

        {error && <Alert tone="error">{error}</Alert>}

        {loading || !impact ? (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
            {[1, 2, 3].map((idx) => (
              <Card key={idx} className="p-5">
                <Skeleton className="h-16 w-full" />
              </Card>
            ))}
          </div>
        ) : (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
              <Card className="p-5">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-slate-500">Mentor Points</span>
                  <Award className="h-5 w-5 text-indigo-500" />
                </div>
                <p className="mt-2 text-3xl font-bold text-slate-900 dark:text-slate-50">
                  {impact.mentorPoints}
                </p>
              </Card>

              <Card className="p-5">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-slate-500">Mentoring Hours</span>
                  <Clock className="h-5 w-5 text-emerald-500" />
                </div>
                <p className="mt-2 text-3xl font-bold text-slate-900 dark:text-slate-50">
                  {impact.totalHours}h
                </p>
              </Card>

              <Card className="p-5">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-slate-500">Mentor Rating</span>
                  <Star className="h-5 w-5 text-amber-500" />
                </div>
                <p className="mt-2 text-3xl font-bold text-slate-900 dark:text-slate-50">
                  {impact.rating.toFixed(1)}
                </p>
              </Card>

              <Card className="p-5">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-slate-500">Active Mentees Gauge</span>
                  <Users className="h-5 w-5 text-sky-500" />
                </div>
                <p className="mt-2 text-2xl font-bold text-slate-900 dark:text-slate-50">
                  {impact.activeMenteesCount} / {impact.maxActiveMentees}
                </p>
                <div className="mt-2 h-2 w-full overflow-hidden rounded-full bg-slate-200 dark:bg-slate-800">
                  <div
                    className="h-full rounded-full bg-indigo-500 transition-all"
                    style={{ width: `${capacityRatio}%` }}
                  />
                </div>
              </Card>

              <Card className="p-5">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-slate-500">Broadcasts Hosted</span>
                  <Radio className="h-5 w-5 text-rose-500" />
                </div>
                <p className="mt-2 text-3xl font-bold text-slate-900 dark:text-slate-50">
                  {impact.broadcastsHosted}
                </p>
              </Card>

              <Card className="p-5">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-slate-500">Verifications & Completions</span>
                  <ShieldCheck className="h-5 w-5 text-teal-500" />
                </div>
                <div className="mt-2 flex items-center gap-3">
                  <Badge tone="brand">{impact.verificationsCompleted} verified</Badge>
                  <Badge tone="success">
                    <CheckCircle2 className="mr-1 h-3.5 w-3.5" />
                    {impact.completedMentorshipsCount} completed
                  </Badge>
                </div>
              </Card>
            </div>

            <Card className="p-5">
              <h2 className="mb-4 text-lg font-semibold text-slate-900 dark:text-slate-50">
                Mentor Directory Profile Settings
              </h2>
              <form onSubmit={handleSaveProfile} className="grid grid-cols-1 gap-4 md:grid-cols-2">
                <Input
                  label="Mentor Headline"
                  value={headline}
                  onChange={(e) => setHeadline(e.target.value)}
                  placeholder="e.g., Final-Year CSE · Backend & System Design Mentor"
                  required
                />
                <Input
                  label="Expertise Areas (comma-separated)"
                  value={expertiseText}
                  onChange={(e) => setExpertiseText(e.target.value)}
                  placeholder="Java, Spring Boot, System Design"
                  required
                />
                <Input
                  label="Mentoring Style"
                  value={mentoringStyle}
                  onChange={(e) => setMentoringStyle(e.target.value)}
                  placeholder="Hands-on code reviews & weekly mock interviews"
                />
                <Input
                  label="Languages (comma-separated)"
                  value={languagesText}
                  onChange={(e) => setLanguagesText(e.target.value)}
                />
                <Input
                  label="Max Active Mentees"
                  type="number"
                  min={1}
                  max={10}
                  value={maxActiveMentees}
                  onChange={(e) => setMaxActiveMentees(e.target.value)}
                />
                <label className="flex cursor-pointer items-center gap-2 self-end rounded-lg border border-slate-200 px-3 py-2.5 text-sm text-slate-700 dark:border-slate-700 dark:text-slate-200">
                  <input
                    type="checkbox"
                    checked={acceptingMentees}
                    onChange={(e) => setAcceptingMentees(e.target.checked)}
                    className="h-4 w-4 rounded border-slate-300"
                  />
                  Accepting new mentorship requests
                </label>
                <div className="md:col-span-2">
                  <Button type="submit" disabled={saving}>
                    {saving ? 'Saving...' : 'Save Mentor Profile'}
                  </Button>
                </div>
              </form>
            </Card>
          </>
        )}
      </div>
    </PortalShell>
  );
};
