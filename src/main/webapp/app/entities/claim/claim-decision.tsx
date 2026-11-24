import React, { useEffect, useState } from 'react';
import { Alert, Button, Form, InputGroup } from 'react-bootstrap';

import axios from 'axios';

import { type IClaimNote } from 'app/shared/model/claim-note.model';

/**
 * The claim's timeline, and the approval a person records. The agent's decision draft joins the timeline as a note
 * when someone allows its write; that is not an approval. Approving is a separate request, and the server decides
 * whether this person may approve this amount.
 */
export const ClaimDecision = ({ claimId, version, onDecided }: { claimId: string | number; version: number; onDecided: () => void }) => {
  const [notes, setNotes] = useState<IClaimNote[]>([]);
  const [amount, setAmount] = useState('');
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    axios
      .get<IClaimNote[]>(`api/claims/${claimId}/timeline`)
      .then(response => setNotes(response.data))
      .catch(() => setNotes([]));
  }, [claimId, version]);

  const approve = async (event: React.FormEvent) => {
    event.preventDefault();
    setError(null);
    try {
      await axios.post(`api/claims/${claimId}/approval`, { amount: Number(amount) });
      setAmount('');
      onDecided();
    } catch (e) {
      const status = e.response?.status;
      const reason = typeof e.response?.data === 'string' ? e.response.data : e.message;
      setError(status === 403 ? 'Refused: this amount is above your approval limit. The supervisor approves.' : `Not approved: ${reason}`);
    }
  };

  return (
    <div className="mb-3">
      <h4>Timeline</h4>
      {notes.length === 0 && <p className="text-muted">No notes yet.</p>}
      {notes.map(note => (
        <div key={note.id} className="mb-2" data-cy="timelineNote">
          <strong>{note.kind === 'AGENT_SUMMARY' ? 'Agent draft' : note.kind}</strong> <span className="text-muted">{note.author}</span>
          <div style={{ whiteSpace: 'pre-wrap' }}>{note.body}</div>
        </div>
      ))}
      <Form onSubmit={approve} className="mt-3">
        <InputGroup>
          <InputGroup.Text>Approve $</InputGroup.Text>
          <Form.Control value={amount} onChange={e => setAmount(e.target.value)} placeholder="amount payable" data-cy="approvalAmount" />
          <Button type="submit" variant="primary" disabled={!amount.trim()} data-cy="approvalSubmit">
            Record approval
          </Button>
        </InputGroup>
      </Form>
      {error && (
        <Alert variant="danger" className="mt-2" data-cy="approvalError">
          {error}
        </Alert>
      )}
    </div>
  );
};

export default ClaimDecision;
