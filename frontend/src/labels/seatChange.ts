import type { SeatChange } from '../wire/types';

/**
 * A seat line of the game's chat: who took a seat or left it, a bot too, and how. A running game's names the seat by
 * its character; a lobby's names none (`seat` null), as the start closes the seats up, so it tells of the table.
 */
export function seatChangeText(change: SeatChange, name: string, seat: string | null): string {
  const place = seat === null ? 'the table' : `${seat}'s seat`;
  switch (change) {
    case 'TOOK':
      return seat === null ? `${name} sat down at the table.` : `${name} took ${place}.`;
    case 'LEFT':
      return `${name} left ${place}.`;
    case 'VOTED_OUT':
      return `The players voted ${name} out of ${place}.`;
    case 'KICKED':
    case 'REMOVED':
      return `The host removed ${name} from ${place}.`;
    case 'BANNED':
      return `The host banned ${name} from the game.`;
    case 'TIMED_OUT':
      return `${name} ran out of time and lost ${place}.`;
  }
}
