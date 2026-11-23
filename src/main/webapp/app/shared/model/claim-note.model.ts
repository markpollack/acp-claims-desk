import dayjs from 'dayjs';

import { IClaim } from 'app/shared/model/claim.model';
import { NoteKind } from 'app/shared/model/enumerations/note-kind.model';

export interface IClaimNote {
  id?: number;
  author?: string;
  kind?: keyof typeof NoteKind;
  body?: string;
  createdAt?: dayjs.Dayjs;
  claim?: IClaim;
}

export const defaultValue: Readonly<IClaimNote> = {};
