import React from 'react';

export interface SelectOption {
  value: string | number;
  label: string;
}

export interface SelectProps extends React.SelectHTMLAttributes<HTMLSelectElement> {
  label: string;
  options: SelectOption[];
  error?: string;
  placeholder?: string;
}

export const Select = React.forwardRef<HTMLSelectElement, SelectProps>(
  ({ label, options, error, placeholder, id, className = '', ...props }, ref) => {
    const selectId = id ?? `select-${label.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`;
    return (
      <div className="space-y-1.5">
        <label
          htmlFor={selectId}
          className="block text-sm font-medium text-navy-700 dark:text-frost"
        >
          {label}
        </label>
        <select
          id={selectId}
          ref={ref}
          aria-invalid={Boolean(error)}
          className={`w-full rounded-xl border bg-white/90 px-3.5 py-2.5 text-sm text-navy-900 shadow-frost-sm transition focus:outline-none focus:ring-2 dark:bg-dusk-900/90 dark:text-frost-soft ${
            error
              ? 'border-red-500 focus:border-red-500 focus:ring-red-200 dark:focus:ring-red-500/30'
              : 'border-mist/45 focus:border-navy-600 focus:ring-mist/35 dark:border-mist/30 dark:focus:border-frost dark:focus:ring-frost/25'
          } ${className}`}
          {...props}
        >
          {placeholder && <option value="">{placeholder}</option>}
          {options.map((opt) => (
            <option key={opt.value} value={opt.value}>
              {opt.label}
            </option>
          ))}
        </select>
        {error && (
          <p role="alert" className="text-xs font-medium text-red-600 dark:text-red-400">
            {error}
          </p>
        )}
      </div>
    );
  },
);
Select.displayName = 'Select';
