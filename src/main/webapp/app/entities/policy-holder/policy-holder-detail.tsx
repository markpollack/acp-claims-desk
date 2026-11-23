import React, { useEffect } from 'react';
import { Button, Col, Row } from 'react-bootstrap';
import { Link, useParams } from 'react-router';
import {} from 'react-jhipster';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { useAppDispatch, useAppSelector } from 'app/config/store';

import { getEntity } from './policy-holder.reducer';

export const PolicyHolderDetail = () => {
  const dispatch = useAppDispatch();

  const { id } = useParams<'id'>();

  useEffect(() => {
    dispatch(getEntity(id!));
  }, []);

  const policyHolderEntity = useAppSelector(state => state.policyHolder.entity);
  return (
    <Row>
      <Col md="8">
        <h2 data-cy="policyHolderDetailsHeading">Policy Holder</h2>
        <dl className="jh-entity-details">
          <dt>
            <span id="id">ID</span>
          </dt>
          <dd>{policyHolderEntity.id}</dd>
          <dt>
            <span id="name">Name</span>
          </dt>
          <dd>{policyHolderEntity.name}</dd>
          <dt>
            <span id="email">Email</span>
          </dt>
          <dd>{policyHolderEntity.email}</dd>
          <dt>
            <span id="phone">Phone</span>
          </dt>
          <dd>{policyHolderEntity.phone}</dd>
        </dl>
        <Button as={Link as any} to="/policy-holder" replace variant="info" data-cy="entityDetailsBackButton">
          <FontAwesomeIcon icon="arrow-left" /> <span className="d-none d-md-inline">Back</span>
        </Button>
        &nbsp;
        <Button as={Link as any} to={`/policy-holder/${policyHolderEntity.id}/edit`} replace variant="primary">
          <FontAwesomeIcon icon="pencil-alt" /> <span className="d-none d-md-inline">Edit</span>
        </Button>
      </Col>
    </Row>
  );
};

export default PolicyHolderDetail;
