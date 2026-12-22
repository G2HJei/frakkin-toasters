import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../../api/queries';
import { AnsweringContext } from '../../input/boardAnswers';
import type { Move } from '../../input/answers';
import { useClock } from '../../live/clockStore';
import { useRoomStore } from '../../live/roomStore';
import { PlayerMatOf, PlayersPanel } from './PlayersPanel';
import { Table, tableContext, type SeatState } from '../tableContext';
import type { GameProjection } from '../../wire/types';

// Player 1's view: his own cards face up, player 2's only counted, his Skill Cards in all and the others by deck.
const game = {
  viewer: { kind: 'PlayerViewer', playerNumber: 1 },
  titles: { president: 'LAURA_ROSLIN', admiral: 'WILLIAM_ADAMA', cag: null },
  turn: { currentPlayer: 1, actingPlayer: 1 },
  presidentHand: { count: 2, revealed: [], cards: null },
  players: [
    {
      number: 1,
      character: 'WILLIAM_ADAMA',
      location: 'ADMIRALS_QUARTERS',
      skillCards: { count: 2, cards: [{ type: 'EXECUTIVE_ORDER', value: 2 }, { type: 'LAUNCH_SCOUT', value: 1 }] },
      loyaltyCards: { count: 1, revealed: [], cards: ['NOT_CYLON'] },
      turns: 1,
      handLimit: 10,
    },
    {
      number: 2,
      character: 'LAURA_ROSLIN',
      location: 'PRESIDENTS_OFFICE',
      skillCards: { count: 3, cards: null },
      loyaltyCards: { count: 1, revealed: [], cards: null },
      turns: 0,
      handLimit: 10,
    },
  ],
} as unknown as GameProjection;

describe('the players', () => {
  it('lights the cards that start a move and the players a move targets, and picks them on a click', () => {
    const move = { option: null, followup: null, event: { kind: 'NoOpEvent' }, submits: true, pick: null } as unknown as Move;
    const onTarget = vi.fn();
    const offer = {
      targets: new Map([
        ['card:SkillCard:EXECUTIVE_ORDER:2', [move]],
        ['player:2', [move]],
      ]),
      acts: new Map(),
      picked: new Set<string>(),
    };
    const { container } = render(
      <Table.Provider value={tableContext(game, false, 1)}>
        <AnsweringContext.Provider value={{ offer, onTarget }}>
          <PlayersPanel />
        </AnsweringContext.Provider>
      </Table.Provider>,
    );

    const playable = container.querySelectorAll('[data-player="1"] button.playable');
    expect(playable).toHaveLength(1);
    fireEvent.click(playable[0]);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'card', deck: 'SkillCard', card: { type: 'EXECUTIVE_ORDER', value: 2 } }, expect.anything());

    const roslin = container.querySelector('[data-player="2"]')!;
    expect(roslin.classList).toContain('target');
    fireEvent.click(roslin);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'player', playerNumber: 2 }, expect.anything());
  });
  it("shows a player's trauma tokens face up to him and as a counted back to the others, and an eliminated seat", () => {
    const ionian = {
      ...game,
      players: [
        { ...game.players![0], trauma: { count: 2, revealed: [], cards: ['BENEVOLENT', 'ANTAGONISTIC'] } },
        { ...game.players![1], trauma: { count: 3, revealed: [], cards: null }, eliminated: true },
      ],
    } as unknown as GameProjection;
    const { container } = render(
      <Table.Provider value={tableContext(ionian, false, 1)}>
        <PlayersPanel />
      </Table.Provider>,
    );

    const own = container.querySelector('[data-player="1"] .pile.trauma')!;
    expect([...own.querySelectorAll('img')].map((img) => img.getAttribute('alt'))).toEqual(['Benevolent trauma token', 'Antagonistic trauma token']);
    const other = container.querySelector('[data-player="2"] .pile.trauma')!;
    expect(other.querySelector('.trauma-back')?.textContent).toBe('×3');
    expect(container.querySelector('[data-player="2"]')?.classList).toContain('eliminated');
    expect(container.querySelector('[data-player="2"] .badge.eliminated')?.textContent).toBe('Eliminated');
  });

  it("marks the host's seat as the host's, beside its presence", () => {
    const { container } = render(
      <Table.Provider value={tableContext(game, false, 1, { 1: 'boyan', 2: 'dana' }, { 1: 'online', 2: 'away' }, 2)}>
        <PlayersPanel />
      </Table.Provider>,
    );

    expect(container.querySelector('[data-player="1"] .presence-chip.host')).toBeNull();
    const who = container.querySelector('[data-player="2"] .who')!;
    expect([...who.querySelectorAll('.presence-chip')].map((chip) => chip.textContent)).toEqual(['away', 'host']);
  });

  describe('in a live game', () => {
    const clock = (first: number, second: number) =>
      act(() =>
        useClock.getState().receive({
          type: 'clock',
          seats: [
            { playerNumber: 1, left: first },
            { playerNumber: 2, left: second },
          ],
        }),
      );
    const panel = (seats: Partial<Record<number, SeatState>>, shown = game) =>
      render(
        <Table.Provider value={tableContext(shown, false, 1, {}, seats)}>
          <PlayersPanel />
          <div className="preview">
            <PlayerMatOf playerNumber={2} />
          </div>
        </Table.Provider>,
      );
    const timer = (seat: number) => document.querySelector(`.players [data-player="${seat}"] .seat-timer`);

    beforeEach(() => vi.useFakeTimers());

    afterEach(() => {
      vi.useRealTimers();
      act(() => {
        useClock.getState().reset();
        useRoomStore.getState().reset();
      });
    });

    it('ends each mat with the time its player has left, which runs while the game waits for him', () => {
      panel({ 1: 'online', 2: 'away' });
      expect(timer(1)).toBeNull();
      expect(document.querySelector('.mat-foot')).toBeEmptyDOMElement();

      clock(1_799_400, 300_000);
      act(() => useClock.getState().tick([2]));
      act(() => {
        vi.advanceTimersByTime(61_000);
      });

      expect(timer(1)).toHaveTextContent(/^0:30:00$/);
      expect(timer(1)).not.toHaveClass('running');
      expect(timer(2)).toHaveTextContent('0:03:59');
      expect(timer(2)).toHaveClass('running', 'low');
      expect(document.querySelector('.players [data-player="2"] .mat-foot')?.firstElementChild).toBe(timer(2));
      act(() => {
        vi.advanceTimersByTime(600_000);
      });
      expect(timer(2)).toHaveTextContent('0:00:00');
    });

    it('needs none for a bot and for an eliminated player, and says once a vacant seat has no time left', () => {
      const eliminated = { ...game, players: [{ ...game.players![0], eliminated: true }, game.players![1]] } as unknown as GameProjection;
      const { unmount } = panel({ 1: 'online', 2: 'bot' }, eliminated);
      clock(60_000, 60_000);
      expect(document.querySelector('.seat-timer')).toBeNull();
      unmount();

      act(() => useRoomStore.setState({ room: { outOfTime: [2] } as unknown as Room }));
      panel({ 1: 'online', 2: 'vacant' });

      expect(timer(2)).toHaveTextContent(/^out of time$/);
      expect(screen.queryByRole('button', { name: /approximate/ })).toBeNull();
    });

    it("explains the others' times beside them, without picking the mat under it", () => {
      const onTarget = vi.fn();
      const offer = { targets: new Map([['player:2', [{} as Move]]]), acts: new Map(), picked: new Set<string>() };
      render(
        <Table.Provider value={tableContext(game, false, 1, {}, { 1: 'online', 2: 'online' })}>
          <AnsweringContext.Provider value={{ offer, onTarget }}>
            <PlayersPanel />
          </AnsweringContext.Provider>
        </Table.Provider>,
      );
      clock(1_800_000, 1_800_000);

      const why = screen.getByRole('button', { name: 'Why this time is approximate' });
      expect(timer(2)).toContainElement(why);
      expect(why).toHaveAccessibleDescription(/nobody can tell who is asked/);
      fireEvent.click(why);

      expect(onTarget).not.toHaveBeenCalled();
    });

    it("has no buttons on a standee's preview", () => {
      panel({ 1: 'online', 2: 'online' });
      clock(1_800_000, 1_800_000);

      expect(document.querySelector('.preview .seat-timer')).toHaveTextContent('0:30:00');
      expect(document.querySelector('.preview button')).toBeNull();
    });
  });

  it("shows the Mutineer's badge with his insignia", () => {
    const mutiny = { ...game, players: [game.players![0], { ...game.players![1], mutineer: true }] } as unknown as GameProjection;
    const { container } = render(
      <Table.Provider value={tableContext(mutiny, false, 1)}>
        <PlayersPanel />
      </Table.Provider>,
    );

    expect(container.querySelector('[data-player="1"] .badge.mutineer')).toBeNull();
    const badge = container.querySelector('[data-player="2"] .badge.mutineer')!;
    expect(badge.textContent).toBe('Mutineer');
    expect(badge.querySelector('img.icon')?.getAttribute('src')).toMatch(/MutineerIcon\/MUTINEER\.png$/);
  });
});
