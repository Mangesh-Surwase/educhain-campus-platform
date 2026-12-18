import React, { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { EduChainApiError, type PublicTranscriptResponse } from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import { Alert, Badge, Button, Card, EduChainLogo, ThemeToggle } from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import { Award, ExternalLink, Printer, ShieldCheck } from 'lucide-react';
import { resolveAchievementRibbon, SkillTagChip } from '../utils/skillVisuals';

export interface PublicTranscriptPageProps {
  portalName: string;
}

export const PublicTranscriptPage: React.FC<PublicTranscriptPageProps> = ({ portalName }) => {
  const { slug } = useParams<{ slug: string }>();
  const { userApi, isAuthenticated } = useAuth();

  const [transcript, setTranscript] = useState<PublicTranscriptResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    if (!slug) {
      setError('Transcript link is invalid or incomplete.');
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    userApi
      .getPublicTranscript(slug)
      .then((res) => {
        if (active) {
          setTranscript(res);
        }
      })
      .catch((err) => {
        if (active) {
          setError(EduChainApiError.fromAxiosError(err).message);
          setTranscript(null);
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
  }, [slug, userApi]);

  return (
    <div className="min-h-screen bg-frost-soft text-navy-900 dark:bg-dusk-950 dark:text-frost-soft print:min-h-0 print:bg-white print:text-black">
      <header className="sticky top-0 z-20 border-b border-mist/25 bg-white/85 backdrop-blur-xl dark:border-mist/20 dark:bg-dusk-950/85 print:hidden">
        <div className="mx-auto flex max-w-4xl flex-wrap items-center justify-between gap-4 px-6 py-4">
          <div className="flex items-center gap-3">
            <Link to="/">
              <EduChainLogo size="sm" />
            </Link>
            <Badge tone="brand">{portalName}</Badge>
            <span className="hidden text-sm text-mist-dark dark:text-mist-light sm:inline">
              Public Skill Transcript
            </span>
          </div>
          <div className="flex items-center gap-2">
            <ThemeToggle />
            {transcript && (
              <Button type="button" variant="champagne" size="sm" onClick={() => window.print()}>
                <Printer className="h-3.5 w-3.5" aria-hidden="true" />
                Print / Save PDF
              </Button>
            )}
            <Link to={isAuthenticated ? '/' : '/login'}>
              <Button variant="primary" size="sm">
                {isAuthenticated ? 'Back to Portal' : 'Sign In'}
              </Button>
            </Link>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-4xl px-6 py-8 print:max-w-none print:p-0">
        {loading ? (
          <Card>
            <p className="text-sm text-mist-dark dark:text-mist-light">
              Loading public skill transcript...
            </p>
          </Card>
        ) : error ? (
          <Alert tone="error" title="Transcript Unavailable">
            {error}
          </Alert>
        ) : (
          transcript && (
            <article className="space-y-6 overflow-hidden rounded-3xl border border-mist/30 bg-white shadow-frost-md dark:border-mist/25 dark:bg-dusk-900 print:rounded-none print:border-0 print:bg-white print:text-black print:shadow-none">
              {/* Top Navy Banner (Clean Light Print Header) */}
              <div className="border-b border-mist/25 bg-navy-600 p-8 text-white print:border-b-2 print:border-navy-900 print:bg-white print:p-4 print:text-black">
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div className="space-y-1.5">
                    <p className="inline-flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider text-champagne print:text-navy-900">
                      <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                      EduChain Verified Campus Skill Transcript
                    </p>
                    <h1 className="font-display text-3xl font-bold tracking-tight">
                      {transcript.fullName}
                    </h1>
                    <p className="text-sm text-frost/90 print:text-slate-700">
                      {transcript.departmentCode ? `${transcript.departmentCode} – ` : ''}
                      {transcript.departmentName ?? 'Department'}
                      {transcript.yearOfStudy ? ` · Year ${transcript.yearOfStudy}` : ''}
                      {transcript.division ? ` (Division ${transcript.division})` : ''}
                    </p>
                  </div>

                  <div className="text-left sm:text-right">
                    <Badge tone="success">Reliability {transcript.reliabilityScore}</Badge>
                    <p className="mt-2 font-mono text-xs text-frost/85 print:text-slate-600">
                      Generated {formatIstDateTime(transcript.generatedAt)}
                    </p>
                    <p className="font-mono text-xs text-champagne/90 print:text-slate-500">
                      ID: {transcript.transcriptSlug}
                    </p>
                  </div>
                </div>
              </div>

              <div className="space-y-6 p-8 pt-2 print:p-4">
                {transcript.bio && (
                  <section className="space-y-1.5">
                    <h2 className="text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light print:text-slate-600">
                      Summary
                    </h2>
                    <p className="text-sm leading-relaxed text-navy-800 dark:text-frost print:text-slate-800">
                      {transcript.bio}
                    </p>
                  </section>
                )}

                <section className="space-y-2.5">
                  <h2 className="text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light print:text-slate-600">
                    Skills & Competencies
                  </h2>
                  <div className="flex flex-wrap gap-2">
                    {(transcript.skillsKnownSummary ?? []).length === 0 ? (
                      <span className="text-sm text-mist-dark">No skills recorded.</span>
                    ) : (
                      transcript.skillsKnownSummary.map((skill) => (
                        <SkillTagChip key={skill} label={skill} variant="known" />
                      ))
                    )}
                  </div>
                </section>

                <section className="space-y-3">
                  <h2 className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider text-mist-dark dark:text-mist-light print:text-slate-600">
                    <Award className="h-4 w-4 text-terracotta print:hidden" aria-hidden="true" />
                    Verified Achievements & Certifications
                  </h2>
                  {(transcript.achievements ?? []).length === 0 ? (
                    <p className="text-sm text-mist-dark">No achievements recorded yet.</p>
                  ) : (
                    <ul className="grid grid-cols-1 gap-3 md:grid-cols-2 print:grid-cols-1">
                      {transcript.achievements.map((item) => {
                        const ribbon = resolveAchievementRibbon(item.category);
                        const RibbonIcon = ribbon.icon;
                        return (
                          <li
                            key={item.id}
                            className="overflow-hidden rounded-2xl border border-mist/25 bg-frost/20 dark:bg-dusk-950/50 print:break-inside-avoid print:rounded-lg print:border-slate-300 print:bg-white"
                          >
                            <div
                              className={`flex items-center justify-between bg-gradient-to-r px-4 py-2 ${ribbon.bannerClass} print:border-b print:border-slate-200 print:bg-none print:text-black`}
                            >
                              <span className="inline-flex items-center gap-1.5 text-xs font-semibold">
                                <RibbonIcon className="h-3.5 w-3.5" aria-hidden="true" />
                                {ribbon.label}
                              </span>
                              <Badge tone="neutral">{item.category}</Badge>
                            </div>
                            <div className="p-4">
                              <div className="flex flex-wrap items-center justify-between gap-2">
                                <span className="font-display font-semibold text-navy-900 dark:text-white print:text-black">
                                  {item.title}
                                </span>
                                {item.achievedDate && (
                                  <span className="font-mono text-xs text-mist-dark dark:text-mist-light print:text-slate-600">
                                    {item.achievedDate}
                                  </span>
                                )}
                              </div>
                              {item.issuer && (
                                <p className="mt-1 text-xs font-medium text-navy-700 dark:text-champagne print:text-slate-700">
                                  Issued by {item.issuer}
                                </p>
                              )}
                              {item.description && (
                                <p className="mt-1 text-sm text-mist-dark dark:text-mist-light print:text-slate-800">
                                  {item.description}
                                </p>
                              )}
                              {item.proofUrl && (
                                <a
                                  href={item.proofUrl}
                                  target="_blank"
                                  rel="noreferrer"
                                  className="mt-2 inline-flex items-center gap-1 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne print:hidden"
                                >
                                  View Certificate / Proof
                                  <ExternalLink className="h-3 w-3" aria-hidden="true" />
                                </a>
                              )}
                            </div>
                          </li>
                        );
                      })}
                    </ul>
                  )}
                </section>

                {(transcript.githubUrl || transcript.linkedinUrl || transcript.portfolioUrl) && (
                  <section className="space-y-1.5 border-t border-mist/25 pt-4 text-xs text-mist-dark dark:text-mist-light print:border-slate-300 print:text-slate-700">
                    <h2 className="font-semibold uppercase tracking-wider">External Profiles</h2>
                    {transcript.githubUrl && (
                      <p>
                        GitHub:{' '}
                        <a
                          href={transcript.githubUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="font-mono text-navy-700 hover:underline dark:text-frost print:text-black"
                        >
                          {transcript.githubUrl}
                        </a>
                      </p>
                    )}
                    {transcript.linkedinUrl && (
                      <p>
                        LinkedIn:{' '}
                        <a
                          href={transcript.linkedinUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="font-mono text-navy-700 hover:underline dark:text-frost print:text-black"
                        >
                          {transcript.linkedinUrl}
                        </a>
                      </p>
                    )}
                    {transcript.portfolioUrl && (
                      <p>
                        Portfolio:{' '}
                        <a
                          href={transcript.portfolioUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="font-mono text-navy-700 hover:underline dark:text-frost print:text-black"
                        >
                          {transcript.portfolioUrl}
                        </a>
                      </p>
                    )}
                  </section>
                )}
              </div>
            </article>
          )
        )}
      </main>
    </div>
  );
};
