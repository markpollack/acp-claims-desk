import React, { useEffect, useMemo, useState } from 'react';
import { Alert, Button, Col, Row } from 'react-bootstrap';
import { Link, useParams } from 'react-router';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';
import axios from 'axios';

import { useAppDispatch, useAppSelector } from 'app/config/store';
import { type IClaimNote } from 'app/shared/model/claim-note.model';

import { getEntity } from './claim.reducer';
import { AmountsCard, EvidenceCard, type Particulars, PeopleCard, RecordApproval, WhatHappenedCard } from './workspace/claim-cards';
import { mayAnswer } from './workspace/approval-dock';
import { displayName, lossAndReport, money, perilWords, statusPill, statusWords } from './workspace/claim-words';
import Conversation from './workspace/conversation';
import { type PermissionRequest, type Person } from './workspace/thread';
import { type Names } from './workspace/thread-view';

const SUPERVISOR = 'ROLE_SUPERVISOR';
const ADJUSTER = 'ROLE_ADJUSTER';

/**
 * The claim page: the claim on the left (amounts from the server, what happened, evidence, people and who is here),
 * its conversation on the right. Only supervisors see the generic Edit button.
 */
export const ClaimDetail = () => {
  const dispatch = useAppDispatch();
  const { id } = useParams<'id'>();
  const claim = useAppSelector(state => state.claim.entity);
  const loading = useAppSelector(state => state.claim.loading);
  const account = useAppSelector(state => state.authentication.account);
  const me: string = account?.login ?? '';
  const supervisor: boolean = (account?.authorities ?? []).includes(SUPERVISOR);
  const myRole = supervisor ? 'supervisor' : (account?.authorities ?? []).includes(ADJUSTER) ? 'adjuster' : null;

  const [particulars, setParticulars] = useState<Particulars | null>(null);
  const [notes, setNotes] = useState<IClaimNote[]>([]);
  const [here, setHere] = useState<Person[]>([]);
  const [approvals, setApprovals] = useState<PermissionRequest[]>([]);

  const loadParticulars = () =>
    axios
      .get<Particulars>(`api/claims/${id}/particulars`)
      .then(response => setParticulars(response.data))
      .catch(() => setParticulars(null));
  const loadNotes = () =>
    axios
      .get<IClaimNote[]>(`api/claims/${id}/timeline`)
      .then(response => setNotes(response.data))
      .catch(() => setNotes([]));

  useEffect(() => {
    dispatch(getEntity(id!));
    loadParticulars();
    loadNotes();
  }, [id]);

  const onNote = () => {
    loadNotes();
    loadParticulars();
  };
  const onDecided = () => {
    dispatch(getEntity(id!));
    onNote();
  };

  const names: Names = useMemo(() => {
    const people = particulars?.people ?? [];
    return {
      me,
      name: (login: string) => displayName(login, people.find(p => p.login === login)?.firstName),
      supervisor: (login: string) =>
        people.find(p => p.login === login)?.role === 'supervisor' || here.find(p => p.login === login)?.role === 'supervisor',
      supervisors: people.filter(p => p.role === 'supervisor').map(p => p.login),
    };
  }, [me, particulars, here]);

  // Who approved: the author of the claim's latest decision note, which the claims service wrote under their login.
  const decision = notes
    .filter(n => n.kind === 'DECISION' && n.author)
    .sort((a, b) => String(a.createdAt ?? '').localeCompare(String(b.createdAt ?? '')))
    .at(-1);
  const approvedBy = decision?.author ? names.name(decision.author) : null;

  if (!claim || String(claim.id) !== id) {
    return loading ? <div className="cd-muted p-4">Loading the claim…</div> : <Alert variant="warning">This claim is not available.</Alert>;
  }

  const adjuster = claim.assignedAdjuster;
  const facts = [
    particulars?.policyHolder,
    claim.policy?.policyNumber && `Policy ${claim.policy.policyNumber}`,
    lossAndReport(claim),
    adjuster?.login && `Assigned to ${displayName(adjuster.login, adjuster.firstName)}`,
  ].filter(Boolean);

  return (
    <div className="d-flex flex-column gap-3">
      <nav aria-label="Breadcrumb" className="small">
        <Link to="/claim" className="text-decoration-none">
          {supervisor ? "Your team's claims" : 'My claims'}
        </Link>{' '}
        <span className="cd-muted">/ {claim.claimNumber}</span>
      </nav>
      <header className="d-flex flex-wrap align-items-center gap-3">
        <h1 className="cd-claim-title m-0" data-cy="claimDetailsHeading">
          {claim.claimNumber} · {perilWords(claim.peril)}
        </h1>
        <span className={`cd-pill ${statusPill(claim.status)}`} data-cy="claimStatus">
          {statusWords(claim.status)}
          {claim.status === 'APPROVED' && particulars?.amounts.approved != null && ` · ${money(particulars.amounts.approved)}`}
        </span>
        {approvals.length > 0 && (
          <span className="cd-pill wait" data-cy="claimWaiting">
            {mayAnswer(approvals[0], myRole) ? 'Waiting for you' : `Waiting for ${approvals[0].requiredRole ?? 'an'} approval`}
          </span>
        )}
        {supervisor && (
          <Button as={Link as any} to={`/claim/${claim.id}/edit`} variant="outline-secondary" size="sm" className="ms-auto">
            <FontAwesomeIcon icon="pencil-alt" /> Edit
          </Button>
        )}
        <div className="cd-muted w-100" data-cy="claimFacts">
          {facts.join(' · ')}
        </div>
      </header>
      <Row className="g-4">
        <Col lg={4} className="d-flex flex-column gap-3">
          <AmountsCard particulars={particulars} supervisor={supervisor} approvedBy={approvedBy} />
          {/* Offered only when this person could approve now: the claim is in review, no approval waits in the
              conversation (the dock is the way then), and the payable maximum is within their authority. The server
              checks again either way. */}
          {claim.status === 'IN_REVIEW' &&
            approvals.length === 0 &&
            particulars &&
            (supervisor || particulars.amounts.payableMaximum <= particulars.amounts.adjusterLimit) && (
              <RecordApproval claimId={claim.id!} onDecided={onDecided} />
            )}
          <WhatHappenedCard claim={claim} />
          <EvidenceCard particulars={particulars} />
          <PeopleCard people={particulars?.people ?? []} here={here} me={me} />
        </Col>
        <Col lg={8}>
          <Conversation
            key={claim.id}
            claim={claim}
            notes={notes}
            names={names}
            evidenceCount={particulars?.evidence.length ?? 0}
            onNote={onNote}
            onHere={setHere}
            myRole={myRole}
            adjusterLimit={particulars?.amounts.adjusterLimit}
            onDecided={onDecided}
            onApprovals={setApprovals}
          />
        </Col>
      </Row>
    </div>
  );
};

export default ClaimDetail;
