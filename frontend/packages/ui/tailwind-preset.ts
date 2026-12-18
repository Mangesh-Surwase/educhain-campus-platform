import type { Config } from 'tailwindcss';

export const winterDuskPreset: Config = {
  darkMode: 'class',
  content: [],
  theme: {
    extend: {
      colors: {
        navy: {
          DEFAULT: '#3D4E6D',
          50: '#F2F5F9',
          100: '#D8E2F3',
          200: '#BCCBE3',
          300: '#98AECB',
          400: '#7D93B2',
          500: '#5A7093',
          600: '#3D4E6D',
          700: '#2E3C56',
          800: '#1E2738',
          900: '#161D2B',
          950: '#0F141F',
        },
        dusk: {
          800: '#243044',
          900: '#1E2738',
          950: '#161D2B',
        },
        mist: {
          DEFAULT: '#7D93B2',
          light: '#A8BAD3',
          dark: '#5B6E8D',
        },
        frost: {
          DEFAULT: '#D8E2F3',
          soft: '#F7F9FC',
          deep: '#C4D4EE',
        },
        champagne: {
          DEFAULT: '#FDE4BC',
          soft: '#FEF4E2',
          deep: '#F7CE8F',
        },
        terracotta: {
          DEFAULT: '#CB8B59',
          50: '#FCF5EF',
          100: '#F7E7D8',
          200: '#EED0B5',
          300: '#E2B38B',
          400: '#D89E6F',
          500: '#CB8B59',
          600: '#B87846',
          700: '#9A6035',
        },
        brand: {
          50: '#F7F9FC',
          100: '#D8E2F3',
          200: '#BCCBE3',
          300: '#98AECB',
          400: '#7D93B2',
          500: '#5A7093',
          600: '#3D4E6D',
          700: '#2E3C56',
          800: '#1E2738',
          900: '#161D2B',
        },
      },
      fontFamily: {
        display: ['"Plus Jakarta Sans"', 'Inter', 'system-ui', 'sans-serif'],
        sans: ['Inter', 'system-ui', '-apple-system', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'SFMono-Regular', 'monospace'],
      },
      boxShadow: {
        'frost-sm': '0 1px 3px rgba(22, 29, 43, 0.06), 0 1px 2px rgba(61, 78, 109, 0.04)',
        'frost-md':
          '0 12px 32px -12px rgba(61, 78, 109, 0.22), 0 4px 12px -4px rgba(22, 29, 43, 0.08)',
        'terracotta-glow': '0 8px 22px -6px rgba(203, 139, 89, 0.48)',
      },
    },
  },
};

export default winterDuskPreset;
