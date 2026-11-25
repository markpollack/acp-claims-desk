import React from 'react';
import { NavItem, NavLink, NavbarBrand } from 'react-bootstrap';
import { NavLink as Link, Link as PlainLink } from 'react-router';

import { faBell, faHome } from '@fortawesome/free-solid-svg-icons';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { type NeedsYou } from 'app/shared/reducers/needs-you';

export const BrandIcon = () => (
  <span className="brand-mark" aria-hidden="true">
    C
  </span>
);

export const Brand = () => (
  <NavbarBrand as={Link} to="/" className="brand-logo">
    <BrandIcon />
    <span className="brand-title">Claims Desk</span>
  </NavbarBrand>
);

export const Home = () => (
  <NavItem>
    <NavLink as={Link} to="/" end className="d-flex align-items-center">
      <FontAwesomeIcon icon={faHome} />
      <span>Home</span>
    </NavLink>
  </NavItem>
);

/** The claims list, named for the person: "My claims" or, for a supervisor, "Team's claims". */
export const ClaimsLink = ({ supervisor }: { supervisor: boolean }) => (
  <NavItem>
    <NavLink as={Link} to="/claim" className="d-flex align-items-center" data-cy="claimsLink">
      <span>{supervisor ? "Team's claims" : 'My claims'}</span>
    </NavLink>
  </NavItem>
);

/** Who is signed in: initials, first name and role on the desk. */
export const Me = ({ name, role }: { name: string; role: string | null }) => (
  <NavItem className="d-flex align-items-center header-me" data-cy="headerMe">
    <span className={`cd-avatar${role === 'Supervisor' ? ' supervisor' : ''}`} aria-hidden="true">
      {name.charAt(0).toUpperCase()}
    </span>
    <span>{role ? `${name} · ${role}` : name}</span>
  </NavItem>
);

/** What needs this person, in words, for the bell's label. */
export const bellLabel = (count: number) => {
  if (count === 0) return 'Nothing needs you';
  return count === 1 ? '1 request needs you' : `${count} requests need you`;
};

/**
 * The bell: how many requests this person may answer, from their own event stream. It opens the claim that asked
 * (the home page when several wait); the answer is given in that claim's conversation.
 */
export const Bell = ({ items }: { items: readonly NeedsYou[] }) => {
  const claims = new Set(items.map(i => i.claimId));
  const to = claims.size === 1 ? `/claim/${items[0].claimId}` : '/';
  return (
    <NavItem>
      <NavLink
        as={PlainLink}
        to={to}
        className="cd-bell"
        aria-label={bellLabel(items.length)}
        title={bellLabel(items.length)}
        data-cy="bell"
      >
        <FontAwesomeIcon icon={faBell} aria-hidden="true" />
        {items.length > 0 && (
          <span className="cd-bell-count" aria-hidden="true" data-cy="bellCount">
            {items.length}
          </span>
        )}
      </NavLink>
    </NavItem>
  );
};
