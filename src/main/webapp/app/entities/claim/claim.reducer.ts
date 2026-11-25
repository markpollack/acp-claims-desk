import { createAsyncThunk, isFulfilled, isPending } from '@reduxjs/toolkit';
import axios from 'axios';

import { IClaim, defaultValue } from 'app/shared/model/claim.model';
import { EntityState, createEntitySlice, serializeAxiosError } from 'app/shared/reducers/reducer.utils';

const initialState: EntityState<IClaim> = {
  loading: false,
  errorMessage: null,
  entities: [],
  entity: defaultValue,
  updating: false,
  updateSuccess: false,
};

const apiUrl = 'api/claims';

/** The claims this person may see (the server decides which). */
export const getEntities = createAsyncThunk(
  'claim/fetch_entity_list',
  async () => axios.get<IClaim[]>(`${apiUrl}?cacheBuster=${Date.now()}`),
  { serializeError: serializeAxiosError },
);

export const getEntity = createAsyncThunk('claim/fetch_entity', async (id: string | number) => axios.get<IClaim>(`${apiUrl}/${id}`), {
  serializeError: serializeAxiosError,
});

export const ClaimSlice = createEntitySlice({
  name: 'claim',
  initialState,
  extraReducers(builder) {
    builder
      .addCase(getEntity.fulfilled, (state, action) => {
        state.loading = false;
        state.entity = action.payload.data;
      })
      .addMatcher(isFulfilled(getEntities), (state, action) => {
        state.loading = false;
        state.entities = action.payload.data;
      })
      .addMatcher(isPending(getEntities, getEntity), state => {
        state.errorMessage = null;
        state.updateSuccess = false;
        state.loading = true;
      });
  },
});

export const { reset } = ClaimSlice.actions;

export default ClaimSlice.reducer;
