const MEDIA_BASE = (import.meta.env.VITE_MEDIA_BASE_URL || import.meta.env.VITE_API_BASE_URL || '').replace(
  /\/+$/,
  ''
);

export function resolveMediaUrl(path?: string | null, version?: number): string | null {
  if (!path) return null;
  const trimmed = path.trim();
  if (!trimmed || trimmed.toLowerCase() === 'null') return null;

  let url: string;
  if (/^https?:\/\//i.test(trimmed)) {
    url = trimmed;
  } else {
    const cleanPath = trimmed.replace(/^\/+/, '');
    url = MEDIA_BASE ? `${MEDIA_BASE}/${cleanPath}` : `/${cleanPath}`;
  }

  if (version && version > 0) {
    const sep = url.includes('?') ? '&' : '?';
    url = `${url}${sep}v=${version}`;
  }
  return url;
}

export function getInitials(name?: string | null): string {
  if (!name) return 'U';
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return 'U';
  if (parts.length === 1) return parts[0][0].toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

export function formatTimestamp(raw?: string | null): string {
  if (!raw) return '';
  const normalized = raw.includes('T') ? raw : raw.replace(' ', 'T');
  const date = new Date(normalized);
  if (Number.isNaN(date.getTime())) {
    return raw.length >= 16 ? raw.slice(0, 16).replace('T', ' · ') : raw;
  }
  const now = new Date();
  const diffMs = now.getTime() - date.getTime();
  const diffMin = Math.floor(diffMs / 60000);
  if (diffMin >= 0 && diffMin < 1) return 'Just now';
  if (diffMin >= 1 && diffMin < 60) return `${diffMin}m ago`;
  const diffHr = Math.floor(diffMin / 60);
  if (diffHr >= 1 && diffHr < 24) return `${diffHr}h ago`;
  const diffDay = Math.floor(diffHr / 24);
  if (diffDay >= 1 && diffDay < 7) return `${diffDay}d ago`;
  return date.toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}

export function getWhatsAppUrl(rawPhone?: string | null): string | null {
  const digits = (rawPhone || '').replace(/\D/g, '');
  if (!digits) return null;
  const number = digits.length === 10 ? `91${digits}` : digits;
  return `https://wa.me/${number}`;
}

export function getTelUrl(rawPhone?: string | null): string | null {
  const clean = (rawPhone || '').trim();
  if (!/\d/.test(clean)) return null;
  return `tel:${clean}`;
}
