import { afterEach, describe, expect, it, vi } from 'vitest';
import React from 'react';
import { MemoryRouter } from 'react-router';

import { render, screen, waitFor, within } from '@testing-library/react';
import { Provider } from 'react-redux';

import { ALICE, BOB, BOBS_CLAIMS, SAMPLE_CLAIMS } from 'app/shared/util/claims-desk.fixture';
import { serve, storeFor } from 'app/shared/util/claims-desk.test-store';

import Claim from './claim';

const renderList = (account: Record<string, unknown>) =>
  render(
    <Provider store={storeFor(account)}>
      <MemoryRouter>
        <Claim />
      </MemoryRouter>
    </Provider>,
  );

describe('Claims list', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("shows an adjuster's claims in the business's words, without create, edit or delete", async () => {
    serve(BOBS_CLAIMS, [{ claimId: 5, claimNumber: 'CLM-2026-0005' }]);
    const { container } = renderList(BOB);

    expect(screen.getByRole('heading', { level: 1 }).textContent).toBe('My claims');
    await waitFor(() => expect(container.querySelectorAll('tbody tr')).toHaveLength(3));

    const headers = screen.getAllByRole('columnheader').map(h => h.textContent);
    expect(headers).toEqual(['Claim', 'Policyholder', 'Peril', 'Reported', 'Claimed', 'Status', 'Waiting on']);

    const rows = [...container.querySelectorAll('tbody tr')];
    const fire = within(rows[0] as HTMLElement);
    expect(fire.getByRole('link', { name: 'CLM-2026-0005' }).getAttribute('href')).toBe('/claim/5');
    expect(rows[0].textContent).toContain('Grace Lin');
    expect(rows[0].textContent).toContain('Fire');
    expect(rows[0].textContent).toContain('9 Nov 2026');
    expect(rows[0].querySelector('td.text-end')?.textContent).toBe('$38,500');
    expect(rows[0].querySelector('.cd-pill.review')?.textContent).toBe('In review');
    expect(rows[0].querySelector('.cd-pill.wait')?.textContent).toBe('Permission request');
    expect(rows[1].textContent).toContain('Escape of water');
    expect(rows[1].querySelector('.cd-pill.none')?.textContent).toBe('You');

    expect(container.querySelector('[data-cy="entityCreateButton"]')).toBeNull();
    expect(container.querySelector('[data-cy="entityEditButton"]')).toBeNull();
    expect(container.querySelector('[data-cy="entityDeleteButton"]')).toBeNull();
  });

  it("shows a supervisor the team's claims with an Adjuster column, and keeps the generated buttons", async () => {
    serve(SAMPLE_CLAIMS);
    const { container } = renderList(ALICE);

    expect(screen.getByRole('heading', { level: 1 }).textContent).toBe("Your team's claims");
    await waitFor(() => expect(container.querySelectorAll('tbody tr')).toHaveLength(5));
    expect(screen.getByRole('columnheader', { name: 'Adjuster' })).toBeTruthy();
    const dougs = [...container.querySelectorAll('tbody tr')].find(r => r.textContent?.includes('CLM-2026-0002'));
    expect(dougs?.textContent).toContain('Doug');
    expect(container.querySelector('[data-cy="entityCreateButton"]')).not.toBeNull();
    expect(container.querySelectorAll('[data-cy="entityEditButton"]')).toHaveLength(5);
    expect(container.querySelectorAll('[data-cy="entityDeleteButton"]')).toHaveLength(5);
  });
});
