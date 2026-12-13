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
