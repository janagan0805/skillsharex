import React from 'react';
import { Loader2 } from 'lucide-react';

export const Spinner: React.FC<{ label?: string; fullScreen?: boolean; className?: string }> = ({
  label,
  fullScreen = false,
  className = '',
}) => {
  const inner = (
    <div className={`flex flex-col items-center justify-center gap-3 py-10 ${className}`}>
      <Loader2 className="h-7 w-7 animate-spin text-primary" />
      {label && <p className="text-sm text-app-muted">{label}</p>}
    </div>
  );

  if (fullScreen) {
    return <div className="flex min-h-[60vh] items-center justify-center">{inner}</div>;
  }
  return inner;
};
