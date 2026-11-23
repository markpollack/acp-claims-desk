import React, { useEffect, useState } from 'react';
import { Button, Col, Row } from 'react-bootstrap';
import { TextFormat } from 'react-jhipster';
import { Link, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { APP_LOCAL_DATE_FORMAT } from 'app/config/constants';
import { useAppDispatch, useAppSelector } from 'app/config/store';

import ClaimChat from './claim-chat';
import ClaimDecision from './claim-decision';
import { getEntity } from './claim.reducer';

export const ClaimDetail = () => {
  const dispatch = useAppDispatch();

  const { id } = useParams<'id'>();

  useEffect(() => {
    dispatch(getEntity(id!));
  }, []);

  const claimEntity = useAppSelector(state => state.claim.entity);
  const [timelineVersion, setTimelineVersion] = useState(0);
  const refresh = () => {
    dispatch(getEntity(id!));
    setTimelineVersion(v => v + 1);
  };
  return (
    <Row>
      <Col md="8">
        <h2 data-cy="claimDetailsHeading">Claim</h2>
        <dl className="jh-entity-details">
          <dt>
            <span id="id">ID</span>
          </dt>
          <dd>{claimEntity.id}</dd>
          <dt>
            <span id="claimNumber">Claim Number</span>
          </dt>
          <dd>{claimEntity.claimNumber}</dd>
          <dt>
            <span id="status">Status</span>
          </dt>
          <dd>{claimEntity.status}</dd>
          <dt>
            <span id="peril">Peril</span>
          </dt>
          <dd>{claimEntity.peril}</dd>
          <dt>
            <span id="lossDate">Loss Date</span>
          </dt>
          <dd>{claimEntity.lossDate ? <TextFormat value={claimEntity.lossDate} type="date" format={APP_LOCAL_DATE_FORMAT} /> : null}</dd>
          <dt>
            <span id="reportedDate">Reported Date</span>
          </dt>
          <dd>
            {claimEntity.reportedDate ? <TextFormat value={claimEntity.reportedDate} type="date" format={APP_LOCAL_DATE_FORMAT} /> : null}
          </dd>
          <dt>
            <span id="description">Description</span>
          </dt>
          <dd>{claimEntity.description}</dd>
          <dt>
            <span id="amountClaimed">Amount Claimed</span>
          </dt>
          <dd>{claimEntity.amountClaimed}</dd>
          <dt>
            <span id="amountApproved">Amount Approved</span>
          </dt>
          <dd>{claimEntity.amountApproved}</dd>
          <dt>Assigned Adjuster</dt>
          <dd>{claimEntity.assignedAdjuster ? claimEntity.assignedAdjuster.login : ''}</dd>
          <dt>Policy</dt>
          <dd>{claimEntity.policy ? claimEntity.policy.policyNumber : ''}</dd>
        </dl>
        {id && <ClaimDecision claimId={id} version={timelineVersion} onDecided={refresh} />}
        <Button as={Link as any} to="/claim" replace variant="info" data-cy="entityDetailsBackButton">
          <FontAwesomeIcon icon="arrow-left" /> <span className="d-none d-md-inline">Back</span>
        </Button>
        &nbsp;
        <Button as={Link as any} to={`/claim/${claimEntity.id}/edit`} replace variant="primary">
          <FontAwesomeIcon icon="pencil-alt" /> <span className="d-none d-md-inline">Edit</span>
        </Button>
      </Col>
      <Col md="4">{id && <ClaimChat claimId={id} onNote={refresh} />}</Col>
    </Row>
  );
};

export default ClaimDetail;
