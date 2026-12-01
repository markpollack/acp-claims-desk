import { beforeEach, describe, expect, it, vi } from 'vitest';
import React from 'react';

import { act, fireEvent, render, waitFor } from '@testing-library/react';
import axios from 'axios';

import { openEventStream } from 'app/shared/util/event-stream';

import Conversation from './conversation';

vi.mock('axios');
vi.mock('app/shared/util/event-stream', () => ({ openEventStream: vi.fn() }));

const names = { me: 'bob', name: (login: string) => login.charAt(0).toUpperCase() + login.slice(1), supervisor: () => false };
const late = { id: 3, claimNumber: 'CLM-2026-0003', lossDate: '2026-08-29', reportedDate: '2026-10-15' } as any;

describe('Conversation', () => {
  let emit: (event: string, data: object) => void;

  beforeEach(() => {
    vi.mocked(axios.post).mockReset().mockResolvedValue({ data: {} });
    vi.mocked(openEventStream)
      .mockReset()
      .mockImplementation((_url, onEvent) => {
        emit = (event, data) => act(() => onEvent({ event, data: { at: '2026-11-24T09:41:00Z', ...data } }));
        return Promise.resolve();
      });
  });

  const renderConversation = (props: Record<string, unknown> = {}) =>
    render(<Conversation claim={late} notes={[]} names={names} evidenceCount={6} onNote={vi.fn()} onHere={vi.fn()} {...props} />);

  it('opens the conversation with the page, and offers starting points, one computed from the dates', async () => {
    const page = renderConversation();
    await waitFor(() => expect(page.getByText('Where would you like to start on this claim?')).toBeTruthy());
    expect(axios.post).toHaveBeenCalledWith('api/claims/3/conversation');
    expect(page.getByText('Loss 29 Aug, reported 15 Oct: 47 days. Clause 6.1 asks for 30.')).toBeTruthy();

    fireEvent.click(page.getByText('Was it reported in time?'));
    const input = page.getByLabelText('Message') as HTMLTextAreaElement;
    expect(input.value).toBe('@agent Was it reported in time? Loss 29 Aug, reported 15 Oct: 47 days. Clause 6.1 asks for 30.');
    expect(axios.post).not.toHaveBeenCalledWith('api/claims/3/conversation/messages', expect.anything());
  });

  it('sends on Enter, keeps Shift+Enter for a new line, and says a message sent mid-answer waits its turn', async () => {
    const page = renderConversation();
    await waitFor(() => expect(page.getByText('Where would you like to start on this claim?')).toBeTruthy());
    emit('said', { login: 'bob', text: '@agent Is this covered?', toAgent: true });
    const input = page.getByLabelText('Message');
    fireEvent.change(input, { target: { value: '@agent And the deductible?' } });
    expect(page.getByText('The agent is answering. Your message sends after the current answer.')).toBeTruthy();

    fireEvent.keyDown(input, { key: 'Enter', shiftKey: true });
    expect(axios.post).not.toHaveBeenCalledWith('api/claims/3/conversation/messages', expect.anything());
    fireEvent.keyDown(input, { key: 'Enter' });
    await waitFor(() =>
      expect(axios.post).toHaveBeenCalledWith('api/claims/3/conversation/messages', { text: '@agent And the deductible?' }),
    );
    await waitFor(() => expect(page.getByText('Sends after the current answer')).toBeTruthy());

    emit('done', { stopReason: 'end_turn' });
    emit('said', { login: 'bob', text: '@agent And the deductible?', toAgent: true });
    expect(page.queryByText('Sends after the current answer')).toBeNull();
  });

  it('offers Stop while the agent answers, stops the turn for everyone, and shows it stopped', async () => {
    const page = renderConversation();
    await waitFor(() => expect(openEventStream).toHaveBeenCalled());
    expect(page.container.querySelector('[data-cy="chatStop"]')).toBeNull();
    emit('said', { login: 'bob', text: '@agent Work through every clause.', toAgent: true });
    emit('message', { text: 'Reading the policy wording…' });

    fireEvent.click(page.getByText('Stop'));
    await waitFor(() => expect(axios.post).toHaveBeenCalledWith('api/claims/3/conversation/cancel'));
    await waitFor(() => expect(page.getByText('Stopping…')).toBeTruthy());

    emit('done', { stopReason: 'cancelled' });
    expect(page.container.querySelector('[data-cy="chatStop"]')).toBeNull();
    expect(page.getByText('Stopped.')).toBeTruthy();
    expect(page.getByText('Reading the policy wording…')).toBeTruthy();
  });

  it('says why the turn was not stopped when the server refuses', async () => {
    const page = renderConversation();
    await waitFor(() => expect(openEventStream).toHaveBeenCalled());
    emit('said', { login: 'bob', text: '@agent Is this covered?', toAgent: true });
    vi.mocked(axios.post).mockRejectedValueOnce({ response: { status: 403, data: 'Not your claim' } });
    fireEvent.click(page.getByText('Stop'));
    await waitFor(() => expect(page.getByText("You can't stop the agent on this claim.")).toBeTruthy());
    expect(page.getByText('Stop')).toBeTruthy();
  });

  it('says plainly when the connection is lost, and offers to reconnect', async () => {
    let lost: (e: Error) => void = () => {};
    vi.mocked(openEventStream).mockImplementation((_url, _onEvent, onError) => {
      lost = onError;
      return Promise.resolve();
    });
    const page = renderConversation();
    await waitFor(() => expect(openEventStream).toHaveBeenCalled());
    act(() => lost(new Error('The stream ended')));
    expect(page.getByText('The connection to the conversation was lost.')).toBeTruthy();
    fireEvent.click(page.getByText('Reconnect'));
    await waitFor(() => expect(openEventStream).toHaveBeenCalledTimes(2));
  });

  it('sends to the people when the text has no @agent, whoever is here, and to the agent when it has', async () => {
    const page = renderConversation();
    await waitFor(() => expect(openEventStream).toHaveBeenCalled());
    const input = page.getByLabelText('Message') as HTMLTextAreaElement;
    expect(input.placeholder).toBe('Start with @agent to ask the agent');

    fireEvent.change(input, { target: { value: 'The estimate is in the evidence.' } });
    expect(page.getByText('No @agent: this goes to the people on this claim; the agent reads it on its next turn.')).toBeTruthy();
    fireEvent.click(page.getByText('Send'));
    await waitFor(() =>
      expect(axios.post).toHaveBeenCalledWith('api/claims/3/conversation/messages', { text: 'The estimate is in the evidence.' }),
    );
    emit('said', { login: 'bob', text: 'The estimate is in the evidence.', toAgent: false });
    expect(page.getByText('To people only')).toBeTruthy();
    expect(page.container.querySelector('[data-cy="agentWorking"]')).toBeNull();

    fireEvent.change(input, { target: { value: 'Is this covered?' } });
    fireEvent.click(page.getByText('@agent'));
    expect(input.value).toBe('@agent Is this covered?');
    expect(page.getByText('The agent answers this, and everyone here sees it.')).toBeTruthy();
    fireEvent.click(page.getByText('@agent'));
    expect(input.value).toBe('@agent Is this covered?');

    emit('said', { login: 'bob', text: '@agent Is this covered?', toAgent: true });
    const mentions = [...page.container.querySelectorAll('[data-cy="mention"]')].map(m => m.textContent);
    expect(mentions).toEqual(['@agent']);
  });

  const approval = {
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
  const fire = { id: 5, claimNumber: 'CLM-2026-0005', lossDate: '2026-11-08', reportedDate: '2026-11-09' } as any;
  const alice = { me: 'alice', name: names.name, supervisor: (login: string) => login === 'alice', supervisors: ['alice'] };

  it('docks the approval for the supervisor, shows a refusal inline and keeps it docked, then shows the recorded outcome', async () => {
    const onDecided = vi.fn();
    const page = render(
      <Conversation
        claim={fire}
        notes={[]}
        names={alice}
        evidenceCount={7}
        onNote={vi.fn()}
        onHere={vi.fn()}
        myRole="supervisor"
        adjusterLimit={10000}
        onDecided={onDecided}
      />,
    );
    await waitFor(() => expect(openEventStream).toHaveBeenCalled());
    emit('said', { login: 'bob', text: 'Draft the decision.', toAgent: true, at: '2026-11-24T09:52:00' });
    emit('permission', approval);
    expect(page.getByText('Needs you')).toBeTruthy();
    expect(page.getByText('The agent asked a supervisor to approve $37,500 · 09:53')).toBeTruthy();
    expect(page.container.querySelector('[data-cy="agentWorking"]')).toBeNull();

    vi.mocked(axios.post).mockRejectedValueOnce({
      response: { status: 403, data: { title: 'Forbidden', detail: 'Only a supervisor may approve' } },
    });
    fireEvent.click(page.getByText('Approve $37,500'));
    await waitFor(() =>
      expect(page.getByText('Refused by the claims service: Only a supervisor may approve. The request stays open.')).toBeTruthy(),
    );
    expect(axios.post).toHaveBeenCalledWith('api/claims/5/conversation/permissions/a1', { allow: true });

    vi.mocked(axios.post).mockRejectedValueOnce({ response: { status: 400, data: 'The amount is above the payable maximum of $37,500' } });
    fireEvent.click(page.getByText('Approve $37,500'));
    await waitFor(() =>
      expect(page.getByText('Not approved: The amount is above the payable maximum of $37,500. The request stays open.')).toBeTruthy(),
    );
    expect(page.getByText('Needs you')).toBeTruthy();
    expect(onDecided).not.toHaveBeenCalled();

    fireEvent.click(page.getByText('Approve $37,500'));
    await waitFor(() => expect(onDecided).toHaveBeenCalled());
    emit('permission', { id: 'a1', title: null, content: null, status: 'allowed', by: 'alice', at: '2026-11-24T10:06:00' });
    expect(page.queryByText('Needs you')).toBeNull();
    expect(page.getByText('Approved $37,500 for CLM-2026-0005')).toBeTruthy();
    expect(page.getByText('Alice · 10:06')).toBeTruthy();
    emit('message', { text: 'Alice approved $37,500; it is recorded on the claim.', at: '2026-11-24T10:06:01' });
    const items = [...page.container.querySelectorAll('.cd-thread > *')].map(el => el.getAttribute('data-cy'));
    expect(items).toEqual(['said', 'agentAnswer', 'approvalAsked', 'approvalDecided', 'agentAnswer']);
  });

  it('docks the approval for the adjuster as needing a supervisor, with nothing to answer', async () => {
    const page = renderConversation({ claim: fire, myRole: 'adjuster', names: { ...names, supervisors: ['alice'] } });
    await waitFor(() => expect(openEventStream).toHaveBeenCalled());
    emit('said', { login: 'bob', text: '@agent Draft the decision.', toAgent: true, at: '2026-11-24T09:52:00' });
    emit('permission', approval);
    fireEvent.change(page.getByLabelText('Message'), { target: { value: '@agent Anything else?' } });
    expect(page.getByText('Needs a supervisor')).toBeTruthy();
    expect(page.getByText("Asked by the agent in Bob's turn, 09:53. Only a supervisor can answer; Alice has been told.")).toBeTruthy();
    expect(page.queryByText('Approve $37,500')).toBeNull();
    expect(
      page.getByText('The agent is waiting for an approval. Your message sends after it, and everyone here sees the answer.'),
    ).toBeTruthy();
  });
});
