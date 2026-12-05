import { type StreamEvent, openEventStream, parseEvents } from './event-stream';

describe('parseEvents', () => {
  it('splits complete events and keeps the unfinished rest', () => {
    const { events, rest } = parseEvents('event:message\ndata:{"text":"Hel"}\n\nevent:message\ndata:{"te');
    expect(events).toEqual([{ event: 'message', data: { text: 'Hel' } }]);
    expect(rest).toBe('event:message\ndata:{"te');
  });

  it('reads the rest once the next chunk completes it', () => {
    const { events, rest } = parseEvents('event:done\ndata:{"stopReason":"end_turn"}\n\n');
    expect(events).toEqual([{ event: 'done', data: { stopReason: 'end_turn' } }]);
    expect(rest).toBe('');
  });

  it('names an event without a name "message", and skips one without data', () => {
    const { events } = parseEvents('data: {"a":1}\n\n:comment\n\n');
    expect(events).toEqual([{ event: 'message', data: { a: 1 } }]);
  });
});

describe('openEventStream', () => {
  const streamOf = (chunks: string[], fail?: Error) =>
    new ReadableStream<Uint8Array>({
      start(controller) {
        chunks.forEach(c => controller.enqueue(new TextEncoder().encode(c)));
        if (fail) setTimeout(() => controller.error(fail), 10);
        else controller.close();
      },
    });

  const respond = (body: ReadableStream<Uint8Array>) =>
    vi.spyOn(globalThis, 'fetch').mockResolvedValue({ ok: true, status: 200, body } as unknown as Response);

  afterEach(() => vi.restoreAllMocks());

  it('delivers events, then reports a stream that fails', async () => {
    respond(streamOf(['event:message\ndata:{"text":"Hi"}\n\n'], new Error('network down')));
    const events: StreamEvent[] = [];
    const onError = vi.fn();
    await openEventStream('api/x/events', e => events.push(e), onError, new AbortController().signal);
    await vi.waitFor(() => expect(onError).toHaveBeenCalledTimes(1));
    expect(events).toEqual([{ event: 'message', data: { text: 'Hi' } }]);
    expect(onError.mock.calls[0][0].message).toBe('network down');
  });

  it('reports a stream that ends unexpectedly', async () => {
    respond(streamOf([]));
    const onError = vi.fn();
    await openEventStream('api/x/events', () => undefined, onError, new AbortController().signal);
    await vi.waitFor(() => expect(onError).toHaveBeenCalledWith(new Error('The stream ended')));
  });

  it('stays quiet when the stream is aborted on purpose', async () => {
    const controller = new AbortController();
    respond(streamOf([], new DOMException('aborted', 'AbortError')));
    controller.abort();
    const onError = vi.fn();
    await openEventStream('api/x/events', () => undefined, onError, controller.signal);
    await new Promise(r => setTimeout(r, 20));
    expect(onError).not.toHaveBeenCalled();
  });

  it('rejects when the stream does not open', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue({ ok: false, status: 403, body: null } as unknown as Response);
    await expect(openEventStream('api/x/events', () => undefined, vi.fn(), new AbortController().signal)).rejects.toThrow('403');
  });
});
