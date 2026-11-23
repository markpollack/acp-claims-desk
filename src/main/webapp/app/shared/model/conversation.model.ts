import dayjs from 'dayjs';

import { IClaim } from 'app/shared/model/claim.model';
import { IUser } from 'app/shared/model/user.model';

export interface IConversation {
  id?: number;
  acpSessionId?: string | null;
  workingDirectory?: string;
  createdAt?: dayjs.Dayjs;
  participants?: IUser[] | null;
  claim?: IClaim;
}

export const defaultValue: Readonly<IConversation> = {};
