import React, { useId } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { AnimatedCounter } from './AnimatedCounter';

export interface ProgressRingProps {
  value: number;
  size?: number;
  strokeWidth?: number;
  label?: string;
  sublabel?: string;
  tone?: 'navy' | 'light';
  className?: string;
}

export const ProgressRing: React.FC<ProgressRingProps> = ({
  value,
  size = 112,
  strokeWidth = 9,
  label = 'Readiness',
  sublabel,
  tone = 'light',
  className = '',
}) => {
  const gradId = useId();
  const prefersReducedMotion = useReducedMotion();
  const clamped = Math.max(0, Math.min(100, Math.round(value)));
  const radius = (size - strokeWidth) / 2;
  const circumference = 2 * Math.PI * radius;
  const targetOffset = circumference - (clamped / 100) * circumference;

  const isDarkSurface = tone === 'navy';

  return (
    <div
      className={`relative inline-flex flex-col items-center justify-center ${className}`}
      style={{ width: size, height: size }}
    >
      <svg
        width={size}
        height={size}
        viewBox={`0 0 ${size} ${size}`}
        className="-rotate-90"
        aria-hidden="true"
      >
        <defs>
          <linearGradient id={gradId} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#CB8B59" />
            <stop offset="100%" stopColor="#FDE4BC" />
          </linearGradient>
        </defs>
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          fill="none"
          stroke={isDarkSurface ? 'rgba(255,255,255,0.16)' : 'rgba(125,147,178,0.25)'}
          strokeWidth={strokeWidth}
        />
        <motion.circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          fill="none"
          stroke={`url(#${gradId})`}
          strokeWidth={strokeWidth}
          strokeLinecap="round"
          strokeDasharray={circumference}
          initial={prefersReducedMotion ? false : { strokeDashoffset: circumference }}
          animate={{ strokeDashoffset: targetOffset }}
          transition={{ duration: 0.75, ease: [0.22, 1, 0.36, 1] }}
        />
      </svg>

      <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center text-center">
        <AnimatedCounter
          value={clamped}
          suffix="%"
          durationMs={500}
          className={`font-display text-xl font-extrabold leading-none ${
            isDarkSurface ? 'text-white' : 'text-navy-900 dark:text-white'
          }`}
        />
        <span
          className={`mt-1 text-[10px] font-semibold uppercase tracking-wider ${
            isDarkSurface ? 'text-champagne' : 'text-mist-dark dark:text-mist-light'
          }`}
        >
          {label}
        </span>
        {sublabel && (
          <span
            className={`text-[9px] font-medium ${
              isDarkSurface ? 'text-frost/75' : 'text-navy-600 dark:text-frost/75'
            }`}
          >
            {sublabel}
          </span>
        )}
      </div>
    </div>
  );
};
