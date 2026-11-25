import { describe, expect, it } from 'vitest';

import reducer, { applyMeEvent, meEvent, resetNeedsYou } from './needs-you';

const needs = (requestId: string, claimId = 5) => ({
  event: 'needs-you',
  data: {
    at: '2026-11-24T09:53:00Z',
    claimId,
    claimNumber: `CLM-2026-000${claimId}`,
    requestId,
    title: 'Approve',
    amount: '37500',
    kind: 'approval',
  },
});

describe('needs you', () => {
  it('adds each request the person may answer once, and drops it when settled', () => {
    const one = applyMeEvent([], needs('a1'));
    expect(applyMeEvent(one, needs('a1'))).toHaveLength(1);
    const two = applyMeEvent(one, needs('a2', 3));
    expect(two.map(n => n.requestId)).toEqual(['a1', 'a2']);
    expect(applyMeEvent(two, { event: 'settled', data: { at: 'T', requestId: 'a1' } }).map(n => n.requestId)).toEqual(['a2']);
    expect(applyMeEvent(two, { event: 'ping', data: {} })).toEqual(two);
  });

  it('keeps approvals only: a draft write is answered in the conversation that asked', () => {
    const write = { event: 'needs-you', data: { ...needs('w1').data, kind: 'write', amount: null, title: 'Write the decision draft' } };
    expect(applyMeEvent([], write)).toEqual([]);
    expect(applyMeEvent([], needs('a1')).map(n => n.kind)).toEqual(['approval']);
  });

  it('keeps them in the store, and a reconnect starts again from the replay', () => {
    const state = reducer(reducer(undefined, meEvent(needs('a1'))), meEvent(needs('a2')));
    expect(state.items).toHaveLength(2);
    expect(reducer(state, resetNeedsYou()).items).toEqual([]);
  });
});
