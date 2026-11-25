import { useEffect } from 'react';

import { useAppDispatch } from 'app/config/store';
import { meEvent, resetNeedsYou } from 'app/shared/reducers/needs-you';

import { openEventStream } from './event-stream';

const RETRY_MS = 10_000;

/**
 * Reads the person's own event stream (GET /api/me/events) while `enabled`: the requests they may answer, replayed on
 * connect, then each new one and each one settled. Keeps them in the `needsYou` state for the bell and the home page.
 * Reconnects after a pause if the stream fails or ends.
 */
export const useMeEvents = (enabled: boolean) => {
  const dispatch = useAppDispatch();
  useEffect(() => {
    dispatch(resetNeedsYou());
    if (!enabled) {
      return undefined;
    }
    const controller = new AbortController();
    let timer: ReturnType<typeof setTimeout> | undefined;
    const retry = () => {
      if (!controller.signal.aborted) timer = setTimeout(connect, RETRY_MS);
    };
    const connect = async () => {
      dispatch(resetNeedsYou());
      try {
        await openEventStream('api/me/events', e => dispatch(meEvent(e)), retry, controller.signal);
      } catch {
        retry();
      }
    };
    connect();
    return () => {
      controller.abort();
      clearTimeout(timer);
    };
  }, [enabled]);
};

export default useMeEvents;
