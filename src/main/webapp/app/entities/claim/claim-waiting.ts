import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';

/** A claim whose conversation has a permission request no one has answered yet (GET /api/claims/waiting). */
export interface IWaitingClaim {
  claimId: number;
  claimNumber: string;
}

export const getWaitingClaims = async () => (await axios.get<IWaitingClaim[]>(`api/claims/waiting?cacheBuster=${Date.now()}`)).data;

/**
 * The claims waiting for an answer that this person may see; empty for people who reach no claims, or when the server
 * cannot say. Read only: the answer is given in the claim's conversation.
 */
export const useWaitingClaims = (enabled: boolean) => {
  const [waiting, setWaiting] = useState<IWaitingClaim[]>([]);

  const refresh = useCallback(() => {
    if (!enabled) {
      setWaiting([]);
      return;
    }
    getWaitingClaims().then(
      found => setWaiting(Array.isArray(found) ? found : []),
      () => setWaiting([]),
    );
  }, [enabled]);

  useEffect(() => {
    refresh();
  }, [refresh]);

  return { waiting, refresh };
};
