import dayjs from 'dayjs';

import { ClaimStatus } from 'app/shared/model/enumerations/claim-status.model';
import { Peril } from 'app/shared/model/enumerations/peril.model';
import { IPolicy } from 'app/shared/model/policy.model';
import { IUser } from 'app/shared/model/user.model';

export interface IClaim {
  id?: number;
  claimNumber?: string;
  status?: keyof typeof ClaimStatus;
  peril?: keyof typeof Peril;
  lossDate?: dayjs.Dayjs;
  reportedDate?: dayjs.Dayjs;
  description?: string;
  amountClaimed?: number;
  amountApproved?: number | null;
  assignedAdjuster?: IUser | null;
  policy?: IPolicy;
}

export const defaultValue: Readonly<IClaim> = {};
