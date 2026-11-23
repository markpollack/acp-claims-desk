import React, { useEffect } from 'react';
import { Button, Col, Row } from 'react-bootstrap';
import { TextFormat } from 'react-jhipster';
import { Link, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { APP_LOCAL_DATE_FORMAT } from 'app/config/constants';
import { useAppDispatch, useAppSelector } from 'app/config/store';

import { getEntity } from './policy.reducer';

export const PolicyDetail = () => {
  const dispatch = useAppDispatch();

  const { id } = useParams<'id'>();

  useEffect(() => {
    dispatch(getEntity(id!));
  }, []);

  const policyEntity = useAppSelector(state => state.policy.entity);
  return (
    <Row>
      <Col md="8">
        <h2 data-cy="policyDetailsHeading">Policy</h2>
        <dl className="jh-entity-details">
          <dt>
            <span id="id">ID</span>
          </dt>
          <dd>{policyEntity.id}</dd>
          <dt>
            <span id="policyNumber">Policy Number</span>
          </dt>
          <dd>{policyEntity.policyNumber}</dd>
          <dt>
            <span id="status">Status</span>
          </dt>
          <dd>{policyEntity.status}</dd>
          <dt>
            <span id="startDate">Start Date</span>
          </dt>
          <dd>
            {policyEntity.startDate ? <TextFormat value={policyEntity.startDate} type="date" format={APP_LOCAL_DATE_FORMAT} /> : null}
          </dd>
          <dt>
            <span id="endDate">End Date</span>
          </dt>
          <dd>{policyEntity.endDate ? <TextFormat value={policyEntity.endDate} type="date" format={APP_LOCAL_DATE_FORMAT} /> : null}</dd>
          <dt>
            <span id="deductible">Deductible</span>
          </dt>
          <dd>{policyEntity.deductible}</dd>
          <dt>
            <span id="wordingFile">Wording File</span>
          </dt>
          <dd>{policyEntity.wordingFile}</dd>
          <dt>Policy Holder</dt>
          <dd>{policyEntity.policyHolder ? policyEntity.policyHolder.name : ''}</dd>
        </dl>
        <Button as={Link as any} to="/policy" replace variant="info" data-cy="entityDetailsBackButton">
          <FontAwesomeIcon icon="arrow-left" /> <span className="d-none d-md-inline">Back</span>
        </Button>
        &nbsp;
        <Button as={Link as any} to={`/policy/${policyEntity.id}/edit`} replace variant="primary">
          <FontAwesomeIcon icon="pencil-alt" /> <span className="d-none d-md-inline">Edit</span>
        </Button>
      </Col>
    </Row>
  );
};

export default PolicyDetail;
