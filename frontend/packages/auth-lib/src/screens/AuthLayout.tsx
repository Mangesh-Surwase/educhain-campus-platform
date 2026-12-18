import React from 'react';
import { Link } from 'react-router-dom';
import type { PortalAudience } from '@educhain/api-client';
import {
  AmbientBackdrop,
  Badge,
  Card,
  CollaborationHeroSvg,
  EduChainLogo,
  PageTransition,
  ThemeToggle,
} from '@educhain/ui';
import { ArrowLeft, CheckCircle2, ShieldCheck } from 'lucide-react';
import {
  getPortalDescriptor,
  getPortalDescriptors,
  inferPortalFromLabel,
} from '../portalMeta';

export interface AuthLayoutProps {
  portalLabel: string;
  title: string;
  subtitle: string;
  portalMode?: PortalAudience;
  children: React.ReactNode;
}

export const AuthLayout: React.FC<AuthLayoutProps> = ({
  portalLabel,
  title,
  subtitle,
  portalMode,
  children,
}) => {
  const resolvedPortal = portalMode ?? inferPortalFromLabel(portalLabel);
  const descriptor = getPortalDescriptor(resolvedPortal);
  const allPortals = getPortalDescriptors();

  return (
    <div className="relative min-h-screen overflow-hidden bg-frost-soft px-4 py-8 text-navy-900 dark:bg-dusk-950 dark:text-frost-soft sm:px-6 lg:px-8">
      <AmbientBackdrop variant={resolvedPortal === 'mentor' ? 'navy' : 'frost'} />

      <div className="relative z-10 mx-auto grid w-full max-w-6xl items-stretch gap-6 lg:grid-cols-12">
        {/* Left Editorial Deep Navy Panel */}
        <aside className="relative flex flex-col justify-between overflow-hidden rounded-3xl border border-mist/25 bg-gradient-to-br from-navy-600 via-navy-700 to-dusk-900 p-7 text-white shadow-frost-lg lg:col-span-5 lg:p-9">
          <AmbientBackdrop variant="navy" />

          <div className="relative z-10 space-y-6">
            <div className="flex items-center justify-between gap-3">
              <Link
                to="/"
                className="inline-flex items-center gap-1.5 text-xs font-medium text-frost/90 transition hover:text-white"
              >
                <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
                Back to landing
              </Link>
              <span className="rounded-full bg-white/10 px-2.5 py-0.5 text-xs font-medium text-champagne">
                {descriptor.shortLabel}
              </span>
            </div>

            <div>
              <EduChainLogo variant="navy" size="md" showTagline />
              <p className="mt-2 text-xs font-medium text-champagne/90">{descriptor.eyebrow}</p>
            </div>

            {/* Layered Illustration Card */}
            <div className="overflow-hidden rounded-2xl border border-white/15 bg-white/8 p-3 backdrop-blur-sm">
              <CollaborationHeroSvg className="h-28 w-full" />
            </div>

            <div className="space-y-2">
              <h2 className="font-display text-2xl font-bold leading-snug text-white">
                {descriptor.headline}
              </h2>
              <p className="text-sm leading-relaxed text-frost/85">{descriptor.description}</p>
            </div>

            <ul className="space-y-2.5 pt-1 text-xs text-frost/90">
              {descriptor.highlights.map((highlight) => (
                <li key={highlight} className="flex items-start gap-2">
                  <CheckCircle2
                    className="mt-0.5 h-4 w-4 shrink-0 text-champagne"
                    aria-hidden="true"
                  />
                  <span>{highlight}</span>
                </li>
              ))}
            </ul>
          </div>

          {/* Portal Switcher & Security Footer */}
          <div className="relative z-10 mt-8 space-y-3 border-t border-white/15 pt-4">
            <div className="flex items-center gap-1.5 font-mono text-[11px] text-frost/80">
              <ShieldCheck className="h-3.5 w-3.5 text-terracotta" aria-hidden="true" />
              <span>PRN-Verified · Role-Protected Portal</span>
            </div>
            <div>
              <p className="mb-2 text-[11px] font-semibold uppercase tracking-wider text-frost/70">
                Switch EduChain Portal
              </p>
              <div className="flex flex-wrap gap-1.5">
                {allPortals.map((item) => {
                  const isCurrent = item.id === resolvedPortal;
                  return (
                    <a
                      key={item.id}
                      href={item.defaultUrl}
                      aria-current={isCurrent ? 'page' : undefined}
                      className={`rounded-lg px-2.5 py-1 text-xs font-medium transition ${
                        isCurrent
                          ? 'bg-terracotta text-white shadow-frost-sm'
                          : 'bg-white/10 text-frost/85 hover:bg-white/20'
                      }`}
                    >
                      {item.shortLabel}
                    </a>
                  );
                })}
              </div>
            </div>
          </div>
        </aside>

        {/* Right Frosted Auth Card */}
        <section className="flex flex-col justify-center lg:col-span-7">
          <div className="mx-auto w-full max-w-lg space-y-4">
            <div className="flex items-center justify-between gap-3">
              <div className="flex items-center gap-2">
                <Badge tone="brand">{portalLabel}</Badge>
                <span className="text-xs font-medium text-mist-dark dark:text-mist-light">
                  {descriptor.eyebrow}
                </span>
              </div>
              <ThemeToggle />
            </div>

            <PageTransition>
              <Card
                variant="glass"
                title={title}
                subtitle={subtitle}
                className="shadow-frost-lg"
              >
                {children}
              </Card>
            </PageTransition>
          </div>
        </section>
      </div>
    </div>
  );
};
