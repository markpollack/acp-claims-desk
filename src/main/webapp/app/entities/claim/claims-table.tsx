import React from 'react';
import { Button, Table } from 'react-bootstrap';
import { Link } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { IClaim } from 'app/shared/model/claim.model';
import { dayDate, money, perilWords, personName, statusPill, statusWords, waitingOn } from 'app/shared/util/claims-desk';

import { type IWaitingClaim, waitingFor } from './claim-waiting';

export interface IClaimsTableProps {
  claims: readonly IClaim[];
  /** The requests the claims' conversations wait on (GET /api/claims/waiting). */
  waiting: readonly IWaitingClaim[];
  /** The viewer's login, so their own claims wait on "You". */
  viewerLogin?: string;
  /** A supervisor's view: an Adjuster column. */
  team?: boolean;
  /** Show the generated edit and delete buttons (supervisors only). */
  manage?: boolean;
}

/** Newest reported first. */
export const byReportedNewest = (a: IClaim, b: IClaim) => String(b.reportedDate ?? '').localeCompare(String(a.reportedDate ?? ''));

/** The claims as a person reads them: number, policyholder, peril, dates, amount, status and what each waits on. */
export const ClaimsTable = ({ claims, waiting, viewerLogin, team = false, manage = false }: IClaimsTableProps) => (
  <div className="cd-card cd-claims-table">
    <Table responsive className="mb-0" data-cy="claimsTable">
      <thead>
        <tr>
          <th scope="col">Claim</th>
          <th scope="col">Policyholder</th>
          <th scope="col">Peril</th>
          {team && <th scope="col">Adjuster</th>}
          <th scope="col">Reported</th>
          <th scope="col" className="text-end">
            Claimed
          </th>
          <th scope="col">Status</th>
          <th scope="col">Waiting on</th>
          {manage && (
            <th scope="col">
              <span className="visually-hidden">Actions</span>
            </th>
          )}
        </tr>
      </thead>
      <tbody>
        {[...claims].sort(byReportedNewest).map(claim => {
          const waits = waitingOn(claim, waitingFor(waiting, claim.id), viewerLogin);
          return (
            <tr key={`claim-${claim.id}`} data-cy="entityTable">
              <td>
                <Link to={`/claim/${claim.id}`} className="cd-claim-link">
                  {claim.claimNumber}
                </Link>
              </td>
              <td>{claim.policy?.policyHolder?.name ?? ''}</td>
              <td>{perilWords(claim.peril)}</td>
              {team && <td>{personName(claim.assignedAdjuster?.login)}</td>}
              <td>{dayDate(claim.reportedDate)}</td>
              <td className="text-end cd-num">{money(claim.amountClaimed)}</td>
              <td>
                <span className={`cd-pill ${statusPill(claim.status)}`}>{statusWords(claim.status)}</span>
              </td>
              <td>
                <span className={`cd-pill ${waits.pill}`}>{waits.words}</span>
              </td>
              {manage && (
                <td className="text-end">
                  <div className="btn-group flex-btn-group-container">
                    <Button
                      as={Link as any}
                      to={`/claim/${claim.id}/edit`}
                      variant="outline-primary"
                      size="sm"
                      data-cy="entityEditButton"
                      aria-label={`Edit ${claim.claimNumber}`}
                    >
                      <FontAwesomeIcon icon="pencil-alt" /> <span className="d-none d-md-inline">Edit</span>
                    </Button>
                    <Button
                      as={Link as any}
                      to={`/claim/${claim.id}/delete`}
                      variant="outline-danger"
                      size="sm"
                      data-cy="entityDeleteButton"
                      aria-label={`Delete ${claim.claimNumber}`}
                    >
                      <FontAwesomeIcon icon="trash" /> <span className="d-none d-md-inline">Delete</span>
                    </Button>
                  </div>
                </td>
              )}
            </tr>
          );
        })}
      </tbody>
    </Table>
  </div>
);

export default ClaimsTable;
