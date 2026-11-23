import React from 'react';
import { Route } from 'react-router';

import ErrorBoundaryRoutes from 'app/shared/error/error-boundary-routes';

import ClaimNote from './claim-note';
import ClaimNoteDeleteDialog from './claim-note-delete-dialog';
import ClaimNoteDetail from './claim-note-detail';
import ClaimNoteUpdate from './claim-note-update';

const ClaimNoteRoutes = () => (
  <ErrorBoundaryRoutes>
    <Route index element={<ClaimNote />} />
    <Route path="new" element={<ClaimNoteUpdate />} />
    <Route path=":id">
      <Route index element={<ClaimNoteDetail />} />
      <Route path="edit" element={<ClaimNoteUpdate />} />
      <Route path="delete" element={<ClaimNoteDeleteDialog />} />
    </Route>
  </ErrorBoundaryRoutes>
);

export default ClaimNoteRoutes;
