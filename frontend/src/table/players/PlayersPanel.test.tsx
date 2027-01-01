import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../../api/queries';
import { AnsweringContext } from '../../input/boardAnswers';
import type { Move } from '../../input/answers';
import { useClock } from '../../live/clockStore';
import { useRoomStore } from '../../live/roomStore';
import { PlayersPanel } from './PlayersPanel';
import { RevealLayer, useReveal } from '../reveal';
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
  it('takes the clicks of what the answers are about on a mat: a title, a character for his abilities, each of the cards that are alike', () => {
    const move = { option: null, followup: null, event: { kind: 'NoOpEvent' }, submits: true, pick: null } as unknown as Move;
    const repair = { type: 'REPAIR', value: 1 };
    const held = {
      ...game,
      titles: { president: null, admiral: game.players![0].character, cag: null },
      players: [{ ...game.players![0], skillCards: { count: 2, cards: [repair, repair] } }, game.players![1]],
    } as unknown as GameProjection;
    const onTarget = vi.fn();
    const onUnpick = vi.fn();
    const offer = {
      targets: new Map(['piece:title:ADMIRAL', 'piece:ability:1', 'card:SkillCard:REPAIR:1:2'].map((key) => [key, [move]])),
      acts: new Map(),
      picked: new Set(['card:SkillCard:REPAIR:1']),
      unpicks: new Set(['card:SkillCard:REPAIR:1']),
      elements: new Map([
        ['card:SkillCard:REPAIR:1', 0],
        ['card:SkillCard:REPAIR:1:2', 1],
      ]),
    };
    const { container } = render(
      <Table.Provider value={tableContext(held, false, 1)}>
        <AnsweringContext.Provider value={{ offer, onTarget, onUnpick }}>
          <PlayersPanel />
        </AnsweringContext.Provider>
      </Table.Provider>,
    );
    const mat = container.querySelector('[data-player="1"]')!;

    fireEvent.click(mat.querySelector('[data-title="ADMIRAL"]')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'piece', piece: 'title:ADMIRAL' }, expect.anything());
    fireEvent.click(mat.querySelector('.avatar-frame')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'piece', piece: 'ability:1' }, expect.anything());

    const [first, second] = mat.querySelectorAll('button.playable');
    fireEvent.click(second);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'card', deck: 'SkillCard', card: repair, copy: 2 }, expect.anything());
    onTarget.mockClear();
    fireEvent.click(first);
    expect(onUnpick).toHaveBeenCalledWith({ type: 'card', deck: 'SkillCard', card: repair, copy: 1 });
    expect(onTarget).not.toHaveBeenCalled();
  });

  it("shows the Loyalty Card of another player the viewer saw on hover, and loads its image at once", () => {
    const looked = {
      ...game,
      players: [{ ...game.players![0], seenLoyaltyCards: [{ ownerPlayerNumber: 2, card: 'NOT_CYLON' }] }, game.players![1]],
    } as unknown as GameProjection;
    const { container } = render(
      <Table.Provider value={tableContext(looked, false, 1)}>
        <PlayersPanel />
        <RevealLayer />
      </Table.Provider>,
    );

    fireEvent.pointerEnter(container.querySelector('[data-player="2"] .hidden-cards.known')!);
    const card = container.querySelector('.reveal-pop .pile img')!;
    expect(card.getAttribute('data-art')).toContain('NOT_CYLON');
    // a lazy one never loads in Safari 17 and 18
    expect(card.getAttribute('loading')).toBe('eager');
    act(() => useReveal.getState().hide());
  });
  it("shows a player's trauma tokens face up to him and as a counted back to the others, and an eliminated seat", () => {
    const ionian = {
      ...game,
      players: [
        { ...game.players![0], trauma: { count: 2, revealed: [], cards: ['BENEVOLENT', 'ANTAGONISTIC'] } },
        { ...game.players![1], character: null, trauma: { count: 3, revealed: [], cards: null }, eliminated: true, eliminatedCharacter: 'GAIUS_BALTAR' },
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
    expect(container.querySelector('[data-player="2"] .avatar')).toHaveAttribute('alt', 'Gaius Baltar');
    expect(container.querySelector('[data-player="2"] .who strong')?.textContent).toBe('Gaius Baltar');
  });

  it('lights the trauma a player has none of yet, each token face up, and the mat of the current player', () => {
    const move = { option: null, followup: null, event: { kind: 'NoOpEvent' }, submits: true, pick: null } as unknown as Move;
    const trauma = (count: number, cards: string[] | null) => ({ count, revealed: [], cards });
    const ionian = {
      ...game,
      turn: { currentPlayer: 2, actingPlayer: 1 },
      players: [
        { ...game.players![0], trauma: trauma(1, ['BENEVOLENT']) },
        { ...game.players![1], trauma: trauma(0, null) },
      ],
    } as unknown as GameProjection;
    const onTarget = vi.fn();
    const panel = (keys: string[]) => (
      <Table.Provider value={tableContext(ionian, false, 1)}>
        <AnsweringContext.Provider value={{ offer: { targets: new Map(keys.map((key) => [key, [move]])), acts: new Map(), picked: new Set() }, onTarget }}>
          <PlayersPanel />
        </AnsweringContext.Provider>
      </Table.Provider>
    );
    const { container, rerender } = render(panel([]));
    const mat = (player: number) => container.querySelector(`[data-player="${player}"]`)!;
    expect(mat(2).querySelector('.pile.trauma')).toBeNull();

    rerender(panel(['piece:trauma:2', 'card:TraumaToken:BENEVOLENT', 'piece:current-player']));
    fireEvent.click(mat(2).querySelector('.pile.trauma')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'piece', piece: 'trauma:2' }, expect.anything());
    fireEvent.click(mat(1).querySelector('.pile.trauma .playable')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'card', deck: 'TraumaToken', card: 'BENEVOLENT' }, expect.anything());
    expect(mat(1).classList).not.toContain('target');
    fireEvent.click(mat(2));
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'piece', piece: 'current-player' }, expect.anything());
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

    it('shows the time each player has left, which runs while the game waits for him', () => {
      panel({ 1: 'online', 2: 'away' });
      expect(timer(1)).toBeNull();

      clock(1_799_400, 300_000);
      act(() => useClock.getState().tick([2]));
      act(() => {
        vi.advanceTimersByTime(61_000);
      });

      expect(timer(1)).toHaveTextContent(/^0:30:00$/);
      expect(timer(1)).not.toHaveClass('running');
      expect(timer(2)).toHaveTextContent('0:03:59');
      expect(timer(2)).toHaveClass('running');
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
  });
});
