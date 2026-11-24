import { describe, expect, it } from 'vitest';

import { andList, displayName, lossAndReport, money } from './claim-words';

describe('claim words', () => {
  it('writes money as dollars', () => {
    expect(money(38500)).toBe('$38,500');
    expect(money(12.5)).toBe('$12.50');
    expect(money(null)).toBe('');
  });

  it('says when the loss was reported', () => {
    expect(lossAndReport({ lossDate: '2026-11-08', reportedDate: '2026-11-09' } as any)).toBe('Loss 8 Nov 2026, reported the next day');
    expect(lossAndReport({ lossDate: '2026-08-29', reportedDate: '2026-10-15' } as any)).toBe('Loss 29 Aug 2026, reported 15 Oct 2026');
  });

  it('names people', () => {
    expect(displayName('bob', null)).toBe('Bob');
    expect(displayName('alice', 'Alice')).toBe('Alice');
    expect(andList(['Bob'])).toBe('Bob');
    expect(andList(['Bob', 'Alice', 'Carol'])).toBe('Bob, Alice and Carol');
  });
});
