// Small presentation helpers: colours for people.

const AVATAR_COLORS = ['#cfc8f6', '#f6c9dc', '#c4e8d9', '#fbe0b0', '#bcd9f2', '#f8d2c2'];

export function avatarColor(id: number): string {
  return AVATAR_COLORS[Math.abs(id) % AVATAR_COLORS.length];
}

export function initialOf(name: string): string {
  return name.trim().charAt(0).toUpperCase() || '?';
}

/** "2026-11" -> "November 2026". */
export function monthLabel(month: string): string {
  const [y, m] = month.split('-').map(Number);
  if (!y || !m) return month;
  return new Date(Date.UTC(y, m - 1, 1)).toLocaleString('en-IN', { month: 'long', year: 'numeric', timeZone: 'UTC' });
}

/** Moves a "YYYY-MM" month forwards or backwards. */
export function shiftMonth(month: string, delta: number): string {
  const [y, m] = month.split('-').map(Number);
  const index = y * 12 + (m - 1) + delta;
  const ny = Math.floor(index / 12);
  const nm = (index % 12) + 1;
  return `${ny}-${String(nm).padStart(2, '0')}`;
}

/** The current month in India, as "YYYY-MM". */
export function currentMonth(now: Date = new Date()): string {
  const ist = new Date(now.getTime() + 5.5 * 3600 * 1000);
  return ist.toISOString().slice(0, 7);
}
