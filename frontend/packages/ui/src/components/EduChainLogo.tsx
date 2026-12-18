import React from 'react';

export interface EduChainLogoProps {
  variant?: 'default' | 'navy' | 'light';
  compact?: boolean;
  showTagline?: boolean;
  size?: 'sm' | 'md' | 'lg';
  className?: string;
}

const SIZE_CLASSES: Record<'sm' | 'md' | 'lg', { box: string; icon: number; text: string }> = {
  sm: { box: 'h-8 w-8 rounded-xl', icon: 20, text: 'text-base' },
  md: { box: 'h-9 w-9 rounded-xl', icon: 22, text: 'text-lg' },
  lg: { box: 'h-11 w-11 rounded-2xl', icon: 26, text: 'text-xl' },
};

export const EduChainLogo: React.FC<EduChainLogoProps> = ({
  variant = 'default',
  compact = false,
  showTagline = false,
  size = 'md',
  className = '',
}) => {
  const s = SIZE_CLASSES[size];
  const isNavySurface = variant === 'navy';
  const isLightOnDark = variant === 'light' || variant === 'navy';

  return (
    <span className={`inline-flex items-center gap-2.5 select-none ${className}`}>
      <span
        className={`relative flex shrink-0 items-center justify-center shadow-frost-sm ${s.box} ${
          isNavySurface
            ? 'bg-white/12 ring-1 ring-white/25'
            : 'bg-gradient-to-br from-navy-600 via-navy-700 to-navy-900 ring-1 ring-mist/30'
        }`}
      >
        <svg
          width={s.icon}
          height={s.icon}
          viewBox="0 0 32 32"
          fill="none"
          aria-hidden="true"
          xmlns="http://www.w3.org/2000/svg"
        >
          {/* Left interlocking link */}
          <rect
            x="4.5"
            y="10.5"
            width="13"
            height="11"
            rx="5.5"
            transform="rotate(-22 11 16)"
            stroke="#D8E2F3"
            strokeWidth="2.4"
          />
          {/* Right interlocking link */}
          <rect
            x="14.5"
            y="10.5"
            width="13"
            height="11"
            rx="5.5"
            transform="rotate(-22 21 16)"
            stroke="#FDE4BC"
            strokeWidth="2.4"
          />
          {/* Ascending graduation spark */}
          <path
            d="M16 4.5L17.4 8.1L21 9.5L17.4 10.9L16 14.5L14.6 10.9L11 9.5L14.6 8.1L16 4.5Z"
            fill="#CB8B59"
          />
        </svg>
      </span>

      {!compact && (
        <span className="flex flex-col leading-none">
          <span
            className={`font-display font-extrabold tracking-tight ${s.text} ${
              isLightOnDark ? 'text-white' : 'text-navy-900 dark:text-white'
            }`}
          >
            Edu<span className="text-terracotta dark:text-champagne">Chain</span>
          </span>
          {showTagline && (
            <span
              className={`mt-0.5 text-[10px] font-medium tracking-wide ${
                isLightOnDark ? 'text-frost/75' : 'text-mist-dark dark:text-mist-light'
              }`}
            >
              Campus Skill Exchange
            </span>
          )}
        </span>
      )}
    </span>
  );
};
