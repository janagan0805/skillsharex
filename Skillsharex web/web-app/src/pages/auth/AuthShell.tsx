import React from 'react';
import { Moon, Sun } from 'lucide-react';
import { useTheme } from '../../context/ThemeContext';

export const AuthShell: React.FC<{ title: string; subtitle: string; children: React.ReactNode }> = ({
  title,
  subtitle,
  children,
}) => {
  const { isDark, toggleTheme } = useTheme();

  return (
    <div className="relative flex min-h-screen flex-col items-center justify-center bg-app-bg px-4 py-10">
      <button
        type="button"
        onClick={toggleTheme}
        className="absolute right-4 top-4 rounded-xl border border-app-border bg-app-surface p-2.5 text-app-muted transition hover:text-app-fg"
        aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
      >
        {isDark ? <Sun className="h-5 w-5" /> : <Moon className="h-5 w-5" />}
      </button>

      <div className="w-full max-w-md">
        <div className="mb-6 flex flex-col items-center text-center">
          <img src="/logo.jpg" alt="SkillShareX" className="mb-3 h-16 w-16 rounded-2xl object-cover shadow-card" />
          <span className="text-2xl font-extrabold tracking-tight text-app-fg">
            SkillShare<span className="text-[#544DCA] dark:text-[#9D96FF]">X</span>
          </span>
        </div>

        <div className="card rounded-3xl p-7 sm:p-8">
          <h1 className="text-center text-2xl font-bold text-app-fg">{title}</h1>
          <p className="mt-1.5 text-center text-sm text-app-muted">{subtitle}</p>
          <div className="mt-7">{children}</div>
        </div>
      </div>
    </div>
  );
};
