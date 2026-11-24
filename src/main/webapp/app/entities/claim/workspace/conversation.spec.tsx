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

  const renderConversation = () =>
    render(<Conversation claim={late} notes={[]} names={names} evidenceCount={6} onNote={vi.fn()} onHere={vi.fn()} />);

  it('opens the conversation with the page, and offers starting points, one computed from the dates', async () => {
    const page = renderConversation();
    await waitFor(() => expect(page.getByText('Where would you like to start on this claim?')).toBeTruthy());
    expect(axios.post).toHaveBeenCalledWith('api/claims/3/conversation');
    expect(page.getByText('Loss 29 Aug, reported 15 Oct: 47 days. Clause 6.1 asks for 30.')).toBeTruthy();

    fireEvent.click(page.getByText('Was it reported in time?'));
    const input = page.getByLabelText('Message') as HTMLTextAreaElement;
    expect(input.value).toBe('Was it reported in time? Loss 29 Aug, reported 15 Oct: 47 days. Clause 6.1 asks for 30.');
    expect(axios.post).not.toHaveBeenCalledWith('api/claims/3/conversation/messages', expect.anything());
  });

  it('sends on Enter, keeps Shift+Enter for a new line, and says a message sent mid-answer waits its turn', async () => {
    const page = renderConversation();
    await waitFor(() => expect(page.getByText('Where would you like to start on this claim?')).toBeTruthy());
    emit('said', { login: 'bob', text: 'Is this covered?' });
    expect(page.getByText('The agent is answering. Your message sends after the current answer.')).toBeTruthy();

    const input = page.getByLabelText('Message');
    fireEvent.change(input, { target: { value: 'And the deductible?' } });
    fireEvent.keyDown(input, { key: 'Enter', shiftKey: true });
    expect(axios.post).not.toHaveBeenCalledWith('api/claims/3/conversation/messages', expect.anything());
    fireEvent.keyDown(input, { key: 'Enter' });
    await waitFor(() => expect(axios.post).toHaveBeenCalledWith('api/claims/3/conversation/messages', { text: 'And the deductible?' }));
    await waitFor(() => expect(page.getByText('Sends after the current answer')).toBeTruthy());

    emit('done', { stopReason: 'end_turn' });
    emit('said', { login: 'bob', text: 'And the deductible?' });
    expect(page.queryByText('Sends after the current answer')).toBeNull();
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
});
