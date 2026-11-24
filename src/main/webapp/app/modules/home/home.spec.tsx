import { afterEach, describe, expect, it } from 'vitest';
import React from 'react';
import { MemoryRouter } from 'react-router';

import { render, screen, waitFor } from '@testing-library/react';
import { vi } from 'vitest';
import { Provider } from 'react-redux';

import { ADMIN, ALICE, BOB, BOBS_CLAIMS, SAMPLE_CLAIMS } from 'app/shared/util/claims-desk.fixture';
import { serve, storeFor } from 'app/shared/util/claims-desk.test-store';

import Home from './home';

const renderHome = (account?: Record<string, unknown>) =>
  render(
    <Provider store={storeFor(account)}>
      <MemoryRouter>
        <Home />
      </MemoryRouter>
    </Provider>,
  );

describe('Home', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('asks a signed-out visitor to sign in, without the JHipster welcome', () => {
    const { container } = renderHome();
    expect(screen.getByRole('link', { name: 'Sign in' }).getAttribute('href')).toBe('/login');
    expect(container.textContent).not.toContain('Java Hipster');
  });

  it('shows a plain page to an account that reaches no claims', () => {
    const get = serve([]);
    const { container } = renderHome(ADMIN);
    expect(container.textContent).toContain('signed in as admin');
    expect(container.querySelector('.cd-task')).toBeNull();
    expect(get).not.toHaveBeenCalled();
  });

  it('greets an adjuster with his claims, his tasks and what is waiting', async () => {
    serve(BOBS_CLAIMS, [{ claimId: 5, claimNumber: 'CLM-2026-0005' }]);
    const { container } = renderHome(BOB);

    expect(screen.getByRole('heading', { level: 1 }).textContent).toMatch(
      /^Good (morning|afternoon|evening), Bob\. What are we working on today\?$/,
    );
    await waitFor(() => expect(screen.getByText('Three claims are yours. One is waiting for an answer in its conversation.')).toBeTruthy());

    const tasks = [...container.querySelectorAll('a.cd-task')];
    expect(tasks.map(t => t.querySelector('.cd-task-title')?.textContent)).toEqual([
      'Review a new claim',
      'Is it covered?',
      "What's missing?",
      'Draft a decision',
    ]);
    expect(tasks[0].getAttribute('href')).toBe('/claim/3');
    expect(tasks[0].textContent).toContain('CLM-2026-0003 · Storm, in review');
    expect(tasks[1].getAttribute('href')).toBe('/claim');

    const waiting = container.querySelector('.cd-waiting');
    expect(waiting?.textContent).toContain('CLM-2026-0005 is waiting for an answer');
    expect(waiting?.textContent).toContain('Grace Lin · Fire');
    expect(waiting?.querySelector('a')?.getAttribute('href')).toBe('/claim/5');

    expect(screen.getByRole('heading', { level: 2 }).textContent).toBe('My claims');
    expect(container.querySelector('table')?.textContent).toContain('$38,500');
  });

  it('greets a supervisor with the team, and no approvals yet', async () => {
    serve(SAMPLE_CLAIMS);
    const { container } = renderHome(ALICE);

    await waitFor(() => expect(screen.getByText('Your team has five claims open: three with Bob, two with Doug.')).toBeTruthy());
    const titles = [...container.querySelectorAll('.cd-task-title')].map(t => t.textContent);
    expect(titles).toEqual(["Your team's claims", 'Check a decision']);
    expect(container.textContent).not.toContain('Approv');
    expect(container.querySelector('.cd-waiting')).toBeNull();
    expect(screen.getByRole('heading', { level: 2 }).textContent).toBe("Your team's claims");
    expect(screen.getByRole('columnheader', { name: 'Adjuster' })).toBeTruthy();
  });
});
