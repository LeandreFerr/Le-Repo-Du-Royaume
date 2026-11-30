import { describe, expect, it } from 'vitest';
import {
  formaterDateUtcLocale,
  normaliserDateUtc,
  parseDateUtcMs,
} from './date-utc.util';

describe('date-utc.util', () => {
  it('ajoute Z uniquement aux dates ISO sans fuseau', () => {
    expect(normaliserDateUtc('2026-11-29T15:00:00')).toBe('2026-11-29T15:00:00Z');
    expect(normaliserDateUtc('2026-11-29T15:00:00Z')).toBe('2026-11-29T15:00:00Z');
    expect(normaliserDateUtc('2026-11-29T15:00:00+01:00')).toBe('2026-11-29T15:00:00+01:00');
    expect(normaliserDateUtc('')).toBe('');
    expect(normaliserDateUtc(null)).toBe('');
  });

  it('parse la date en millisecondes UTC', () => {
    const msSansZ = parseDateUtcMs('2026-11-29T15:00:00');
    const msAvecZ = parseDateUtcMs('2026-11-29T15:00:00Z');
    expect(msSansZ).toBe(msAvecZ);
    expect(Number.isNaN(parseDateUtcMs(''))).toBe(true);
  });

  it('formate une date valide sans lever d erreur', () => {
    expect(formaterDateUtcLocale('2026-11-29T15:00:00').length).toBeGreaterThan(0);
    expect(formaterDateUtcLocale(null)).toBe('');
  });
});
