import React from 'react';

interface ProgressBarProps {
  value: number;
  className?: string;
  height?: string;
}

export const ProgressBar: React.FC<ProgressBarProps> = ({
  value,
  className = '',
  height = 'h-2',
}) => {
  const pct = Math.max(0, Math.min(100, Number.isFinite(value) ? value : 0));
  return (
    <div className={`w-full overflow-hidden rounded-full bg-app-surface-variant ${height} ${className}`}>
      <div
        className={`${height} rounded-full bg-brand-gradient transition-all duration-300`}
        style={{ width: `${pct}%` }}
      />
    </div>
  );
};

export const StatusBadge: React.FC<{ status: string; className?: string }> = ({
  status,
  className = '',
}) => {
  const key = status.toLowerCase().replace(/\s+/g, '_');

  const styles: Record<string, string> = {
    active: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-900/40 dark:text-emerald-300',
    completed: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-900/40 dark:text-emerald-300',
    course_completed: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-900/40 dark:text-emerald-300',
    online: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-900/40 dark:text-emerald-300',
    in_progress: 'bg-blue-100 text-blue-800 dark:bg-blue-900/40 dark:text-blue-300',
    awaiting_approval: 'bg-amber-100 text-amber-800 dark:bg-amber-900/40 dark:text-amber-300',
    rejected: 'bg-red-100 text-red-800 dark:bg-red-900/40 dark:text-red-300',
    inactive: 'bg-slate-200 text-slate-700 dark:bg-slate-700/60 dark:text-slate-300',
    offline: 'bg-slate-200 text-slate-700 dark:bg-slate-700/60 dark:text-slate-300',
    locked: 'bg-slate-200 text-slate-600 dark:bg-slate-800 dark:text-slate-400',
    not_started: 'bg-primary-container text-primary-container-fg',
    enrolled: 'bg-primary-container text-primary-container-fg',
  };

  const label = status
    .replace(/_/g, ' ')
    .replace(/\b\w/g, (ch) => ch.toUpperCase());

  return (
    <span
      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-semibold ${
        styles[key] || 'bg-app-surface-variant text-app-muted'
      } ${className}`}
    >
      {label}
    </span>
  );
};
