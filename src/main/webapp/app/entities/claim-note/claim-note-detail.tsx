import React, { useEffect } from 'react';
import { Button, Col, Row } from 'react-bootstrap';
import { TextFormat } from 'react-jhipster';
import { Link, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { APP_DATE_FORMAT } from 'app/config/constants';
import { useAppDispatch, useAppSelector } from 'app/config/store';

import { getEntity } from './claim-note.reducer';

export const ClaimNoteDetail = () => {
  const dispatch = useAppDispatch();

  const { id } = useParams<'id'>();

  useEffect(() => {
    dispatch(getEntity(id!));
  }, []);

  const claimNoteEntity = useAppSelector(state => state.claimNote.entity);
  return (
    <Row>
      <Col md="8">
        <h2 data-cy="claimNoteDetailsHeading">Claim Note</h2>
        <dl className="jh-entity-details">
          <dt>
            <span id="id">ID</span>
          </dt>
          <dd>{claimNoteEntity.id}</dd>
          <dt>
            <span id="author">Author</span>
          </dt>
          <dd>{claimNoteEntity.author}</dd>
          <dt>
            <span id="kind">Kind</span>
          </dt>
          <dd>{claimNoteEntity.kind}</dd>
          <dt>
            <span id="body">Body</span>
          </dt>
          <dd>{claimNoteEntity.body}</dd>
          <dt>
            <span id="createdAt">Created At</span>
          </dt>
          <dd>
            {claimNoteEntity.createdAt ? <TextFormat value={claimNoteEntity.createdAt} type="date" format={APP_DATE_FORMAT} /> : null}
          </dd>
          <dt>Claim</dt>
          <dd>{claimNoteEntity.claim ? claimNoteEntity.claim.claimNumber : ''}</dd>
        </dl>
        <Button as={Link as any} to="/claim-note" replace variant="info" data-cy="entityDetailsBackButton">
          <FontAwesomeIcon icon="arrow-left" /> <span className="d-none d-md-inline">Back</span>
        </Button>
        &nbsp;
        <Button as={Link as any} to={`/claim-note/${claimNoteEntity.id}/edit`} replace variant="primary">
          <FontAwesomeIcon icon="pencil-alt" /> <span className="d-none d-md-inline">Edit</span>
        </Button>
      </Col>
    </Row>
  );
};

export default ClaimNoteDetail;
