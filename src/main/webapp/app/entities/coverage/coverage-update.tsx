import React, { useEffect } from 'react';
import { Button, Col, FormText, Row } from 'react-bootstrap';
import { ValidatedField, ValidatedForm, isNumber } from 'react-jhipster';
import { Link, useNavigate, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { useAppDispatch, useAppSelector } from 'app/config/store';
import { getEntities as getPolicies } from 'app/entities/policy/policy.reducer';
import { Peril } from 'app/shared/model/enumerations/peril.model';

import { createEntity, getEntity, reset, updateEntity } from './coverage.reducer';

export const CoverageUpdate = () => {
  const dispatch = useAppDispatch();

  const navigate = useNavigate();

  const { id } = useParams<'id'>();
  const isNew = id === undefined;

  const policies = useAppSelector(state => state.policy.entities);
  const coverageEntity = useAppSelector(state => state.coverage.entity);
  const loading = useAppSelector(state => state.coverage.loading);
  const updating = useAppSelector(state => state.coverage.updating);
  const updateSuccess = useAppSelector(state => state.coverage.updateSuccess);
  const perilValues = Object.keys(Peril);

  const handleClose = () => {
    navigate('/coverage');
  };

  useEffect(() => {
    if (isNew) {
      dispatch(reset());
    } else {
      dispatch(getEntity(id));
    }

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
    if (values.coverageLimit !== undefined && typeof values.coverageLimit !== 'number') {
      values.coverageLimit = Number(values.coverageLimit);
    }

    const entity = {
      ...coverageEntity,
      ...values,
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
          peril: 'WATER',
          ...coverageEntity,
          policy: coverageEntity?.policy?.id,
        };

  return (
    <div>
      <Row className="justify-content-center">
        <Col md="8">
          <h2 id="claimsdeskApp.coverage.home.createOrEditLabel" data-cy="CoverageCreateUpdateHeading">
            Create or edit a Coverage
          </h2>
        </Col>
      </Row>
      <Row className="justify-content-center">
        <Col md="8">
          {loading ? (
            <p>Loading...</p>
          ) : (
            <ValidatedForm mode="all" defaultValues={defaultValues()} onSubmit={saveEntity}>
              {!isNew && <ValidatedField name="id" required readOnly id="coverage-id" label="ID" validate={{ required: true }} />}
              <ValidatedField label="Peril" id="coverage-peril" name="peril" data-cy="peril" type="select">
                {perilValues.map(peril => (
                  <option value={peril} key={peril}>
                    {peril}
                  </option>
                ))}
              </ValidatedField>
              <ValidatedField
                label="Coverage Limit"
                id="coverage-coverageLimit"
                name="coverageLimit"
                data-cy="coverageLimit"
                type="text"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                  min: { value: 0, message: 'This field should be at least 0.' },
                  validate: v => isNumber(v) || 'This field should be a number.',
                }}
              />
              <ValidatedField id="coverage-policy" name="policy" data-cy="policy" label="Policy" type="select" required>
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
              <Button as={Link as any} id="cancel-save" data-cy="entityCreateCancelButton" to="/coverage" replace variant="info">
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

export default CoverageUpdate;
