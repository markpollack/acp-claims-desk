import React, { useState } from 'react';
import { Alert, Button } from 'react-bootstrap';
import ReactMarkdown from 'react-markdown';

import { faCheck } from '@fortawesome/free-solid-svg-icons';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { type IClaimNote } from 'app/shared/model/claim-note.model';

import { clock, initial, money } from './claim-words';
import { type PermissionRequest, type Segment, type ThreadItem, type ToolCall, describeTools, mentionParts, toolNames } from './thread';

/** How the thread names people: their first name when the page knows it, and their role on the claim. */
export interface Names {
  name: (login: string) => string;
  supervisor: (login: string) => boolean;
  me: string;
  /** The supervisors on the claim, when the page knows them, so a request for one can say who was told. */
  supervisors?: string[];
}

/** "a supervisor", "an adjuster": who may answer an approval request. */
export const roleWords = (role?: string | null): string => {
  if (role === 'supervisor') return 'a supervisor';
  if (role === 'adjuster') return 'an adjuster';
  return 'a person';
};

/** "Approve $37,500 for CLM-2026-0005?", from the amount and the claim, or the server's title. */
export const approvalQuestion = (request: PermissionRequest, claimNumber?: string): string =>
  request.amount && claimNumber ? `Approve ${money(request.amount)} for ${claimNumber}?` : (request.title ?? 'Approve the amount?');

/** The approval line: what the agent asked, of whom, and when. The request itself is docked above the input box. */
export const ApprovalAsked = ({ request, at }: { request: PermissionRequest; at: string }) => {
  let what = `The agent asked ${roleWords(request.requiredRole)} to approve ${money(request.amount)}`;
  if (request.status === 'expired') what += ' · nobody answered in time';
  if (request.status === 'cancelled') what += ' · the turn was stopped before anyone answered';
  if (request.status === 'refused') what = `The agent asked to approve ${money(request.amount)}; the server refused the request`;
  return (
    <div className="cd-event" role="status" data-cy="approvalAsked">
      {what} · {clock(at)}
    </div>
  );
};

/**
 * A person's answer to the approval, as the claims service recorded it. The service checked the person's role and the
 * amount before it recorded anything; the agent heard the outcome afterwards.
 */
export const ApprovalDecided = ({ request, names, claimNumber }: { request: PermissionRequest; names: Names; claimNumber?: string }) => {
  const who = names.name(request.by ?? '');
  const when = request.settledAt ? ` · ${clock(request.settledAt)}` : '';
  if (request.status === 'allowed') {
    return (
      <div className="cd-decided ok" role="status" data-cy="approvalDecided">
        <div className="d-flex flex-wrap align-items-center gap-2">
          <FontAwesomeIcon icon={faCheck} className="text-success" aria-hidden="true" />
          <span className="fw-bold flex-grow-1">
            Approved {money(request.amount)}
            {claimNumber ? ` for ${claimNumber}` : ''}
          </span>
          <span className="cd-pill ok">
            {who}
            {when}
          </span>
        </div>
        <div className="small">
          Recorded by the claims service under {who}&apos;s login, after it checked the role and that the amount is within the payable
          maximum. The agent was told afterwards.
        </div>
      </div>
    );
  }
  return (
    <div className="cd-decided no" role="status" data-cy="approvalDecided">
      <div className="d-flex flex-wrap align-items-center gap-2">
        <span className="fw-bold flex-grow-1">Declined for now</span>
        <span className="cd-pill no">
          {who}
          {when}
        </span>
      </div>
      <div className="small">Nothing was recorded; the claim stays in review. Say why in the conversation.</div>
    </div>
  );
};

const AgentAvatar = () => (
  <span className="cd-avatar agent" aria-hidden="true">
    <FontAwesomeIcon icon="robot" />
  </span>
);

/** The agent's text, as Markdown: lists, bold and clause numbers read properly. No raw HTML is rendered. */
export const AgentText = ({ text }: { text: string }) => (
  <div className="cd-message-body" data-cy="agentText">
    <ReactMarkdown skipHtml>{text}</ReactMarkdown>
  </div>
);

/** One folded line for a group of tool calls, with a button to show what they touched. */
export const ToolRow = ({ calls }: { calls: ToolCall[] }) => {
  const [open, setOpen] = useState(false);
  let icon: 'eye' | 'pen' | 'search' | 'wrench' = 'wrench';
  if (calls.some(c => c.kind === 'edit' || c.kind === 'delete' || c.kind === 'move')) icon = 'pen';
  else if (calls.every(c => c.kind === 'read')) icon = 'eye';
  else if (calls.every(c => c.kind === 'search' || c.kind === 'fetch')) icon = 'search';
  return (
    <div className="d-flex flex-column gap-1">
      <button type="button" className="cd-tool" onClick={() => setOpen(!open)} aria-expanded={open} data-cy="toolRow">
        <FontAwesomeIcon icon={icon} aria-hidden="true" />
        <span>{describeTools(calls)}</span>
        <span className="cd-muted">{open ? 'Hide' : 'Show files'}</span>
      </button>
      {open && <div className="cd-muted cd-tool-list">{toolNames(calls).join(' · ')}</div>}
    </div>
  );
};

/** What the request asks, in words, and what it would write. */
export const describePermission = (request: PermissionRequest): { action: string; what: string } => {
  const title = request.title ?? '';
  if (/decision-draft\.md/.test(title)) {
    return { action: 'Write the decision draft', what: "decision-draft.md, in this claim's folder. Nothing else may be written." };
  }
  return { action: title || 'A write to the claim folder', what: '' };
};

/** The request's state in words, with who answered it and when. */
export const permissionOutcome = (request: PermissionRequest, name: (login: string) => string): { label: string; tone: string } => {
  const when = request.settledAt ? ` · ${clock(request.settledAt)}` : '';
  switch (request.status) {
    case 'pending':
      return { label: 'Waiting for an answer', tone: 'wait' };
    case 'allowed':
      return { label: `Allowed once by ${name(request.by ?? '')}${when}`, tone: 'ok' };
    case 'rejected':
      return { label: `Rejected by ${name(request.by ?? '')}${when}`, tone: 'no' };
    case 'expired':
      return { label: 'Expired: nobody answered in time', tone: 'none' };
    case 'cancelled':
      return { label: 'Cancelled: the turn was stopped', tone: 'none' };
    case 'refused':
      return { label: 'Refused by the server', tone: 'no' };
    default:
      return { label: request.status, tone: 'none' };
  }
};

export const PermissionCard = ({
  request,
  names,
  onAnswer,
}: {
  request: PermissionRequest;
  names: Names;
  onAnswer: (request: PermissionRequest, allow: boolean) => void;
}) => {
  const { action, what } = describePermission(request);
  const outcome = permissionOutcome(request, names.name);
  return (
    <div className="cd-card cd-permission" role="group" aria-label="Permission request" data-cy="permission">
      <div className="d-flex flex-wrap align-items-center gap-2">
        <FontAwesomeIcon icon="shield-halved" className={request.status === 'allowed' ? 'text-success' : 'cd-muted'} aria-hidden="true" />
        <span className="cd-section-title">Permission</span>
        <span className="fw-semibold flex-grow-1">{action}</span>
        <span className={`cd-pill ${outcome.tone}`} data-cy="permissionOutcome">
          {outcome.label}
        </span>
      </div>
      {what && <div className="cd-muted small">{what}</div>}
      {request.status === 'refused' && (
        <div className="small">
          The server refused this request: the agent may read the claim&apos;s files and write only the decision draft, in this claim&apos;s
          folder.
        </div>
      )}
      {request.status === 'pending' && (
        <div className="d-flex gap-2">
          <Button size="sm" variant="primary" onClick={() => onAnswer(request, true)} data-cy="permissionAllow">
            Allow once
          </Button>
          <Button size="sm" variant="outline-secondary" onClick={() => onAnswer(request, false)} data-cy="permissionReject">
            Reject
          </Button>
        </div>
      )}
    </div>
  );
};

const SegmentView = ({
  segment,
  names,
  onAnswer,
}: {
  segment: Segment;
  names: Names;
  onAnswer: (request: PermissionRequest, allow: boolean) => void;
}) => {
  switch (segment.type) {
    case 'text':
      return <AgentText text={segment.text} />;
    case 'tools':
      return <ToolRow calls={segment.calls} />;
    case 'permission':
      return <PermissionCard request={segment.request} names={names} onAnswer={onAnswer} />;
    default:
      return null;
  }
};

/** The line of a draft that says what it recommends, or its first line of prose. */
export const draftSummary = (body: string): string => {
  const lines = body
    .split('\n')
    .map(line =>
      line
        .replace(/^[#>*\-\s]+/, '')
        .replace(/[*_`]/g, '')
        .trim(),
    )
    .filter(Boolean);
  const line = lines.find(l => /recommend/i.test(l)) ?? lines.find(l => !/^draft decision/i.test(l)) ?? lines[0] ?? '';
  return line.length > 180 ? `${line.slice(0, 177)}…` : line;
};

/** The decision draft, when it joined the claim: a recommendation, not a decision. */
export const DraftResult = ({ note }: { note: IClaimNote }) => {
  const [open, setOpen] = useState(false);
  return (
    <div className="cd-result d-flex flex-column gap-2" data-cy="draftResult">
      <div className="d-flex align-items-center gap-2 fw-semibold">
        <FontAwesomeIcon icon="file-lines" className="text-primary" aria-hidden="true" />
        Decision draft added to the claim
        <span className="cd-muted fw-normal small ms-auto">{note.createdAt ? clock(note.createdAt as any) : ''}</span>
      </div>
      <div>{draftSummary(note.body ?? '')}</div>
      <div className="cd-muted small">A recommendation for the file. A person decides. {note.author && `(${note.author})`}</div>
      <div>
        <Button variant="link" className="p-0 fw-semibold text-decoration-none" onClick={() => setOpen(!open)} aria-expanded={open}>
          {open ? 'Hide the draft' : 'Read the draft'}
        </Button>
      </div>
      {open && <AgentText text={note.body ?? ''} />}
    </div>
  );
};

const NoteView = ({ note }: { note: IClaimNote }) => {
  if (note.kind === 'AGENT_SUMMARY') return <DraftResult note={note} />;
  if (note.kind === 'DECISION') {
    return (
      <div className="cd-event" role="status" data-cy="timelineNote">
        {note.body} Recorded by {note.author} · {clock(note.createdAt as any)}
      </div>
    );
  }
  return (
    <div className="cd-card cd-permission" data-cy="timelineNote">
      <div className="small cd-muted">
        {note.kind === 'INFO_REQUEST' ? 'Information requested' : 'Note'} · {note.author} · {clock(note.createdAt as any)}
      </div>
      <div className="cd-plain">{note.body}</div>
    </div>
  );
};

/** One item of the thread. */
export const ThreadItemView = ({
  item,
  names,
  onAnswer,
  claimNumber,
}: {
  item: ThreadItem;
  names: Names;
  onAnswer: (request: PermissionRequest, allow: boolean) => void;
  claimNumber?: string;
}) => {
  switch (item.type) {
    case 'said': {
      const name = names.name(item.login);
      return (
        <div className="cd-message" data-cy="said">
          <span className={`cd-avatar ${names.supervisor(item.login) ? 'supervisor' : ''}`} aria-hidden="true">
            {initial(name)}
          </span>
          <div className="d-flex flex-column gap-1 cd-min-0">
            <div className="cd-who">
              <b>{name}</b>
              <span className="cd-muted small">{clock(item.at)}</span>
              {!item.toAgent && (
                <span className="cd-pill none cd-pill-small" data-cy="toPeople">
                  To people only
                </span>
              )}
            </div>
            <div className="cd-message-body cd-plain">
              {mentionParts(item.text).map((part, i) =>
                part.mention ? (
                  <span key={i} className="cd-mention" data-cy="mention">
                    {part.text}
                  </span>
                ) : (
                  <React.Fragment key={i}>{part.text}</React.Fragment>
                ),
              )}
            </div>
          </div>
        </div>
      );
    }
    case 'agent': {
      const empty = item.segments.length === 0;
      return (
        <div className="cd-message" data-cy="agentAnswer">
          <AgentAvatar />
          <div className="d-flex flex-column gap-2 cd-min-0 flex-grow-1">
            <div className="cd-who">
              <b>Agent</b>
              <span className="cd-agent-badge">AGENT</span>
              <span className="cd-muted small">{clock(item.at)}</span>
            </div>
            {item.segments.map((segment, i) => (
              <SegmentView key={i} segment={segment} names={names} onAnswer={onAnswer} />
            ))}
            {!item.done && !item.waiting && (
              <div className="cd-muted" aria-label="The agent is answering" data-cy="agentWorking">
                …
              </div>
            )}
            {item.done && empty && !item.failure && !item.stopped && <div className="cd-muted small">No answer.</div>}
            {item.stopped && (
              <div className="cd-muted small" data-cy="agentStopped">
                Stopped.
              </div>
            )}
            {!item.done && item.waiting && empty && <div className="cd-muted small">Waiting for the approval.</div>}
            {item.failure && (
              <Alert variant="danger" className="py-2 mb-0 small">
                The agent could not finish: {item.failure}. Send the message again.
              </Alert>
            )}
          </div>
        </div>
      );
    }
    case 'note':
      return <NoteView note={item.note} />;
    case 'approval':
      return <ApprovalAsked request={item.request} at={item.at} />;
    case 'decided':
      return <ApprovalDecided request={item.request} names={names} claimNumber={claimNumber} />;
    case 'presence':
      return (
        <div className="cd-event" data-cy="presence">
          {item.login === names.me ? 'You' : names.name(item.login)} {item.joined ? 'joined' : 'left'} · {clock(item.at)}
        </div>
      );
    default:
      return null;
  }
};
