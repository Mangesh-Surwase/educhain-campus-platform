import React from 'react';
import { Link } from 'react-router-dom';
import type { SkillCardDto } from '@educhain/api-client';
import { Badge, Button, LikeBurstButton } from '@educhain/ui';
import {
  ArrowUpRight,
  Bookmark,
  MessageSquare,
  ShieldCheck,
  Star,
} from 'lucide-react';
import { SkillCoverBanner } from '../utils/skillVisuals';

export interface SkillCardProps {
  card: SkillCardDto;
  onToggleLike: (card: SkillCardDto) => void;
  onToggleBookmark: (card: SkillCardDto) => void;
  busy?: boolean;
}

export const SkillCard: React.FC<SkillCardProps> = ({
  card,
  onToggleLike,
  onToggleBookmark,
  busy = false,
}) => {
  const teacherInitials = (card.teacher?.fullName ?? `P${card.ownerId}`)
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase())
    .join('');

  return (
    <article className="group flex flex-col justify-between rounded-2xl border border-mist/30 bg-white/92 p-5 shadow-frost-sm backdrop-blur-md transition duration-200 hover:-translate-y-1 hover:border-terracotta/55 hover:shadow-frost-lg dark:border-mist/20 dark:bg-dusk-900/88">
      <div className="space-y-3.5">
        {card.thumbnailUrl ? (
          <div className="relative aspect-video overflow-hidden rounded-xl border border-mist/25">
            <img
              src={card.thumbnailUrl}
              alt={card.title}
              className="h-full w-full object-cover transition duration-300 group-hover:scale-[1.03]"
            />
            <div className="pointer-events-none absolute inset-0 bg-gradient-to-t from-dusk-950/75 via-transparent to-transparent" />
            <span className="absolute bottom-2.5 left-2.5 rounded-full bg-white/15 px-2.5 py-0.5 text-[11px] font-semibold text-champagne backdrop-blur-md">
              {card.categoryName}
            </span>
            <span className="absolute right-2.5 top-2.5 rounded-full bg-dusk-950/75 px-2.5 py-0.5 font-mono text-[11px] font-medium text-champagne backdrop-blur-sm">
              {card.mode === 'BOTH' ? 'HYBRID' : card.mode}
            </span>
          </div>
        ) : (
          <SkillCoverBanner
            categoryName={card.categoryName}
            skillName={card.skillName}
            mode={card.mode}
            level={card.level}
          />
        )}

        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-1.5">
            <Badge tone="brand">{card.skillName}</Badge>
            <Badge tone="neutral">{card.level}</Badge>
            {card.verifiedLevel && (
              <Badge tone="success">
                <ShieldCheck className="h-3 w-3" aria-hidden="true" />
                Verified {card.verifiedLevel}
              </Badge>
            )}
          </div>
          <span className="rounded-lg bg-champagne/65 px-2 py-0.5 font-mono text-xs font-semibold text-navy-900 dark:bg-champagne/20 dark:text-champagne">
            {card.creditRatePerHour} cr/hr
          </span>
        </div>

        <div>
          <Link
            to={`/skills/${card.id}`}
            className="font-display text-base font-bold text-navy-900 transition hover:text-terracotta-700 hover:underline dark:text-white dark:hover:text-champagne"
          >
            {card.title}
          </Link>
          <p className="mt-1 line-clamp-2 text-sm leading-relaxed text-mist-dark dark:text-mist-light">
            {card.description}
          </p>
        </div>

        {card.tags && card.tags.length > 0 && (
          <div className="flex flex-wrap gap-1.5">
            {card.tags.slice(0, 4).map((tag) => (
              <span
                key={tag}
                className="rounded-md border border-mist/20 bg-frost/30 px-2 py-0.5 font-mono text-[11px] text-navy-700 dark:bg-dusk-950/60 dark:text-frost"
              >
                #{tag}
              </span>
            ))}
          </div>
        )}
      </div>

      <div className="mt-4 space-y-3 border-t border-mist/20 pt-3.5">
        <div className="flex items-center justify-between gap-2 text-xs">
          <Link
            to={`/u/${card.ownerId}`}
            className="flex min-w-0 items-center gap-2 text-navy-800 hover:underline dark:text-frost"
          >
            {card.teacher?.avatarUrl ? (
              <img
                src={card.teacher.avatarUrl}
                alt={card.teacher.fullName}
                className="h-6 w-6 shrink-0 rounded-full object-cover ring-1 ring-mist/40"
              />
            ) : (
              <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-navy-600 font-display text-[10px] font-bold text-champagne">
                {teacherInitials}
              </span>
            )}
            <span className="truncate font-semibold">
              {card.teacher?.fullName ?? 'Verified Instructor'}
            </span>
            {card.teacher?.departmentCode && (
              <span className="shrink-0 font-mono text-[11px] text-mist-dark dark:text-mist-light">
                · {card.teacher.departmentCode}
              </span>
            )}
          </Link>

          <span className="inline-flex shrink-0 items-center gap-1 font-mono text-xs font-medium text-navy-800 dark:text-champagne">
            <Star className="h-3.5 w-3.5 fill-terracotta text-terracotta" aria-hidden="true" />
            {card.avgRating} ({card.sessionsCount})
          </span>
        </div>

        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <LikeBurstButton
              liked={card.likedByMe}
              count={card.likesCount}
              disabled={busy}
              label={card.likedByMe ? `Liked (${card.likesCount})` : `Like (${card.likesCount})`}
              onToggle={() => onToggleLike(card)}
            />
            <Button
              type="button"
              size="sm"
              variant={card.bookmarkedByMe ? 'champagne' : 'ghost'}
              disabled={busy}
              onClick={() => onToggleBookmark(card)}
            >
              <Bookmark
                className={`h-3.5 w-3.5 ${card.bookmarkedByMe ? 'fill-terracotta text-terracotta' : ''}`}
                aria-hidden="true"
              />
              {card.bookmarkedByMe ? 'Saved' : 'Save'}
            </Button>
          </div>

          <Link
            to={`/skills/${card.id}`}
            className="inline-flex items-center gap-1 text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne"
          >
            <MessageSquare className="h-3.5 w-3.5" aria-hidden="true" />
            <span>{card.commentsCount} Q&A</span>
            <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
          </Link>
        </div>
      </div>
    </article>
  );
};
