import React from 'react';

export interface TextareaProps extends React.TextareaHTMLAttributes<HTMLTextAreaElement> {
  label: string;
  error?: string;
  hint?: string;
}

export const Textarea = React.forwardRef<HTMLTextAreaElement, TextareaProps>(
  ({ label, error, hint, id, rows = 3, className = '', ...props }, ref) => {
    const fieldId = id ?? `field-${label.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`;
    return (
      <div className="space-y-1.5">
        <label
          htmlFor={fieldId}
          className="block text-sm font-medium text-navy-700 dark:text-frost"
        >
          {label}
        </label>
        <textarea
          id={fieldId}
          ref={ref}
          rows={rows}
          aria-invalid={Boolean(error)}
          className={`w-full rounded-xl border bg-white/90 px-3.5 py-2.5 text-sm text-navy-900 shadow-frost-sm transition placeholder:text-mist focus:outline-none focus:ring-2 dark:bg-dusk-900/90 dark:text-frost-soft dark:placeholder:text-mist/80 ${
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
Textarea.displayName = 'Textarea';
