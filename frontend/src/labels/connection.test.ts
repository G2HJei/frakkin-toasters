import { describe, expect, it } from 'vitest';
import { deletedNotice } from './connection';

describe('deletedNotice', () => {
  it('says why by what the game was when the server deleted it', () => {
    expect(deletedNotice({ mode: 'SANDBOX', status: 'RUNNING' })).toMatch(/^This sandbox was deleted/);
    expect(deletedNotice({ mode: 'STANDARD', status: 'RUNNING' })).toBe(
      'This game was deleted: a game goes after 48 hours without a move.',
    );
    expect(deletedNotice({ mode: 'STANDARD', status: 'LOBBY' })).toMatch(/^This lobby was deleted/);
    // the room may not have come yet
    expect(deletedNotice(null)).toMatch(/^This lobby was deleted/);
  });
});
