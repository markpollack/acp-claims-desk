import React from 'react';
import { Route } from 'react-router';

import ErrorBoundaryRoutes from 'app/shared/error/error-boundary-routes';
import PageNotFound from 'app/shared/error/page-not-found';

import Claim from './claim';

export default () => {
  return (
    <div>
      <ErrorBoundaryRoutes>
        <Route path="/claim/*" element={<Claim />} />
        <Route path="*" element={<PageNotFound />} />
      </ErrorBoundaryRoutes>
    </div>
  );
};
