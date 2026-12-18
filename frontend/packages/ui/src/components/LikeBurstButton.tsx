import React, { useState } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { Heart } from 'lucide-react';

export interface LikeBurstButtonProps {
  liked: boolean;
  count: number;
  onToggle: () => void;
  disabled?: boolean;
  label?: string;
  className?: string;
}

export const LikeBurstButton: React.FC<LikeBurstButtonProps> = ({
  liked,
  count,
  onToggle,
  disabled = false,
  label = 'Like skill',
  className = '',
}) => {
  const prefersReducedMotion = useReducedMotion();
  const [burstKey, setBurstKey] = useState(0);

  const handleClick = () => {
    if (!liked && !prefersReducedMotion) {
      setBurstKey((prev) => prev + 1);
    }
    onToggle();
  };

  return (
    <motion.button
      type="button"
      onClick={handleClick}
      disabled={disabled}
      aria-label={label}
      aria-pressed={liked}
      whileTap={!disabled && !prefersReducedMotion ? { scale: 0.92 } : undefined}
      className={`relative inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-terracotta/50 disabled:cursor-not-allowed disabled:opacity-60 ${
        liked
          ? 'border-terracotta/45 bg-champagne/80 text-terracotta-700 shadow-frost-sm dark:border-terracotta/50 dark:bg-terracotta/20 dark:text-champagne'
          : 'border-mist/35 bg-white/85 text-navy-700 hover:bg-frost/50 dark:border-mist/25 dark:bg-dusk-900/80 dark:text-frost dark:hover:bg-navy-700/60'
      } ${className}`}
    >
      {burstKey > 0 && !prefersReducedMotion && (
        <motion.span
          key={burstKey}
          aria-hidden="true"
          initial={{ scale: 0.5, opacity: 0.85 }}
          animate={{ scale: 1.9, opacity: 0 }}
          transition={{ duration: 0.45, ease: 'easeOut' }}
          className="pointer-events-none absolute left-3 h-4 w-4 rounded-full border-2 border-terracotta bg-champagne/50"
        />
      )}
      <motion.span
        animate={liked && !prefersReducedMotion ? { scale: [1, 1.28, 1] } : { scale: 1 }}
        transition={{ duration: 0.28 }}
        className="inline-flex"
      >
        <Heart
          className={`h-3.5 w-3.5 ${
            liked ? 'fill-terracotta text-terracotta' : 'text-mist-dark dark:text-mist-light'
          }`}
          aria-hidden="true"
        />
      </motion.span>
      <span className="font-mono tabular-nums">{count}</span>
    </motion.button>
  );
};
