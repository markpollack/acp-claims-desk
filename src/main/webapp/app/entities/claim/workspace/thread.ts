import dayjs from 'dayjs';

import { type IClaimNote } from 'app/shared/model/claim-note.model';
import { type StreamEvent } from 'app/shared/util/event-stream';

/** A permission request from the agent, and what became of it. */
export interface PermissionRequest {
  id: string | null;
  title: string | null;
  content: string | null;
  status: 'pending' | 'allowed' | 'rejected' | 'expired' | 'refused';
  by: string | null;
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
  | { type: 'said'; key: string; at: string; login: string; text: string }
  | { type: 'agent'; key: string; at: string; segments: Segment[]; done: boolean; failure: string | null }
  | { type: 'note'; key: string; at: string; note: IClaimNote }
  | { type: 'presence'; key: string; at: string; login: string; joined: boolean };

export interface Person {
  login: string;
  role: string;
}

export interface Thread {
  items: ThreadItem[];
  /** The agent is answering. */
  busy: boolean;
  /** Who has the conversation open now, as the server last said. */
  here: Person[];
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

/**
 * Builds the conversation's one thread from the stream's events and the claim's timeline notes, in time order. A
 * person's message starts the agent's answer; its text, tool calls and permission requests join that answer in the
 * order they arrived. Notes appear at their own time, so the decision draft follows the answer that wrote it. Every
 * time is the server's.
 */
export const buildThread = (events: StreamEvent[], notes: IClaimNote[] = []): Thread => {
  const items: ThreadItem[] = [];
  let here: Person[] = [];
  let agent: Agent | null = null;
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
      case 'said':
        finish();
        items.push({ type: 'said', key: `said-${i}`, at, login: e.data.login, text: e.data.text });
        answer(at);
        break;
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
        if (request.status === 'pending' || request.status === 'refused') {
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
  notes.forEach(note => items.push({ type: 'note', key: `note-${note.id}`, at: String(note.createdAt ?? ''), note }));
  const time = (item: ThreadItem) => (item.at ? dayjs(item.at).valueOf() : 0);
  const sorted = items.map((item, index) => ({ item, index })).sort((a, b) => time(a.item) - time(b.item) || a.index - b.index);
  return { items: sorted.map(s => s.item), busy, here };
};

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
