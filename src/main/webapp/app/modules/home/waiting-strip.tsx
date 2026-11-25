import React from 'react';
import { Link } from 'react-router';

import { faClock } from '@fortawesome/free-solid-svg-icons';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { IWaitingClaim } from 'app/entities/claim/claim-waiting';
import { IClaim } from 'app/shared/model/claim.model';
import { money, perilWords } from 'app/shared/util/claims-desk';

export interface IWaitingStripProps {
  waiting: readonly IWaitingClaim[];
  claims: readonly IClaim[];
}

/** What the request asks, in a sentence, and who answers it. */
const asks = (w: IWaitingClaim) => {
  if (w.kind === 'approval') {
    const who = w.requiredRole === 'adjuster' ? 'an adjuster' : 'a supervisor';
    return {
      title: `${w.claimNumber} is waiting for ${w.requiredRole === 'adjuster' ? 'adjuster' : 'supervisor'} approval`,
      line: `The agent asked ${who} to approve ${money(w.amount)}. Only ${who} can answer, in the claim's conversation.`,
    };
  }
  return {
    title: `${w.claimNumber} is waiting for an answer`,
    line: "The agent asks to write the decision draft. Allow it once or reject it in the claim's conversation.",
  };
};

/**
 * One amber card per request a claim's conversation waits on that is not this person's own approval (those are under
 * "Waiting for you"): the decision draft's write, or an approval someone else answers. The answer is given in the
 * conversation.
 */
export const WaitingStrip = ({ waiting, claims }: IWaitingStripProps) => {
  if (waiting.length === 0) {
    return null;
  }
  return (
    <section aria-label="Waiting for an answer" className="cd-waiting-list">
      {waiting.map((w, i) => {
        const claim = claims.find(c => c.id === w.claimId);
        const about = claim ? [claim.policy?.policyHolder?.name, perilWords(claim.peril)].filter(Boolean).join(' · ') : '';
        const { title, line } = asks(w);
        return (
          <div key={`${w.claimId}-${w.kind ?? 'write'}-${i}`} className="cd-card cd-waiting cd-waiting-card" data-cy="homeWaiting">
            <span className="cd-icon-tile cd-tint-amber">
              <FontAwesomeIcon icon={faClock} aria-hidden="true" />
            </span>
            <div className="cd-waiting-text">
              <div className="fw-semibold">{title}</div>
              <div className="cd-muted">
                {about && `${about}. `}
                {line}
              </div>
            </div>
            <Link to={`/claim/${w.claimId}`} className="cd-waiting-link">
              Open the conversation
            </Link>
          </div>
        );
      })}
    </section>
  );
};

export default WaitingStrip;
