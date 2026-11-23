import React, { useEffect, useRef, useState } from 'react';
import { Alert, Button, Card, Form } from 'react-bootstrap';

import axios from 'axios';

import { type StreamEvent, openEventStream } from 'app/shared/util/event-stream';

interface Entry {
  who: string;
  text: string;
}

/**
 * Chat with the agent about one claim. The first message opens the conversation and its event stream; the agent's
 * answer arrives on the stream, chunk by chunk.
 */
export const ClaimChat = ({ claimId }: { claimId: string | number }) => {
  const base = `api/claims/${claimId}/conversation`;
  const [entries, setEntries] = useState<Entry[]>([]);
  const [activity, setActivity] = useState<string[]>([]);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const streamRef = useRef<AbortController | null>(null);

  useEffect(() => () => streamRef.current?.abort(), [claimId]);

  const onEvent = (e: StreamEvent) => {
    if (e.event === 'said') {
      setEntries(prev => [...prev, { who: e.data.login, text: e.data.text }, { who: 'agent', text: '' }]);
    } else if (e.event === 'message') {
      setEntries(prev => [...prev.slice(0, -1), { who: 'agent', text: (prev.at(-1)?.text ?? '') + e.data.text }]);
    } else if (e.event === 'tool' && e.data.title) {
      setActivity(prev => [...prev, `${e.data.title} ${e.data.status}`.trim()]);
    } else if (e.event === 'permission') {
      setActivity(prev => [...prev, `Permission asked: ${e.data.title}. Answer: ${e.data.answer}`]);
    } else if (e.event === 'done' || e.event === 'failed') {
      setBusy(false);
      if (e.event === 'failed') setError(e.data.message);
    }
  };

  const onStreamError = (e: Error) => {
    streamRef.current = null;
    setBusy(false);
    setError(`The connection to the agent was lost (${e.message}). Send again to reconnect.`);
  };

  const open = async () => {
    if (streamRef.current) return;
    await axios.post(base);
    const controller = new AbortController();
    await openEventStream(`${base}/events`, onEvent, onStreamError, controller.signal);
    streamRef.current = controller;
  };

  const send = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!text.trim() || busy) return;
    setBusy(true);
    setError(null);
    try {
      await open();
      await axios.post(`${base}/messages`, { text });
      setText('');
    } catch (e) {
      setBusy(false);
      setError(`The message was not sent: ${e.message}`);
    }
  };

  return (
    <Card data-cy="claimChat">
      <Card.Header>Ask the agent</Card.Header>
      <Card.Body>
        {entries.map((entry, i) => (
          <div key={i} className="mb-2" data-cy={entry.who === 'agent' ? 'agentAnswer' : 'said'}>
            <strong>{entry.who}</strong>
            <div style={{ whiteSpace: 'pre-wrap' }}>{entry.text || (busy && entry.who === 'agent' ? '…' : '')}</div>
          </div>
        ))}
        {activity.length > 0 && (
          <details className="mb-2 small text-muted">
            <summary>What the agent did ({activity.length})</summary>
            {activity.map((a, i) => (
              <div key={i}>{a}</div>
            ))}
          </details>
        )}
        {error && <Alert variant="danger">{error}</Alert>}
        <Form onSubmit={send}>
          <Form.Control
            as="textarea"
            rows={2}
            value={text}
            placeholder="Is this covered?"
            onChange={e => setText(e.target.value)}
            disabled={busy}
            data-cy="chatInput"
          />
          <Button type="submit" className="mt-2" disabled={busy || !text.trim()} data-cy="chatSend">
            {busy ? 'The agent is answering…' : 'Send'}
          </Button>
        </Form>
      </Card.Body>
    </Card>
  );
};

export default ClaimChat;
