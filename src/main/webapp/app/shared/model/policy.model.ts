import dayjs from 'dayjs';

import { PolicyStatus } from 'app/shared/model/enumerations/policy-status.model';
import { IPolicyHolder } from 'app/shared/model/policy-holder.model';

export interface IPolicy {
  id?: number;
  policyNumber?: string;
  status?: keyof typeof PolicyStatus;
  startDate?: dayjs.Dayjs;
  endDate?: dayjs.Dayjs;
  deductible?: number;
  wordingFile?: string;
  policyHolder?: IPolicyHolder;
}

export const defaultValue: Readonly<IPolicy> = {};
