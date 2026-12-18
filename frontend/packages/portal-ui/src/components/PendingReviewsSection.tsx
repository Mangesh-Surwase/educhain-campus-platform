import React from 'react';
import type { PendingReviewItemDto } from '@educhain/api-client';
import { Badge, Button } from '@educhain/ui';
import { formatIstDateTime } from '@educhain/utils';
import { Star } from 'lucide-react';

export interface PendingReviewsSectionProps {
  items: PendingReviewItemDto[];
  onRateItem: (item: PendingReviewItemDto) => void;
}

export const PendingReviewsSection: React.FC<PendingReviewsSectionProps> = ({
  items,
  onRateItem,
}) => {
  if (items.length === 0) {
    return null;
  }

  return (
    <section
      aria-label="Pending Session Reviews"
      className="rounded-2xl border border-terracotta/35 bg-champagne/45 p-5 shadow-frost-sm dark:border-champagne/25 dark:bg-champagne/10"
    >
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Star className="h-4 w-4 fill-terracotta text-terracotta" aria-hidden="true" />
          <h2 className="font-display text-sm font-bold text-navy-900 dark:text-champagne">
            Share Post-Session Feedback ({items.length})
          </h2>
        </div>
        <Badge tone="terracotta">Rating-Driven Credits</Badge>
      </div>

      <ul className="space-y-2">
        {items.map((item) => (
          <li
            key={item.sessionId}
            className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-mist/30 bg-white/90 px-4 py-2.5 text-xs dark:border-mist/20 dark:bg-dusk-900/85"
          >
            <div className="space-y-0.5">
              <p className="font-semibold text-navy-900 dark:text-white">
                Rate {item.revieweeName}{' '}
                <span className="font-mono text-[11px] font-normal text-mist-dark dark:text-mist-light">
                  ({item.roleOfReviewee})
                </span>
              </p>
              <p className="font-mono text-[11px] text-mist-dark dark:text-mist-light">
                Session #{item.sessionId} · {formatIstDateTime(item.scheduledStart)} ·{' '}
                {item.effectiveMinutes} min overlap
              </p>
            </div>
            <Button type="button" size="sm" onClick={() => onRateItem(item)}>
              <Star className="h-3.5 w-3.5" aria-hidden="true" />
              Rate Session
            </Button>
          </li>
        ))}
      </ul>
    </section>
  );
};
