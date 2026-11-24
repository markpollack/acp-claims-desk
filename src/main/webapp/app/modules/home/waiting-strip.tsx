import React from 'react';
import { Link } from 'react-router';

import { faClock } from '@fortawesome/free-solid-svg-icons';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { IWaitingClaim } from 'app/entities/claim/claim-waiting';
import { IClaim } from 'app/shared/model/claim.model';
import { perilWords } from 'app/shared/util/claims-desk';

export interface IWaitingStripProps {
  waiting: readonly IWaitingClaim[];
  claims: readonly IClaim[];
}

/**
 * One amber card per claim whose conversation has a permission request no one has answered. The server makes only the
 * decision draft's write a pending request, so that is what each card says; the answer is given in the conversation.
 */
export const WaitingStrip = ({ waiting, claims }: IWaitingStripProps) => {
  if (waiting.length === 0) {
    return null;
  }
  return (
    <section aria-label="Waiting for an answer" className="cd-waiting-list">
      {waiting.map(w => {
        const claim = claims.find(c => c.id === w.claimId);
        const about = claim ? [claim.policy?.policyHolder?.name, perilWords(claim.peril)].filter(Boolean).join(' · ') : '';
        return (
          <div key={w.claimId} className="cd-card cd-waiting cd-waiting-card" data-cy="homeWaiting">
            <span className="cd-icon-tile cd-tint-amber">
              <FontAwesomeIcon icon={faClock} aria-hidden="true" />
            </span>
            <div className="cd-waiting-text">
              <div className="fw-semibold">{w.claimNumber} is waiting for an answer</div>
              <div className="cd-muted">
                {about && `${about}. `}
                The agent asks to write the decision draft. Allow it once or reject it in the claim&apos;s conversation.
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
