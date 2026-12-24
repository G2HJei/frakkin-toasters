import { create } from 'zustand';
import type { SeatState } from '../table/tableContext';
import { isSecretEvent } from '../wire/schema';
import type { ClockMessage, GameProjection } from '../wire/types';

type Times = Partial<Record<number, number>>;

export interface ClockState {
  // what each seat had left `at` that moment of the browser's clock, in milliseconds: null in a game without a clock
  left: Times | null;
  at: number;
  // the seats whose time runs since
  ticking: number[];
  receive(message: ClockMessage): void;
  tick(seats: number[]): void;
  reset(): void;
}

const NOTHING = { left: null, at: 0, ticking: [] as number[] };

/**
 * A live game's clock. The server sends what every seat has left at a connection, with each new turn and with added
 * time, and the page runs it down in between. The viewer's own time is exact, the others' only what he may know.
 */
export const useClock = create<ClockState>((set) => ({
  ...NOTHING,
  receive: (message) =>
    set({ left: Object.fromEntries((message.seats ?? []).map((seat) => [seat.playerNumber, seat.left])), at: Date.now() }),
  tick: (seats) =>
    set((state) => {
      const now = Date.now();
      const left = state.left && Object.fromEntries(Object.keys(state.left).map((seat) => [seat, leftAt(state, Number(seat), now) ?? 0]));
      return { left, at: now, ticking: seats };
    }),
  reset: () => set(NOTHING),
}));

export function leftAt(clock: Pick<ClockState, 'left' | 'at' | 'ticking'>, seat: number, now: number): number | null {
  const had = clock.left?.[seat];
  if (had === undefined) {
    return null;
  }
  return clock.ticking.includes(seat) ? Math.max(0, had - Math.max(0, now - clock.at)) : had;
}

/**
 * The seats whose time runs while the game waits as the viewer sees it, those a person holds alone. In a secret wait the
 * server takes from everyone's time that the others see, so that it doesn't tell whom the game asks: all but the
 * viewer's own run then, and his too when it asks him.
 */
export function paying(game: GameProjection | null, seats: Partial<Record<number, SeatState>>): number[] {
  const people = Object.keys(seats)
    .map(Number)
    .filter((seat) => seats[seat] === 'online' || seats[seat] === 'away');
  const viewer = game?.viewer?.kind === 'PlayerViewer' ? game.viewer.playerNumber : null;
  const input = game?.outcome ? null : game?.input;
  // everyone who hasn't picked yet, where several pick at once in the open
  const picking = (game?.picks?.players ?? []).filter((pick) => !pick.picked).map((pick) => pick.player);
  if (picking.length > 0 && input) {
    return people.filter((seat) => picking.includes(seat));
  }
  switch (input?.kind) {
    case 'Decide':
      return isSecretEvent(input.action) ? people : people.filter((seat) => seat === input.player);
    case 'Choose':
      return people.filter((seat) => seat === input.player);
    case 'WaitingFor':
      return people.filter((seat) => (input.players ?? []).includes(seat));
    case 'Waiting':
      return people.filter((seat) => seat !== viewer);
    default:
      return [];
  }
}
