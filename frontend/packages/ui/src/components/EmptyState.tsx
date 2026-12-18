import React from 'react';
import { EmptyCalendarSvg, EmptyInboxSvg, EmptySearchSvg } from './EduIllustrations';

export interface EmptyStateProps {
  variant?: 'search' | 'calendar' | 'inbox';
  title: string;
  description: string;
  action?: React.ReactNode;
  className?: string;
}

export const EmptyState: React.FC<EmptyStateProps> = ({
  variant = 'search',
  title,
  description,
  action,
  className = '',
}) => {
  const renderArt = () => {
    if (variant === 'calendar') return <EmptyCalendarSvg className="h-20 w-32" />;
    if (variant === 'inbox') return <EmptyInboxSvg className="h-20 w-32" />;
    return <EmptySearchSvg className="h-20 w-32" />;
  };

  return (
    <div
      className={`flex flex-col items-center justify-center gap-3 rounded-2xl border border-dashed border-mist/40 bg-frost/20 px-6 py-9 text-center dark:border-mist/25 dark:bg-dusk-950/50 ${className}`}
    >
      {renderArt()}
      <div className="max-w-md space-y-1">
        <p className="font-display text-base font-bold text-navy-900 dark:text-white">{title}</p>
        <p className="text-sm leading-relaxed text-mist-dark dark:text-mist-light">
          {description}
        </p>
      </div>
      {action && <div className="flex flex-wrap items-center justify-center gap-2 pt-1">{action}</div>}
    </div>
  );
};
