/**
 * Reads a failed request's error without trusting its type. A caught value is unknown: an Axios error carries the
 * server's answer in `response`, and anything else (a network failure, a thrown string) does not.
 */
const responseOf = (error: unknown): { status?: unknown; data?: unknown } | undefined => {
  if (typeof error !== 'object' || error === null || !('response' in error)) return undefined;
  const { response } = error;
  return typeof response === 'object' && response !== null ? response : undefined;
};

/** The HTTP status of a failed request, or undefined when the error did not come from a response. */
export const httpStatus = (error: unknown): number | undefined => {
  const status = responseOf(error)?.status;
  return typeof status === 'number' ? status : undefined;
};

/** The server's plain-text explanation when it sent one, otherwise the error's own message. */
export const httpReason = (error: unknown): string => {
  const data = responseOf(error)?.data;
  if (typeof data === 'string') return data;
  return error instanceof Error ? error.message : String(error);
};
