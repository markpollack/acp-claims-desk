import React from 'react';
import { NavItem, NavLink, NavbarBrand } from 'react-bootstrap';
import { NavLink as Link } from 'react-router';

import { faHome } from '@fortawesome/free-solid-svg-icons';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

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
