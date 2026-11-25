import React from 'react';
import { Link } from 'react-router';

import { faShieldHalved } from '@fortawesome/free-solid-svg-icons';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';
import dayjs from 'dayjs';

import { IClaim } from 'app/shared/model/claim.model';
import { type NeedsYou } from 'app/shared/reducers/needs-you';
import { capitalise, countWords, money, perilWords, personName } from 'app/shared/util/claims-desk';

/** "One approval is waiting for you.", for the greeting. */
export const needsYouLine = (count: number) =>
  count === 1 ? 'One approval is waiting for you.' : `${capitalise(countWords(count))} approvals are waiting for you.`;

/** "Approve $37,500 for CLM-2026-0005", from the amount and the claim, or the server's title. */
export const needsYouTitle = (item: NeedsYou) =>
  item.amount
    ? `Approve ${money(item.amount)} for ${item.claimNumber}`
    : (item.title ?? `A request on ${item.claimNumber}`).replace(/\?$/, '');

/**
 * One card per request this person may answer, from their own event stream: what it asks, the claim it is about, and
 * the conversation it was asked in. The answer is given there, and the claims service checks it.
 */
export const WaitingForYou = ({ items, claims }: { items: readonly NeedsYou[]; claims: readonly IClaim[] }) => {
  if (items.length === 0) {
    return null;
  }
  return (
    <section id="waiting" aria-labelledby="home-waiting-title" className="cd-home-needs">
      <h2 id="home-waiting-title" className="cd-home-claims-title">
        Waiting for you
      </h2>
      {items.map(item => {
        const claim = claims.find(c => c.id === item.claimId);
        const about = claim ? [claim.policy?.policyHolder?.name, perilWords(claim.peril)].filter(Boolean).join(' · ') : '';
        const adjuster = claim?.assignedAdjuster?.login;
        const where = adjuster ? `in ${personName(adjuster)}'s conversation` : "in the claim's conversation";
        const when = item.at ? ` at ${dayjs(item.at).format('HH:mm')}` : '';
        return (
          <div key={item.requestId} className="cd-card cd-waiting cd-needs-card" data-cy="homeNeedsYou">
            <span className="cd-icon-tile cd-tint-amber cd-needs-icon">
              <FontAwesomeIcon icon={faShieldHalved} aria-hidden="true" />
            </span>
            <div className="cd-waiting-text">
              <div className="fw-bold fs-5">{needsYouTitle(item)}</div>
              {about && <div>{about}</div>}
              <div className="cd-muted small">
                Asked by the agent {where}
                {when}. Your answer goes to the claims service, which checks your role and the amount.
              </div>
            </div>
            <Link to={`/claim/${item.claimId}`} className="btn btn-primary" data-cy="homeNeedsYouOpen">
              Open the conversation
            </Link>
          </div>
        );
      })}
    </section>
  );
};

export default WaitingForYou;
