import { describe, expect, it, vi } from 'vitest';
import React from 'react';

import { fireEvent, render } from '@testing-library/react';

import { AgentText, PermissionCard, ThreadItemView, draftSummary } from './thread-view';

const names = { me: 'bob', name: (login: string) => login.charAt(0).toUpperCase() + login.slice(1), supervisor: () => false };

describe('the thread', () => {
  it("renders the agent's answer as Markdown, and never its raw HTML", () => {
    const { container } = render(
      <AgentText text={'**Covered** under:\n\n- clause 2.2\n- clause 4.1\n\n<script>alert(1)</script><b>raw</b>'} />,
    );
    expect(container.querySelector('strong')?.textContent).toBe('Covered');
    expect(container.querySelectorAll('li')).toHaveLength(2);
    expect(container.querySelector('script')).toBeNull();
    expect(container.querySelector('b')).toBeNull();
  });

  it('offers Allow once and Reject on a pending request, and answers it', () => {
    const onAnswer = vi.fn();
    const request = { id: 'r1', title: 'Write decision-draft.md', content: 'Draft', status: 'pending' as const, by: null };
    const { getByText } = render(<PermissionCard request={request} names={names} onAnswer={onAnswer} />);
    expect(getByText('Write the decision draft')).toBeTruthy();
    expect(getByText("decision-draft.md, in this claim's folder. Nothing else may be written.")).toBeTruthy();
    fireEvent.click(getByText('Allow once'));
    expect(onAnswer).toHaveBeenCalledWith(request, true);
    expect(getByText('Reject')).toBeTruthy();
  });

  it('shows a settled request with who answered and when, and a refusal plainly', () => {
    const allowed = render(
      <PermissionCard
        request={{
          id: 'r1',
          title: 'Write decision-draft.md',
          content: null,
          status: 'allowed',
          by: 'bob',
          settledAt: '2026-11-24T09:52:00',
        }}
        names={names}
        onAnswer={vi.fn()}
      />,
    );
    expect(allowed.getByText('Allowed once by Bob · 09:52')).toBeTruthy();
    expect(allowed.queryByText('Allow once')).toBeNull();

    const refused = render(
      <PermissionCard
        request={{ id: null, title: 'Write homeguard-policy-wording.md', content: null, status: 'refused', by: 'server' }}
        names={names}
        onAnswer={vi.fn()}
      />,
    );
    expect(refused.getByText('Refused by the server')).toBeTruthy();
    expect(refused.getByText(/The server refused this request/)).toBeTruthy();
  });

  it('folds tool calls into one line and shows their files on request', () => {
    const { getByText, queryByText } = render(
      <ThreadItemView
        item={{
          type: 'agent',
          key: 'a',
          at: '2026-11-24T09:41:00',
          done: true,
          failure: null,
          segments: [
            {
              type: 'tools',
              calls: [
                { id: '1', title: 'Read claim.md', kind: 'read', status: 'completed' },
                { id: '2', title: 'Read policy.md', kind: 'read', status: 'completed' },
              ],
            },
          ],
        }}
        names={names}
        onAnswer={vi.fn()}
      />,
    );
    expect(getByText('Read 2 files')).toBeTruthy();
    expect(queryByText('claim.md · policy.md')).toBeNull();
    fireEvent.click(getByText('Show files'));
    expect(getByText('claim.md · policy.md')).toBeTruthy();
  });

  it('shows "…" while the agent is answering, and who joined as an event line', () => {
    const working = render(
      <ThreadItemView
        item={{ type: 'agent', key: 'a', at: '2026-11-24T09:41:00', done: false, failure: null, segments: [] }}
        names={names}
        onAnswer={vi.fn()}
      />,
    );
    expect(working.getByText('…')).toBeTruthy();
    const joined = render(
      <ThreadItemView
        item={{ type: 'presence', key: 'p', at: '2026-11-24T10:02:00', login: 'alice', joined: true }}
        names={names}
        onAnswer={vi.fn()}
      />,
    );
    expect(joined.getByText('Alice joined · 10:02')).toBeTruthy();
  });

  it('summarises the decision draft by its recommendation line', () => {
    expect(draftSummary('# Draft decision: CLM-2026-0005\n\n**Recommendation:** pay the claim.\n\nMore.')).toBe(
      'Recommendation: pay the claim.',
    );
    expect(draftSummary('# Draft decision\n\nCovered under clause 2.2.')).toBe('Covered under clause 2.2.');
  });
});
