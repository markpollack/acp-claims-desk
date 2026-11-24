import React, { useEffect } from 'react';
import { Button, Col, Row } from 'react-bootstrap';
import { Link, useParams } from 'react-router';
import {} from 'react-jhipster';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { useAppDispatch, useAppSelector } from 'app/config/store';

import { getEntity } from './coverage.reducer';

export const CoverageDetail = () => {
  const dispatch = useAppDispatch();

  const { id } = useParams<'id'>();

  useEffect(() => {
    dispatch(getEntity(id!));
  }, []);

  const coverageEntity = useAppSelector(state => state.coverage.entity);
  return (
    <Row>
      <Col md="8">
        <h2 data-cy="coverageDetailsHeading">Coverage</h2>
        <dl className="jh-entity-details">
          <dt>
            <span id="id">ID</span>
          </dt>
          <dd>{coverageEntity.id}</dd>
          <dt>
            <span id="peril">Peril</span>
          </dt>
          <dd>{coverageEntity.peril}</dd>
          <dt>
            <span id="coverageLimit">Coverage Limit</span>
          </dt>
          <dd>{coverageEntity.coverageLimit}</dd>
          <dt>Policy</dt>
          <dd>{coverageEntity.policy ? coverageEntity.policy.policyNumber : ''}</dd>
        </dl>
        <Button as={Link as any} to="/coverage" replace variant="info" data-cy="entityDetailsBackButton">
          <FontAwesomeIcon icon="arrow-left" /> <span className="d-none d-md-inline">Back</span>
        </Button>
        &nbsp;
        <Button as={Link as any} to={`/coverage/${coverageEntity.id}/edit`} replace variant="primary">
          <FontAwesomeIcon icon="pencil-alt" /> <span className="d-none d-md-inline">Edit</span>
        </Button>
      </Col>
    </Row>
  );
};

export default CoverageDetail;
