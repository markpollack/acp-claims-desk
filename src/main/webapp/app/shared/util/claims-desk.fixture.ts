import { IClaim } from 'app/shared/model/claim.model';

// The five sample claims as GET /api/claims returns them, for the client specs.

const claim = (
  id: number,
  peril: IClaim['peril'],
  reportedDate: string,
  amountClaimed: number,
  adjuster: string,
  holder: string,
  status: IClaim['status'] = 'IN_REVIEW',
): IClaim => ({
  id,
  claimNumber: `CLM-2026-000${id}`,
  status,
  peril,
  reportedDate: reportedDate as any,
  amountClaimed,
  assignedAdjuster: { id: adjuster === 'bob' ? 3 : 4, login: adjuster },
  policy: { id, policyNumber: `HG-00000${id}`, policyHolder: { id, name: holder } },
});

export const SAMPLE_CLAIMS: IClaim[] = [
  claim(1, 'WATER', '2026-10-27', 6705, 'bob', 'Priya Raman'),
  claim(2, 'WATER', '2026-11-04', 4200, 'doug', 'Tom Okafor'),
  claim(3, 'STORM', '2026-10-15', 5500, 'bob', 'Elena Petrova'),
  claim(4, 'WATER', '2026-10-12', 7900, 'doug', 'James Whitfield'),
  claim(5, 'FIRE', '2026-11-09', 38500, 'bob', 'Grace Lin'),
];

export const BOBS_CLAIMS = SAMPLE_CLAIMS.filter(c => c.assignedAdjuster?.login === 'bob');

export const BOB = { login: 'bob', firstName: 'Bob', activated: true, authorities: ['ROLE_USER', 'ROLE_ADJUSTER'] };
export const ALICE = { login: 'alice', firstName: 'Alice', activated: true, authorities: ['ROLE_USER', 'ROLE_SUPERVISOR'] };
export const ADMIN = { login: 'admin', firstName: 'Administrator', activated: true, authorities: ['ROLE_USER', 'ROLE_ADMIN'] };
