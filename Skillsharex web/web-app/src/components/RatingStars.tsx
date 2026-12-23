import React from 'react';
import { Star } from 'lucide-react';

interface RatingStarsProps {
  rating: number;
  count?: number;
  size?: 'sm' | 'md';
  showValue?: boolean;
}

export const RatingStars: React.FC<RatingStarsProps> = ({
  rating,
  count,
  size = 'sm',
  showValue = true,
}) => {
  const iconCls = size === 'sm' ? 'h-3.5 w-3.5' : 'h-4 w-4';
  const safeRating = Number.isFinite(rating) ? rating : 0;

  return (
    <span className="inline-flex items-center gap-1 text-xs font-medium text-app-muted">
      <Star className={`${iconCls} fill-amber-400 text-amber-400`} />
      {showValue && <span className="font-semibold text-app-fg">{safeRating.toFixed(1)}</span>}
      {count !== undefined && <span>({count})</span>}
    </span>
  );
};

export const RatingInput: React.FC<{ value: number; onChange: (val: number) => void }> = ({
  value,
  onChange,
}) => (
  <div className="flex items-center gap-1">
    {[1, 2, 3, 4, 5].map((star) => (
      <button
        key={star}
        type="button"
        onClick={() => onChange(star)}
        className="rounded p-1 transition hover:scale-110"
        aria-label={`Rate ${star} star${star > 1 ? 's' : ''}`}
      >
        <Star
          className={`h-6 w-6 ${
            star <= value ? 'fill-amber-400 text-amber-400' : 'text-app-outline'
          }`}
        />
      </button>
    ))}
  </div>
);
