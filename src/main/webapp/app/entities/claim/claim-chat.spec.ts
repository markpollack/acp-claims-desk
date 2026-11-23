import { describe, expect, it } from 'vitest';

import { type PermissionRequest, applyPermission } from './claim-chat';

describe('applyPermission', () => {
  const pending: PermissionRequest = { id: 'r1', title: 'Write decision-draft.md', content: 'Draft', status: 'pending', by: null };

  it('adds a pending request, then records who answered it', () => {
    const asked = applyPermission([], pending);
    const answered = applyPermission(asked, { id: 'r1', title: null, content: null, status: 'allowed', by: 'bob' });
    expect(answered).toEqual([{ ...pending, status: 'allowed', by: 'bob' }]);
  });

  it('adds a request the server refused, with nothing to answer', () => {
    const refused: PermissionRequest = {
      id: null,
      title: 'Write homeguard-policy-wording.md',
      content: null,
      status: 'refused',
      by: 'server',
    };
    expect(applyPermission([pending], refused)).toEqual([pending, refused]);
  });
});
