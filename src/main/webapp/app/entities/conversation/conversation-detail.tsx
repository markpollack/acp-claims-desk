import React, { useEffect } from 'react';
import { Button, Col, Row } from 'react-bootstrap';
import { TextFormat } from 'react-jhipster';
import { Link, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { APP_DATE_FORMAT } from 'app/config/constants';
import { useAppDispatch, useAppSelector } from 'app/config/store';

import { getEntity } from './conversation.reducer';

export const ConversationDetail = () => {
  const dispatch = useAppDispatch();

  const { id } = useParams<'id'>();

  useEffect(() => {
    dispatch(getEntity(id!));
  }, []);

  const conversationEntity = useAppSelector(state => state.conversation.entity);
  return (
    <Row>
      <Col md="8">
        <h2 data-cy="conversationDetailsHeading">Conversation</h2>
        <dl className="jh-entity-details">
          <dt>
            <span id="id">ID</span>
          </dt>
          <dd>{conversationEntity.id}</dd>
          <dt>
            <span id="acpSessionId">Acp Session Id</span>
          </dt>
          <dd>{conversationEntity.acpSessionId}</dd>
          <dt>
            <span id="workingDirectory">Working Directory</span>
          </dt>
          <dd>{conversationEntity.workingDirectory}</dd>
          <dt>
            <span id="createdAt">Created At</span>
          </dt>
          <dd>
            {conversationEntity.createdAt ? <TextFormat value={conversationEntity.createdAt} type="date" format={APP_DATE_FORMAT} /> : null}
          </dd>
          <dt>Participant</dt>
          <dd>
            {conversationEntity.participants
              ? conversationEntity.participants.map((val, i) => (
                  <span key={val.id}>
                    <a>{val.login}</a>
                    {conversationEntity.participants && i === conversationEntity.participants.length - 1 ? '' : ', '}
                  </span>
                ))
              : null}
          </dd>
          <dt>Claim</dt>
          <dd>{conversationEntity.claim ? conversationEntity.claim.claimNumber : ''}</dd>
        </dl>
        <Button as={Link as any} to="/conversation" replace variant="info" data-cy="entityDetailsBackButton">
          <FontAwesomeIcon icon="arrow-left" /> <span className="d-none d-md-inline">Back</span>
        </Button>
        &nbsp;
        <Button as={Link as any} to={`/conversation/${conversationEntity.id}/edit`} replace variant="primary">
          <FontAwesomeIcon icon="pencil-alt" /> <span className="d-none d-md-inline">Edit</span>
        </Button>
      </Col>
    </Row>
  );
};

export default ConversationDetail;
