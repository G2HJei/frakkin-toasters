import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { SeatState } from '../table/tableContext';
import type { ClockMessage, GameProjection } from '../wire/types';
import { leftAt, paying, useClock } from './clockStore';

const MINUTE = 60_000;

const seats: Partial<Record<number, SeatState>> = { 1: 'online', 2: 'away', 3: 'online', 4: 'bot', 5: 'vacant' };

// player 1's view of a game that waits as its input says
function waiting(input: unknown, rest: object = {}): GameProjection {
  return { viewer: { kind: 'PlayerViewer', playerNumber: 1 }, input, ...rest } as unknown as GameProjection;
}

const clock = (...minutes: number[]): ClockMessage => ({
  type: 'clock',
  seats: minutes.map((left, index) => ({ playerNumber: index + 1, left: left * MINUTE })),
});

const left = () => [1, 2, 3].map((seat) => leftAt(useClock.getState(), seat, Date.now()));

beforeEach(() => vi.useFakeTimers());

afterEach(() => {
  vi.useRealTimers();
  useClock.getState().reset();
});

describe('the seats whose time runs', () => {
  it("are the asked player's alone in public", () => {
    expect(paying(waiting({ kind: 'Decide', player: 1, action: 'MoveEvent' }), seats)).toEqual([1]);
    expect(paying(waiting({ kind: 'Choose', player: 1 }), seats)).toEqual([1]);
    expect(paying(waiting({ kind: 'WaitingFor', players: [2], action: 'MoveEvent' }), seats)).toEqual([2]);
  });

  it('are those of everyone who has not picked yet, where several pick at once', () => {
    const picks = { action: 'PickDrawEvent', players: [1, 2, 3].map((player) => ({ player, picked: player === 2, draws: null, discards: null })) };
    expect(paying(waiting({ kind: 'Decide', player: 1, action: 'PickDrawEvent' }, { picks }), seats)).toEqual([1, 3]);
    expect(paying(waiting({ kind: 'WaitingFor', players: [1, 3], action: 'PickDrawEvent' }, { picks }), seats)).toEqual([1, 3]);
  });

  it("are all the others in a secret wait, and the viewer's own only when it asks him", () => {
    expect(paying(waiting({ kind: 'Waiting' }), seats)).toEqual([2, 3]);
    expect(paying(waiting({ kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent' }), seats)).toEqual([1, 2, 3]);
    const observer = { ...waiting({ kind: 'Waiting' }), viewer: { kind: 'Observer' } } as unknown as GameProjection;
    expect(paying(observer, seats)).toEqual([1, 2, 3]);
  });

  it('are none that a bot holds, or nobody does, nor any once the game is over', () => {
    expect(paying(waiting({ kind: 'WaitingFor', players: [4] }), seats)).toEqual([]);
    expect(paying(waiting({ kind: 'WaitingFor', players: [5] }), seats)).toEqual([]);
    expect(paying(waiting(null), seats)).toEqual([]);
    expect(paying(waiting({ kind: 'Waiting' }, { outcome: { winner: 'CYLONS' } }), seats)).toEqual([]);
    expect(paying(null, seats)).toEqual([]);
  });
});

describe('the clock', () => {
  it('runs down the seats that pay, from one wait to the next, never below 0', () => {
    useClock.getState().receive(clock(30, 20, 1));
    useClock.getState().tick([2]);
    vi.advanceTimersByTime(5 * MINUTE);
    expect(left()).toEqual([30 * MINUTE, 15 * MINUTE, MINUTE]);

    useClock.getState().tick([1, 3]);
    vi.advanceTimersByTime(2 * MINUTE);

    expect(left()).toEqual([28 * MINUTE, 15 * MINUTE, 0]);
    useClock.getState().tick([]);
    vi.advanceTimersByTime(MINUTE);
    expect(left()).toEqual([28 * MINUTE, 15 * MINUTE, 0]);
  });

  it('goes on from what the server sends over it', () => {
    useClock.getState().receive(clock(30, 20, 10));
    useClock.getState().tick([1]);
    vi.advanceTimersByTime(3 * MINUTE);

    useClock.getState().receive(clock(58, 50, 40));
    vi.advanceTimersByTime(MINUTE);

    expect(left()).toEqual([57 * MINUTE, 50 * MINUTE, 40 * MINUTE]);
  });

  it('is none before the server sent one, as in a game by email', () => {
    useClock.getState().tick([1]);

    expect(left()).toEqual([null, null, null]);
  });
});
