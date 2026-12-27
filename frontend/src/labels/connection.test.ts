import { describe, expect, it } from 'vitest';
import { abandonedNotice, deletedNotice } from './connection';

describe('deletedNotice', () => {
  it('says why by what the game was when the server deleted it', () => {
    expect(deletedNotice({ status: 'RUNNING' })).toBe(
      'This game was deleted: a game goes after 7 days without a move.',
    );
    expect(deletedNotice({ status: 'LOBBY' })).toMatch(/^This lobby was deleted/);
    // the room may not have come yet
    expect(deletedNotice(null)).toMatch(/^This lobby was deleted/);
  });
});

describe('abandonedNotice', () => {
  it('tells whoever had a game open that it was abandoned', () => {
    expect(abandonedNotice({ mode: 'STANDARD', hostUserId: 'adama' }, 'adama')).toBe('The game was abandoned, so it was deleted.');
    expect(abandonedNotice(null, 'adama')).toBe('The game was abandoned, so it was deleted.');
  });

  it('tells the user of a sandbox that he deleted it, and whoever watched it that its user did', () => {
    expect(abandonedNotice({ mode: 'SANDBOX', hostUserId: 'adama' }, 'adama')).toBe('You deleted this sandbox.');
    expect(abandonedNotice({ mode: 'SANDBOX', hostUserId: 'adama' }, 'roslin')).toBe('Its user deleted this sandbox.');
  });
});
