import React, { useEffect } from 'react';
import { Button, Col, FormText, Row } from 'react-bootstrap';
import { ValidatedField, ValidatedForm } from 'react-jhipster';
import { Link, useNavigate, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { useAppDispatch, useAppSelector } from 'app/config/store';
import { getEntities as getClaims } from 'app/entities/claim/claim.reducer';
import { EvidenceKind } from 'app/shared/model/enumerations/evidence-kind.model';
import { convertDateTimeFromServer, convertDateTimeToServer, displayDefaultDateTime } from 'app/shared/util/date-utils';

import { createEntity, getEntity, reset, updateEntity } from './evidence.reducer';

export const EvidenceUpdate = () => {
  const dispatch = useAppDispatch();

  const navigate = useNavigate();

  const { id } = useParams<'id'>();
  const isNew = id === undefined;

  const claims = useAppSelector(state => state.claim.entities);
  const evidenceEntity = useAppSelector(state => state.evidence.entity);
  const loading = useAppSelector(state => state.evidence.loading);
  const updating = useAppSelector(state => state.evidence.updating);
  const updateSuccess = useAppSelector(state => state.evidence.updateSuccess);
  const evidenceKindValues = Object.keys(EvidenceKind);

  const handleClose = () => {
    navigate('/evidence');
  };

  useEffect(() => {
    if (isNew) {
      dispatch(reset());
    } else {
      dispatch(getEntity(id));
    }

    dispatch(getClaims({}));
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
    values.uploadedAt = convertDateTimeToServer(values.uploadedAt);

    const entity = {
      ...evidenceEntity,
      ...values,
      claim: claims.find(it => it.id.toString() === values.claim?.toString()),
    };

    if (isNew) {
      dispatch(createEntity(entity));
    } else {
      dispatch(updateEntity(entity));
    }
  };

  const defaultValues = () =>
    isNew
      ? {
          uploadedAt: displayDefaultDateTime(),
        }
      : {
          kind: 'INTAKE_NOTE',
          ...evidenceEntity,
          uploadedAt: convertDateTimeFromServer(evidenceEntity.uploadedAt),
          claim: evidenceEntity?.claim?.id,
        };

  return (
    <div>
      <Row className="justify-content-center">
        <Col md="8">
          <h2 id="claimsdeskApp.evidence.home.createOrEditLabel" data-cy="EvidenceCreateUpdateHeading">
            Create or edit a Evidence
          </h2>
        </Col>
      </Row>
      <Row className="justify-content-center">
        <Col md="8">
          {loading ? (
            <p>Loading...</p>
          ) : (
            <ValidatedForm mode="all" defaultValues={defaultValues()} onSubmit={saveEntity}>
              {!isNew && <ValidatedField name="id" required readOnly id="evidence-id" label="ID" validate={{ required: true }} />}
              <ValidatedField label="Kind" id="evidence-kind" name="kind" data-cy="kind" type="select">
                {evidenceKindValues.map(evidenceKind => (
                  <option value={evidenceKind} key={evidenceKind}>
                    {evidenceKind}
                  </option>
                ))}
              </ValidatedField>
              <ValidatedField
                label="File Name"
                id="evidence-fileName"
                name="fileName"
                data-cy="fileName"
                type="text"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField label="Description" id="evidence-description" name="description" data-cy="description" type="text" />
              <ValidatedField
                label="Uploaded At"
                id="evidence-uploadedAt"
                name="uploadedAt"
                data-cy="uploadedAt"
                type="datetime-local"
                placeholder="YYYY-MM-DD HH:mm"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField id="evidence-claim" name="claim" data-cy="claim" label="Claim" type="select" required>
                <option value="" key="0" />
                {claims
                  ? claims.map(otherEntity => (
                      <option value={otherEntity.id} key={otherEntity.id}>
                        {otherEntity.claimNumber}
                      </option>
                    ))
                  : null}
              </ValidatedField>
              <FormText>This field is required.</FormText>
              <Button as={Link as any} id="cancel-save" data-cy="entityCreateCancelButton" to="/evidence" replace variant="info">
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

export default EvidenceUpdate;
