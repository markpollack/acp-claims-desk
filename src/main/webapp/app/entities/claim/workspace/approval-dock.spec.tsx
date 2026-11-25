import { describe, expect, it, vi } from 'vitest';
import React from 'react';

import { fireEvent, render, waitFor } from '@testing-library/react';

import { ApprovalDock, mayAnswer } from './approval-dock';
import { type PermissionRequest } from './thread';
import { ApprovalAsked, ApprovalDecided } from './thread-view';

const names = (me: string) => ({
  me,
  name: (login: string) => login.charAt(0).toUpperCase() + login.slice(1),
  supervisor: (login: string) => login === 'alice',
  supervisors: ['alice'],
});

const request: PermissionRequest = {
  id: 'a1',
  title: 'Approve $37,500 for CLM-2026-0005?',
  content: null,
  status: 'pending',
  by: null,
  kind: 'approval',
  amount: '37500',
  requiredRole: 'supervisor',
  at: '2026-11-24T09:53:00',
};

describe('the docked approval request', () => {
  it('tells an adjuster it needs a supervisor, who was told, and offers him no answer', () => {
    const page = render(
      <ApprovalDock
        request={request}
        askedIn="bob"
        names={names('bob')}
        myRole="adjuster"
        claimNumber="CLM-2026-0005"
        onAnswer={vi.fn()}
      />,
    );
    expect(page.getByText('Approve $37,500 for CLM-2026-0005?')).toBeTruthy();
    expect(page.getByText('Needs a supervisor')).toBeTruthy();
    expect(page.getByText("Asked by the agent in Bob's turn, 09:53. Only a supervisor can answer; Alice has been told.")).toBeTruthy();
    expect(page.queryByText('Approve $37,500')).toBeNull();
    expect(page.queryByText('Decline')).toBeNull();
  });

  it('tells the supervisor it needs her, says the claims service checks her answer, and sends it', async () => {
    const onAnswer = vi.fn(() => Promise.resolve(null));
    const page = render(
      <ApprovalDock
        request={request}
        askedIn="bob"
        names={names('alice')}
        myRole="supervisor"
        claimNumber="CLM-2026-0005"
        adjusterLimit={10000}
        onAnswer={onAnswer}
      />,
    );
    expect(page.getByText('Needs you')).toBeTruthy();
    expect(
      page.getByText(/^Asked by the agent in Bob's turn, 09:53\. Above the adjuster's \$10,000 limit, so a supervisor decides\./),
    ).toBeTruthy();
    expect(
      page.getByText(/Your answer goes to the claims service, which checks your role and the amount; the agent only hears the outcome\./),
    ).toBeTruthy();
    fireEvent.click(page.getByText('Approve $37,500'));
    await waitFor(() => expect(onAnswer).toHaveBeenCalledWith(request, true));
    fireEvent.click(page.getByText('Decline'));
    await waitFor(() => expect(onAnswer).toHaveBeenCalledWith(request, false));
    expect(page.queryByTestId('approvalRefusal')).toBeNull();
  });

  it("shows the server's reason when it refuses, and stays docked", async () => {
    const page = render(
      <ApprovalDock
        request={request}
        askedIn="bob"
        names={names('alice')}
        myRole="supervisor"
        claimNumber="CLM-2026-0005"
        onAnswer={() => Promise.resolve('Not approved: the amount is above the payable maximum. The request stays open.')}
      />,
    );
    fireEvent.click(page.getByText('Approve $37,500'));
    await waitFor(() =>
      expect(page.getByText('Not approved: the amount is above the payable maximum. The request stays open.')).toBeTruthy(),
    );
    expect(page.getByText('Approve $37,500')).toBeTruthy();
  });

  it('answers only for the role the request is addressed to', () => {
    expect(mayAnswer(request, 'supervisor')).toBe(true);
    expect(mayAnswer(request, 'adjuster')).toBe(false);
    expect(mayAnswer({ ...request, requiredRole: null }, 'adjuster')).toBe(true);
    expect(mayAnswer({ ...request, requiredRole: 'adjuster' }, 'supervisor')).toBe(true);
  });
});

describe('the approval in the thread', () => {
  it('says what the agent asked, of whom, and when', () => {
    const page = render(<ApprovalAsked request={request} at="2026-11-24T09:53:00" />);
    expect(page.getByText('The agent asked a supervisor to approve $37,500 · 09:53')).toBeTruthy();
  });

  it('shows the recorded approval with who decided and when, and a decline', () => {
    const approved = render(
      <ApprovalDecided
        request={{ ...request, status: 'allowed', by: 'alice', settledAt: '2026-11-24T10:06:00' }}
        names={names('alice')}
        claimNumber="CLM-2026-0005"
      />,
    );
    expect(approved.getByText('Approved $37,500 for CLM-2026-0005')).toBeTruthy();
    expect(approved.getByText('Alice · 10:06')).toBeTruthy();
    expect(approved.getByText(/^Recorded by the claims service under Alice's login/)).toBeTruthy();

    const declined = render(
      <ApprovalDecided
        request={{ ...request, status: 'rejected', by: 'alice', settledAt: '2026-11-24T10:06:00' }}
        names={names('alice')}
      />,
    );
    expect(declined.getByText('Declined for now')).toBeTruthy();
    expect(declined.getByText(/Nothing was recorded/)).toBeTruthy();
  });
});
