import { describe, expect, it } from 'vitest';

import {
  type PermissionRequest,
  applyPermission,
  buildThread,
  describeTools,
  mentionParts,
  mentionsAgent,
  pendingApprovals,
  pendingRequests,
  toolNames,
  withMention,
} from './thread';

const ev = (event: string, at: string, data: object = {}) => ({ event, data: { at: `2026-11-24T09:${at}Z`, ...data } });

describe('the @agent mention', () => {
  it('decides who a message is for, as a word in any case, wherever it is', () => {
    expect(mentionsAgent('@agent Draft the decision.')).toBe(true);
    expect(mentionsAgent('Alice, can you ask @Agent too?')).toBe(true);
    expect(mentionsAgent('Alice, the estimate is in.')).toBe(false);
    expect(mentionsAgent('mail me at bob@agentworks.example')).toBe(false);
    expect(mentionsAgent('@agents')).toBe(false);
  });

  it('is put at the start once, and shown apart from the text', () => {
    expect(withMention('Is this covered?')).toBe('@agent Is this covered?');
    expect(withMention('@agent Is this covered?')).toBe('@agent Is this covered?');
    expect(mentionParts('@agent Draft it')).toEqual([
      { text: '@agent', mention: true },
      { text: ' Draft it', mention: false },
    ]);
  });
});

describe('applyPermission', () => {
  const pending: PermissionRequest = { id: 'r1', title: 'Write decision-draft.md', content: 'Draft', status: 'pending', by: null };

  it('adds a pending request, then records who answered it and when', () => {
    const asked = applyPermission([], pending);
    const answered = applyPermission(asked, { id: 'r1', title: null, content: null, status: 'allowed', by: 'bob', at: 'T' });
    expect(answered).toEqual([{ ...pending, status: 'allowed', by: 'bob', settledAt: 'T' }]);
  });

  it('adds a request the server refused, with nothing to answer', () => {
    const refused: PermissionRequest = {
      id: null,
      title: 'Write homeguard-policy-wording.md',
      content: null,
      status: 'refused',
      by: 'server',
    };
    expect(applyPermission([pending], refused)).toEqual([pending, refused]);
  });
});

describe('buildThread', () => {
  it("puts a person's message, then the agent's answer with its tools and text in the order they arrived", () => {
    const thread = buildThread([
      ev('open', '40:00', { sessionId: 's' }),
      ev('said', '41:00', { login: 'bob', text: 'Is this covered?' }),
      ev('tool', '41:01', { id: 't1', title: 'Read claim.md', kind: 'read', status: 'pending' }),
      ev('tool', '41:02', { id: 't2', title: 'Read policy.md', kind: 'read', status: 'pending' }),
      ev('tool', '41:03', { id: 't1', title: null, kind: '', status: 'completed' }),
      ev('message', '41:04', { text: '**Yes**, ' }),
      ev('message', '41:05', { text: 'under 2.2.' }),
      ev('done', '41:06', { stopReason: 'end_turn' }),
    ]);
    expect(thread.busy).toBe(false);
    expect(thread.items.map(i => i.type)).toEqual(['said', 'agent']);
    const agent = thread.items[1];
    expect(agent.type === 'agent' && agent.segments).toEqual([
      {
        type: 'tools',
        calls: [
          { id: 't1', title: 'Read claim.md', kind: 'read', status: 'completed' },
          { id: 't2', title: 'Read policy.md', kind: 'read', status: 'pending' },
        ],
      },
      { type: 'text', text: '**Yes**, under 2.2.' },
    ]);
  });

  it('ends a stopped turn as stopped, and settles its waiting request as cancelled', () => {
    const thread = buildThread([
      ev('said', '52:00', { login: 'bob', text: 'Draft the decision.' }),
      ev('permission', '52:10', { id: 'r1', title: 'Write decision-draft.md', content: 'Draft', status: 'pending', by: null }),
      ev('permission', '52:20', { id: 'r1', title: 'Write decision-draft.md', content: null, status: 'cancelled', by: null }),
      ev('done', '52:21', { stopReason: 'cancelled' }),
    ]);
    expect(thread.busy).toBe(false);
    expect(pendingRequests(thread)).toEqual([]);
    expect(thread.items[1]).toMatchObject({ type: 'agent', done: true, stopped: true });
    const agent = thread.items[1];
    expect(agent.type === 'agent' && agent.segments[0]).toMatchObject({ type: 'permission', request: { status: 'cancelled' } });
  });

  it('is busy while the agent answers', () => {
    const thread = buildThread([ev('said', '41:00', { login: 'bob', text: 'Hi' })]);
    expect(thread.busy).toBe(true);
    expect(thread.items[1]).toMatchObject({ type: 'agent', done: false, segments: [] });
  });

  it('settles a permission request in place, and lists it as pending until then', () => {
    const asked = [
      ev('said', '52:00', { login: 'bob', text: 'Draft the decision.' }),
      ev('permission', '52:10', { id: 'r1', title: 'Write decision-draft.md', content: 'Draft', status: 'pending', by: null }),
    ];
    expect(pendingRequests(buildThread(asked)).map(r => r.id)).toEqual(['r1']);
    const answered = buildThread([
      ...asked,
      ev('permission', '52:30', { id: 'r1', title: null, content: null, status: 'allowed', by: 'bob' }),
    ]);
    expect(pendingRequests(answered)).toEqual([]);
    const agent = answered.items[1];
    expect(agent.type === 'agent' && agent.segments[0]).toMatchObject({
      type: 'permission',
      request: { id: 'r1', title: 'Write decision-draft.md', status: 'allowed', by: 'bob', settledAt: '2026-11-24T09:52:30Z' },
    });
  });

  it("places the claim's timeline notes among the events at their own time", () => {
    const thread = buildThread(
      [
        ev('said', '41:00', { login: 'bob', text: 'Is this covered?' }),
        ev('done', '41:30'),
        ev('said', '52:00', { login: 'bob', text: 'Draft the decision.' }),
        ev('done', '52:40'),
        ev('joined', '55:00', { login: 'alice', here: [{ login: 'alice', role: 'supervisor' }] }),
      ],
      [{ id: 7, kind: 'AGENT_SUMMARY', author: 'agent, write allowed by bob', body: 'Draft', createdAt: '2026-11-24T09:52:41Z' as any }],
    );
    expect(thread.items.map(i => i.type)).toEqual(['said', 'agent', 'said', 'agent', 'note', 'presence']);
    expect(thread.here).toEqual([{ login: 'alice', role: 'supervisor' }]);
  });

  it('records who joined and left, and who is here now', () => {
    const thread = buildThread([
      ev('joined', '41:00', { login: 'bob', here: [{ login: 'bob', role: 'adjuster' }] }),
      ev('joined', '42:00', {
        login: 'alice',
        here: [
          { login: 'alice', role: 'supervisor' },
          { login: 'bob', role: 'adjuster' },
        ],
      }),
      ev('left', '43:00', { login: 'alice', here: [{ login: 'bob', role: 'adjuster' }] }),
    ]);
    expect(thread.items).toMatchObject([
      { type: 'presence', login: 'bob', joined: true },
      { type: 'presence', login: 'alice', joined: true },
      { type: 'presence', login: 'alice', joined: false },
    ]);
    expect(thread.here).toEqual([{ login: 'bob', role: 'adjuster' }]);
  });

  it('shows a message to the people only without starting an answer, and keeps an answer under way going', () => {
    const quiet = buildThread([ev('said', '55:00', { login: 'bob', text: 'Alice, the estimate is in.', toAgent: false })]);
    expect(quiet.busy).toBe(false);
    expect(quiet.items).toMatchObject([{ type: 'said', toAgent: false }]);

    const during = buildThread([
      ev('said', '41:00', { login: 'bob', text: 'Is this covered?' }),
      ev('message', '41:01', { text: 'Yes, ' }),
      ev('said', '41:02', { login: 'alice', text: 'Looks right to me.', toAgent: false }),
      ev('message', '41:03', { text: 'under 2.2.' }),
      ev('done', '41:04'),
    ]);
    expect(during.items.map(i => i.type)).toEqual(['said', 'agent', 'said']);
    const agent = during.items[1];
    expect(agent.type === 'agent' && agent.segments).toEqual([{ type: 'text', text: 'Yes, under 2.2.' }]);
    expect(during.items[0]).toMatchObject({ toAgent: true });
  });

  it('lines up an approval at the time it was asked, docks it while pending, then a card when it is recorded', () => {
    const asked = [
      ev('said', '52:00', { login: 'bob', text: 'Draft the decision.', toAgent: true }),
      ev('message', '52:30', { text: 'Drafted.' }),
      ev('permission', '53:00', {
        id: 'a1',
        title: 'Approve $37,500 for CLM-2026-0005?',
        content: null,
        status: 'pending',
        by: null,
        kind: 'approval',
        amount: '37500',
        requiredRole: 'supervisor',
      }),
      ev('said', '55:00', { login: 'bob', text: 'Alice, over to you.', toAgent: false }),
    ];
    const pending = buildThread(asked);
    expect(pending.items.map(i => i.type)).toEqual(['said', 'agent', 'approval', 'said']);
    expect(pending.awaitingApproval).toBe(true);
    expect(pending.items[1]).toMatchObject({ type: 'agent', done: false, waiting: true });
    expect(pendingApprovals(pending)).toMatchObject([{ askedIn: 'bob', request: { id: 'a1', requiredRole: 'supervisor' } }]);
    expect(pendingRequests(pending)).toEqual([]);

    const decided = buildThread([
      ...asked,
      ev('permission', '59:00', { id: 'a1', title: null, content: null, status: 'allowed', by: 'alice' }),
      ev('message', '59:01', { text: 'Alice approved $37,500.' }),
      ev('done', '59:02'),
    ]);
    expect(decided.items.map(i => i.type)).toEqual(['said', 'agent', 'approval', 'said', 'decided', 'agent']);
    expect(pendingApprovals(decided)).toEqual([]);
    expect(decided.awaitingApproval).toBe(false);
    expect(decided.busy).toBe(false);
    expect(decided.items[4]).toMatchObject({
      type: 'decided',
      request: { id: 'a1', status: 'allowed', by: 'alice', amount: '37500', settledAt: '2026-11-24T09:59:00Z' },
    });
    const decision = { id: 9, kind: 'DECISION', author: 'alice', body: 'Approved: $37500 payable.', createdAt: '2026-11-24T09:58:59Z' };
    const draft = { id: 8, kind: 'AGENT_SUMMARY', author: 'agent', body: 'Draft', createdAt: '2026-11-24T09:52:40Z' };
    const withNotes = buildThread([...asked, ev('permission', '59:00', { id: 'a1', status: 'allowed', by: 'alice' })], [
      draft,
      decision,
    ] as any);
    expect(withNotes.items.filter(i => i.type === 'note').map(i => i.type === 'note' && i.note.id)).toEqual([8]);
    expect(buildThread(asked, [decision] as any).items.some(i => i.type === 'note')).toBe(true);
  });

  it('ends the answer with the failure the server reported', () => {
    const thread = buildThread([
      ev('said', '41:00', { login: 'bob', text: 'Hi' }),
      ev('failed', '41:05', { message: 'The agent stopped' }),
    ]);
    expect(thread.busy).toBe(false);
    expect(thread.items[1]).toMatchObject({ type: 'agent', done: true, failure: 'The agent stopped' });
  });
});

describe('describeTools', () => {
  it('says what a group of calls did, in words, and names their files', () => {
    const calls = [
      { id: '1', title: 'Read /work/CLM-1/claim.md', kind: 'read', status: 'completed' },
      { id: '2', title: 'Read /work/CLM-1/policy.md', kind: 'read', status: 'completed' },
      { id: '3', title: 'Write decision-draft.md', kind: 'edit', status: 'failed' },
    ];
    expect(describeTools(calls)).toBe('Read 2 files · wrote 1 file · 1 failed');
    expect(toolNames(calls)).toEqual(['claim.md', 'policy.md', 'decision-draft.md']);
  });
});
