import React from 'react';
import { AlertCircle, AlertTriangle, CheckCircle2, Info } from 'lucide-react';

export type AlertTone = 'info' | 'success' | 'warning' | 'error';

const TONE_CLASSES: Record<AlertTone, string> = {
  info: 'border-mist/40 bg-frost/60 text-navy-900 dark:border-mist/30 dark:bg-navy-700/45 dark:text-frost',
  success:
    'border-emerald-300/70 bg-emerald-50/90 text-emerald-900 dark:border-emerald-700/50 dark:bg-emerald-950/45 dark:text-emerald-200',
  warning:
    'border-terracotta/40 bg-champagne/65 text-navy-900 dark:border-terracotta/45 dark:bg-terracotta/15 dark:text-champagne',
  error:
    'border-red-300/80 bg-red-50/90 text-red-900 dark:border-red-700/50 dark:bg-red-950/45 dark:text-red-200',
};

const TONE_ICON: Record<AlertTone, React.ReactNode> = {
  info: <Info className="h-4 w-4 shrink-0 text-navy-600 dark:text-frost" aria-hidden="true" />,
  success: (
    <CheckCircle2
      className="h-4 w-4 shrink-0 text-emerald-600 dark:text-emerald-400"
      aria-hidden="true"
    />
  ),
  warning: (
    <AlertTriangle
      className="h-4 w-4 shrink-0 text-terracotta-700 dark:text-champagne"
      aria-hidden="true"
    />
  ),
  error: (
    <AlertCircle className="h-4 w-4 shrink-0 text-red-600 dark:text-red-400" aria-hidden="true" />
  ),
};

export interface AlertProps {
  tone?: AlertTone;
  title?: string;
  className?: string;
  children: React.ReactNode;
}

export const Alert: React.FC<AlertProps> = ({
  tone = 'info',
  title,
  className = '',
  children,
}) => (
  <div
    role="alert"
    className={`flex items-start gap-2.5 rounded-xl border px-4 py-3 text-sm backdrop-blur-sm ${TONE_CLASSES[tone]} ${className}`}
  >
    <div className="mt-0.5">{TONE_ICON[tone]}</div>
    <div className="min-w-0 flex-1">
      {title && <p className="font-display font-semibold">{title}</p>}
      <div>{children}</div>
    </div>
  </div>
);
