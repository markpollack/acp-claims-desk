import React from 'react';
import { Route } from 'react-router';

import ErrorBoundaryRoutes from 'app/shared/error/error-boundary-routes';

import Claim from './claim';
import ClaimDetail from './claim-detail';

const ClaimRoutes = () => (
  <ErrorBoundaryRoutes>
    <Route index element={<Claim />} />
    <Route path=":id" element={<ClaimDetail />} />
  </ErrorBoundaryRoutes>
);

export default ClaimRoutes;
