import type { DownState } from '../live/GameSocket';
import type { Room } from '../wire/types';

// why the connection is down until the user connects again: the turn panel's short word, the heading of the dialog over
// the page and the sentence under it
export const DOWN_NOTICE: Record<DownState, { short: string; heading: string; sentence: string }> = {
  disconnected: {
    short: 'Disconnected',
    heading: 'Disconnected',
    sentence: "The connection to the game dropped, and trying again didn't bring it back.",
  },
  replaced: {
    short: 'Elsewhere',
    heading: 'Open in other tabs',
    sentence: 'You opened games in two other tabs or windows: only two are connected at a time.',
  },
  idle: { short: 'Idle', heading: 'Disconnected while away', sentence: 'Disconnected after 30 minutes without activity.' },
};

// the same dialog over a page of the site, which has no connection: it asks the server as it opens
export const SERVER_LOST = { heading: 'Disconnected', sentence: "The server doesn't answer, and trying again didn't help." };

// Why the game is gone, by what the room last said it was.
export function abandonedNotice(room: Pick<Room, 'mode' | 'hostUserId'> | null, myId: string | undefined): string {
  if (room?.mode === 'SANDBOX') {
    return room.hostUserId === myId ? 'You deleted this sandbox.' : 'Its user deleted this sandbox.';
  }
  return 'The game was abandoned, so it was deleted.';
}

export function deletedNotice(room: Pick<Room, 'status'> | null): string {
  return room?.status === 'RUNNING'
    ? 'This game was deleted: a game goes after 7 days without a move.'
    : "This lobby was deleted: a game that doesn't start within 48 hours goes.";
}
