import React from 'react';
import { Route } from 'react-router';

import ErrorBoundaryRoutes from 'app/shared/error/error-boundary-routes';
import PageNotFound from 'app/shared/error/page-not-found';

import Claim from './claim';
import ClaimNote from './claim-note';
import Conversation from './conversation';
import Coverage from './coverage';
import Evidence from './evidence';
import Policy from './policy';
import PolicyHolder from './policy-holder';
/* jhipster-needle-add-route-import - JHipster will add routes here */

export default () => {
  return (
    <div>
      <ErrorBoundaryRoutes>
        {/* prettier-ignore */}
        <Route path="/policy-holder/*" element={<PolicyHolder />} />
        <Route path="/policy/*" element={<Policy />} />
        <Route path="/coverage/*" element={<Coverage />} />
        <Route path="/claim/*" element={<Claim />} />
        <Route path="/evidence/*" element={<Evidence />} />
        <Route path="/claim-note/*" element={<ClaimNote />} />
        <Route path="/conversation/*" element={<Conversation />} />
        {/* jhipster-needle-add-route-path - JHipster will add routes here */}
        <Route path="*" element={<PageNotFound />} />
      </ErrorBoundaryRoutes>
    </div>
  );
};
