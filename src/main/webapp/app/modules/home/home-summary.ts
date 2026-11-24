import { IClaim } from 'app/shared/model/claim.model';
import { capitalise, countWords, isOpen, personName } from 'app/shared/util/claims-desk';

/** The line under the greeting, computed from the claims the server gave this person. */
export const summaryLine = (claims: readonly IClaim[], waitingCount: number, supervisor: boolean) => {
  const open = claims.filter(isOpen);
  const parts = [supervisor ? teamLine(open) : ownLine(open.length)];
  if (waitingCount > 0) {
    parts.push(waitingLine(waitingCount, supervisor));
  }
  return parts.join(' ');
};

const ownLine = (count: number) => {
  if (count === 0) {
    return 'No open claims are yours right now.';
  }
  return count === 1 ? 'One claim is yours.' : `${capitalise(countWords(count))} claims are yours.`;
};

const teamLine = (open: readonly IClaim[]) => {
  if (open.length === 0) {
    return 'Your team has no claims open.';
  }
  const byAdjuster = new Map<string, number>();
  open.forEach(claim => {
    const who = claim.assignedAdjuster?.login ? `with ${personName(claim.assignedAdjuster.login)}` : 'unassigned';
    byAdjuster.set(who, (byAdjuster.get(who) ?? 0) + 1);
  });
  const shares = [...byAdjuster.entries()]
    .sort(([a, x], [b, y]) => y - x || a.localeCompare(b))
    .map(([who, count]) => `${countWords(count)} ${who}`);
  const claims = open.length === 1 ? 'one claim' : `${countWords(open.length)} claims`;
  return `Your team has ${claims} open: ${shares.join(', ')}.`;
};

const waitingLine = (count: number, supervisor: boolean) => {
  if (supervisor) {
    return count === 1
      ? 'One conversation is waiting for an answer.'
      : `${capitalise(countWords(count))} conversations are waiting for answers.`;
  }
  return count === 1 ? 'One is waiting for an answer in its conversation.' : `${capitalise(countWords(count))} are waiting for answers.`;
};

/** The claim to suggest for "Review a new claim": a new one first, otherwise the open claim reported longest ago. */
export const claimToReview = (claims: readonly IClaim[]): IClaim | undefined => {
  const byReportedOldest = (a: IClaim, b: IClaim) => String(a.reportedDate ?? '').localeCompare(String(b.reportedDate ?? ''));
  const submitted = claims.filter(c => c.status === 'SUBMITTED').sort(byReportedOldest);
  if (submitted.length > 0) {
    return submitted[0];
  }
  return claims.filter(isOpen).sort(byReportedOldest)[0];
};
