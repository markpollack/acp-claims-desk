import './home.scss';

import React, { useEffect, useRef } from 'react';
import { Link } from 'react-router';

import { useAppDispatch, useAppSelector } from 'app/config/store';
import { getEntities } from 'app/entities/claim/claim.reducer';
import { useWaitingClaims } from 'app/entities/claim/claim-waiting';
import ClaimsTable from 'app/entities/claim/claims-table';
import { type NeedsYou } from 'app/shared/reducers/needs-you';
import { deskRole, firstName, greeting } from 'app/shared/util/claims-desk';

import { summaryLine } from './home-summary';
import TaskCards, { adjusterTasks, supervisorTasks } from './task-cards';
import WaitingForYou, { needsYouLine } from './waiting-for-you';
import WaitingStrip from './waiting-strip';

const NO_NEEDS: NeedsYou[] = [];

/** Signed in, on the desk: the greeting, common tasks, what is waiting, and the person's claims. */
const DeskHome = ({ account, supervisor }: { account: any; supervisor: boolean }) => {
  const dispatch = useAppDispatch();
  const claims = useAppSelector(state => state.claim.entities);
  const loading = useAppSelector(state => state.claim.loading);
  const needsYou = useAppSelector(state => state.needsYou?.items ?? NO_NEEDS);
  const { waiting, refresh } = useWaitingClaims(true);
  // The person's own approvals are under "Waiting for you"; the strip shows the rest.
  const others = waiting.filter(w => !(w.kind === 'approval' && w.needsMe));

  useEffect(() => {
    dispatch(getEntities());
  }, []);

  // A request asked or settled changes what the claims wait on.
  const needsKey = needsYou.map((n: NeedsYou) => n.requestId).join(',');
  const lastNeedsKeyRef = useRef(needsKey);
  useEffect(() => {
    if (lastNeedsKeyRef.current !== needsKey) refresh();
    lastNeedsKeyRef.current = needsKey;
  }, [needsKey]);

  const tasks = supervisor ? supervisorTasks(needsYou[0]?.claimId) : adjusterTasks(claims);
  const listTitle = supervisor ? "Your team's claims" : 'My claims';

  return (
    <div className="cd-home">
      <section className="cd-home-intro">
        <h1 className="cd-home-greeting">
          {greeting()}, {firstName(account)}. {needsYou.length > 0 ? needsYouLine(needsYou.length) : 'What are we working on today?'}
        </h1>
        <p className="cd-muted cd-home-summary" data-cy="homeSummary">
          {loading && claims.length === 0 ? ' ' : summaryLine(claims, others.length, supervisor)}
        </p>
      </section>

      <WaitingForYou items={needsYou} claims={claims} />

      <TaskCards tasks={tasks} />

      <WaitingStrip waiting={others} claims={claims} />

      <section id="claims" className="cd-home-claims" aria-labelledby="home-claims-title">
        <h2 id="home-claims-title" className="cd-home-claims-title">
          {listTitle}
        </h2>
        {claims.length > 0 ? (
          <ClaimsTable claims={claims} waiting={waiting} viewerLogin={account?.login} team={supervisor} />
        ) : (
          !loading && <p className="cd-muted">{supervisor ? 'Your team has no claims.' : 'No claims are assigned to you.'}</p>
        )}
      </section>
    </div>
  );
};

/** Signed in without an adjuster or supervisor role (admin, user): no claims to show. */
const PlainHome = ({ account }: { account: any }) => (
  <div className="cd-home">
    <section className="cd-home-intro">
      <h1 className="cd-home-greeting">
        {greeting()}, {firstName(account)}.
      </h1>
      <p className="cd-muted cd-home-summary">
        You are signed in as {account.login}. Claims are shown to adjusters and supervisors; this account is neither, so it reaches no
        claims.
      </p>
    </section>
  </div>
);

/** Signed out: a sign-in prompt. */
const SignedOutHome = () => (
  <div className="cd-home">
    <section className="cd-home-intro">
      <h1 className="cd-home-greeting">Claims Desk</h1>
      <p className="cd-muted cd-home-summary">Sign in to work on your claims.</p>
      <div>
        <Link to="/login" className="btn btn-primary" data-cy="homeSignIn">
          Sign in
        </Link>
      </div>
    </section>
  </div>
);

export const Home = () => {
  const account = useAppSelector(state => state.authentication.account);

  if (!account?.login) {
    return <SignedOutHome />;
  }
  const role = deskRole(account);
  if (!role) {
    return <PlainHome account={account} />;
  }
  return <DeskHome account={account} supervisor={role === 'Supervisor'} />;
};

export default Home;
