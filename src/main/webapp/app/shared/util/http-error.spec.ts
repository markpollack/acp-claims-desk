import { AxiosError, AxiosHeaders } from 'axios';

import { httpReason, httpStatus } from './http-error';

const responseError = (status: number, data: unknown) =>
  new AxiosError('Request failed', 'ERR_BAD_RESPONSE', undefined, undefined, {
    status,
    statusText: '',
    headers: {},
    config: { headers: new AxiosHeaders() },
    data,
  });

describe('httpStatus', () => {
  it('reads the status of a failed response', () => {
    expect(httpStatus(responseError(403, ''))).toBe(403);
  });

  it('reads the same shape from a plain object', () => {
    expect(httpStatus({ response: { status: 404 } })).toBe(404);
    expect(httpStatus({ response: { status: '404' } })).toBeUndefined();
  });

  it('is undefined for an error without a response', () => {
    expect(httpStatus(new AxiosError('Network Error'))).toBeUndefined();
    expect(httpStatus(new Error('boom'))).toBeUndefined();
    expect(httpStatus('boom')).toBeUndefined();
    expect(httpStatus(null)).toBeUndefined();
    expect(httpStatus({ response: null })).toBeUndefined();
  });
});

describe('httpReason', () => {
  it("prefers the server's plain-text explanation", () => {
    expect(httpReason(responseError(400, 'Amount exceeds the peril limit'))).toBe('Amount exceeds the peril limit');
  });

  it("falls back to the error's message when the body is not text", () => {
    expect(httpReason(responseError(500, { detail: 'x' }))).toBe('Request failed');
    expect(httpReason(new Error('boom'))).toBe('boom');
  });

  it('describes a thrown non-error value', () => {
    expect(httpReason('boom')).toBe('boom');
  });
});
