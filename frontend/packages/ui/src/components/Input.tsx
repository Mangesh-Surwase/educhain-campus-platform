import React from 'react';

export interface InputProps extends React.InputHTMLAttributes<HTMLInputElement> {
  label: string;
  error?: string;
  hint?: string;
  mono?: boolean;
}

export const Input = React.forwardRef<HTMLInputElement, InputProps>(
  ({ label, error, hint, mono = false, id, className = '', ...props }, ref) => {
    const inputId = id ?? `field-${label.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`;
    return (
      <div className="space-y-1.5">
        <label
          htmlFor={inputId}
          className="block text-sm font-medium text-navy-700 dark:text-frost"
        >
          {label}
        </label>
        <input
          id={inputId}
          ref={ref}
          aria-invalid={Boolean(error)}
          className={`w-full rounded-xl border bg-white/90 px-3.5 py-2.5 text-sm text-navy-900 shadow-frost-sm transition placeholder:text-mist focus:outline-none focus:ring-2 dark:bg-dusk-900/90 dark:text-frost-soft dark:placeholder:text-mist/80 ${
            mono ? 'font-mono tracking-wide' : ''
          } ${
            error
              ? 'border-red-500 focus:border-red-500 focus:ring-red-200 dark:focus:ring-red-500/30'
              : 'border-mist/45 focus:border-navy-600 focus:ring-mist/35 dark:border-mist/30 dark:focus:border-frost dark:focus:ring-frost/25'
          } ${className}`}
          {...props}
        />
        {hint && !error && (
          <p className="text-xs text-mist-dark dark:text-mist-light">{hint}</p>
        )}
        {error && (
          <p role="alert" className="text-xs font-medium text-red-600 dark:text-red-400">
            {error}
          </p>
        )}
      </div>
    );
  },
);
Input.displayName = 'Input';
