import { type IClaim } from 'app/shared/model/claim.model';

import { daysToReport, shortDay } from './claim-words';

/** Clause 6.1 of the HomeGuard wording: a loss is reported within 30 days. */
export const REPORTING_DAYS = 30;

/** A way into an empty conversation: a title, a line saying what it does, and the message it puts in the input box. */
export interface StartingPoint {
  key: string;
  title: string;
  line: string;
  message: string;
  /** Computed from the claim's own data, and worth a look first. */
  flagged?: boolean;
}

/**
 * The late-report starting point, computed by code from the claim's dates: only when the report came more than
 * {@link REPORTING_DAYS} days after the loss.
 */
export const lateReport = (claim: IClaim): StartingPoint | null => {
  const days = daysToReport(claim);
  if (days == null || days <= REPORTING_DAYS) return null;
  const facts = `Loss ${shortDay(claim.lossDate)}, reported ${shortDay(claim.reportedDate)}: ${days} days. Clause 6.1 asks for ${REPORTING_DAYS}.`;
  return {
    key: 'late-report',
    title: 'Was it reported in time?',
    line: facts,
    message: `Was it reported in time? ${facts}`,
    flagged: true,
  };
};

/** The starting points for this claim: is it covered, the late report when there is one, what's missing, the draft. */
export const startingPoints = (claim: IClaim): StartingPoint[] => {
  const late = lateReport(claim);
  return [
    {
      key: 'covered',
      title: 'Is this covered?',
      line: 'Check it against the HomeGuard wording, clause by clause.',
      message: 'Is this covered?',
    },
    ...(late ? [late] : []),
    {
      key: 'missing',
      title: 'What evidence is missing?',
      line: 'Is there enough to show what happened and what it cost?',
      message: 'What evidence is missing?',
    },
    {
      key: 'draft',
      title: 'Draft the decision',
      line: 'A recommendation memo for the file. You decide.',
      message: 'Draft the decision.',
    },
  ];
};
