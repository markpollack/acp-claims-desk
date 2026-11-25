import { describe, expect, it } from 'vitest';

import { SAMPLE_CLAIMS } from './claims-desk.fixture';
import { countWords, dayDate, deskRole, greeting, money, perilWords, personName, statusPill, statusWords, waitingOn } from './claims-desk';

describe('claims desk words', () => {
  it('shows amounts as currency', () => {
    expect(money(38500)).toBe('$38,500');
    expect(money('6705.00')).toBe('$6,705');
    expect(money(6705.5)).toBe('$6,705.50');
    expect(money(null)).toBe('');
  });

  it('names perils and statuses in words, not the enum', () => {
    expect(perilWords('WATER')).toBe('Escape of water');
    expect(perilWords('FIRE')).toBe('Fire');
    expect(perilWords('STORM')).toBe('Storm');
    expect(perilWords('THEFT')).toBe('Theft');
    expect(statusWords('IN_REVIEW')).toBe('In review');
    expect(statusWords('NEEDS_INFO')).toBe('Needs information');
    expect(statusPill('IN_REVIEW')).toBe('review');
    expect(statusPill('APPROVED')).toBe('ok');
    expect(statusPill('DENIED')).toBe('no');
  });

  it('writes dates and names as a person does', () => {
    expect(dayDate('2026-11-09')).toBe('9 Nov 2026');
    expect(personName('bob')).toBe('Bob');
    expect(countWords(3)).toBe('three');
    expect(countWords(12)).toBe('12');
  });

  it('greets by the time of day', () => {
    expect(greeting(new Date(2026, 10, 24, 9))).toBe('Good morning');
    expect(greeting(new Date(2026, 10, 24, 14))).toBe('Good afternoon');
    expect(greeting(new Date(2026, 10, 24, 20))).toBe('Good evening');
  });

  it('knows the desk roles and nothing else', () => {
    expect(deskRole({ authorities: ['ROLE_USER', 'ROLE_ADJUSTER'] })).toBe('Adjuster');
    expect(deskRole({ authorities: ['ROLE_USER', 'ROLE_SUPERVISOR'] })).toBe('Supervisor');
    expect(deskRole({ authorities: ['ROLE_USER', 'ROLE_ADMIN'] })).toBeNull();
  });

  it('says what a claim waits on, from the viewer side', () => {
    const fire = SAMPLE_CLAIMS[4];
    expect(waitingOn(fire, true, 'bob')).toEqual({ words: 'Permission request', pill: 'wait' });
    expect(waitingOn(fire, { kind: 'write', needsMe: true }, 'bob')).toEqual({ words: 'Permission request', pill: 'wait' });
    expect(waitingOn(fire, { kind: 'approval', requiredRole: 'supervisor', needsMe: false }, 'bob')).toEqual({
      words: 'Supervisor approval',
      pill: 'wait',
    });
    expect(waitingOn(fire, { kind: 'approval', requiredRole: 'supervisor', needsMe: true }, 'alice')).toEqual({
      words: 'You',
      pill: 'wait',
    });
    expect(waitingOn(fire, false, 'bob')).toEqual({ words: 'You', pill: 'none' });
    expect(waitingOn(fire, false, 'alice')).toEqual({ words: 'Bob', pill: 'none' });
    expect(waitingOn({ ...fire, status: 'PAID' }, false, 'bob').words).toBe('Nobody');
  });
});
