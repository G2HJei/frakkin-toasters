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

// Why the server deleted the game, by what the room last said it was. The cleanup leaves alone a sandbox someone has
// open, so one deleted under him was deleted by its user.
export function deletedNotice(room: Pick<Room, 'mode' | 'status' | 'hostUserId'> | null, myId: string | undefined): string {
  if (room?.mode === 'SANDBOX') {
    return room.hostUserId === myId ? 'You deleted this sandbox.' : 'Its user deleted this sandbox.';
  }
  return room?.status === 'RUNNING'
    ? 'This game was deleted: a game goes after 48 hours without a move.'
    : "This lobby was deleted: a game that doesn't start within 48 hours goes.";
}
