/** @type {import('tailwindcss').Config} */
export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        primary: {
          DEFAULT: 'rgb(var(--color-primary) / <alpha-value>)',
          fg: 'rgb(var(--color-on-primary) / <alpha-value>)',
          container: 'rgb(var(--color-primary-container) / <alpha-value>)',
          'container-fg': 'rgb(var(--color-on-primary-container) / <alpha-value>)',
        },
        secondary: {
          DEFAULT: 'rgb(var(--color-secondary) / <alpha-value>)',
          container: 'rgb(var(--color-secondary-container) / <alpha-value>)',
          'container-fg': 'rgb(var(--color-on-secondary-container) / <alpha-value>)',
        },
        brand: {
          purple: '#544DCA',
          lavender: '#E8E6FF',
          indigo: '#6C47FF',
          cyan: '#4BC9FF',
          ai: '#0285FF',
          online: '#22C55E',
        },
        app: {
          bg: 'rgb(var(--color-bg) / <alpha-value>)',
          surface: 'rgb(var(--color-surface) / <alpha-value>)',
          'surface-variant': 'rgb(var(--color-surface-variant) / <alpha-value>)',
          fg: 'rgb(var(--color-on-surface) / <alpha-value>)',
          muted: 'rgb(var(--color-on-surface-variant) / <alpha-value>)',
          outline: 'rgb(var(--color-outline) / <alpha-value>)',
          border: 'rgb(var(--color-outline-variant) / <alpha-value>)',
          error: 'rgb(var(--color-error) / <alpha-value>)',
          'error-container': 'rgb(var(--color-error-container) / <alpha-value>)',
          'error-container-fg': 'rgb(var(--color-on-error-container) / <alpha-value>)',
        },
      },
      backgroundImage: {
        'brand-gradient': 'linear-gradient(90deg, #6C47FF 0%, #4BC9FF 100%)',
        'header-gradient': 'linear-gradient(135deg, #544DCA 0%, #6E5FE0 100%)',
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'Segoe UI', 'Roboto', 'sans-serif'],
      },
      boxShadow: {
        card: '0 2px 12px rgba(84, 77, 202, 0.08)',
        'card-dark': '0 4px 16px rgba(0, 0, 0, 0.35)',
        fab: '0 8px 24px rgba(2, 133, 255, 0.35)',
      },
      borderRadius: {
        '2xl': '1rem',
        '3xl': '1.5rem',
      },
    },
  },
  plugins: [],
};
