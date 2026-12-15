// Small presentation helpers: colours for people, emoji for expenses.

const AVATAR_COLORS = ['#cfc8f6', '#f6c9dc', '#c4e8d9', '#fbe0b0', '#bcd9f2', '#f8d2c2'];

export function avatarColor(id: number): string {
  return AVATAR_COLORS[Math.abs(id) % AVATAR_COLORS.length];
}

export function initialOf(name: string): string {
  return name.trim().charAt(0).toUpperCase() || '?';
}

const EMOJI_RULES: Array<[RegExp, string]> = [
  [/grocer|vegetable|fruit|milk|egg|bread|kirana|bigbasket|blinkit|zepto/i, '🛒'],
  [/pizza|burger|dinner|lunch|breakfast|food|swiggy|zomato|biryani|snack|cafe|chai|coffee/i, '🍕'],
  [/rent|flat|house|deposit/i, '🏠'],
  [/wifi|wi-fi|internet|broadband|recharge|jio|airtel/i, '📶'],
  [/electric|power|bijli|light bill/i, '💡'],
  [/water|tanker/i, '💧'],
  [/gas|cylinder|lpg|oil|cooking/i, '🍳'],
  [/uber|ola|cab|auto|taxi|metro|bus|petrol|fuel/i, '🚕'],
  [/movie|netflix|prime|hotstar|spotify|party|game/i, '🎬'],
  [/clean|maid|soap|detergent|broom/i, '🧼'],
  [/trip|travel|flight|train|hotel/i, '✈️'],
  [/medicine|doctor|pharmacy|health/i, '💊'],
];

export function expenseEmoji(description: string): string {
  for (const [pattern, emoji] of EMOJI_RULES) {
    if (pattern.test(description)) return emoji;
  }
  return '🧾';
}

const CATEGORY_EMOJI: Record<string, string> = {
  GROCERIES: '🛒',
  FOOD: '🍕',
  RENT: '🏠',
  INTERNET: '📶',
  ELECTRICITY: '💡',
  WATER: '💧',
  COOKING: '🍳',
  TRANSPORT: '🚕',
  ENTERTAINMENT: '🎬',
  CLEANING: '🧼',
  TRAVEL: '✈️',
  HEALTH: '💊',
};

/** Emoji for a category key from the summary API (matches the emoji shown on each expense). */
export function categoryEmoji(category: string): string {
  return CATEGORY_EMOJI[category] ?? '🧾';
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
