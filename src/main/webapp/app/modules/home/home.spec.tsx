import { afterEach, describe, expect, it } from 'vitest';
import React from 'react';
import { MemoryRouter } from 'react-router';

import { act, render, screen, waitFor } from '@testing-library/react';
import { vi } from 'vitest';
import { Provider } from 'react-redux';

import { meEvent } from 'app/shared/reducers/needs-you';
import { ALICE, BOB, BOBS_CLAIMS, PLAIN_USER, SAMPLE_CLAIMS } from 'app/shared/util/claims-desk.fixture';
import { serve, storeFor } from 'app/shared/util/claims-desk.test-store';

import Home from './home';

const renderHome = (account?: Record<string, unknown>, store = storeFor(account)) =>
  render(
    <Provider store={store}>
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
    const { container } = renderHome(PLAIN_USER);
    expect(container.textContent).toContain('signed in as user');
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

  it('greets a supervisor with the team, and nothing waiting for her', async () => {
    serve(SAMPLE_CLAIMS);
    const { container } = renderHome(ALICE);

    await waitFor(() => expect(screen.getByText('Your team has five claims open: three with Bob, two with Doug.')).toBeTruthy());
    expect(screen.getByRole('heading', { level: 1 }).textContent).toMatch(/What are we working on today\?$/);
    const titles = [...container.querySelectorAll('.cd-task-title')].map(t => t.textContent);
    expect(titles).toEqual(['Approvals', "Your team's claims", 'Check a decision']);
    expect(container.textContent).not.toContain('Waiting for you');
    expect(container.querySelector('.cd-waiting')).toBeNull();
    expect(screen.getByRole('heading', { level: 2 }).textContent).toBe("Your team's claims");
    expect(screen.getByRole('columnheader', { name: 'Adjuster' })).toBeTruthy();
  });

  it('puts the approval waiting for a supervisor first, and the table says it waits on her', async () => {
    serve(SAMPLE_CLAIMS, [
      { claimId: 5, claimNumber: 'CLM-2026-0005', kind: 'approval', amount: '37500', requiredRole: 'supervisor', needsMe: true },
    ]);
    const store = storeFor(ALICE);
    const { container } = renderHome(ALICE, store);
    act(() => {
      store.dispatch(
        meEvent({
          event: 'needs-you',
          data: {
            at: '2026-11-24T09:53:00',
            claimId: 5,
            claimNumber: 'CLM-2026-0005',
            requestId: 'a1',
            title: 'Approve',
            amount: '37500',
            kind: 'approval',
          },
        }),
      );
    });

    expect(screen.getByRole('heading', { level: 1 }).textContent).toMatch(
      /^Good (morning|afternoon|evening), Alice\. One approval is waiting for you\.$/,
    );
    await waitFor(() => expect(screen.getByText('Your team has five claims open: three with Bob, two with Doug.')).toBeTruthy());
    const card = container.querySelector('[data-cy="homeNeedsYou"]');
    expect(screen.getByRole('heading', { name: 'Waiting for you' })).toBeTruthy();
    expect(card?.textContent).toContain('Approve $37,500 for CLM-2026-0005');
    expect(card?.textContent).toContain('Grace Lin · Fire');
    expect(card?.textContent).toContain("Asked by the agent in Bob's conversation at 09:53.");
    expect(card?.querySelector('a')?.textContent).toBe('Open the conversation');
    expect(card?.querySelector('a')?.getAttribute('href')).toBe('/claim/5');
    // Her own approval is not repeated in the strip
    expect(container.querySelector('[data-cy="homeWaiting"]')).toBeNull();
    expect(container.querySelector('a.cd-task')?.getAttribute('href')).toBe('/claim/5');
    await waitFor(() => {
      const row = [...container.querySelectorAll('tbody tr')].find(r => r.textContent?.includes('CLM-2026-0005'));
      expect(row?.lastElementChild?.textContent).toBe('You');
    });
  });

  it('tells an adjuster his claim waits for supervisor approval', async () => {
    serve(BOBS_CLAIMS, [
      { claimId: 5, claimNumber: 'CLM-2026-0005', kind: 'approval', amount: '37500', requiredRole: 'supervisor', needsMe: false },
    ]);
    const { container } = renderHome(BOB);
    await waitFor(() => expect(container.querySelector('[data-cy="homeWaiting"]')).toBeTruthy());
    const waiting = container.querySelector('[data-cy="homeWaiting"]');
    expect(waiting?.textContent).toContain('CLM-2026-0005 is waiting for supervisor approval');
    expect(waiting?.textContent).toContain('The agent asked a supervisor to approve $37,500.');
    const row = [...container.querySelectorAll('tbody tr')].find(r => r.textContent?.includes('CLM-2026-0005'));
    expect(row?.lastElementChild?.textContent).toBe('Supervisor approval');
    expect(container.textContent).not.toContain('Waiting for you');
  });
});
