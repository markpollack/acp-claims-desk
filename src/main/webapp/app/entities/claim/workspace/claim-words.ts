import dayjs from 'dayjs';

import { type IClaim } from 'app/shared/model/claim.model';

/**
 * The claim page's own words: limits, evidence kinds, dates and names. Perils, statuses and money come from the desk's
 * shared words, `app/shared/util/claims-desk`, so the home page, the list and the claim page read the same.
 */
export { money, perilWords, statusPill, statusWords } from 'app/shared/util/claims-desk';

/** The peril's limit as the policy names it: "Fire limit". */
export const PERIL_LIMIT_WORDS: Record<string, string> = {
  WATER: 'Water limit',
  FIRE: 'Fire limit',
  STORM: 'Storm limit',
  THEFT: 'Theft limit',
};

export const EVIDENCE_KIND_WORDS: Record<string, string> = {
  INTAKE_NOTE: 'Note',
  STATEMENT: 'Statement',
  REPORT: 'Report',
  PHOTO: 'Photo',
  INVOICE: 'Invoice',
  ESTIMATE: 'Estimate',
};

/** "8 Nov 2026". */
export const day = (date: dayjs.ConfigType): string => dayjs(date).format('D MMM YYYY');

/** "29 Aug". */
export const shortDay = (date: dayjs.ConfigType): string => dayjs(date).format('D MMM');

/** "09:41", in the reader's time zone. */
export const clock = (at: dayjs.ConfigType): string => dayjs(at).format('HH:mm');

/** Whole days from the loss to the report. */
export const daysToReport = (claim: IClaim): number | null =>
  claim.lossDate && claim.reportedDate ? dayjs(claim.reportedDate).startOf('day').diff(dayjs(claim.lossDate).startOf('day'), 'day') : null;

/** "Loss 8 Nov 2026, reported the next day". */
export const lossAndReport = (claim: IClaim): string => {
  if (!claim.lossDate) return '';
  const days = daysToReport(claim);
  let reported = '';
  if (days === 0) reported = ', reported the same day';
  else if (days === 1) reported = ', reported the next day';
  else if (claim.reportedDate) reported = `, reported ${day(claim.reportedDate)}`;
  return `Loss ${day(claim.lossDate)}${reported}`;
};

/** "Bob", from the first name, or the login with a capital. */
export const displayName = (login: string, firstName?: string | null): string =>
  firstName || (login ? login.charAt(0).toUpperCase() + login.slice(1) : '');

export const initial = (name: string): string => (name ? name.charAt(0).toUpperCase() : '?');

/** "Bob", "Bob and Alice", "Bob, Alice and Carol". */
export const andList = (names: string[]): string =>
  names.length <= 1 ? (names[0] ?? '') : `${names.slice(0, -1).join(', ')} and ${names[names.length - 1]}`;
