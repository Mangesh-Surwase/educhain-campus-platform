import React, { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';

export interface SplashScreenProps {
  portalLabel?: string;
  durationMs?: number;
  disabled?: boolean;
}

const SPLASH_SESSION_KEY = 'educhain_splash_seen';

function shouldSkipSplash(disabled?: boolean): boolean {
  if (disabled) return true;
  if (typeof window === 'undefined') return true;
  if (typeof navigator !== 'undefined' && navigator.webdriver) return true;
  const userAgent = typeof navigator !== 'undefined' ? navigator.userAgent : '';
  if (/jsdom/i.test(userAgent)) return true;
  try {
    if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) {
      return true;
    }
    if (window.sessionStorage.getItem(SPLASH_SESSION_KEY) === '1') {
      return true;
    }
  } catch {
    return true;
  }
  return false;
}

export const SplashScreen: React.FC<SplashScreenProps> = ({
  portalLabel = 'Campus Skill Exchange',
  durationMs = 1050,
  disabled = false,
}) => {
  const [visible, setVisible] = useState<boolean>(() => !shouldSkipSplash(disabled));

  useEffect(() => {
    if (!visible) return;
    try {
      window.sessionStorage.setItem(SPLASH_SESSION_KEY, '1');
    } catch {
      // Ignore storage access restrictions
    }
    const timer = window.setTimeout(() => setVisible(false), durationMs);
    return () => window.clearTimeout(timer);
  }, [durationMs, visible]);

  return (
    <AnimatePresence>
      {visible && (
        <motion.div
          key="educhain-splash"
          initial={{ opacity: 1 }}
          exit={{ opacity: 0, transition: { duration: 0.35, ease: 'easeOut' } }}
          onClick={() => setVisible(false)}
          aria-hidden="true"
          className="fixed inset-0 z-50 flex flex-col items-center justify-center bg-dusk-950 text-white"
        >
          {/* Ambient warm glow */}
          <div className="pointer-events-none absolute h-72 w-72 rounded-full bg-champagne/15 blur-3xl" />
          <div className="pointer-events-none absolute -bottom-16 h-64 w-64 rounded-full bg-terracotta/20 blur-3xl" />

          <motion.div
            initial={{ scale: 0.9, opacity: 0 }}
            animate={{ scale: 1, opacity: 1 }}
            transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}
            className="relative flex flex-col items-center gap-4"
          >
            <div className="flex h-20 w-20 items-center justify-center rounded-3xl border border-white/20 bg-navy-600/90 shadow-frost-lg">
              <svg width="48" height="48" viewBox="0 0 32 32" fill="none">
                <motion.rect
                  x="4.5"
                  y="10.5"
                  width="13"
                  height="11"
                  rx="5.5"
                  transform="rotate(-22 11 16)"
                  stroke="#D8E2F3"
                  strokeWidth="2.4"
                  initial={{ pathLength: 0 }}
                  animate={{ pathLength: 1 }}
                  transition={{ duration: 0.6, ease: 'easeInOut' }}
                />
                <motion.rect
                  x="14.5"
                  y="10.5"
                  width="13"
                  height="11"
                  rx="5.5"
                  transform="rotate(-22 21 16)"
                  stroke="#FDE4BC"
                  strokeWidth="2.4"
                  initial={{ pathLength: 0 }}
                  animate={{ pathLength: 1 }}
                  transition={{ duration: 0.6, delay: 0.15, ease: 'easeInOut' }}
                />
                <motion.path
                  d="M16 4.5L17.4 8.1L21 9.5L17.4 10.9L16 14.5L14.6 10.9L11 9.5L14.6 8.1L16 4.5Z"
                  fill="#CB8B59"
                  initial={{ scale: 0, opacity: 0 }}
                  animate={{ scale: 1, opacity: 1 }}
                  transition={{ delay: 0.4, duration: 0.3, type: 'spring' }}
                />
              </svg>
            </div>

            <div className="text-center">
              <p className="font-display text-2xl font-extrabold tracking-tight text-white">
                Edu<span className="text-champagne">Chain</span>
              </p>
              <p className="mt-1 font-mono text-xs uppercase tracking-[0.2em] text-mist-light">
                {portalLabel}
              </p>
            </div>

            <div className="h-1 w-32 overflow-hidden rounded-full bg-white/10">
              <motion.div
                className="h-full rounded-full bg-gradient-to-r from-frost via-champagne to-terracotta"
                initial={{ x: '-100%' }}
                animate={{ x: '0%' }}
                transition={{ duration: durationMs / 1000, ease: 'easeInOut' }}
              />
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
};
