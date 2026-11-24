import { configureStore } from '@reduxjs/toolkit';
import axios from 'axios';
import { vi } from 'vitest';

import { getAccount } from 'app/shared/reducers/authentication';
import sharedReducers from 'app/shared/reducers';
import { IClaim } from 'app/shared/model/claim.model';

/** A fresh store signed in as the given account (none: signed out), for the client specs. */
export const storeFor = (account?: Record<string, unknown>) => {
  const store = configureStore({ reducer: sharedReducers });
  if (account) {
    store.dispatch({ type: getAccount.fulfilled.type, payload: { data: account } });
  }
  return store;
};

/** Answers GET /api/claims and GET /api/claims/waiting as the server would for this person. */
export const serve = (claims: IClaim[], waiting: { claimId: number; claimNumber: string }[] = []) =>
  vi.spyOn(axios, 'get').mockImplementation((url: string) => {
    if (url.startsWith('api/claims/waiting')) {
      return Promise.resolve({ data: waiting });
    }
    if (url.startsWith('api/claims')) {
      return Promise.resolve({ data: claims, headers: {} });
    }
    return Promise.reject(new Error(`unexpected GET ${url}`));
  });
