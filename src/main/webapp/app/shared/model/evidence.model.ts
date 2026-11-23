import dayjs from 'dayjs';

import { IClaim } from 'app/shared/model/claim.model';
import { EvidenceKind } from 'app/shared/model/enumerations/evidence-kind.model';

export interface IEvidence {
  id?: number;
  kind?: keyof typeof EvidenceKind;
  fileName?: string;
  description?: string | null;
  uploadedAt?: dayjs.Dayjs;
  claim?: IClaim;
}

export const defaultValue: Readonly<IEvidence> = {};
