import { describe, expect, it } from 'vitest';

import { lateReport, startingPoints } from './starting-points';

describe('startingPoints', () => {
  it('adds the late-report card, computed from the dates, when the report came more than 30 days after the loss', () => {
    const claim = { lossDate: '2026-08-29', reportedDate: '2026-10-15' } as any;
    expect(lateReport(claim)).toMatchObject({
      title: 'Was it reported in time?',
      message: 'Was it reported in time? Loss 29 Aug, reported 15 Oct: 47 days. Clause 6.1 asks for 30.',
      flagged: true,
    });
    expect(startingPoints(claim).map(p => p.key)).toEqual(['covered', 'late-report', 'missing', 'draft']);
  });

  it('has no late-report card within 30 days', () => {
    expect(lateReport({ lossDate: '2026-11-08', reportedDate: '2026-11-09' } as any)).toBeNull();
    expect(lateReport({ lossDate: '2026-10-01', reportedDate: '2026-10-31' } as any)).toBeNull();
    expect(startingPoints({ lossDate: '2026-11-08', reportedDate: '2026-11-09' } as any).map(p => p.title)).toEqual([
      'Is this covered?',
      'What evidence is missing?',
      'Draft the decision',
    ]);
  });
});
