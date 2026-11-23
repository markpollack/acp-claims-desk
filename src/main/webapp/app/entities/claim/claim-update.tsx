import React, { useEffect } from 'react';
import { Button, Col, FormText, Row } from 'react-bootstrap';
import { ValidatedField, ValidatedForm, isNumber } from 'react-jhipster';
import { Link, useNavigate, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { useAppDispatch, useAppSelector } from 'app/config/store';
import { getEntities as getPolicies } from 'app/entities/policy/policy.reducer';
import { getUsers } from 'app/modules/administration/user-management/user-management.reducer';
import { ClaimStatus } from 'app/shared/model/enumerations/claim-status.model';
import { Peril } from 'app/shared/model/enumerations/peril.model';

import { createEntity, getEntity, reset, updateEntity } from './claim.reducer';

export const ClaimUpdate = () => {
  const dispatch = useAppDispatch();

  const navigate = useNavigate();

  const { id } = useParams<'id'>();
  const isNew = id === undefined;

  const users = useAppSelector(state => state.userManagement.users);
  const policies = useAppSelector(state => state.policy.entities);
  const claimEntity = useAppSelector(state => state.claim.entity);
  const loading = useAppSelector(state => state.claim.loading);
  const updating = useAppSelector(state => state.claim.updating);
  const updateSuccess = useAppSelector(state => state.claim.updateSuccess);
  const claimStatusValues = Object.keys(ClaimStatus);
  const perilValues = Object.keys(Peril);

  const handleClose = () => {
    navigate('/claim');
  };

  useEffect(() => {
    if (isNew) {
      dispatch(reset());
    } else {
      dispatch(getEntity(id));
    }

    dispatch(getUsers({}));
    dispatch(getPolicies({}));
  }, []);

  useEffect(() => {
    if (updateSuccess) {
      handleClose();
    }
  }, [updateSuccess]);

  const saveEntity = values => {
    if (values.id !== undefined && typeof values.id !== 'number') {
      values.id = Number(values.id);
    }
    if (values.amountClaimed !== undefined && typeof values.amountClaimed !== 'number') {
      values.amountClaimed = Number(values.amountClaimed);
    }
    if (values.amountApproved !== undefined && typeof values.amountApproved !== 'number') {
      values.amountApproved = Number(values.amountApproved);
    }

    const entity = {
      ...claimEntity,
      ...values,
      assignedAdjuster: users.find(it => it.id.toString() === values.assignedAdjuster?.toString()),
      policy: policies.find(it => it.id.toString() === values.policy?.toString()),
    };

    if (isNew) {
      dispatch(createEntity(entity));
    } else {
      dispatch(updateEntity(entity));
    }
  };

  const defaultValues = () =>
    isNew
      ? {}
      : {
          status: 'SUBMITTED',
          peril: 'WATER',
          ...claimEntity,
          assignedAdjuster: claimEntity?.assignedAdjuster?.id,
          policy: claimEntity?.policy?.id,
        };

  return (
    <div>
      <Row className="justify-content-center">
        <Col md="8">
          <h2 id="claimsdeskApp.claim.home.createOrEditLabel" data-cy="ClaimCreateUpdateHeading">
            Create or edit a Claim
          </h2>
        </Col>
      </Row>
      <Row className="justify-content-center">
        <Col md="8">
          {loading ? (
            <p>Loading...</p>
          ) : (
            <ValidatedForm mode="all" defaultValues={defaultValues()} onSubmit={saveEntity}>
              {!isNew && <ValidatedField name="id" required readOnly id="claim-id" label="ID" validate={{ required: true }} />}
              <ValidatedField
                label="Claim Number"
                id="claim-claimNumber"
                name="claimNumber"
                data-cy="claimNumber"
                type="text"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField label="Status" id="claim-status" name="status" data-cy="status" type="select">
                {claimStatusValues.map(claimStatus => (
                  <option value={claimStatus} key={claimStatus}>
                    {claimStatus}
                  </option>
                ))}
              </ValidatedField>
              <ValidatedField label="Peril" id="claim-peril" name="peril" data-cy="peril" type="select">
                {perilValues.map(peril => (
                  <option value={peril} key={peril}>
                    {peril}
                  </option>
                ))}
              </ValidatedField>
              <ValidatedField
                label="Loss Date"
                id="claim-lossDate"
                name="lossDate"
                data-cy="lossDate"
                type="date"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField
                label="Reported Date"
                id="claim-reportedDate"
                name="reportedDate"
                data-cy="reportedDate"
                type="date"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField
                label="Description"
                id="claim-description"
                name="description"
                data-cy="description"
                type="textarea"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField
                label="Amount Claimed"
                id="claim-amountClaimed"
                name="amountClaimed"
                data-cy="amountClaimed"
                type="text"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                  min: { value: 0, message: 'This field should be at least 0.' },
                  validate: v => isNumber(v) || 'This field should be a number.',
                }}
              />
              <ValidatedField
                label="Amount Approved"
                id="claim-amountApproved"
                name="amountApproved"
                data-cy="amountApproved"
                type="text"
                validate={{
                  min: { value: 0, message: 'This field should be at least 0.' },
                  validate: v => isNumber(v) || 'This field should be a number.',
                }}
              />
              <ValidatedField
                id="claim-assignedAdjuster"
                name="assignedAdjuster"
                data-cy="assignedAdjuster"
                label="Assigned Adjuster"
                type="select"
              >
                <option value="" key="0" />
                {users
                  ? users.map(otherEntity => (
                      <option value={otherEntity.id} key={otherEntity.id}>
                        {otherEntity.login}
                      </option>
                    ))
                  : null}
              </ValidatedField>
              <ValidatedField id="claim-policy" name="policy" data-cy="policy" label="Policy" type="select" required>
                <option value="" key="0" />
                {policies
                  ? policies.map(otherEntity => (
                      <option value={otherEntity.id} key={otherEntity.id}>
                        {otherEntity.policyNumber}
                      </option>
                    ))
                  : null}
              </ValidatedField>
              <FormText>This field is required.</FormText>
              <Button as={Link as any} id="cancel-save" data-cy="entityCreateCancelButton" to="/claim" replace variant="info">
                <FontAwesomeIcon icon="arrow-left" />
                &nbsp;
                <span className="d-none d-md-inline">Back</span>
              </Button>
              &nbsp;
              <Button variant="primary" id="save-entity" data-cy="entityCreateSaveButton" type="submit" disabled={updating}>
                <FontAwesomeIcon icon="save" />
                &nbsp; Save
              </Button>
            </ValidatedForm>
          )}
        </Col>
      </Row>
    </div>
  );
};

export default ClaimUpdate;
