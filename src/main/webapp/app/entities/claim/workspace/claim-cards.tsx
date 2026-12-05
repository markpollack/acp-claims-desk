import React, { useState } from 'react';
import { Alert, Button, Form, InputGroup } from 'react-bootstrap';

import axios from 'axios';

import { type IClaim } from 'app/shared/model/claim.model';
import { httpReason, httpStatus } from 'app/shared/util/http-error';

import { EVIDENCE_KIND_WORDS, PERIL_LIMIT_WORDS, displayName, initial, money } from './claim-words';
import { type Person } from './thread';

/** The claim's particulars, from `GET api/claims/{id}/particulars`. Every amount is the server's. */
export interface Particulars {
  policyHolder: string;
  amounts: {
    claimed: number;
    deductible: number;
    peril: string;
    perilLimit: number | null;
    payableMaximum: number;
    approved: number | null;
    adjusterLimit: number;
  };
  evidence: { id: number; kind: string; fileName: string; description: string | null }[];
  people: PersonOnClaim[];
}

export interface PersonOnClaim {
  login: string;
  firstName: string | null;
  role: string;
  assigned: boolean;
}

/**
 * The claim's amounts, all from the server: claimed, the deductible (clause 4.1), the peril's limit (clause 5.1), the
 * payable maximum the claims service computes, and the amount approved, with who approved it (the decision note's
 * author). Never a number from the agent.
 */
export const AmountsCard = ({
  particulars,
  supervisor,
  approvedBy,
}: {
  particulars: Particulars | null;
  supervisor: boolean;
  /** Who recorded the approval, as the page names them. */
  approvedBy?: string | null;
}) => {
  const a = particulars?.amounts;
  return (
    <section className="cd-card cd-side-card" aria-label="Amounts" data-cy="claimAmounts">
      <h3 className="cd-section-title">Amounts</h3>
      {a ? (
        <>
          <div className="cd-amount-row">
            <span>Claimed</span>
            <b>{money(a.claimed)}</b>
          </div>
          <div className="cd-amount-row">
            <span>
              Deductible <span className="cd-muted">(clause 4.1)</span>
            </span>
            <b>− {money(a.deductible)}</b>
          </div>
          <div className="cd-amount-row">
            <span>
              {PERIL_LIMIT_WORDS[a.peril] ?? 'Limit'} <span className="cd-muted">(clause 5.1)</span>
            </span>
            {a.perilLimit == null ? <b className="cd-muted">Not covered</b> : <b>{money(a.perilLimit)}</b>}
          </div>
          <div className="cd-amount-row cd-amount-total" data-cy="payableMaximum">
            <span>Payable at most</span>
            <b>{money(a.payableMaximum)}</b>
          </div>
          <div className="cd-amount-row">
            <span>Approved</span>
            {a.approved == null ? (
              <b className="cd-muted">Not yet</b>
            ) : (
              <b data-cy="amountApproved">
                {money(a.approved)}
                {approvedBy ? ` by ${approvedBy}` : ''}
              </b>
            )}
          </div>
          <div className="cd-note-box cd-muted">
            {a.perilLimit == null
              ? 'The policy does not cover this peril, so nothing is payable.'
              : `The amount claimed less the deductible, within the ${(PERIL_LIMIT_WORDS[a.peril] ?? 'limit').toLowerCase()}. Computed by the claims service from the policy.`}
            {!supervisor &&
              a.payableMaximum > a.adjusterLimit &&
              ` Above your approval limit of ${money(a.adjusterLimit)}: a supervisor approves.`}
          </div>
        </>
      ) : (
        <div className="cd-muted">Loading…</div>
      )}
    </section>
  );
};

/**
 * The approval a person records. Approving is a separate request, and the server decides whether this person may
 * approve this amount; the agent's draft is not an approval.
 */
export const RecordApproval = ({ claimId, onDecided }: { claimId: string | number; onDecided: () => void }) => {
  const [amount, setAmount] = useState('');
  const [error, setError] = useState<string | null>(null);

  const approve = async (event: React.FormEvent) => {
    event.preventDefault();
    setError(null);
    try {
      await axios.post(`api/claims/${claimId}/approval`, { amount: Number(amount) });
      setAmount('');
      onDecided();
    } catch (e) {
      const status = httpStatus(e);
      const reason = httpReason(e);
      setError(status === 403 ? 'Refused: this amount is above your approval limit. The supervisor approves.' : `Not approved: ${reason}`);
    }
  };

  return (
    <section className="cd-card cd-side-card" aria-label="Record approval">
      <h3 className="cd-section-title">Record approval</h3>
      <Form onSubmit={approve}>
        <InputGroup>
          <InputGroup.Text>Approve $</InputGroup.Text>
          <Form.Control
            value={amount}
            onChange={e => setAmount(e.target.value)}
            placeholder="Amount"
            aria-label="Amount to approve"
            data-cy="approvalAmount"
          />
          <Button type="submit" variant="primary" disabled={!amount.trim()} data-cy="approvalSubmit">
            Record approval
          </Button>
        </InputGroup>
      </Form>
      {error && (
        <Alert variant="danger" className="mb-0" data-cy="approvalError">
          {error}
        </Alert>
      )}
    </section>
  );
};

export const WhatHappenedCard = ({ claim }: { claim: IClaim }) => (
  <section className="cd-card cd-side-card" aria-label="What happened">
    <h3 className="cd-section-title">What happened</h3>
    <div className="cd-prose">{claim.description}</div>
  </section>
);

export const EvidenceCard = ({ particulars }: { particulars: Particulars | null }) => {
  const evidence = particulars?.evidence ?? [];
  return (
    <section className="cd-card cd-side-card" aria-label="Evidence" data-cy="claimEvidence">
      <h3 className="cd-section-title">Evidence · {evidence.length}</h3>
      <div>
        {evidence.length === 0 && <div className="cd-muted">No evidence yet.</div>}
        {evidence.map(item => (
          <div key={item.id} className="cd-evidence-row">
            <span className="cd-tag">{EVIDENCE_KIND_WORDS[item.kind] ?? item.kind}</span>
            <span>{item.description || item.fileName}</span>
          </div>
        ))}
      </div>
    </section>
  );
};

/** Everyone on the claim, its assigned adjuster first, with whoever has the page open now, as the server says. */
export const peopleOnClaim = (people: PersonOnClaim[], here: Person[]): PersonOnClaim[] => [
  ...people,
  ...here
    .filter(person => !people.some(p => p.login === person.login))
    .map(person => ({ login: person.login, firstName: null, role: person.role, assigned: false })),
];

export const PeopleCard = ({ people, here, me }: { people: PersonOnClaim[]; here: Person[]; me: string }) => (
  <section className="cd-card cd-side-card" aria-label="People" data-cy="claimPeople">
    <h3 className="cd-section-title">People on this claim</h3>
    {peopleOnClaim(people, here).map(person => {
      const name = displayName(person.login, person.firstName);
      const role = person.role === 'supervisor' ? 'Supervisor' : 'Adjuster';
      return (
        <div key={person.login} className="cd-person" data-cy="person">
          <span className={`cd-avatar ${person.role === 'supervisor' ? 'supervisor' : ''}`} aria-hidden="true">
            {initial(name)}
          </span>
          <div className="flex-grow-1">
            {name}{' '}
            <span className="cd-muted">
              · {role}
              {person.assigned && ', assigned'}
              {person.login === me && ' (you)'}
            </span>
          </div>
          {here.some(h => h.login === person.login) && <span className="cd-pill ok">Here now</span>}
        </div>
      );
    })}
  </section>
);
