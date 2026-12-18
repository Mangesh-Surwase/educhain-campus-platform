import React from 'react';

export type BadgeTone =
  | 'neutral'
  | 'brand'
  | 'success'
  | 'warning'
  | 'danger'
  | 'frost'
  | 'champagne'
  | 'terracotta'
  | 'navy';

const BADGE_CLASSES: Record<BadgeTone, string> = {
  neutral:
    'bg-navy-50 text-navy-700 border border-mist/25 dark:bg-dusk-800 dark:text-frost dark:border-mist/20',
  brand:
    'bg-frost/85 text-navy-700 border border-mist/35 dark:bg-navy-600/60 dark:text-frost dark:border-mist/30',
  frost:
    'bg-frost text-navy-700 border border-frost-deep dark:bg-navy-700/70 dark:text-frost',
  champagne:
    'bg-champagne text-navy-900 border border-terracotta/30 dark:bg-champagne/20 dark:text-champagne',
  terracotta:
    'bg-terracotta/15 text-terracotta-700 border border-terracotta/35 dark:bg-terracotta/20 dark:text-champagne',
  navy: 'bg-navy-600 text-white border border-navy-700/40',
  success:
    'bg-emerald-50 text-emerald-800 border border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-700/40',
  warning:
    'bg-amber-50 text-amber-800 border border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-700/40',
  danger:
    'bg-red-50 text-red-800 border border-red-200 dark:bg-red-950/50 dark:text-red-300 dark:border-red-700/40',
};

export interface BadgeProps {
  tone?: BadgeTone;
  className?: string;
  children: React.ReactNode;
}

export const Badge: React.FC<BadgeProps> = ({
  tone = 'neutral',
  className = '',
  children,
}) => (
  <span
    className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-medium ${BADGE_CLASSES[tone]} ${className}`}
  >
    {children}
  </span>
);
