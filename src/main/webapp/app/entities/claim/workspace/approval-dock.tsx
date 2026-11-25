import React, { useState } from 'react';
import { Alert, Button } from 'react-bootstrap';

import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { andList, clock, money } from './claim-words';
import { type PermissionRequest } from './thread';
import { type Names, approvalQuestion, roleWords } from './thread-view';

/**
 * Whether this person holds the role the request is addressed to, as the server decides it: a supervisor answers an
 * adjuster's approval too. The server checks it again when they answer.
 */
export const mayAnswer = (request: PermissionRequest, myRole: string | null | undefined): boolean =>
  !request.requiredRole || request.requiredRole === myRole || (request.requiredRole === 'adjuster' && myRole === 'supervisor');

/** "the agent in Bob's turn": whose message the agent was answering when it asked. */
const turnWords = (askedIn: string | null, names: Names): string => (askedIn ? `the agent in ${names.name(askedIn)}'s turn` : 'the agent');

/** Who was told about a request for a supervisor: the supervisors the page knows of, else "a supervisor". */
const toldWords = (request: PermissionRequest, names: Names): string => {
  const told = request.requiredRole === 'supervisor' ? (names.supervisors ?? []).filter(s => s !== names.me) : [];
  return told.length
    ? `${andList(told.map(names.name))} ${told.length === 1 ? 'has' : 'have'} been told`
    : `${roleWords(request.requiredRole)} has been told`;
};

/**
 * The agent's approval request, docked above the input box while it waits. Everyone in the conversation sees it. The
 * person who holds the role it is addressed to can approve or decline; their answer is their own request to the claims
 * service, which checks their role and the amount and records the decision before the agent hears the outcome. When
 * the service refuses, its reason shows here and the request stays docked.
 */
export const ApprovalDock = ({
  request,
  askedIn,
  names,
  myRole,
  claimNumber,
  adjusterLimit,
  onAnswer,
}: {
  request: PermissionRequest;
  askedIn: string | null;
  names: Names;
  myRole: string | null | undefined;
  claimNumber?: string;
  adjusterLimit?: number | null;
  /** Sends the answer; resolves to the reason it was refused, or null when the server took it. */
  onAnswer: (request: PermissionRequest, allow: boolean) => Promise<string | null>;
}) => {
  const [sending, setSending] = useState(false);
  const [refusal, setRefusal] = useState<string | null>(null);
  const mine = mayAnswer(request, myRole);
  const asked = `Asked by ${turnWords(askedIn, names)}${request.at ? `, ${clock(request.at)}` : ''}.`;
  const limit =
    request.requiredRole === 'supervisor' && adjusterLimit != null
      ? ` Above the adjuster's ${money(adjusterLimit)} limit, so a supervisor decides.`
      : '';

  const answer = async (allow: boolean) => {
    setSending(true);
    setRefusal(null);
    const reason = await onAnswer(request, allow);
    setRefusal(reason);
    setSending(false);
  };

  return (
    <div className={`cd-dock ${mine ? 'mine' : ''}`} role="group" aria-label="Approval request" data-cy="approvalDock">
      <div className="d-flex flex-wrap align-items-center gap-2">
        <FontAwesomeIcon icon="shield-halved" className="cd-dock-icon" aria-hidden="true" />
        <span className="cd-dock-title flex-grow-1">{approvalQuestion(request, claimNumber)}</span>
        <span className="cd-pill wait" data-cy="approvalNeeds">
          {mine ? 'Needs you' : `Needs ${roleWords(request.requiredRole)}`}
        </span>
      </div>
      {mine ? (
        <>
          <div className="small">
            {asked}
            {limit} Your answer goes to the claims service, which checks your role and the amount; the agent only hears the outcome.
          </div>
          <div className="d-flex flex-wrap gap-2">
            <Button variant="success" disabled={sending} onClick={() => answer(true)} data-cy="approvalApprove">
              Approve {money(request.amount)}
            </Button>
            <Button variant="outline-secondary" disabled={sending} onClick={() => answer(false)} data-cy="approvalDecline">
              Decline
            </Button>
          </div>
        </>
      ) : (
        <div className="small">
          {asked} Only {roleWords(request.requiredRole)} can answer; {toldWords(request, names)}.
        </div>
      )}
      {refusal && (
        <Alert variant="danger" className="py-2 mb-0 small" data-cy="approvalRefusal">
          {refusal}
        </Alert>
      )}
    </div>
  );
};

export default ApprovalDock;
