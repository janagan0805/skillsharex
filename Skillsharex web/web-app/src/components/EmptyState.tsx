import React from 'react';
import type { LucideIcon } from 'lucide-react';

interface EmptyStateProps {
  icon: LucideIcon;
  title: string;
  description?: string;
  action?: React.ReactNode;
}

export const EmptyState: React.FC<EmptyStateProps> = ({ icon: Icon, title, description, action }) => (
  <div className="card flex flex-col items-center justify-center px-6 py-12 text-center">
    <div className="mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-primary-container text-primary">
      <Icon className="h-7 w-7" />
    </div>
    <h3 className="text-base font-semibold text-app-fg">{title}</h3>
    {description && <p className="mt-1.5 max-w-sm text-sm text-app-muted">{description}</p>}
    {action && <div className="mt-5">{action}</div>}
  </div>
);
