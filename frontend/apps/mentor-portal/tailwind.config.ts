import type { Config } from 'tailwindcss';
import { winterDuskPreset } from '../../packages/ui/tailwind-preset';

export default {
  presets: [winterDuskPreset],
  content: [
    './index.html',
    './src/**/*.{ts,tsx}',
    '../../packages/ui/src/**/*.{ts,tsx}',
    '../../packages/auth-lib/src/**/*.{ts,tsx}',
    '../../packages/portal-ui/src/**/*.{ts,tsx}',
  ],
  theme: {
    extend: {},
  },
  plugins: [],
} satisfies Config;
