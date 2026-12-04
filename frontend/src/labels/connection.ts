import type { DownState } from '../live/GameSocket';

// why the connection is down until the user connects again: the turn panel's short word and the sentence everywhere else
export const DOWN_NOTICE: Record<DownState, { short: string; sentence: string }> = {
  disconnected: { short: 'Disconnected', sentence: 'The connection to the game dropped.' },
  replaced: { short: 'Elsewhere', sentence: 'You opened a game in another tab or window: only one is connected at a time.' },
  idle: { short: 'Idle', sentence: 'Disconnected after 30 minutes without activity.' },
};

// why the server deleted the game
export function deletedNotice(sandbox: boolean): string {
  return sandbox
    ? 'This sandbox was deleted: a sandbox goes once it is finished, or after 24 hours without a move.'
    : "This lobby was deleted: a game that doesn't start within 24 hours goes.";
}
