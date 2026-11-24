import React, { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { Alert, Button, Form } from 'react-bootstrap';

import axios from 'axios';

import { type IClaim } from 'app/shared/model/claim.model';
import { type IClaimNote } from 'app/shared/model/claim-note.model';
import { type StreamEvent, openEventStream } from 'app/shared/util/event-stream';

import { andList } from './claim-words';
import { type StartingPoint, startingPoints } from './starting-points';
import { type Person, type PermissionRequest, buildThread } from './thread';
import { type Names, ThreadItemView } from './thread-view';

type Status = 'opening' | 'open' | 'lost' | 'failed';

/** A message this page sent that has not come back on the stream yet. */
interface Queued {
  text: string;
  /** How many of this person's messages with this text the stream had when it was sent. */
  before: number;
}

const BOTTOM_SLACK = 48;

/**
 * The claim's conversation: one thread, in time order, of what people said, the agent's answers with their tool
 * calls and permission requests, the claim's timeline notes, and who joined or left. The page opens the conversation
 * (or joins it) as it loads; the stream replays it so far, then each event as it happens. Every message goes to the
 * agent. A permission answer is the person's own request to the server, which checks it.
 */
export const Conversation = ({
  claim,
  notes,
  names,
  evidenceCount,
  onNote,
  onHere,
}: {
  claim: IClaim;
  notes: IClaimNote[];
  names: Names;
  evidenceCount: number;
  onNote: () => void;
  onHere: (here: Person[]) => void;
}) => {
  const base = `api/claims/${claim.id}/conversation`;
  const [events, setEvents] = useState<StreamEvent[]>([]);
  const [status, setStatus] = useState<Status>('opening');
  const [error, setError] = useState<string | null>(null);
  const [text, setText] = useState('');
  const [queued, setQueued] = useState<Queued[]>([]);
  const streamRef = useRef<AbortController | null>(null);
  const threadRef = useRef<HTMLDivElement | null>(null);
  const inputRef = useRef<HTMLTextAreaElement | null>(null);
  const atBottomRef = useRef(true);
  const onNoteRef = useRef(onNote);
  onNoteRef.current = onNote;

  const thread = useMemo(() => buildThread(events, notes), [events, notes]);
  const mine = (said: string) => thread.items.filter(i => i.type === 'said' && i.login === names.me && i.text === said).length;
  const waiting = queued.filter(q => mine(q.text) <= q.before);
  const empty = !thread.items.some(i => i.type === 'said') && waiting.length === 0;

  const hereKey = thread.here.map(p => `${p.login}:${p.role}`).join(',');
  useEffect(() => {
    onHere(thread.here);
  }, [hereKey]);

  useEffect(() => {
    if (waiting.length !== queued.length) setQueued(waiting);
  }, [thread]);

  /** Opens or joins the conversation and reads its stream; the stream replays it from the start. */
  const connect = async () => {
    streamRef.current?.abort();
    const controller = new AbortController();
    streamRef.current = controller;
    setEvents([]);
    setStatus('opening');
    setError(null);
    try {
      await axios.post(base);
      await openEventStream(
        `${base}/events`,
        e => {
          setEvents(prev => [...prev, e]);
          if (e.event === 'note') onNoteRef.current();
        },
        () => {
          setStatus('lost');
          setError('The connection to the conversation was lost.');
        },
        controller.signal,
      );
      if (!controller.signal.aborted) setStatus('open');
    } catch (e) {
      if (controller.signal.aborted) return;
      setStatus('failed');
      setError(
        e.response?.status === 403 ? "You can't open this claim's conversation." : 'The conversation did not open. Try again in a moment.',
      );
    }
  };

  useEffect(() => {
    connect();
    return () => streamRef.current?.abort();
  }, [claim.id]);

  // Stay at the newest message while the reader is at the bottom; leave them where they are if they scrolled up.
  useLayoutEffect(() => {
    const el = threadRef.current;
    if (el && atBottomRef.current) el.scrollTop = el.scrollHeight;
  }, [thread, waiting.length]);

  const onScroll = () => {
    const el = threadRef.current;
    if (el) atBottomRef.current = el.scrollHeight - el.scrollTop - el.clientHeight < BOTTOM_SLACK;
  };

  const send = async () => {
    const message = text.trim();
    if (!message || status === 'opening') return;
    setError(null);
    try {
      if (status !== 'open') await connect();
      const before = mine(message);
      await axios.post(`${base}/messages`, { text: message });
      setQueued(prev => [...prev, { text: message, before }]);
      setText('');
      atBottomRef.current = true;
    } catch (e) {
      const code = e.response?.status;
      if (code === 404) setError('The conversation has closed. Reconnect, then send again.');
      else if (code === 403) setError("You can't send messages on this claim.");
      else setError('The message was not sent. Try again.');
    }
  };

  const onSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    send();
  };

  const onKeyDown = (event: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      send();
    }
  };

  const answer = async (request: PermissionRequest, allow: boolean) => {
    setError(null);
    try {
      await axios.post(`${base}/permissions/${request.id}`, { allow });
    } catch (e) {
      const code = e.response?.status;
      if (code === 409) setError('That request was already answered, or it has expired.');
      else if (code === 403) setError("You can't answer requests on this claim.");
      else setError('The answer was not sent. Try again.');
    }
  };

  const start = (point: StartingPoint) => {
    setText(point.message);
    inputRef.current?.focus();
  };

  const present = thread.here.map(p => names.name(p.login));
  const who = present.length ? `${andList(present)}, with the agent` : 'With the agent';

  return (
    <section className="cd-card cd-conversation" aria-label="Conversation" data-cy="claimChat">
      <div className="cd-conversation-header">
        <div className="fw-bold fs-5 flex-grow-1">Conversation</div>
        <div className="cd-muted small">{who}</div>
      </div>
      <div className="cd-thread" ref={threadRef} onScroll={onScroll} aria-live="polite">
        {thread.items.map(item => (
          <ThreadItemView key={item.key} item={item} names={names} onAnswer={answer} />
        ))}
        {waiting.map((q, i) => (
          <div key={`queued-${i}`} className="cd-message" data-cy="queued">
            <span className="cd-avatar" aria-hidden="true">
              {names.name(names.me).charAt(0)}
            </span>
            <div className="d-flex flex-column gap-1 cd-min-0">
              <div className="cd-who">
                <b>{names.name(names.me)}</b>
                <span className="cd-pill none">{thread.busy ? 'Sends after the current answer' : 'Sending…'}</span>
              </div>
              <div className="cd-message-body cd-plain cd-muted">{q.text}</div>
            </div>
          </div>
        ))}
        {empty && status === 'open' && (
          <div className="cd-start-panel" data-cy="startingPoints">
            <div className="text-center">
              <h2 className="fs-4 fw-bold mb-1">Where would you like to start on this claim?</h2>
              <p className="cd-muted mb-0">
                The agent has the policy wording and the claim&apos;s {evidenceCount} evidence {evidenceCount === 1 ? 'file' : 'files'}.
              </p>
            </div>
            <div className="cd-start-grid">
              {startingPoints(claim).map(point => (
                <button
                  key={point.key}
                  type="button"
                  className={`cd-start ${point.flagged ? 'flagged' : ''}`}
                  onClick={() => start(point)}
                  data-cy={`start-${point.key}`}
                >
                  <span className="fw-semibold">{point.title}</span>
                  <span className="cd-muted small">{point.line}</span>
                </button>
              ))}
            </div>
          </div>
        )}
      </div>
      <div className="cd-conversation-footer">
        {error && (
          <Alert variant="danger" className="py-2 mb-0 d-flex align-items-center gap-2" data-cy="chatError">
            <span className="flex-grow-1">{error}</span>
            {(status === 'lost' || status === 'failed') && (
              <Button size="sm" variant="outline-danger" onClick={() => connect()}>
                Reconnect
              </Button>
            )}
          </Alert>
        )}
        <Form onSubmit={onSubmit} className="cd-composer">
          <Form.Label htmlFor="cd-message" visuallyHidden>
            Message
          </Form.Label>
          <Form.Control
            id="cd-message"
            as="textarea"
            rows={2}
            ref={inputRef}
            value={text}
            placeholder="Ask the agent about this claim"
            onChange={e => setText(e.target.value)}
            onKeyDown={onKeyDown}
            data-cy="chatInput"
          />
          <div className="d-flex flex-wrap align-items-center gap-2">
            <span className="cd-muted small flex-grow-1" data-cy="chatHint">
              {thread.busy
                ? 'The agent is answering. Your message sends after the current answer.'
                : 'The agent answers, and everyone here sees it.'}
            </span>
            <Button type="submit" variant="primary" disabled={!text.trim() || status === 'opening'} data-cy="chatSend">
              Send
            </Button>
          </div>
        </Form>
      </div>
    </section>
  );
};

export default Conversation;
