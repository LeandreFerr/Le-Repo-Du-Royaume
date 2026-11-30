const OFFSET_REGEX = /(?:[zZ]|[+-]\d{2}:?\d{2})$/;

export function normaliserDateUtc(value: string | null | undefined): string {
  if (!value) {
    return '';
  }
  const trimmed = value.trim();
  if (!trimmed) {
    return '';
  }
  return OFFSET_REGEX.test(trimmed) ? trimmed : `${trimmed}Z`;
}

export function parseDateUtcMs(value: string | null | undefined): number {
  const normalized = normaliserDateUtc(value);
  if (!normalized) {
    return Number.NaN;
  }
  return new Date(normalized).getTime();
}

export function formaterDateUtcLocale(
  value: string | null | undefined,
  options: Intl.DateTimeFormatOptions = {
    dateStyle: 'short',
    timeStyle: 'short',
  },
): string {
  const ms = parseDateUtcMs(value);
  if (!Number.isFinite(ms)) {
    return '';
  }
  return new Date(ms).toLocaleString('fr-FR', options);
}
