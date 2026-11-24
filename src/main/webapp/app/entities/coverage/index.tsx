import React from 'react';
import { Route } from 'react-router';

import ErrorBoundaryRoutes from 'app/shared/error/error-boundary-routes';

import Coverage from './coverage';
import CoverageDeleteDialog from './coverage-delete-dialog';
import CoverageDetail from './coverage-detail';
import CoverageUpdate from './coverage-update';

const CoverageRoutes = () => (
  <ErrorBoundaryRoutes>
    <Route index element={<Coverage />} />
    <Route path="new" element={<CoverageUpdate />} />
    <Route path=":id">
      <Route index element={<CoverageDetail />} />
      <Route path="edit" element={<CoverageUpdate />} />
      <Route path="delete" element={<CoverageDeleteDialog />} />
    </Route>
  </ErrorBoundaryRoutes>
);

export default CoverageRoutes;
