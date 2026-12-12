import type { SeatChange } from '../wire/types';

/** A seat line of a running game's chat: who took a seat or left it, a bot too, and how, the seat by its character. */
export function seatChangeText(change: SeatChange, name: string, seat: string): string {
  switch (change) {
    case 'TOOK':
      return `${name} took ${seat}'s seat.`;
    case 'LEFT':
      return `${name} left ${seat}'s seat.`;
    case 'VOTED_OUT':
      return `The players voted ${name} out of ${seat}'s seat.`;
    case 'KICKED':
    case 'REMOVED':
      return `The host removed ${name} from ${seat}'s seat.`;
    case 'BANNED':
      return `The host banned ${name} from the game.`;
  }
}
