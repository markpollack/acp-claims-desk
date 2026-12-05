import React, { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { Alert, Button, Form } from 'react-bootstrap';

import axios from 'axios';

import { type IClaim } from 'app/shared/model/claim.model';
import { type IClaimNote } from 'app/shared/model/claim-note.model';
import { type StreamEvent, openEventStream } from 'app/shared/util/event-stream';
import { httpStatus } from 'app/shared/util/http-error';

import { ApprovalDock } from './approval-dock';
import { andList } from './claim-words';
import { type StartingPoint, startingPoints } from './starting-points';
import { type Person, type PermissionRequest, buildThread, isApproval, mentionsAgent, pendingApprovals, withMention } from './thread';
import { type Names, ThreadItemView } from './thread-view';

type Status = 'opening' | 'open' | 'lost' | 'failed';

/** A message this page sent that has not come back on the stream yet. */
interface Queued {
  text: string;
  toAgent: boolean;
  /** How many of this person's messages with this text the stream had when it was sent. */
  before: number;
}

const BOTTOM_SLACK = 48;

/** The server's reason for refusing a request: its plain-text body, or a problem's detail. */
export const reasonOf = (e: any): string | null => {
  const data = e?.response?.data;
  if (typeof data === 'string' && data.trim()) return data.trim();
  return data?.detail || data?.message || data?.title || null;
};

/** What the dock says when the server refuses an approval answer. The request stays pending. */
export const approvalRefusal = (e: any): string => {
  const code = e?.response?.status;
  const reason = reasonOf(e);
  if (code === 403)
    return `Refused by the claims service: ${reason ?? 'you do not hold the role this approval needs'}. The request stays open.`;
  if (code === 400) return `Not approved: ${reason ?? 'the claims service refused the amount'}. The request stays open.`;
  if (code === 409) return 'That request was already answered, or it has expired.';
  return 'The answer was not sent. Try again.';
};

/**
 * The claim's conversation: one thread, in time order, of what people said, the agent's answers with their tool
 * calls and permission requests, the claim's timeline notes, and who joined or left. The page opens the conversation
 * (or joins it) as it loads; the stream replays it so far, then each event as it happens. A message goes to the agent
 * when `@agent` is on, otherwise to the people only (the agent reads it on its next turn). While the agent answers,
 * Stop ends its turn for everyone; messages waiting behind it still go. An approval request docks
 * above the input box until someone answers it. Every answer is the person's own request to the server, which checks it.
 */
export const Conversation = ({
  claim,
  notes,
  names,
  evidenceCount,
  onNote,
  onHere,
  myRole = null,
  adjusterLimit,
  onDecided,
  onApprovals,
}: {
  claim: IClaim;
  notes: IClaimNote[];
  names: Names;
  evidenceCount: number;
  onNote: () => void;
  onHere: (here: Person[]) => void;
  /** The reader's role on the desk, to tell whether an approval request is theirs to answer. */
  myRole?: 'supervisor' | 'adjuster' | null;
  adjusterLimit?: number | null;
  /** An approval was answered: the claim's status and amounts may have changed. */
  onDecided?: () => void;
  /** The approval requests still waiting, for the claim's header. */
  onApprovals?: (pending: PermissionRequest[]) => void;
}) => {
  const base = `api/claims/${claim.id}/conversation`;
  const [events, setEvents] = useState<StreamEvent[]>([]);
  const [status, setStatus] = useState<Status>('opening');
  const [error, setError] = useState<string | null>(null);
  const [text, setText] = useState('');
  const [queued, setQueued] = useState<Queued[]>([]);
  const [stopping, setStopping] = useState(false);
  const streamRef = useRef<AbortController | null>(null);
  const threadRef = useRef<HTMLDivElement | null>(null);
  const inputRef = useRef<HTMLTextAreaElement | null>(null);
  const atBottomRef = useRef(true);
  const onNoteRef = useRef(onNote);
  onNoteRef.current = onNote;
  const onDecidedRef = useRef(onDecided);
  onDecidedRef.current = onDecided;
  const approvalIdsRef = useRef(new Set<string>());

  const thread = useMemo(() => buildThread(events, notes), [events, notes]);
  const mine = (said: string) => thread.items.filter(i => i.type === 'said' && i.login === names.me && i.text === said).length;
  const waiting = queued.filter(q => mine(q.text) <= q.before);
  const empty = !thread.items.some(i => i.type === 'said') && waiting.length === 0;
  const docked = pendingApprovals(thread);
  // The mention decides, as on the server: with "@agent" in the text the agent answers; without, it is for the people.
  const toAgent = mentionsAgent(text);

  const hereKey = thread.here.map(p => `${p.login}:${p.role}`).join(',');
  useEffect(() => {
    onHere(thread.here);
  }, [hereKey]);

  const dockedKey = docked.map(d => d.request.id).join(',');
  useEffect(() => {
    onApprovals?.(docked.map(d => d.request));
  }, [dockedKey]);

  useEffect(() => {
    if (waiting.length !== queued.length) setQueued(waiting);
  }, [thread]);

  useEffect(() => {
    if (!thread.busy) setStopping(false);
  }, [thread.busy]);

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
          if (e.event === 'permission' && e.data?.id) {
            if (isApproval(e.data)) approvalIdsRef.current.add(e.data.id);
            if (approvalIdsRef.current.has(e.data.id) && (e.data.status === 'allowed' || e.data.status === 'rejected')) {
              onDecidedRef.current?.();
            }
          }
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
        httpStatus(e) === 403 ? "You can't open this claim's conversation." : 'The conversation did not open. Try again in a moment.',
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
      setQueued(prev => [...prev, { text: message, toAgent: mentionsAgent(message), before }]);
      setText('');
      atBottomRef.current = true;
    } catch (e) {
      const code = httpStatus(e);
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

  /** Stops the agent's running turn; it ends on the stream as stopped. Messages waiting behind it still go. */
  const stop = async () => {
    setError(null);
    setStopping(true);
    try {
      await axios.post(`${base}/cancel`);
    } catch (e) {
      setStopping(false);
      const code = httpStatus(e);
      if (code === 404) setError('The conversation has closed. Reconnect, then try again.');
      else if (code === 403) setError("You can't stop the agent on this claim.");
      else setError('The agent was not stopped. Try again.');
    }
  };

  const answer = async (request: PermissionRequest, allow: boolean) => {
    setError(null);
    try {
      await axios.post(`${base}/permissions/${request.id}`, { allow });
    } catch (e) {
      const code = httpStatus(e);
      if (code === 409) setError('That request was already answered, or it has expired.');
      else if (code === 403) setError("You can't answer requests on this claim.");
      else setError('The answer was not sent. Try again.');
    }
  };

  /** Answers an approval; resolves to the server's reason when it refuses, and the request stays docked. */
  const answerApproval = async (request: PermissionRequest, allow: boolean): Promise<string | null> => {
    try {
      await axios.post(`${base}/permissions/${request.id}`, { allow });
      onDecidedRef.current?.();
      return null;
    } catch (e) {
      return approvalRefusal(e);
    }
  };

  const start = (point: StartingPoint) => {
    setText(withMention(point.message));
    inputRef.current?.focus();
  };

  const present = thread.here.map(p => names.name(p.login));
  const who = present.length ? `${andList(present)}, with the agent` : 'With the agent';
  let hint: string;
  if (!toAgent) {
    hint = 'No @agent: this goes to the people on this claim; the agent reads it on its next turn.';
  } else if (stopping) {
    hint = 'Stopping the agent. Your message sends once it has stopped.';
  } else if (thread.awaitingApproval) {
    hint = 'The agent is waiting for an approval. Your message sends after it, and everyone here sees the answer.';
  } else if (thread.busy) {
    hint = 'The agent is answering. Your message sends after the current answer.';
  } else {
    hint = 'The agent answers this, and everyone here sees it.';
  }
  const placeholder = 'Start with @agent to ask the agent';

  /** The `@agent` chip: puts the mention at the start of the message. */
  const mention = () => {
    setText(withMention(text));
    inputRef.current?.focus();
  };

  return (
    <section className="cd-card cd-conversation" aria-label="Conversation" data-cy="claimChat">
      <div className="cd-conversation-header">
        <div className="fw-bold fs-5 flex-grow-1">Conversation</div>
        <div className="cd-muted small">{who}</div>
      </div>
      <div className="cd-thread" ref={threadRef} onScroll={onScroll} aria-live="polite">
        {thread.items.map(item => (
          <ThreadItemView key={item.key} item={item} names={names} onAnswer={answer} claimNumber={claim.claimNumber} />
        ))}
        {waiting.map((q, i) => (
          <div key={`queued-${i}`} className="cd-message" data-cy="queued">
            <span className="cd-avatar" aria-hidden="true">
              {names.name(names.me).charAt(0)}
            </span>
            <div className="d-flex flex-column gap-1 cd-min-0">
              <div className="cd-who">
                <b>{names.name(names.me)}</b>
                <span className="cd-pill none">{q.toAgent && thread.busy ? 'Sends after the current answer' : 'Sending…'}</span>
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
        {docked.map(d => (
          <ApprovalDock
            key={d.request.id ?? d.key}
            request={d.request}
            askedIn={d.askedIn}
            names={names}
            myRole={myRole}
            claimNumber={claim.claimNumber}
            adjusterLimit={adjusterLimit}
            onAnswer={answerApproval}
          />
        ))}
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
            placeholder={placeholder}
            onChange={e => setText(e.target.value)}
            onKeyDown={onKeyDown}
            data-cy="chatInput"
          />
          <div className="d-flex flex-wrap align-items-center gap-2">
            <button
              type="button"
              className={`cd-chip ${toAgent ? 'on' : ''}`}
              onClick={mention}
              title="Ask the agent: puts @agent at the start of the message"
              data-cy="agentToggle"
            >
              @agent
            </button>
            <span className="cd-muted small flex-grow-1" data-cy="chatHint">
              {hint}
            </span>
            {thread.busy && (
              <Button
                type="button"
                variant="outline-danger"
                onClick={stop}
                disabled={stopping}
                title="Stop the agent's answer"
                data-cy="chatStop"
              >
                {stopping ? 'Stopping…' : 'Stop'}
              </Button>
            )}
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
