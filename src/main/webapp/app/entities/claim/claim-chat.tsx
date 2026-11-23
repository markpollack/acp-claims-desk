import React, { useEffect, useRef, useState } from 'react';
import { Alert, Button, Card, Form } from 'react-bootstrap';

import axios from 'axios';

import { type StreamEvent, openEventStream } from 'app/shared/util/event-stream';

interface Entry {
  who: string;
  text: string;
}

/** A permission request from the agent, and what became of it. */
export interface PermissionRequest {
  id: string | null;
  title: string;
  content: string | null;
  status: 'pending' | 'allowed' | 'rejected' | 'expired' | 'refused';
  by: string | null;
}

/** Applies one `permission` event to the conversation's requests: a new request, or what became of one. */
export const applyPermission = (requests: PermissionRequest[], event: PermissionRequest): PermissionRequest[] => {
  if (event.status === 'pending' || event.status === 'refused') {
    return [...requests, event];
  }
  return requests.map(r => (r.id === event.id ? { ...r, status: event.status, by: event.by } : r));
};

/**
 * Chat with the agent about one claim. Opening the panel's conversation joins it if someone is already in it; the
 * stream replays it so far, then the agent's answers arrive chunk by chunk. Each message shows who sent it. When the
 * agent asks permission to write the decision draft, anyone in the conversation may answer, once; the server refuses
 * every other request itself.
 */
export const ClaimChat = ({ claimId, onNote }: { claimId: string | number; onNote?: () => void }) => {
  const base = `api/claims/${claimId}/conversation`;
  const [entries, setEntries] = useState<Entry[]>([]);
  const [permissions, setPermissions] = useState<PermissionRequest[]>([]);
  const [activity, setActivity] = useState<string[]>([]);
  const [text, setText] = useState('');
  const [joined, setJoined] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const streamRef = useRef<AbortController | null>(null);

  useEffect(() => () => streamRef.current?.abort(), [claimId]);

  const onEvent = (e: StreamEvent) => {
    if (e.event === 'said') {
      setBusy(true);
      setEntries(prev => [...prev, { who: e.data.login, text: e.data.text }, { who: 'agent', text: '' }]);
    } else if (e.event === 'message') {
      setEntries(prev => [...prev.slice(0, -1), { who: 'agent', text: (prev.at(-1)?.text ?? '') + e.data.text }]);
    } else if (e.event === 'tool' && e.data.title) {
      setActivity(prev => [...prev, `${e.data.title} ${e.data.status}`.trim()]);
    } else if (e.event === 'permission') {
      setPermissions(prev => applyPermission(prev, e.data));
    } else if (e.event === 'note') {
      onNote?.();
    } else if (e.event === 'done' || e.event === 'failed') {
      setBusy(false);
      if (e.event === 'failed') setError(e.data.message);
    }
  };

  const onStreamError = (e: Error) => {
    streamRef.current = null;
    setJoined(false);
    setBusy(false);
    setError(`The connection to the agent was lost (${e.message}). Send again to reconnect.`);
  };

  /** Opens or joins the claim's conversation. The stream replays it from the start, so the panel starts empty. */
  const open = async () => {
    if (streamRef.current) return;
    await axios.post(base);
    setEntries([]);
    setPermissions([]);
    setActivity([]);
    const controller = new AbortController();
    await openEventStream(`${base}/events`, onEvent, onStreamError, controller.signal);
    streamRef.current = controller;
    setJoined(true);
  };

  const join = async () => {
    setError(null);
    try {
      await open();
    } catch (e) {
      setError(`The conversation did not open: ${e.message}`);
    }
  };

  const send = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!text.trim()) return;
    setError(null);
    try {
      await open();
      await axios.post(`${base}/messages`, { text });
      setText('');
    } catch (e) {
      setError(`The message was not sent: ${e.message}`);
    }
  };

  const answer = async (request: PermissionRequest, allow: boolean) => {
    try {
      await axios.post(`${base}/permissions/${request.id}`, { allow });
    } catch (e) {
      setError(`The answer was not accepted: ${e.message}`);
    }
  };

  return (
    <Card data-cy="claimChat">
      <Card.Header>Ask the agent</Card.Header>
      <Card.Body>
        {!joined && (
          <Button variant="link" className="p-0 mb-2" onClick={join} data-cy="chatJoin">
            Open or join the conversation
          </Button>
        )}
        {entries.map((entry, i) => (
          <div key={i} className="mb-2" data-cy={entry.who === 'agent' ? 'agentAnswer' : 'said'}>
            <strong>{entry.who}</strong>
            <div style={{ whiteSpace: 'pre-wrap' }}>{entry.text || (busy && entry.who === 'agent' ? '…' : '')}</div>
          </div>
        ))}
        {permissions.map((request, i) => (
          <Alert key={request.id ?? `refused-${i}`} variant={request.status === 'pending' ? 'warning' : 'secondary'} data-cy="permission">
            <div>
              <strong>The agent asks permission:</strong> {request.title}
            </div>
            {request.content && <pre className="small mt-2 mb-2">{request.content}</pre>}
            {request.status === 'pending' ? (
              <>
                <Button size="sm" variant="success" onClick={() => answer(request, true)} data-cy="permissionAllow">
                  Allow this write once
                </Button>{' '}
                <Button size="sm" variant="outline-danger" onClick={() => answer(request, false)} data-cy="permissionReject">
                  Reject
                </Button>
              </>
            ) : (
              <div data-cy="permissionOutcome">
                {request.status === 'refused' ? 'Refused by the server: the agent may write only the decision draft.' : request.status}
                {request.by && request.status !== 'refused' && ` by ${request.by}`}
              </div>
            )}
          </Alert>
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
            data-cy="chatInput"
          />
          <Button type="submit" className="mt-2" disabled={!text.trim()} data-cy="chatSend">
            {busy ? 'Send (it waits for the current answer)' : 'Send'}
          </Button>
        </Form>
      </Card.Body>
    </Card>
  );
};

export default ClaimChat;
