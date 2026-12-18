import React, { createContext, useCallback, useContext, useMemo, useRef, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import { AlertCircle, AlertTriangle, CheckCircle2, Info, X } from 'lucide-react';

export type ToastTone = 'info' | 'success' | 'warning' | 'error';

export interface ToastOptions {
  title: string;
  description?: string;
  tone?: ToastTone;
  durationMs?: number;
}

interface ToastItem extends ToastOptions {
  id: string;
  tone: ToastTone;
}

interface ToastContextValue {
  toast: (options: ToastOptions) => string;
  dismiss: (id: string) => void;
}

const ToastContext = createContext<ToastContextValue>({
  toast: () => '',
  dismiss: () => {},
});

const TOAST_CLASSES: Record<ToastTone, string> = {
  info: 'border-mist/40 bg-white/95 text-navy-900 dark:border-mist/30 dark:bg-dusk-900/95 dark:text-frost',
  success:
    'border-emerald-300/70 bg-emerald-50/95 text-emerald-950 dark:border-emerald-700/50 dark:bg-dusk-900/95 dark:text-emerald-200',
  warning:
    'border-terracotta/45 bg-champagne/90 text-navy-900 dark:border-terracotta/50 dark:bg-dusk-900/95 dark:text-champagne',
  error:
    'border-red-300/80 bg-red-50/95 text-red-950 dark:border-red-700/50 dark:bg-dusk-900/95 dark:text-red-200',
};

const TOAST_ICON: Record<ToastTone, React.ReactNode> = {
  info: <Info className="h-4 w-4 shrink-0 text-navy-600 dark:text-frost" aria-hidden="true" />,
  success: (
    <CheckCircle2
      className="h-4 w-4 shrink-0 text-emerald-600 dark:text-emerald-400"
      aria-hidden="true"
    />
  ),
  warning: (
    <AlertTriangle
      className="h-4 w-4 shrink-0 text-terracotta-700 dark:text-champagne"
      aria-hidden="true"
    />
  ),
  error: (
    <AlertCircle className="h-4 w-4 shrink-0 text-red-600 dark:text-red-400" aria-hidden="true" />
  ),
};

export const ToastProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [items, setItems] = useState<ToastItem[]>([]);
  const timersRef = useRef<Map<string, ReturnType<typeof setTimeout>>>(new Map());
  const prefersReducedMotion = useReducedMotion();

  const dismiss = useCallback((id: string) => {
    const existing = timersRef.current.get(id);
    if (existing) {
      clearTimeout(existing);
      timersRef.current.delete(id);
    }
    setItems((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const toast = useCallback(
    ({ title, description, tone = 'info', durationMs = 4500 }: ToastOptions) => {
      const id = `toast-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
      setItems((prev) => [...prev.slice(-3), { id, title, description, tone }]);
      if (durationMs > 0) {
        const timer = setTimeout(() => dismiss(id), durationMs);
        timersRef.current.set(id, timer);
      }
      return id;
    },
    [dismiss],
  );

  const value = useMemo(() => ({ toast, dismiss }), [toast, dismiss]);

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div
        aria-live="polite"
        aria-label="Notifications"
        className="pointer-events-none fixed bottom-4 right-4 z-50 flex w-full max-w-sm flex-col gap-2 px-4 sm:px-0"
      >
        <AnimatePresence initial={false}>
          {items.map((item) => (
            <motion.div
              key={item.id}
              role={item.tone === 'error' ? 'alert' : 'status'}
              initial={prefersReducedMotion ? false : { opacity: 0, y: 12, scale: 0.96 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={prefersReducedMotion ? undefined : { opacity: 0, y: 8, scale: 0.97 }}
              transition={{ duration: 0.18 }}
              className={`pointer-events-auto flex items-start gap-2.5 rounded-xl border px-4 py-3 text-sm shadow-frost-md backdrop-blur-lg ${TOAST_CLASSES[item.tone]}`}
            >
              <div className="mt-0.5">{TOAST_ICON[item.tone]}</div>
              <div className="min-w-0 flex-1">
                <p className="font-display font-semibold">{item.title}</p>
                {item.description && (
                  <p className="mt-0.5 text-xs opacity-90">{item.description}</p>
                )}
              </div>
              <button
                type="button"
                onClick={() => dismiss(item.id)}
                aria-label="Dismiss notification"
                className="rounded-md p-1 opacity-70 transition hover:bg-black/5 hover:opacity-100 dark:hover:bg-white/10"
              >
                <X className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
            </motion.div>
          ))}
        </AnimatePresence>
      </div>
    </ToastContext.Provider>
  );
};

export function useToast(): ToastContextValue {
  return useContext(ToastContext);
}
