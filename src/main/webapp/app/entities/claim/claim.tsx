import React, { useEffect, useState } from 'react';
import { Button, Table } from 'react-bootstrap';
import { TextFormat, getSortState } from 'react-jhipster';
import { Link, useLocation, useNavigate } from 'react-router';

import { faSort, faSortDown, faSortUp } from '@fortawesome/free-solid-svg-icons';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { APP_LOCAL_DATE_FORMAT } from 'app/config/constants';
import { useAppDispatch, useAppSelector } from 'app/config/store';
import { overrideSortStateWithQueryParams } from 'app/shared/util/entity-utils';
import { ASC, DESC } from 'app/shared/util/pagination.constants';

import { getEntities } from './claim.reducer';

export const Claim = () => {
  const dispatch = useAppDispatch();

  const pageLocation = useLocation();
  const navigate = useNavigate();

  const [sortState, setSortState] = useState(overrideSortStateWithQueryParams(getSortState(pageLocation, 'id'), pageLocation.search));

  const claimList = useAppSelector(state => state.claim.entities);
  const loading = useAppSelector(state => state.claim.loading);

  const getAllEntities = () => {
    dispatch(
      getEntities({
        sort: `${sortState.sort},${sortState.order}`,
      }),
    );
  };

  const sortEntities = () => {
    getAllEntities();
    const endURL = `?sort=${sortState.sort},${sortState.order}`;
    if (pageLocation.search !== endURL) {
      navigate(`${pageLocation.pathname}${endURL}`);
    }
  };

  useEffect(() => {
    sortEntities();
  }, [sortState.order, sortState.sort]);

  const sort = p => () => {
    setSortState({
      ...sortState,
      order: sortState.order === ASC ? DESC : ASC,
      sort: p,
    });
  };

  const handleSyncList = () => {
    sortEntities();
  };

  const getSortIconByFieldName = (fieldName: string) => {
    const sortFieldName = sortState.sort;
    const { order } = sortState;
    if (sortFieldName !== fieldName) {
      return faSort;
    }
    return order === ASC ? faSortUp : faSortDown;
  };

  return (
    <div>
      <h2 id="claim-heading" data-cy="ClaimHeading">
        Claims
        <div className="d-flex justify-content-end">
          <Button className="me-2" variant="info" onClick={handleSyncList} disabled={loading}>
            <FontAwesomeIcon icon="sync" spin={loading} /> Refresh list
          </Button>
          <Link to="/claim/new" className="btn btn-primary jh-create-entity" id="jh-create-entity" data-cy="entityCreateButton">
            <FontAwesomeIcon icon="plus" />
            &nbsp; Create a new Claim
          </Link>
        </div>
      </h2>
      <div className="table-responsive">
        {claimList?.length > 0 ? (
          <Table responsive>
            <thead>
              <tr>
                <th className="hand" onClick={sort('id')}>
                  ID <FontAwesomeIcon icon={getSortIconByFieldName('id')} />
                </th>
                <th className="hand" onClick={sort('claimNumber')}>
                  Claim Number <FontAwesomeIcon icon={getSortIconByFieldName('claimNumber')} />
                </th>
                <th className="hand" onClick={sort('status')}>
                  Status <FontAwesomeIcon icon={getSortIconByFieldName('status')} />
                </th>
                <th className="hand" onClick={sort('peril')}>
                  Peril <FontAwesomeIcon icon={getSortIconByFieldName('peril')} />
                </th>
                <th className="hand" onClick={sort('lossDate')}>
                  Loss Date <FontAwesomeIcon icon={getSortIconByFieldName('lossDate')} />
                </th>
                <th className="hand" onClick={sort('reportedDate')}>
                  Reported Date <FontAwesomeIcon icon={getSortIconByFieldName('reportedDate')} />
                </th>
                <th className="hand" onClick={sort('description')}>
                  Description <FontAwesomeIcon icon={getSortIconByFieldName('description')} />
                </th>
                <th className="hand" onClick={sort('amountClaimed')}>
                  Amount Claimed <FontAwesomeIcon icon={getSortIconByFieldName('amountClaimed')} />
                </th>
                <th className="hand" onClick={sort('amountApproved')}>
                  Amount Approved <FontAwesomeIcon icon={getSortIconByFieldName('amountApproved')} />
                </th>
                <th>
                  Assigned Adjuster <FontAwesomeIcon icon="sort" />
                </th>
                <th>
                  Policy <FontAwesomeIcon icon="sort" />
                </th>
                <th />
              </tr>
            </thead>
            <tbody>
              {claimList.map(claim => (
                <tr key={`entity-${claim.id}`} data-cy="entityTable">
                  <td>
                    <Button as={Link as any} to={`/claim/${claim.id}`} variant="link" size="sm">
                      {claim.id}
                    </Button>
                  </td>
                  <td>{claim.claimNumber}</td>
                  <td>{claim.status}</td>
                  <td>{claim.peril}</td>
                  <td>{claim.lossDate ? <TextFormat type="date" value={claim.lossDate} format={APP_LOCAL_DATE_FORMAT} /> : null}</td>
                  <td>
                    {claim.reportedDate ? <TextFormat type="date" value={claim.reportedDate} format={APP_LOCAL_DATE_FORMAT} /> : null}
                  </td>
                  <td>{claim.description}</td>
                  <td>{claim.amountClaimed}</td>
                  <td>{claim.amountApproved}</td>
                  <td>{claim.assignedAdjuster ? claim.assignedAdjuster.login : ''}</td>
                  <td>{claim.policy ? <Link to={`/policy/${claim.policy.id}`}>{claim.policy.policyNumber}</Link> : ''}</td>
                  <td className="text-end">
                    <div className="btn-group flex-btn-group-container">
                      <Button as={Link as any} to={`/claim/${claim.id}`} variant="info" size="sm" data-cy="entityDetailsButton">
                        <FontAwesomeIcon icon="eye" /> <span className="d-none d-md-inline">View</span>
                      </Button>
                      <Button as={Link as any} to={`/claim/${claim.id}/edit`} variant="primary" size="sm" data-cy="entityEditButton">
                        <FontAwesomeIcon icon="pencil-alt" /> <span className="d-none d-md-inline">Edit</span>
                      </Button>
                      <Button
                        onClick={() => (globalThis.location.href = `/claim/${claim.id}/delete`)}
                        variant="danger"
                        size="sm"
                        data-cy="entityDeleteButton"
                      >
                        <FontAwesomeIcon icon="trash" /> <span className="d-none d-md-inline">Delete</span>
                      </Button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </Table>
        ) : (
          !loading && <div className="alert alert-warning">No Claims found</div>
        )}
      </div>
    </div>
  );
};

export default Claim;
