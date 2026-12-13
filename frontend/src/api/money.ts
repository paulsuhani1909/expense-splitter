/** Money is always paise on the wire, matching the backend. Never work with rupees as a float. */

export function paiseToRupeeString(paise: number): string {
  const sign = paise < 0 ? '-' : '';
  const abs = Math.abs(paise);
  const rupees = Math.floor(abs / 100);
  const remainder = abs % 100;
  return `${sign}₹${rupees.toLocaleString('en-IN')}.${remainder.toString().padStart(2, '0')}`;
}

/** Parses a rupee amount typed by a user (e.g. "123.45" or "123") into exact paise, with no float error. */
export function rupeesToPaise(input: string): number | null {
  const trimmed = input.trim();
  if (!/^\d+(\.\d{1,2})?$/.test(trimmed)) return null;
  const [rupeesPart, paisePart = ''] = trimmed.split('.');
  const paddedPaise = (paisePart + '00').slice(0, 2);
  const value = Number(rupeesPart) * 100 + Number(paddedPaise);
  return Number.isSafeInteger(value) ? value : null;
}
