import dayjs from 'dayjs';

import { type IClaim } from 'app/shared/model/claim.model';

/** The claim page's words for the claim's codes, and its money, dates and names, in one place. */

export const PERIL_WORDS: Record<string, string> = {
  WATER: 'Water damage',
  FIRE: 'Fire damage',
  STORM: 'Storm damage',
  THEFT: 'Theft',
};

/** The peril's limit as the policy names it: "Fire limit". */
export const PERIL_LIMIT_WORDS: Record<string, string> = {
  WATER: 'Water limit',
  FIRE: 'Fire limit',
  STORM: 'Storm limit',
  THEFT: 'Theft limit',
};

export const STATUS_WORDS: Record<string, { label: string; tone: 'review' | 'wait' | 'ok' | 'no' | 'none' }> = {
  SUBMITTED: { label: 'Submitted', tone: 'none' },
  IN_REVIEW: { label: 'In review', tone: 'review' },
  NEEDS_INFO: { label: 'Needs information', tone: 'wait' },
  APPROVED: { label: 'Approved', tone: 'ok' },
  DENIED: { label: 'Denied', tone: 'no' },
  PAID: { label: 'Paid', tone: 'ok' },
};

export const EVIDENCE_KIND_WORDS: Record<string, string> = {
  INTAKE_NOTE: 'Note',
  STATEMENT: 'Statement',
  REPORT: 'Report',
  PHOTO: 'Photo',
  INVOICE: 'Invoice',
  ESTIMATE: 'Estimate',
};

const wholeDollars = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 });
const dollarsAndCents = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', minimumFractionDigits: 2 });

/** "$38,500", or "$12.50" when there are cents. */
export const money = (amount: number | null | undefined): string => {
  if (amount == null) return '';
  const value = Number(amount);
  return Number.isInteger(value) ? wholeDollars.format(value) : dollarsAndCents.format(value);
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
