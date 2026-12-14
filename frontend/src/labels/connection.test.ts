import { describe, expect, it } from 'vitest';
import { deletedNotice } from './connection';

describe('deletedNotice', () => {
  it('says why by what the game was when the server deleted it', () => {
    expect(deletedNotice({ mode: 'STANDARD', status: 'RUNNING', hostUserId: 'adama' }, 'adama')).toBe(
      'This game was deleted: a game goes after 48 hours without a move.',
    );
    expect(deletedNotice({ mode: 'STANDARD', status: 'LOBBY', hostUserId: 'adama' }, 'roslin')).toMatch(/^This lobby was deleted/);
    // the room may not have come yet
    expect(deletedNotice(null, 'adama')).toMatch(/^This lobby was deleted/);
  });

  it('tells the user of a sandbox that he deleted it, and whoever watched it that its user did', () => {
    expect(deletedNotice({ mode: 'SANDBOX', status: 'RUNNING', hostUserId: 'adama' }, 'adama')).toBe('You deleted this sandbox.');
    expect(deletedNotice({ mode: 'SANDBOX', status: 'RUNNING', hostUserId: 'adama' }, 'roslin')).toBe('Its user deleted this sandbox.');
  });
});
