import { describe, expect, it } from 'vitest';

import { BOBS_CLAIMS, SAMPLE_CLAIMS } from 'app/shared/util/claims-desk.fixture';

import { claimToReview, summaryLine } from './home-summary';

describe('home summary', () => {
  it("counts an adjuster's own open claims", () => {
    expect(summaryLine(BOBS_CLAIMS, 0, false)).toBe('Three claims are yours.');
    expect(summaryLine(BOBS_CLAIMS.slice(0, 1), 0, false)).toBe('One claim is yours.');
    expect(summaryLine([], 0, false)).toBe('No open claims are yours right now.');
    expect(summaryLine([{ ...BOBS_CLAIMS[0], status: 'PAID' }], 0, false)).toBe('No open claims are yours right now.');
  });

  it("says who has the team's open claims", () => {
    expect(summaryLine(SAMPLE_CLAIMS, 0, true)).toBe('Your team has five claims open: three with Bob, two with Doug.');
  });

  it('adds what is waiting for an answer', () => {
    expect(summaryLine(BOBS_CLAIMS, 1, false)).toBe('Three claims are yours. One is waiting for an answer in its conversation.');
    expect(summaryLine(SAMPLE_CLAIMS, 2, true)).toContain('Two conversations are waiting for answers.');
  });

  it('suggests a new claim first, otherwise the open claim reported longest ago', () => {
    expect(claimToReview(BOBS_CLAIMS)?.claimNumber).toBe('CLM-2026-0003');
    expect(claimToReview([...BOBS_CLAIMS, { ...SAMPLE_CLAIMS[1], status: 'SUBMITTED' }])?.claimNumber).toBe('CLM-2026-0002');
    expect(claimToReview([])).toBeUndefined();
  });
});
