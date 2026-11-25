import { ReducersMapObject } from '@reduxjs/toolkit';

import entitiesReducers from 'app/entities/reducers';
import loadingBar from 'app/shared/reducers/loading-bar';

import authentication from './authentication';
import needsYou from './needs-you';

const rootReducer: ReducersMapObject = {
  authentication,
  loadingBar,
  needsYou,
  ...entitiesReducers,
};

export default rootReducer;
