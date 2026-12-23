import React, { useState } from 'react';
import { getInitials, resolveMediaUrl } from '../utils/format';

interface AvatarProps {
  src?: string | null;
  name?: string | null;
  size?: 'xs' | 'sm' | 'md' | 'lg' | 'xl';
  version?: number;
  online?: boolean;
  className?: string;
}

const SIZE_MAP = {
  xs: 'h-7 w-7 text-xs',
  sm: 'h-9 w-9 text-xs',
  md: 'h-11 w-11 text-sm',
  lg: 'h-16 w-16 text-lg',
  xl: 'h-24 w-24 text-2xl',
};

const DOT_MAP = {
  xs: 'h-2 w-2',
  sm: 'h-2.5 w-2.5',
  md: 'h-3 w-3',
  lg: 'h-3.5 w-3.5',
  xl: 'h-4 w-4',
};

export const Avatar: React.FC<AvatarProps> = ({
  src,
  name,
  size = 'md',
  version,
  online,
  className = '',
}) => {
  const [errored, setErrored] = useState(false);
  const url = resolveMediaUrl(src, version);

  return (
    <div className={`relative inline-flex shrink-0 ${className}`}>
      {url && !errored ? (
        <img
          src={url}
          alt={name || 'User avatar'}
          onError={() => setErrored(true)}
          className={`${SIZE_MAP[size]} rounded-full object-cover ring-2 ring-app-border`}
        />
      ) : (
        <div
          className={`${SIZE_MAP[size]} flex items-center justify-center rounded-full bg-primary-container font-bold text-primary-container-fg ring-2 ring-app-border`}
        >
          {getInitials(name)}
        </div>
      )}
      {online !== undefined && (
        <span
          className={`absolute bottom-0 right-0 rounded-full ring-2 ring-app-surface ${DOT_MAP[size]} ${
            online ? 'bg-brand-online' : 'bg-app-outline'
          }`}
          title={online ? 'Online' : 'Offline'}
        />
      )}
    </div>
  );
};
