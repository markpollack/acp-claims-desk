import dayjs from 'dayjs';

import { type IClaimNote } from 'app/shared/model/claim-note.model';
import { type StreamEvent } from 'app/shared/util/event-stream';

/** A permission request from the agent, and what became of it. */
export interface PermissionRequest {
  id: string | null;
  title: string | null;
  content: string | null;
  /** `cancelled`: the turn that asked was stopped before anyone answered. */
  status: 'pending' | 'allowed' | 'rejected' | 'expired' | 'refused' | 'cancelled';
  by: string | null;
  /** A write to the claim folder, or an approval of an amount (step 9). Absent on older events: a write. */
  kind?: 'write' | 'approval';
  /** The amount to approve, as the server sent it ("37500"); approvals only. */
  amount?: string | null;
  /** The role that may answer: a supervisor above the adjuster's limit, else an adjuster. Null: anyone here. */
  requiredRole?: 'supervisor' | 'adjuster' | null;
  /** When it was asked, and when it was settled: the server's times. */
  at?: string;
  settledAt?: string;
}

/** Applies one `permission` event to the requests: a new request, or what became of one. */
export const applyPermission = (requests: PermissionRequest[], event: PermissionRequest): PermissionRequest[] => {
  if (event.status === 'pending' || event.status === 'refused') {
    return [...requests, event];
  }
  return requests.map(r => (r.id === event.id ? { ...r, status: event.status, by: event.by, settledAt: event.at } : r));
};

/** One tool call, as its latest update describes it. */
export interface ToolCall {
  id: string;
  title: string;
  kind: string;
  status: string;
}

/** A part of the agent's answer, in the order it arrived. */
export type Segment =
  { type: 'text'; text: string } | { type: 'tools'; calls: ToolCall[] } | { type: 'permission'; request: PermissionRequest };

/** One item of the conversation's thread. */
export type ThreadItem =
  | { type: 'said'; key: string; at: string; login: string; text: string; toAgent: boolean }
  | {
      type: 'agent';
      key: string;
      at: string;
      segments: Segment[];
      done: boolean;
      failure: string | null;
      /** The agent's turn is waiting for a person to answer its approval request. */
      waiting?: boolean;
      /** Someone stopped the turn: it ended with stop reason `cancelled`. */
      stopped?: boolean;
    }
  /** The agent asked for an approval: a line at the time it asked. Its request settles in place. */
  | { type: 'approval'; key: string; at: string; request: PermissionRequest; askedIn: string | null }
  /** A person answered the approval: a card at the time it was recorded. */
  | { type: 'decided'; key: string; at: string; request: PermissionRequest }
  | { type: 'note'; key: string; at: string; note: IClaimNote }
  | { type: 'presence'; key: string; at: string; login: string; joined: boolean };

export interface Person {
  login: string;
  role: string;
}

export interface Thread {
  items: ThreadItem[];
  /** The agent is answering: its turn may be stopped. */
  busy: boolean;
  /** Who has the conversation open now, as the server last said. */
  here: Person[];
  /** The agent is waiting for an approval it asked for. */
  awaitingApproval: boolean;
}

type Agent = Extract<ThreadItem, { type: 'agent' }>;

const withTool = (calls: ToolCall[], event: any): ToolCall[] => {
  const known = calls.find(c => c.id === event.id);
  if (!known) {
    return [...calls, { id: event.id, title: event.title ?? '', kind: event.kind ?? '', status: event.status ?? '' }];
  }
  return calls.map(c =>
    c.id === event.id ? { ...c, title: event.title || c.title, kind: event.kind || c.kind, status: event.status || c.status } : c,
  );
};

/** The `@agent` mention, as a word, in any case: the server's rule for a message to the agent. */
const MENTION = /(^|[^\w@])@agent\b/i;

/** The mention decides: a message goes to the agent if and only if its text mentions `@agent`. */
export const mentionsAgent = (text: string): boolean => MENTION.test(text);

/** The text with "@agent " put at its start, unless it already mentions the agent. */
export const withMention = (text: string): string => (mentionsAgent(text) ? text : `@agent ${text.replace(/^\s+/, '')}`);

/** A message's text in parts, the `@agent` mentions apart, so they can be shown highlighted. */
export const mentionParts = (text: string): { text: string; mention: boolean }[] =>
  text
    .split(/((?<![\w@])@agent\b)/i)
    .filter(part => part !== '')
    .map(part => ({ text: part, mention: /^@agent$/i.test(part) }));

/** An approval request, rather than a write to the claim folder. */
export const isApproval = (request: { kind?: string }) => request.kind === 'approval';

/**
 * Builds the conversation's one thread from the stream's events and the claim's timeline notes, in time order. A
 * person's message to the agent starts the agent's answer; its text, tool calls and write requests join that answer in
 * the order they arrived. A message to the people only starts nothing. An approval request is its own line at the time
 * it was asked; when a person answers it, a card follows at the time it was recorded, and what the agent says next is
 * a new answer after it. Notes appear at their own time, so the decision draft follows the answer that wrote it. Every
 * time is the server's.
 */
export const buildThread = (events: StreamEvent[], notes: IClaimNote[] = []): Thread => {
  const items: ThreadItem[] = [];
  let here: Person[] = [];
  let agent: Agent | null = null;
  let asker: string | null = null;
  const answer = (at: string): Agent => {
    if (agent) return agent;
    const started: Agent = { type: 'agent', key: `agent-${items.length}`, at, segments: [], done: false, failure: null };
    items.push(started);
    agent = started;
    return started;
  };
  const finish = () => {
    if (agent) agent.done = true;
    agent = null;
  };
  events.forEach((e, i) => {
    const at: string = e.data?.at ?? '';
    switch (e.event) {
      case 'said': {
        const toAgent = e.data.toAgent !== false;
        if (toAgent) finish();
        items.push({ type: 'said', key: `said-${i}`, at, login: e.data.login, text: e.data.text, toAgent });
        if (toAgent) {
          asker = e.data.login;
          answer(at);
        }
        break;
      }
      case 'message': {
        const segments = answer(at).segments;
        const last = segments.at(-1);
        if (last?.type === 'text') last.text += e.data.text;
        else segments.push({ type: 'text', text: e.data.text });
        break;
      }
      case 'tool': {
        if (!e.data.id) break;
        const segments = answer(at).segments;
        const last = segments.at(-1);
        const earlier = segments.find(s => s.type === 'tools' && s.calls.some(c => c.id === e.data.id));
        const group = earlier ?? (last?.type === 'tools' ? last : null);
        if (group?.type === 'tools') group.calls = withTool(group.calls, e.data);
        else segments.push({ type: 'tools', calls: withTool([], e.data) });
        break;
      }
      case 'permission': {
        const request = e.data as PermissionRequest;
        const asked = items.find(
          (item): item is Extract<ThreadItem, { type: 'approval' }> => item.type === 'approval' && item.request.id === request.id,
        );
        if (isApproval(request) && (request.status === 'pending' || request.status === 'refused')) {
          items.push({ type: 'approval', key: `approval-${i}`, at, request: { ...request }, askedIn: asker });
          if (request.status === 'pending' && agent) agent.waiting = true;
        } else if (asked && request.id) {
          asked.request = applyPermission([asked.request], request)[0];
          if (agent) agent.waiting = false;
          if (request.status === 'allowed' || request.status === 'rejected') {
            items.push({ type: 'decided', key: `decided-${i}`, at, request: asked.request });
            // What the agent says after the answer follows the card, as a new answer.
            finish();
          }
        } else if (request.status === 'pending' || request.status === 'refused') {
          answer(at).segments.push({ type: 'permission', request });
        } else {
          items.forEach(item => {
            if (item.type !== 'agent') return;
            item.segments.forEach(s => {
              if (s.type === 'permission' && s.request.id === request.id) {
                s.request = applyPermission([s.request], request)[0];
              }
            });
          });
        }
        break;
      }
      case 'done':
        if (e.data?.stopReason === 'cancelled') answer(at).stopped = true;
        finish();
        break;
      case 'failed': {
        const failed = answer(at);
        failed.failure = e.data.message ?? 'The agent stopped';
        failed.done = true;
        agent = null;
        break;
      }
      case 'joined':
      case 'left':
        items.push({ type: 'presence', key: `presence-${i}`, at, login: e.data.login, joined: e.event === 'joined' });
        here = e.data.here ?? here;
        break;
      default:
        break;
    }
  });
  const busy = items.some(item => item.type === 'agent' && !item.done);
  const awaitingApproval = items.some(item => item.type === 'approval' && item.request.status === 'pending');
  // An approval answered in the conversation shows as its card; its decision note would say the same thing twice.
  const approvedHere = items.some(item => item.type === 'decided' && item.request.status === 'allowed');
  notes
    .filter(note => !(approvedHere && note.kind === 'DECISION'))
    .forEach(note => items.push({ type: 'note', key: `note-${note.id}`, at: String(note.createdAt ?? ''), note }));
  const time = (item: ThreadItem) => (item.at ? dayjs(item.at).valueOf() : 0);
  const sorted = items.map((item, index) => ({ item, index })).sort((a, b) => time(a.item) - time(b.item) || a.index - b.index);
  return { items: sorted.map(s => s.item), busy, here, awaitingApproval };
};

/** The approval requests still waiting for a person, with whose turn asked for them. */
export const pendingApprovals = (thread: Thread): Extract<ThreadItem, { type: 'approval' }>[] =>
  thread.items.filter(
    (item): item is Extract<ThreadItem, { type: 'approval' }> => item.type === 'approval' && item.request.status === 'pending',
  );

/** The permission requests still waiting for a person. */
export const pendingRequests = (thread: Thread): PermissionRequest[] =>
  thread.items.flatMap(item =>
    item.type === 'agent' ? item.segments.flatMap(s => (s.type === 'permission' && s.request.status === 'pending' ? [s.request] : [])) : [],
  );

const fileName = (title: string): string => {
  const match = /([\w.-]+\.\w+)\s*$/.exec(title.replace(/`/g, ''));
  return match ? match[1] : title;
};

/** What a group of tool calls did, in words: "Read 7 files · wrote 1 file". */
export const describeTools = (calls: ToolCall[]): string => {
  const count = (kind: (k: string) => boolean) => calls.filter(c => kind(c.kind)).length;
  const files = (n: number) => `${n} ${n === 1 ? 'file' : 'files'}`;
  const read = count(k => k === 'read');
  const edit = count(k => k === 'edit' || k === 'delete' || k === 'move');
  const search = count(k => k === 'search' || k === 'fetch');
  const other = calls.length - read - edit - search;
  const parts = [
    read && `read ${files(read)}`,
    edit && `wrote ${files(edit)}`,
    search && `searched ${search === 1 ? 'once' : `${search} times`}`,
    other && `used ${other === 1 ? 'a tool' : `${other} tools`}`,
  ].filter(Boolean) as string[];
  const failed = calls.filter(c => c.status === 'failed').length;
  const text = parts.join(' · ') + (failed ? ` · ${failed} failed` : '');
  return text.charAt(0).toUpperCase() + text.slice(1);
};

/** Each call's file or title, for the unfolded tool row. */
export const toolNames = (calls: ToolCall[]): string[] => calls.map(c => fileName(c.title || c.kind || 'tool'));
