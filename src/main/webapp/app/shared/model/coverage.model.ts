import { Peril } from 'app/shared/model/enumerations/peril.model';
import { IPolicy } from 'app/shared/model/policy.model';

export interface ICoverage {
  id?: number;
  peril?: keyof typeof Peril;
  coverageLimit?: number;
  policy?: IPolicy;
}

export const defaultValue: Readonly<ICoverage> = {};
