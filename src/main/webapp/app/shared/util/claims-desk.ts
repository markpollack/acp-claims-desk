import dayjs from 'dayjs';

import { IClaim } from 'app/shared/model/claim.model';

// The claims desk in the business's words: roles, perils, statuses, amounts and dates as a person reads them.

export const ROLE_ADJUSTER = 'ROLE_ADJUSTER';
export const ROLE_SUPERVISOR = 'ROLE_SUPERVISOR';

interface IAccountLike {
  login?: string;
  firstName?: string | null;
  authorities?: string[];
}

export const isSupervisor = (account?: IAccountLike | null) => !!account?.authorities?.includes(ROLE_SUPERVISOR);

export const isAdjuster = (account?: IAccountLike | null) => !!account?.authorities?.includes(ROLE_ADJUSTER);

/** The person's role on the desk, or null for accounts that reach no claims (admin, user). */
export const deskRole = (account?: IAccountLike | null): 'Supervisor' | 'Adjuster' | null => {
  if (isSupervisor(account)) {
    return 'Supervisor';
  }
  return isAdjuster(account) ? 'Adjuster' : null;
};

/** A login as a name: "bob" reads "Bob". */
export const personName = (login?: string | null) => (login ? login.charAt(0).toUpperCase() + login.slice(1) : '');

export const firstName = (account?: IAccountLike | null) => account?.firstName || personName(account?.login);

export const greeting = (now: Date = new Date()) => {
  const hour = now.getHours();
  if (hour < 12) {
    return 'Good morning';
  }
  return hour < 18 ? 'Good afternoon' : 'Good evening';
};

const NUMBER_WORDS = ['no', 'one', 'two', 'three', 'four', 'five', 'six', 'seven', 'eight', 'nine', 'ten'];

/** A small count in words ("three"), larger ones in figures. */
export const countWords = (count: number) => NUMBER_WORDS[count] ?? String(count);

export const capitalise = (text: string) => text.charAt(0).toUpperCase() + text.slice(1);

const PERILS: Record<string, string> = {
  WATER: 'Escape of water',
  FIRE: 'Fire',
  STORM: 'Storm',
  THEFT: 'Theft',
};

export const perilWords = (peril?: string | null) => (peril ? (PERILS[peril] ?? peril) : '');

/** Each status in words, with the badge style that supports it. */
const STATUSES: Record<string, { words: string; pill: string }> = {
  SUBMITTED: { words: 'New', pill: 'review' },
  IN_REVIEW: { words: 'In review', pill: 'review' },
  NEEDS_INFO: { words: 'Needs information', pill: 'wait' },
  APPROVED: { words: 'Approved', pill: 'ok' },
  DENIED: { words: 'Denied', pill: 'no' },
  PAID: { words: 'Paid', pill: 'ok' },
};

export const statusWords = (status?: string | null) => (status ? (STATUSES[status]?.words ?? status) : '');

export const statusPill = (status?: string | null) => (status ? (STATUSES[status]?.pill ?? 'none') : 'none');

/** A claim someone is still working on. */
export const isOpen = (claim: IClaim) => claim.status === 'SUBMITTED' || claim.status === 'IN_REVIEW' || claim.status === 'NEEDS_INFO';

const DOLLARS = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 });
const DOLLARS_AND_CENTS = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', minimumFractionDigits: 2 });

/** An amount as currency: 38500 reads "$38,500", 6705.5 reads "$6,705.50". */
export const money = (amount?: number | string | null) => {
  if (amount === null || amount === undefined || amount === '') {
    return '';
  }
  const value = Number(amount);
  return Number.isInteger(value) ? DOLLARS.format(value) : DOLLARS_AND_CENTS.format(value);
};

/** A date as a person writes it: "9 Nov 2026". */
export const dayDate = (date?: dayjs.ConfigType) => (date ? dayjs(date).format('D MMM YYYY') : '');

/** A request a claim's conversation waits on (GET /api/claims/waiting): its kind and whether it is this person's. */
export interface IWaitingLike {
  kind?: string;
  needsMe?: boolean;
  requiredRole?: string | null;
}

/**
 * What a claim waits on, from the viewer's side: the viewer's own approval, a supervisor's approval, an answer in its
 * conversation, a person, or nothing.
 */
export const waitingOn = (
  claim: IClaim,
  waiting: boolean | IWaitingLike | undefined,
  viewerLogin?: string,
): { words: string; pill: string } => {
  if (waiting && typeof waiting === 'object' && waiting.kind === 'approval') {
    if (waiting.needsMe) {
      return { words: 'You', pill: 'wait' };
    }
    return { words: waiting.requiredRole === 'adjuster' ? 'Adjuster approval' : 'Supervisor approval', pill: 'wait' };
  }
  if (waiting) {
    return { words: 'Permission request', pill: 'wait' };
  }
  switch (claim.status) {
    case 'SUBMITTED':
    case 'IN_REVIEW': {
      const adjuster = claim.assignedAdjuster?.login;
      if (!adjuster) {
        return { words: 'An adjuster', pill: 'none' };
      }
      return { words: adjuster === viewerLogin ? 'You' : personName(adjuster), pill: 'none' };
    }
    case 'NEEDS_INFO':
      return { words: 'Policyholder', pill: 'none' };
    case 'APPROVED':
      return { words: 'Payment', pill: 'none' };
    default:
      return { words: 'Nobody', pill: 'none' };
  }
};
