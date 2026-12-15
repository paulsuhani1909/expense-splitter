import { describe, expect, it } from 'vitest';
import { avatarColor, categoryEmoji, currentMonth, expenseEmoji, initialOf, monthLabel, shiftMonth } from './flair';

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


describe('summary helpers', () => {
  it('gives each category its emoji and falls back for unknown ones', () => {
    expect(categoryEmoji('RENT')).toBe('🏠');
    expect(categoryEmoji('FOOD')).toBe('🍕');
    expect(categoryEmoji('OTHER')).toBe('🧾');
    expect(categoryEmoji('SOMETHING_NEW')).toBe('🧾');
  });

  it('writes months for people', () => {
    expect(monthLabel('2026-11')).toBe('November 2026');
    expect(monthLabel('nonsense')).toBe('nonsense');
  });

  it('moves between months across year boundaries', () => {
    expect(shiftMonth('2026-01', -1)).toBe('2025-12');
    expect(shiftMonth('2026-12', 1)).toBe('2027-01');
    expect(shiftMonth('2026-06', 0)).toBe('2026-06');
  });

  it('uses the Indian date for the current month', () => {
    // 20:00 UTC on 30 Nov is already 1:30 am on 1 Dec in India.
    expect(currentMonth(new Date('2026-11-30T20:00:00Z'))).toBe('2026-12');
    expect(currentMonth(new Date('2026-11-30T10:00:00Z'))).toBe('2026-11');
  });
});
