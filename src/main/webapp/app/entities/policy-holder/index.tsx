import React from 'react';
import { Route } from 'react-router';

import ErrorBoundaryRoutes from 'app/shared/error/error-boundary-routes';

import PolicyHolder from './policy-holder';
import PolicyHolderDeleteDialog from './policy-holder-delete-dialog';
import PolicyHolderDetail from './policy-holder-detail';
import PolicyHolderUpdate from './policy-holder-update';

const PolicyHolderRoutes = () => (
  <ErrorBoundaryRoutes>
    <Route index element={<PolicyHolder />} />
    <Route path="new" element={<PolicyHolderUpdate />} />
    <Route path=":id">
      <Route index element={<PolicyHolderDetail />} />
      <Route path="edit" element={<PolicyHolderUpdate />} />
      <Route path="delete" element={<PolicyHolderDeleteDialog />} />
    </Route>
  </ErrorBoundaryRoutes>
);

export default PolicyHolderRoutes;
