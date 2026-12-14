import { describe, expect, it } from 'vitest';
import { paiseToRupeeString, rupeesToPaise } from './money';

describe('paiseToRupeeString', () => {
  it('formats whole and fractional amounts with two decimals', () => {
    expect(paiseToRupeeString(0)).toBe('₹0.00');
    expect(paiseToRupeeString(5)).toBe('₹0.05');
    expect(paiseToRupeeString(17400)).toBe('₹174.00');
    expect(paiseToRupeeString(25050)).toBe('₹250.50');
  });

  it('uses Indian digit grouping', () => {
    expect(paiseToRupeeString(123456700)).toBe('₹12,34,567.00');
  });

  it('keeps the sign in front of the rupee symbol', () => {
    expect(paiseToRupeeString(-9950)).toBe('-₹99.50');
  });
});

describe('rupeesToPaise', () => {
  it('parses whole rupees and one or two decimals exactly', () => {
    expect(rupeesToPaise('250')).toBe(25000);
    expect(rupeesToPaise('250.5')).toBe(25050);
    expect(rupeesToPaise('250.05')).toBe(25005);
    expect(rupeesToPaise('  0.10 ')).toBe(10);
  });

  it('has no floating point error', () => {
    // 0.1 + 0.2 style problems: 19.99 * 100 is 1998.9999999999998 as a float.
    expect(rupeesToPaise('19.99')).toBe(1999);
    expect(rupeesToPaise('1.15')).toBe(115);
  });

  it('rejects anything that is not a plain rupee amount', () => {
    for (const bad of ['', 'abc', '-5', '1.234', '1,000', '1e3', '.5', '5.', '₹5']) {
      expect(rupeesToPaise(bad), `input: "${bad}"`).toBeNull();
    }
  });

  it('rejects numbers too large to represent exactly', () => {
    expect(rupeesToPaise('99999999999999999999')).toBeNull();
  });
});
