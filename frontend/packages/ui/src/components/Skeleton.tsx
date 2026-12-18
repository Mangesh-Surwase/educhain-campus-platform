import React from 'react';

export interface SkeletonProps {
  className?: string;
}

export const Skeleton: React.FC<SkeletonProps> = ({ className = 'h-4 w-full' }) => (
  <div
    aria-hidden="true"
    className={`ec-skeleton-shimmer rounded-lg ${className}`}
  />
);

export const SkeletonCard: React.FC<{ className?: string }> = ({ className = '' }) => (
  <div
    aria-hidden="true"
    className={`rounded-2xl border border-mist/25 bg-white/80 p-5 shadow-frost-sm dark:border-mist/20 dark:bg-dusk-900/80 ${className}`}
  >
    <div className="mb-4 flex items-center justify-between gap-3">
      <Skeleton className="h-5 w-24 rounded-full" />
      <Skeleton className="h-5 w-16 rounded-full" />
    </div>
    <Skeleton className="mb-2 h-6 w-3/4" />
    <Skeleton className="mb-4 h-4 w-full" />
    <div className="flex items-center justify-between pt-2">
      <Skeleton className="h-4 w-28" />
      <Skeleton className="h-8 w-20 rounded-xl" />
    </div>
  </div>
);
