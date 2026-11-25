import { describe, expect, it } from 'vitest';
import React from 'react';

import { render } from '@testing-library/react';

import { AmountsCard, type Particulars } from './claim-cards';

const particulars = (approved: number | null): Particulars =>
  ({
    policyHolder: 'Dana Whitfield',
    amounts: {
      claimed: 38500,
      deductible: 1000,
      peril: 'FIRE',
      perilLimit: 150000,
      payableMaximum: 37500,
      approved,
      adjusterLimit: 10000,
    },
    evidence: [],
    people: [],
  }) as Particulars;

describe('the amounts card', () => {
  it('says who approved the amount, from the decision the claims service recorded', () => {
    const { container } = render(<AmountsCard particulars={particulars(37500)} supervisor approvedBy="Alice" />);
    expect(container.querySelector('[data-cy="amountApproved"]')?.textContent).toBe('$37,500 by Alice');
  });

  it('says not yet before an approval', () => {
    const { getByText } = render(<AmountsCard particulars={particulars(null)} supervisor={false} />);
    expect(getByText('Not yet')).toBeTruthy();
  });
});
