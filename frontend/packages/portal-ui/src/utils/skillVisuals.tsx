import React from 'react';
import {
  Award,
  BookOpen,
  Briefcase,
  Code2,
  Cpu,
  Database,
  Globe,
  Layers,
  Medal,
  Palette,
  Server,
  ShieldCheck,
  Terminal,
  Trophy,
} from 'lucide-react';

export interface SkillVisualTheme {
  icon: React.ComponentType<{ className?: string }>;
  gradientClass: string;
  accentDot: string;
}

export function resolveSkillVisualTheme(nameOrCategory?: string | null): SkillVisualTheme {
  const key = (nameOrCategory ?? '').toLowerCase();

  if (/java|spring|backend|api|microservice|node|go|rust/.test(key)) {
    return {
      icon: Server,
      gradientClass: 'from-navy-700 via-navy-600 to-dusk-900',
      accentDot: 'bg-terracotta',
    };
  }
  if (/react|frontend|web|html|css|typescript|javascript|next/.test(key)) {
    return {
      icon: Code2,
      gradientClass: 'from-navy-600 via-mist-dark to-navy-800',
      accentDot: 'bg-champagne',
    };
  }
  if (/docker|cloud|devops|kubernetes|aws|linux|git/.test(key)) {
    return {
      icon: Terminal,
      gradientClass: 'from-dusk-950 via-navy-700 to-navy-600',
      accentDot: 'bg-frost',
    };
  }
  if (/sql|db|database|mongo|redis|data|analytics/.test(key)) {
    return {
      icon: Database,
      gradientClass: 'from-navy-800 via-navy-600 to-mist-dark',
      accentDot: 'bg-champagne',
    };
  }
  if (/ai|ml|python|machine|deep|vision|nlp/.test(key)) {
    return {
      icon: Cpu,
      gradientClass: 'from-dusk-900 via-navy-700 to-terracotta-700',
      accentDot: 'bg-terracotta',
    };
  }
  if (/design|ui|ux|figma|product|graphic/.test(key)) {
    return {
      icon: Palette,
      gradientClass: 'from-navy-700 via-terracotta-700 to-navy-900',
      accentDot: 'bg-champagne',
    };
  }
  if (/dsa|algo|system|architecture|interview|placement/.test(key)) {
    return {
      icon: Layers,
      gradientClass: 'from-navy-900 via-navy-600 to-terracotta-700',
      accentDot: 'bg-champagne',
    };
  }
  if (/network|security|cyber/.test(key)) {
    return {
      icon: Globe,
      gradientClass: 'from-dusk-950 via-navy-800 to-mist-dark',
      accentDot: 'bg-frost',
    };
  }

  return {
    icon: BookOpen,
    gradientClass: 'from-navy-700 via-navy-600 to-dusk-900',
    accentDot: 'bg-champagne',
  };
}

export const SkillTagChip: React.FC<{
  label: string;
  variant?: 'known' | 'wanted' | 'navy';
}> = ({ label, variant = 'known' }) => {
  const { icon: Icon } = resolveSkillVisualTheme(label);

  const classes =
    variant === 'navy'
      ? 'border-white/20 bg-white/10 text-champagne'
      : variant === 'wanted'
        ? 'border-terracotta/30 bg-champagne/45 text-navy-900 dark:border-champagne/25 dark:bg-champagne/15 dark:text-champagne'
        : 'border-mist/35 bg-frost/55 text-navy-800 dark:border-mist/25 dark:bg-navy-800/75 dark:text-frost';

  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-xs font-medium ${classes}`}
    >
      <Icon className="h-3 w-3 shrink-0 text-terracotta" aria-hidden="true" />
      <span>{label}</span>
    </span>
  );
};

export interface SkillCoverBannerProps {
  title?: string;
  categoryName: string;
  skillName: string;
  mode?: string;
  level?: string;
  compact?: boolean;
}

export const SkillCoverBanner: React.FC<SkillCoverBannerProps> = ({
  categoryName,
  skillName,
  mode,
  level,
  compact = false,
}) => {
  const { icon: Icon, gradientClass, accentDot } = resolveSkillVisualTheme(
    `${skillName} ${categoryName}`,
  );

  return (
    <div
      className={`relative overflow-hidden rounded-xl border border-mist/25 bg-gradient-to-br ${gradientClass} ${
        compact ? 'h-28 p-3' : 'aspect-video p-4'
      } text-white`}
    >
      <div className="pointer-events-none absolute -right-8 -top-8 h-28 w-28 rounded-full bg-champagne/20 blur-xl" />
      <div className="pointer-events-none absolute -bottom-10 -left-6 h-24 w-24 rounded-full bg-terracotta/25 blur-xl" />
      <svg
        viewBox="0 0 240 120"
        fill="none"
        aria-hidden="true"
        className="pointer-events-none absolute inset-0 h-full w-full opacity-20"
      >
        <circle cx="204" cy="28" r="36" stroke="#FDE4BC" strokeWidth="1" strokeDasharray="4 4" />
        <path d="M18 98 Q 92 64 176 92 T 236 68" stroke="#D8E2F3" strokeWidth="1.2" />
      </svg>

      <div className="relative z-10 flex h-full flex-col justify-between">
        <div className="flex items-center justify-between gap-2">
          <span className="inline-flex items-center gap-1.5 rounded-full bg-white/12 px-2.5 py-0.5 text-[11px] font-semibold text-champagne backdrop-blur-sm">
            <span className={`h-1.5 w-1.5 rounded-full ${accentDot}`} />
            {categoryName}
          </span>
          {mode && (
            <span className="rounded-full bg-dusk-950/65 px-2.5 py-0.5 font-mono text-[10px] font-semibold text-frost backdrop-blur-sm">
              {mode === 'BOTH' ? 'HYBRID' : mode}
            </span>
          )}
        </div>

        <div className="flex items-end justify-between gap-2">
          <div className="flex items-center gap-2.5">
            <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-white/14 ring-1 ring-white/25 backdrop-blur-sm">
              <Icon className="h-4 w-4 text-champagne" aria-hidden="true" />
            </span>
            <div className="min-w-0">
              <p className="truncate font-display text-sm font-bold text-white">{skillName}</p>
              {level && (
                <p className="font-mono text-[10px] uppercase tracking-wider text-frost/80">
                  {level} Track
                </p>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export function resolveAchievementRibbon(category: string): {
  icon: React.ComponentType<{ className?: string }>;
  bannerClass: string;
  label: string;
} {
  switch (category) {
    case 'HACKATHON':
      return {
        icon: Trophy,
        bannerClass: 'from-navy-700 via-navy-600 to-terracotta-700 text-champagne',
        label: 'Hackathon Honor',
      };
    case 'PLACEMENT':
      return {
        icon: Briefcase,
        bannerClass: 'from-dusk-900 via-navy-700 to-navy-600 text-champagne',
        label: 'Campus Placement',
      };
    case 'CERTIFICATION':
      return {
        icon: ShieldCheck,
        bannerClass: 'from-navy-600 via-mist-dark to-navy-800 text-white',
        label: 'Verified Credential',
      };
    case 'COMPETITION':
      return {
        icon: Medal,
        bannerClass: 'from-navy-800 via-navy-600 to-terracotta-700 text-champagne',
        label: 'Competition Award',
      };
    default:
      return {
        icon: Award,
        bannerClass: 'from-navy-700 via-navy-600 to-dusk-900 text-champagne',
        label: 'Campus Achievement',
      };
  }
}
