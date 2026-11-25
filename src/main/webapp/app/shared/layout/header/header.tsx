import './header.scss';

import React, { useEffect, useRef } from 'react';
import { Nav, Navbar } from 'react-bootstrap';

import LoadingBar, { LoadingBarRef } from 'react-top-loading-bar';

import { useAppSelector } from 'app/config/store';
import { deskRole, firstName } from 'app/shared/util/claims-desk';
import { useMeEvents } from 'app/shared/util/me-events';
import { AccountMenu, AdminMenu, EntitiesMenu } from '../menus';

import { Bell, Brand, ClaimsLink, Home, Me } from './header-components';

export interface IHeaderProps {
  isAuthenticated: boolean;
  isAdmin: boolean;
  ribbonEnv: string;
  isInProduction: boolean;
  isOpenAPIEnabled: boolean;
}

const Header = (props: IHeaderProps) => {
  const loadingBarRef = useRef<LoadingBarRef>(null);
  const loadingCount = useAppSelector(state => state.loadingBar.count);
  const account = useAppSelector(state => state.authentication.account);
  const role = deskRole(account);
  const onTheDesk = props.isAuthenticated && !!role;
  const needsYou = useAppSelector(state => state.needsYou.items);
  useMeEvents(onTheDesk);

  useEffect(() => {
    if (loadingCount > 0) {
      loadingBarRef.current?.continuousStart();
    } else {
      loadingBarRef.current?.complete();
    }
  }, [loadingCount]);

  const renderDevRibbon = () =>
    !props.isInProduction && (
      <div className="ribbon dev">
        <a href="">Development</a>
      </div>
    );

  /* jhipster-needle-add-element-to-menu - JHipster will add new menu items here */

  return (
    <div id="app-header">
      {renderDevRibbon()}
      <LoadingBar ref={loadingBarRef} className="loading-bar" color="#009cd8" />
      <Navbar data-cy="navbar" data-bs-theme="dark" expand="md" fixed="top" className="jh-navbar" collapseOnSelect>
        <Brand />
        <Navbar.Toggle aria-controls="header-tabs" aria-label="Menu" />
        <Navbar.Collapse id="header-tabs">
          <Nav className="me-auto">
            <Home />
            {props.isAuthenticated && role && <ClaimsLink supervisor={role === 'Supervisor'} />}
          </Nav>
          <Nav className="align-items-md-center">
            {onTheDesk && (role === 'Supervisor' || needsYou.length > 0) && <Bell items={needsYou} />}
            {props.isAuthenticated && account?.login && <Me name={firstName(account)} role={role} />}
            {props.isAuthenticated && (props.isAdmin || role === 'Supervisor') && <EntitiesMenu />}
            {props.isAuthenticated && props.isAdmin && (
              <AdminMenu showOpenAPI={props.isOpenAPIEnabled} showDatabase={!props.isInProduction} />
            )}
            <AccountMenu isAuthenticated={props.isAuthenticated} />
          </Nav>
        </Navbar.Collapse>
      </Navbar>
    </div>
  );
};

export default Header;
