import React from 'react';
import { motion, useReducedMotion } from 'framer-motion';

export const PageTransition: React.FC<{
  children: React.ReactNode;
  className?: string;
}> = ({ children, className = '' }) => {
  const prefersReducedMotion = useReducedMotion();

  if (prefersReducedMotion) {
    return <div className={className}>{children}</div>;
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      exit={{ opacity: 0, y: -4 }}
      transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
      className={className}
    >
      {children}
    </motion.div>
  );
};

export const StaggerGrid: React.FC<{
  children: React.ReactNode;
  className?: string;
}> = ({ children, className = '' }) => {
  const prefersReducedMotion = useReducedMotion();

  if (prefersReducedMotion) {
    return <div className={className}>{children}</div>;
  }

  return (
    <motion.div
      initial="hidden"
      animate="visible"
      variants={{
        hidden: {},
        visible: {
          transition: { staggerChildren: 0.045 },
        },
      }}
      className={className}
    >
      {children}
    </motion.div>
  );
};

export const StaggerItem: React.FC<{
  children: React.ReactNode;
  className?: string;
}> = ({ children, className = '' }) => {
  const prefersReducedMotion = useReducedMotion();

  if (prefersReducedMotion) {
    return <div className={className}>{children}</div>;
  }

  return (
    <motion.div
      variants={{
        hidden: { opacity: 0, y: 10 },
        visible: {
          opacity: 1,
          y: 0,
          transition: { duration: 0.24, ease: [0.22, 1, 0.36, 1] },
        },
      }}
      className={className}
    >
      {children}
    </motion.div>
  );
};

export interface AmbientBackdropProps {
  variant?: 'frost' | 'navy';
  className?: string;
}

export const AmbientBackdrop: React.FC<AmbientBackdropProps> = ({
  variant = 'frost',
  className = '',
}) => {
  const prefersReducedMotion = useReducedMotion();

  return (
    <div
      aria-hidden="true"
      className={`pointer-events-none absolute inset-0 overflow-hidden ${className}`}
    >
      <motion.div
        animate={
          prefersReducedMotion
            ? undefined
            : { x: [0, 18, 0], y: [0, -14, 0], scale: [1, 1.05, 1] }
        }
        transition={{ duration: 16, repeat: Infinity, ease: 'easeInOut' }}
        className={`absolute -left-24 -top-24 h-80 w-80 rounded-full blur-3xl ${
          variant === 'navy'
            ? 'bg-mist/25 dark:bg-mist/15'
            : 'bg-frost/90 dark:bg-navy-600/35'
        }`}
      />
      <motion.div
        animate={
          prefersReducedMotion
            ? undefined
            : { x: [0, -20, 0], y: [0, 16, 0], scale: [1, 1.06, 1] }
        }
        transition={{ duration: 20, repeat: Infinity, ease: 'easeInOut' }}
        className={`absolute -bottom-24 -right-20 h-96 w-96 rounded-full blur-3xl ${
          variant === 'navy'
            ? 'bg-terracotta/20 dark:bg-champagne/10'
            : 'bg-champagne/65 dark:bg-terracotta/15'
        }`}
      />
    </div>
  );
};
