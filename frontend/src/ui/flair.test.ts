import { describe, expect, it } from 'vitest';
import { avatarColor, expenseEmoji, initialOf } from './flair';

describe('expenseEmoji', () => {
  it.each([
    ['Eggs and bread', '🛒'],
    ['Swiggy dinner', '🍕'],
    ['June rent', '🏠'],
    ['Airtel recharge', '📶'],
    ['Uber to airport', '🚕'],
    ['Netflix', '🎬'],
  ])('%s -> %s', (description, emoji) => {
    expect(expenseEmoji(description)).toBe(emoji);
  });

  it('falls back to a receipt for anything unrecognised', () => {
    expect(expenseEmoji('Misc')).toBe('🧾');
    expect(expenseEmoji('')).toBe('🧾');
  });
});

describe('initialOf', () => {
  it('uppercases the first letter and ignores leading spaces', () => {
    expect(initialOf('asha')).toBe('A');
    expect(initialOf('  ben')).toBe('B');
  });

  it('returns a question mark for an empty name', () => {
    expect(initialOf('')).toBe('?');
    expect(initialOf('   ')).toBe('?');
  });
});

describe('avatarColor', () => {
  it('gives the same person the same colour every time', () => {
    expect(avatarColor(7)).toBe(avatarColor(7));
  });

  it('always returns a colour, even for odd ids', () => {
    expect(avatarColor(0)).toMatch(/^#[0-9a-f]{6}$/);
    expect(avatarColor(-3)).toMatch(/^#[0-9a-f]{6}$/);
    expect(avatarColor(10_000)).toMatch(/^#[0-9a-f]{6}$/);
  });
});
