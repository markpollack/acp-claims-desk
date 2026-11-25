import { beforeEach, describe, expect, it, vi } from 'vitest';
import React from 'react';
import { MemoryRouter } from 'react-router';

import { act, render } from '@testing-library/react';
import { Provider } from 'react-redux';

import { ALICE, BOB } from 'app/shared/util/claims-desk.fixture';
import { storeFor } from 'app/shared/util/claims-desk.test-store';
import { openEventStream } from 'app/shared/util/event-stream';

import Header from './header';

vi.mock('app/shared/util/event-stream', () => ({ openEventStream: vi.fn(() => Promise.resolve()) }));

describe('Header', () => {
  let mountedWrapper;
  const devProps = {
    isAuthenticated: true,
    isAdmin: true,
    ribbonEnv: 'dev',
    isInProduction: false,
    isOpenAPIEnabled: true,
  };
  const prodProps = {
    ...devProps,
    ribbonEnv: 'prod',
    isInProduction: true,
    isOpenAPIEnabled: false,
  };
  const userProps = {
    ...prodProps,
    isAdmin: false,
  };
  const guestProps = {
    ...prodProps,
    isAdmin: false,
    isAuthenticated: false,
  };

  const wrapper = (props = devProps, account?: Record<string, unknown>) => {
    if (!mountedWrapper) {
      const store = storeFor(account);
      const { container } = render(
        <Provider store={store}>
          <MemoryRouter>
            <Header {...props} />
          </MemoryRouter>
        </Provider>,
      );
      mountedWrapper = container.innerHTML;
    }
    return mountedWrapper;
  };

  beforeEach(() => {
    mountedWrapper = undefined;
  });

  it('should render a Header component in dev profile with LoadingBar, Navbar, Nav and dev ribbon', () => {
    const html = wrapper();

    // Find Navbar component
    expect(html).toContain('navbar');
    // Find AdminMenu component
    expect(html).toContain('admin-menu');
    // Find EntitiesMenu component
    expect(html).toContain('entity-menu');
    // Find AccountMenu component
    expect(html).toContain('account-menu');
    // Ribbon
    expect(html).toContain('ribbon');
  });

  it('should render a Header component in prod profile with LoadingBar, Navbar, Nav', () => {
    const html = wrapper(prodProps);

    // Find Navbar component
    expect(html).toContain('navbar');
    // Find AdminMenu component
    expect(html).toContain('admin-menu');
    // Find EntitiesMenu component
    expect(html).toContain('entity-menu');
    // Find AccountMenu component
    expect(html).toContain('account-menu');
    // No Ribbon
    expect(html).not.toContain('ribbon');
  });

  it('should render a Header component in prod profile with logged-in User', () => {
    const html = wrapper(userProps);

    // Find Navbar component
    expect(html).toContain('navbar');
    // Not find AdminMenu component
    expect(html).not.toContain('admin-menu');
    // Not find EntitiesMenu component: a plain user reaches no entity
    expect(html).not.toContain('entity-menu');
    // Find AccountMenu component
    expect(html).toContain('account-menu');
  });

  it('should render a Header component in prod profile with no logged-in User', () => {
    const html = wrapper(guestProps);

    // Find Navbar component
    expect(html).toContain('navbar');
    // Not find AdminMenu component
    expect(html).not.toContain('admin-menu');
    // Not find EntitiesMenu component
    expect(html).not.toContain('entity-menu');
    // Find AccountMenu component
    expect(html).toContain('account-menu');
  });

  it('names the desk and, for an adjuster, links to My claims with his name and role', () => {
    const html = wrapper(userProps, BOB);

    expect(html).toContain('Claims Desk');
    expect(html).not.toContain('Claimsdesk');
    expect(html).toContain('My claims');
    expect(html).toContain('href="/claim"');
    expect(html).toContain('Bob · Adjuster');
    // Adjusters reach only their claims, so no generated entity menu
    expect(html).not.toContain('entity-menu');
    expect(html).toContain('account-menu');
    // No bell while nothing needs him
    expect(html).not.toContain('fa-bell');
  });

  it("links a supervisor to the team's claims, with her name and role, and keeps the entity menu", () => {
    const html = wrapper(userProps, ALICE);

    expect(html).toContain("Team's claims");
    expect(html).toContain('Alice · Supervisor');
    expect(html).toContain('entity-menu');
    expect(html).not.toContain('admin-menu');
    // A quiet bell: nothing needs her yet
    expect(html).toContain('aria-label="Nothing needs you"');
    expect(html).not.toContain('cd-bell-count');
  });

  it("lights the bell from the person's own stream, links to the claim that asked, and clears it when settled", () => {
    let emit: (event: string, data: object) => void = () => {};
    vi.mocked(openEventStream).mockImplementation((_url, onEvent) => {
      emit = (event, data) => act(() => onEvent({ event, data }));
      return Promise.resolve();
    });
    const page = render(
      <Provider store={storeFor(BOB)}>
        <MemoryRouter>
          <Header {...userProps} />
        </MemoryRouter>
      </Provider>,
    );
    expect(openEventStream).toHaveBeenCalledWith('api/me/events', expect.any(Function), expect.any(Function), expect.anything());
    expect(page.queryByLabelText('Nothing needs you')).toBeNull();

    emit('needs-you', {
      at: '2026-11-24T09:53:00Z',
      claimId: 5,
      claimNumber: 'CLM-2026-0005',
      requestId: 'a1',
      title: 'Approve',
      amount: '7500',
      kind: 'approval',
    });
    const bell = page.getByLabelText('1 request needs you');
    expect(bell.getAttribute('href')).toBe('/claim/5');
    expect(bell.textContent).toBe('1');

    emit('settled', { at: '2026-11-24T10:06:00Z', requestId: 'a1' });
    expect(page.queryByLabelText('1 request needs you')).toBeNull();
  });
});
