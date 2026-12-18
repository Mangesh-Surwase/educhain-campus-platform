import React from 'react';

export type CardVariant = 'default' | 'glass' | 'champagne' | 'navy';

export interface CardProps {
  title?: string;
  subtitle?: string;
  variant?: CardVariant;
  hoverable?: boolean;
  action?: React.ReactNode;
  className?: string;
  children: React.ReactNode;
}

const CARD_VARIANTS: Record<CardVariant, string> = {
  default:
    'border-mist/25 bg-white/90 text-navy-900 backdrop-blur-md shadow-frost-sm dark:border-mist/20 dark:bg-dusk-900/85 dark:text-frost-soft',
  glass:
    'border-frost/80 bg-frost/35 text-navy-900 backdrop-blur-xl shadow-frost-sm dark:border-mist/25 dark:bg-dusk-900/65 dark:text-frost-soft',
  champagne:
    'border-terracotta/30 bg-champagne/45 text-navy-900 backdrop-blur-md shadow-frost-sm dark:border-champagne/25 dark:bg-champagne/10 dark:text-frost-soft',
  navy: 'border-mist/30 bg-navy-600 text-white shadow-frost-md',
};

export const Card: React.FC<CardProps> = ({
  title,
  subtitle,
  variant = 'default',
  hoverable = false,
  action,
  className = '',
  children,
}) => {
  const isNavy = variant === 'navy';

  return (
    <div
      className={`rounded-2xl border p-6 transition-all duration-200 ${CARD_VARIANTS[variant]} ${
        hoverable ? 'hover:-translate-y-0.5 hover:shadow-frost-md' : ''
      } ${className}`}
    >
      {(title || subtitle || action) && (
        <div className="mb-4 flex items-start justify-between gap-4">
          <div className="space-y-1">
            {title && (
              <h2
                className={`font-display text-lg font-semibold ${
                  isNavy ? 'text-white' : 'text-navy-900 dark:text-frost-soft'
                }`}
              >
                {title}
              </h2>
            )}
            {subtitle && (
              <p
                className={`text-sm ${
                  isNavy ? 'text-frost/90' : 'text-mist-dark dark:text-mist-light'
                }`}
              >
                {subtitle}
              </p>
            )}
          </div>
          {action && <div className="shrink-0">{action}</div>}
        </div>
      )}
      {children}
    </div>
  );
};
