import React from 'react';
import { motion, useReducedMotion, type HTMLMotionProps } from 'framer-motion';
import { Loader2 } from 'lucide-react';

export type ButtonVariant =
  | 'primary'
  | 'navy'
  | 'secondary'
  | 'champagne'
  | 'danger'
  | 'ghost';

export type ButtonSize = 'sm' | 'md' | 'lg';

export interface ButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  size?: ButtonSize;
  loading?: boolean;
  fullWidth?: boolean;
}

const VARIANT_CLASSES: Record<ButtonVariant, string> = {
  primary:
    'bg-terracotta text-white border border-terracotta-600/30 shadow-frost-sm hover:bg-terracotta-600 hover:shadow-terracotta-glow focus-visible:ring-terracotta/50',
  navy:
    'bg-navy-600 text-white border border-navy-700/40 shadow-frost-sm hover:bg-navy-700 focus-visible:ring-mist/60 dark:bg-frost dark:text-navy-900 dark:hover:bg-white',
  secondary:
    'border border-mist/45 bg-white/85 text-navy-700 shadow-frost-sm hover:bg-frost/55 focus-visible:ring-mist/50 dark:border-mist/30 dark:bg-dusk-900/85 dark:text-frost dark:hover:bg-navy-700/60',
  champagne:
    'border border-terracotta/30 bg-champagne text-navy-900 shadow-frost-sm hover:bg-champagne-deep focus-visible:ring-terracotta/40',
  danger:
    'bg-red-600 text-white border border-red-700/30 shadow-frost-sm hover:bg-red-700 focus-visible:ring-red-400',
  ghost:
    'text-navy-700 hover:bg-frost/50 focus-visible:ring-mist/50 dark:text-frost dark:hover:bg-navy-800/70',
};

const SIZE_CLASSES: Record<ButtonSize, string> = {
  sm: 'rounded-lg px-3 py-1.5 text-xs',
  md: 'rounded-xl px-4 py-2 text-sm',
  lg: 'rounded-xl px-5 py-2.5 text-sm',
};

export const Button: React.FC<ButtonProps> = ({
  variant = 'primary',
  size = 'md',
  loading = false,
  fullWidth = false,
  disabled,
  className = '',
  children,
  ...props
}) => {
  const prefersReducedMotion = useReducedMotion();
  const isDisabled = Boolean(disabled || loading);

  return (
    <motion.button
      whileTap={!isDisabled && !prefersReducedMotion ? { scale: 0.98 } : undefined}
      transition={{ duration: 0.12 }}
      disabled={isDisabled}
      className={`inline-flex items-center justify-center gap-2 font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 focus-visible:ring-offset-transparent disabled:cursor-not-allowed disabled:opacity-60 ${SIZE_CLASSES[size]} ${VARIANT_CLASSES[variant]} ${fullWidth ? 'w-full' : ''} ${className}`}
      {...(props as HTMLMotionProps<'button'>)}
    >
      {loading ? (
        <>
          <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
          <span>Please wait...</span>
        </>
      ) : (
        children
      )}
    </motion.button>
  );
};
