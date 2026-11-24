import React, { useEffect, useMemo } from 'react';
import { Button } from 'react-bootstrap';
import { Link } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { useAppDispatch, useAppSelector } from 'app/config/store';
import { isAdjuster, isSupervisor } from 'app/shared/util/claims-desk';

import { getEntities } from './claim.reducer';
import { useWaitingClaims } from './claim-waiting';
import ClaimsTable from './claims-table';

/**
 * The claims list: "My claims" for an adjuster, "Your team's claims" for a supervisor. The server decides which claims
 * each person gets (GET /api/claims); this page only shows them.
 */
export const Claim = () => {
  const dispatch = useAppDispatch();

  const account = useAppSelector(state => state.authentication.account);
  const claimList = useAppSelector(state => state.claim.entities);
  const loading = useAppSelector(state => state.claim.loading);

  const supervisor = isSupervisor(account);
  const onTheDesk = supervisor || isAdjuster(account);
  const { waiting, refresh } = useWaitingClaims(onTheDesk);
  const waitingIds = useMemo(() => new Set(waiting.map(w => w.claimId)), [waiting]);

  useEffect(() => {
    dispatch(getEntities({}));
  }, []);

  const handleSyncList = () => {
    dispatch(getEntities({}));
    refresh();
  };

  const title = supervisor ? "Your team's claims" : 'My claims';

  return (
    <div className="cd-claims">
      <div className="d-flex flex-wrap align-items-center gap-2 mb-3">
        <h1 id="claim-heading" data-cy="ClaimHeading" className="cd-page-title me-auto">
          {title}
        </h1>
        <Button variant="outline-secondary" onClick={handleSyncList} disabled={loading}>
          <FontAwesomeIcon icon="sync" spin={loading} /> Refresh list
        </Button>
        {supervisor && (
          <Link to="/claim/new" className="btn btn-primary jh-create-entity" id="jh-create-entity" data-cy="entityCreateButton">
            <FontAwesomeIcon icon="plus" />
            &nbsp; New claim
          </Link>
        )}
      </div>
      {claimList?.length > 0 ? (
        <ClaimsTable claims={claimList} waitingIds={waitingIds} viewerLogin={account?.login} team={supervisor} manage={supervisor} />
      ) : (
        !loading && <div className="alert alert-info">{supervisor ? 'Your team has no claims.' : 'No claims are assigned to you.'}</div>
      )}
    </div>
  );
};

export default Claim;
