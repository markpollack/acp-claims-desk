import React, { useEffect } from 'react';
import { Button, Col, FormText, Row } from 'react-bootstrap';
import { ValidatedField, ValidatedForm, isNumber } from 'react-jhipster';
import { Link, useNavigate, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { useAppDispatch, useAppSelector } from 'app/config/store';
import { getEntities as getPolicyHolders } from 'app/entities/policy-holder/policy-holder.reducer';
import { PolicyStatus } from 'app/shared/model/enumerations/policy-status.model';

import { createEntity, getEntity, reset, updateEntity } from './policy.reducer';

export const PolicyUpdate = () => {
  const dispatch = useAppDispatch();

  const navigate = useNavigate();

  const { id } = useParams<'id'>();
  const isNew = id === undefined;

  const policyHolders = useAppSelector(state => state.policyHolder.entities);
  const policyEntity = useAppSelector(state => state.policy.entity);
  const loading = useAppSelector(state => state.policy.loading);
  const updating = useAppSelector(state => state.policy.updating);
  const updateSuccess = useAppSelector(state => state.policy.updateSuccess);
  const policyStatusValues = Object.keys(PolicyStatus);

  const handleClose = () => {
    navigate('/policy');
  };

  useEffect(() => {
    if (isNew) {
      dispatch(reset());
    } else {
      dispatch(getEntity(id));
    }

    dispatch(getPolicyHolders({}));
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
    if (values.deductible !== undefined && typeof values.deductible !== 'number') {
      values.deductible = Number(values.deductible);
    }

    const entity = {
      ...policyEntity,
      ...values,
      policyHolder: policyHolders.find(it => it.id.toString() === values.policyHolder?.toString()),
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
          status: 'ACTIVE',
          ...policyEntity,
          policyHolder: policyEntity?.policyHolder?.id,
        };

  return (
    <div>
      <Row className="justify-content-center">
        <Col md="8">
          <h2 id="claimsdeskApp.policy.home.createOrEditLabel" data-cy="PolicyCreateUpdateHeading">
            Create or edit a Policy
          </h2>
        </Col>
      </Row>
      <Row className="justify-content-center">
        <Col md="8">
          {loading ? (
            <p>Loading...</p>
          ) : (
            <ValidatedForm mode="all" defaultValues={defaultValues()} onSubmit={saveEntity}>
              {!isNew && <ValidatedField name="id" required readOnly id="policy-id" label="ID" validate={{ required: true }} />}
              <ValidatedField
                label="Policy Number"
                id="policy-policyNumber"
                name="policyNumber"
                data-cy="policyNumber"
                type="text"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField label="Status" id="policy-status" name="status" data-cy="status" type="select">
                {policyStatusValues.map(policyStatus => (
                  <option value={policyStatus} key={policyStatus}>
                    {policyStatus}
                  </option>
                ))}
              </ValidatedField>
              <ValidatedField
                label="Start Date"
                id="policy-startDate"
                name="startDate"
                data-cy="startDate"
                type="date"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField
                label="End Date"
                id="policy-endDate"
                name="endDate"
                data-cy="endDate"
                type="date"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField
                label="Deductible"
                id="policy-deductible"
                name="deductible"
                data-cy="deductible"
                type="text"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                  min: { value: 0, message: 'This field should be at least 0.' },
                  validate: v => isNumber(v) || 'This field should be a number.',
                }}
              />
              <ValidatedField
                label="Wording File"
                id="policy-wordingFile"
                name="wordingFile"
                data-cy="wordingFile"
                type="text"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField
                id="policy-policyHolder"
                name="policyHolder"
                data-cy="policyHolder"
                label="Policy Holder"
                type="select"
                required
              >
                <option value="" key="0" />
                {policyHolders
                  ? policyHolders.map(otherEntity => (
                      <option value={otherEntity.id} key={otherEntity.id}>
                        {otherEntity.name}
                      </option>
                    ))
                  : null}
              </ValidatedField>
              <FormText>This field is required.</FormText>
              <Button as={Link as any} id="cancel-save" data-cy="entityCreateCancelButton" to="/policy" replace variant="info">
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

export default PolicyUpdate;
