import { Storage } from 'react-jhipster';

import { AUTHENTICATION_TOKEN_KEY } from 'app/shared/jhipster/constants';

/** One server-sent event: its name and its data, parsed as JSON. */
export interface StreamEvent {
  event: string;
  data: any;
}

/**
 * Splits server-sent event text into events. Returns the events complete so far and the unfinished rest, to be
 * prefixed to the next chunk.
 */
export const parseEvents = (text: string): { events: StreamEvent[]; rest: string } => {
  const blocks = text.replace(/\r\n/g, '\n').split('\n\n');
  const rest = blocks.pop() ?? '';
  const events = blocks
    .map(block => {
      let event = 'message';
      const data: string[] = [];
      block.split('\n').forEach(line => {
        if (line.startsWith('event:')) event = line.slice(6).trim();
        else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''));
      });
      return data.length ? { event, data: JSON.parse(data.join('\n')) } : null;
    })
    .filter((e): e is StreamEvent => e !== null);
  return { events, rest };
};

/**
 * Reads a server-sent event stream with fetch, so the request carries the same `Authorization: Bearer` header as the
 * rest of the app (the browser's EventSource cannot send it). Resolves once the stream is open, and rejects if it does
 * not open. Then calls `onEvent` for each event. If the stream fails or ends before `signal` aborts it, calls `onError`
 * once; an abort through `signal` is intentional and reported to neither.
 */
export const openEventStream = async (
  url: string,
  onEvent: (e: StreamEvent) => void,
  onError: (error: Error) => void,
  signal: AbortSignal,
): Promise<void> => {
  const token = Storage.local.get(AUTHENTICATION_TOKEN_KEY) || Storage.session.get(AUTHENTICATION_TOKEN_KEY);
  const response = await fetch(url, {
    headers: { Accept: 'text/event-stream', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    signal,
  });
  if (!response.ok || !response.body) {
    throw new Error(`The stream did not open: ${response.status}`);
  }
  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
  const read = async (pending: string): Promise<void> => {
    const { value, done } = await reader.read();
    if (done) {
      throw new Error('The stream ended');
    }
    const { events, rest } = parseEvents(pending + value);
    events.forEach(onEvent);
    return read(rest);
  };
  read('').catch((error: Error) => {
    if (!signal.aborted) {
      onError(error);
    }
  });
};
