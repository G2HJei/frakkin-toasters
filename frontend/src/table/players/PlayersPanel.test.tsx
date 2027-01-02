import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../../api/queries';
import { AnsweringContext } from '../../input/boardAnswers';
import type { Move } from '../../input/answers';
import { usePreview } from '../../art/Art';
import { useSelection, type Asking } from '../../input/selection';
import { useClock } from '../../live/clockStore';
import { useRoomStore } from '../../live/roomStore';
import { PlayersPanel } from './PlayersPanel';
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

const noMove = { option: null, followup: null, event: { kind: 'NoOpEvent' }, submits: true, pick: null } as unknown as Move;

const mat = (player: number) => document.querySelector(`.players [data-player="${player}"]`)!;
// whose mats are open
const open = () => [...document.querySelectorAll('.players .mat.open')].map((one) => Number(one.getAttribute('data-player')));
const inFull = (player: number) => [...mat(player).querySelectorAll('.in-full img')].map((img) => img.getAttribute('alt'));
const click = (element: Element) => fireEvent.click(element, { detail: 1 });

function pointer(type: string, pointerType: string): MouseEvent {
  const event = new MouseEvent(type, { bubbles: true });
  Object.defineProperty(event, 'pointerType', { value: pointerType });
  return event;
}

function tap(element: Element) {
  fireEvent(element, pointer('pointerdown', 'touch'));
  fireEvent(element, pointer('pointerup', 'touch'));
  click(element);
}

describe('the players', () => {
  it('answers with a lit card on a click, and with a player on a click on his mat once a player is what is asked for', () => {
    const onTarget = vi.fn();
    const panel = (keys: string[], picked: string[] = []) => (
      <Table.Provider value={tableContext(game, false, 1)}>
        <AnsweringContext.Provider value={{ offer: { targets: new Map(keys.map((key) => [key, [noMove]])), acts: new Map(), picked: new Set(picked), unpicks: new Set(picked) }, onTarget }}>
          <PlayersPanel />
        </AnsweringContext.Provider>
      </Table.Provider>
    );
    const order = 'card:SkillCard:EXECUTIVE_ORDER:2';
    const { rerender } = render(panel([order, 'player:2']));

    const playable = mat(1).querySelectorAll('button.playable');
    expect(playable).toHaveLength(1);
    click(playable[0]);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'card', deck: 'SkillCard', card: { type: 'EXECUTIVE_ORDER', value: 2 } }, expect.anything());

    // as the action starts a click on his mat opens it, where a button picks him
    onTarget.mockClear();
    expect(mat(2)).not.toHaveClass('target');
    click(mat(2).querySelector('.who')!);
    expect(onTarget).not.toHaveBeenCalled();
    expect(open()).toEqual([2]);
    click(mat(2).querySelector('.mat-pick')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'player', playerNumber: 2 }, expect.anything());
    click(mat(2).querySelector('.mat-close')!);

    // with the card picked the players are left
    onTarget.mockClear();
    rerender(panel(['player:2'], [order]));
    expect(mat(2)).toHaveClass('target');
    click(mat(2).querySelector('.who')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'player', playerNumber: 2 }, expect.anything());
    expect(open()).toEqual([1]);

    // what he has still opens it
    onTarget.mockClear();
    click(mat(2).querySelector('.mat-has')!);
    expect(open()).toEqual([2]);
    expect(onTarget).not.toHaveBeenCalled();
  });
  it('takes the clicks of what the answers are about on a mat: a title, a character for his abilities, each of the cards that are alike', () => {
    const repair = { type: 'REPAIR', value: 1 };
    const held = {
      ...game,
      titles: { president: null, admiral: game.players![0].character, cag: null },
      players: [{ ...game.players![0], skillCards: { count: 2, cards: [repair, repair] } }, game.players![1]],
    } as unknown as GameProjection;
    const onTarget = vi.fn();
    const onUnpick = vi.fn();
    const offer = {
      targets: new Map(['piece:title:ADMIRAL', 'piece:ability:1', 'card:SkillCard:REPAIR:1:2'].map((key) => [key, [noMove]])),
      acts: new Map(),
      picked: new Set(['card:SkillCard:REPAIR:1']),
      unpicks: new Set(['card:SkillCard:REPAIR:1']),
      elements: new Map([
        ['card:SkillCard:REPAIR:1', 0],
        ['card:SkillCard:REPAIR:1:2', 1],
      ]),
    };
    render(
      <Table.Provider value={tableContext(held, false, 1)}>
        <AnsweringContext.Provider value={{ offer, onTarget, onUnpick }}>
          <PlayersPanel />
        </AnsweringContext.Provider>
      </Table.Provider>,
    );

    click(mat(1).querySelector('[data-title="ADMIRAL"] button')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'piece', piece: 'title:ADMIRAL' }, expect.anything());
    click(mat(1).querySelector('.avatar-frame')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'piece', piece: 'ability:1' }, expect.anything());

    const [first, second] = mat(1).querySelectorAll('.skill-cards button.playable');
    click(second);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'card', deck: 'SkillCard', card: repair, copy: 2 }, expect.anything());
    onTarget.mockClear();
    click(first);
    expect(onUnpick).toHaveBeenCalledWith({ type: 'card', deck: 'SkillCard', card: repair, copy: 1 });
    expect(onTarget).not.toHaveBeenCalled();
  });

  it('marks a player of whom the viewer saw a Loyalty Card, and shows it in his open mat', () => {
    const looked = {
      ...game,
      players: [{ ...game.players![0], seenLoyaltyCards: [{ ownerPlayerNumber: 2, card: 'NOT_CYLON' }] }, game.players![1]],
    } as unknown as GameProjection;
    render(
      <Table.Provider value={tableContext(looked, false, 1)}>
        <PlayersPanel />
      </Table.Provider>,
    );

    expect(mat(1).querySelector('.known')).toBeNull();
    expect(mat(2).querySelectorAll('.mini.known')).toHaveLength(1);
    // only the back tells that he has one
    expect(mat(2).querySelector('.mini.known img')!.getAttribute('data-art')).not.toContain('NOT_CYLON');
    click(mat(2).querySelector('.mat-has')!);
    const loyalty = mat(2).querySelector('[data-motion="pile:LOYALTY"]')!;
    expect(loyalty.querySelector('.hidden-cards .back-count')).toHaveTextContent('×1');
    expect([...loyalty.querySelectorAll('.known img')].map((img) => img.getAttribute('data-art'))).toEqual([expect.stringContaining('NOT_CYLON')]);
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

    const own = mat(1).querySelector('.trauma-tokens')!;
    expect([...own.querySelectorAll('img')].map((img) => img.getAttribute('alt'))).toEqual(['Benevolent trauma token', 'Antagonistic trauma token']);
    expect(mat(2).querySelector('.mini.trauma')).toHaveTextContent('3');
    click(mat(2).querySelector('.mat-has')!);
    const backs = mat(2).querySelector('.trauma-tokens .trauma-back')!;
    expect(backs.querySelectorAll('img')).toHaveLength(3);
    expect(backs).toHaveTextContent('×3');
    expect(container.querySelector('[data-player="2"]')?.classList).toContain('eliminated');
    expect(container.querySelector('[data-player="2"] .badge.eliminated')?.textContent).toBe('Eliminated');
    expect(container.querySelector('[data-player="2"] .avatar')).toHaveAttribute('alt', 'Gaius Baltar');
    expect(container.querySelector('[data-player="2"] .who strong')?.textContent).toBe('Gaius Baltar');
  });

  it('lights the trauma a player has none of yet, each token face up, and the mat of the current player', () => {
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
        <AnsweringContext.Provider value={{ offer: { targets: new Map(keys.map((key) => [key, [noMove]])), acts: new Map(), picked: new Set() }, onTarget }}>
          <PlayersPanel />
        </AnsweringContext.Provider>
      </Table.Provider>
    );
    const { rerender } = render(panel([]));
    expect(mat(2).querySelector('.mini.trauma')).toBeNull();

    rerender(panel(['piece:trauma:2', 'card:TraumaToken:BENEVOLENT']));
    expect(mat(2).querySelector('.mini.trauma')).toHaveClass('target');
    click(mat(1).querySelector('.trauma-tokens .playable')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'card', deck: 'TraumaToken', card: 'BENEVOLENT' }, expect.anything());
    click(mat(2).querySelector('.mat-has')!);
    click(mat(2).querySelector('.trauma-tokens')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'piece', piece: 'trauma:2' }, expect.anything());

    rerender(panel(['piece:current-player']));
    expect(mat(1)).not.toHaveClass('target');
    click(mat(2).querySelector('.who')!);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'piece', piece: 'current-player' }, expect.anything());
  });

  describe('the open mat', () => {
    const held = {
      ...game,
      players: [...game.players!, { ...game.players![1], number: 3, character: 'GAIUS_BALTAR' }],
    } as unknown as GameProjection;
    const panel = (shown: GameProjection = held, asked: number | null = 1, sandbox = false) =>
      render(
        <Table.Provider value={tableContext(shown, sandbox, asked)}>
          <PlayersPanel />
        </Table.Provider>,
      );
    const wait = (ms: number) => act(() => void vi.advanceTimersByTime(ms));
    const over = (element: Element) => {
      fireEvent(element, pointer('pointermove', 'mouse'));
      wait(300);
    };

    beforeEach(() => vi.useFakeTimers());

    afterEach(() => {
      vi.useRealTimers();
      act(() => {
        useSelection.getState().clear();
        usePreview.setState({ art: null, source: null });
      });
    });

    it("is the viewer's own, the last one, and nobody's for who only watches", () => {
      const second = { ...held, viewer: { kind: 'PlayerViewer', playerNumber: 2 } } as unknown as GameProjection;
      const { unmount } = panel(second, 2);
      expect([...document.querySelectorAll('.players .mat')].map((one) => one.getAttribute('data-player'))).toEqual(['3', '1', '2']);
      expect(open()).toEqual([2]);
      unmount();

      panel({ ...held, viewer: { kind: 'ObserverViewer' } } as unknown as GameProjection, null);
      expect(open()).toEqual([]);
    });

    it('says what its player is and has besides the cards, each title also by its card', () => {
      const marked = {
        ...held,
        titles: { president: 'LAURA_ROSLIN', admiral: 'LAURA_ROSLIN', cag: 'LAURA_ROSLIN' },
        nukes: 2,
        players: held.players!.map((one) => (one.number === 2 ? { ...one, mutineer: true, revealedCylon: true, miracleTokens: 1 } : one)),
      } as unknown as GameProjection;
      panel(marked);
      click(mat(2).querySelector('.mat-has')!);
      expect([...mat(2).querySelectorAll('.badges .badge')].map((chip) => chip.textContent)).toEqual(['President', 'Admiral', '2 nukes', 'CAG', 'Mutineer', 'Cylon', 'Miracle']);
      expect([...mat(2).querySelectorAll('.titles img')].map((img) => img.getAttribute('alt'))).toEqual(['President', 'Admiral', 'CAG']);
    });

    it("is the asked player's in a sandbox", () => {
      panel({ ...held, viewer: { kind: 'OmniscientViewer' } } as unknown as GameProjection, 3, true);
      expect(open()).toEqual([3]);
    });

    it('is the one the mouse rests on, and his own again once it leaves', () => {
      panel();
      fireEvent(mat(2), pointer('pointermove', 'mouse'));
      wait(50);
      // on its way to another
      over(mat(3));
      expect(open()).toEqual([3]);
      over(document.body);
      expect(open()).toEqual([1]);
    });

    it('stays open on a click until the next one or its button, with the others still shown on hover', () => {
      panel();
      over(mat(2));
      click(mat(2).querySelector('.who')!);
      over(document.body);
      expect(open()).toEqual([2]);
      over(mat(3));
      expect(open()).toEqual([3]);
      over(document.body);
      expect(open()).toEqual([2]);

      over(mat(2));
      // a click beside its cards doesn't close it
      click(mat(2).querySelector('.mat-open')!);
      expect(open()).toEqual([2]);
      click(mat(2).querySelector('.who')!);
      expect(open()).toEqual([1]);
      // the mouse that closed it has to leave it first
      over(mat(2));
      expect(open()).toEqual([1]);
      over(document.body);
      over(mat(2));
      expect(open()).toEqual([2]);

      click(mat(2).querySelector('.who')!);
      click(screen.getByRole('button', { name: 'Close the mat of Laura Roslin' }));
      expect(open()).toEqual([1]);
    });

    it('takes a click on "Close" right after the mouse opened it as one on the icons that were there', () => {
      panel();
      over(mat(2));
      click(mat(2).querySelector('.mat-close')!);
      over(document.body);
      expect(open()).toEqual([2]);
      click(mat(2).querySelector('.mat-close')!);
      expect(open()).toEqual([1]);

      over(document.body);
      over(mat(2));
      wait(500);
      click(mat(2).querySelector('.mat-close')!);
      expect(open()).toEqual([1]);
    });

    it("closes the viewer's own until it is opened again", () => {
      panel();
      tap(mat(1).querySelector('.mat-close')!);
      expect(open()).toEqual([]);
      tap(mat(1).querySelector('.who')!);
      expect(open()).toEqual([1]);
    });

    it('stays while a question about the board is open', () => {
      panel();
      act(() => useSelection.setState({ asking: {} as Asking }));
      over(mat(2));
      expect(open()).toEqual([1]);
    });

    it('shows the card under the mouse in full, and keeps the one a click is on', () => {
      panel();
      // each column shows its last one
      expect(inFull(1)).toHaveLength(2);
      const loyalty = mat(1).querySelector('[data-motion="pile:LOYALTY"] .cascade-slot')!;
      expect(loyalty).not.toHaveClass('in-full');
      fireEvent.pointerOver(loyalty, { pointerType: 'mouse' });
      expect(loyalty).toHaveClass('in-full');
      fireEvent.pointerOut(loyalty, { pointerType: 'mouse' });
      expect(loyalty).not.toHaveClass('in-full');
      click(loyalty.querySelector('.cascade-card')!);
      expect(loyalty).toHaveClass('in-full');
      click(loyalty.querySelector('.cascade-card')!);
      expect(loyalty).not.toHaveClass('in-full');
    });

    it('shows a lit card in full on a tap, whose button then answers', () => {
      const onTarget = vi.fn();
      const offer = { targets: new Map([['card:SkillCard:EXECUTIVE_ORDER:2', [noMove]]]), acts: new Map(), picked: new Set<string>() };
      render(
        <Table.Provider value={tableContext(held, false, 1)}>
          <AnsweringContext.Provider value={{ offer, onTarget }}>
            <PlayersPanel />
          </AnsweringContext.Provider>
        </Table.Provider>,
      );
      const card = mat(1).querySelector('button.playable')!;
      tap(card);
      expect(onTarget).not.toHaveBeenCalled();
      expect(card.closest('.cascade-slot')).toHaveClass('in-full');
      tap(mat(1).querySelector('.cascade-act')!);
      expect(onTarget).toHaveBeenCalledWith({ type: 'card', deck: 'SkillCard', card: { type: 'EXECUTIVE_ORDER', value: 2 } }, expect.anything());

      tap(card);
      expect(mat(1).querySelector('.cascade-act')).toBeNull();
    });

    it('shows the sheet of a character on a click on his portrait, and leaves the mats as they are', () => {
      panel();
      click(mat(2).querySelector('.avatar-frame')!);
      expect(usePreview.getState().art?.label).toBe('Laura Roslin');
      expect(open()).toEqual([1]);
    });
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
