import { type PayloadAction, createSlice } from '@reduxjs/toolkit';

import { type StreamEvent } from 'app/shared/util/event-stream';

/** A request this person may answer, from their own event stream (GET /api/me/events, `needs-you`). */
export interface NeedsYou {
  at: string;
  claimId: number;
  claimNumber: string;
  requestId: string;
  title: string | null;
  amount: string | null;
}

export interface NeedsYouState {
  items: NeedsYou[];
}

/** Applies one event of the person's stream: a request they may answer joins the list; a settled one leaves it. */
export const applyMeEvent = (items: readonly NeedsYou[], event: StreamEvent): NeedsYou[] => {
  if (event.event === 'needs-you' && event.data?.requestId) {
    return [...items.filter(i => i.requestId !== event.data.requestId), event.data as NeedsYou];
  }
  if (event.event === 'settled' && event.data?.requestId) {
    return items.filter(i => i.requestId !== event.data.requestId);
  }
  return [...items];
};

const initialState: NeedsYouState = { items: [] };

/** What needs this person, for the bell and the home page. The stream replays it on connect, so a connect resets it. */
export const NeedsYouSlice = createSlice({
  name: 'needsYou',
  initialState,
  reducers: {
    reset() {
      return initialState;
    },
    meEvent(state, action: PayloadAction<StreamEvent>) {
      state.items = applyMeEvent(state.items, action.payload);
    },
  },
});

export const { reset: resetNeedsYou, meEvent } = NeedsYouSlice.actions;

export default NeedsYouSlice.reducer;
