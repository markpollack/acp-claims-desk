import React, { useEffect } from 'react';
import { Button, Col, FormText, Row } from 'react-bootstrap';
import { ValidatedField, ValidatedForm } from 'react-jhipster';
import { Link, useNavigate, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { useAppDispatch, useAppSelector } from 'app/config/store';
import { getEntities as getClaims } from 'app/entities/claim/claim.reducer';
import { NoteKind } from 'app/shared/model/enumerations/note-kind.model';
import { convertDateTimeFromServer, convertDateTimeToServer, displayDefaultDateTime } from 'app/shared/util/date-utils';

import { createEntity, getEntity, reset, updateEntity } from './claim-note.reducer';

export const ClaimNoteUpdate = () => {
  const dispatch = useAppDispatch();

  const navigate = useNavigate();

  const { id } = useParams<'id'>();
  const isNew = id === undefined;

  const claims = useAppSelector(state => state.claim.entities);
  const claimNoteEntity = useAppSelector(state => state.claimNote.entity);
  const loading = useAppSelector(state => state.claimNote.loading);
  const updating = useAppSelector(state => state.claimNote.updating);
  const updateSuccess = useAppSelector(state => state.claimNote.updateSuccess);
  const noteKindValues = Object.keys(NoteKind);

  const handleClose = () => {
    navigate('/claim-note');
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
    values.createdAt = convertDateTimeToServer(values.createdAt);

    const entity = {
      ...claimNoteEntity,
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
          createdAt: displayDefaultDateTime(),
        }
      : {
          kind: 'NOTE',
          ...claimNoteEntity,
          createdAt: convertDateTimeFromServer(claimNoteEntity.createdAt),
          claim: claimNoteEntity?.claim?.id,
        };

  return (
    <div>
      <Row className="justify-content-center">
        <Col md="8">
          <h2 id="claimsdeskApp.claimNote.home.createOrEditLabel" data-cy="ClaimNoteCreateUpdateHeading">
            Create or edit a Claim Note
          </h2>
        </Col>
      </Row>
      <Row className="justify-content-center">
        <Col md="8">
          {loading ? (
            <p>Loading...</p>
          ) : (
            <ValidatedForm mode="all" defaultValues={defaultValues()} onSubmit={saveEntity}>
              {!isNew && <ValidatedField name="id" required readOnly id="claim-note-id" label="ID" validate={{ required: true }} />}
              <ValidatedField
                label="Author"
                id="claim-note-author"
                name="author"
                data-cy="author"
                type="text"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField label="Kind" id="claim-note-kind" name="kind" data-cy="kind" type="select">
                {noteKindValues.map(noteKind => (
                  <option value={noteKind} key={noteKind}>
                    {noteKind}
                  </option>
                ))}
              </ValidatedField>
              <ValidatedField
                label="Body"
                id="claim-note-body"
                name="body"
                data-cy="body"
                type="textarea"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField
                label="Created At"
                id="claim-note-createdAt"
                name="createdAt"
                data-cy="createdAt"
                type="datetime-local"
                placeholder="YYYY-MM-DD HH:mm"
                validate={{
                  required: { value: true, message: 'This field is required.' },
                }}
              />
              <ValidatedField id="claim-note-claim" name="claim" data-cy="claim" label="Claim" type="select" required>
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
              <Button as={Link as any} id="cancel-save" data-cy="entityCreateCancelButton" to="/claim-note" replace variant="info">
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

export default ClaimNoteUpdate;
