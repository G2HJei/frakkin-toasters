import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AnsweringContext, NO_OFFER, type Offer } from '../../input/boardAnswers';
import type { Move } from '../../input/answers';
import type { CrossroadsSeat, CrossroadsStep, GameProjection, InputProjection, PlayerProjection, TraumaToken } from '../../wire/types';
import { Table, tableContext } from '../tableContext';
import { CrossroadsBoard } from './CrossroadsBoard';
import { BoardButtons } from '../board/BoardButtons';
import { AFTER_THE_BATTLE, CrossroadsPhase } from './CrossroadsPhase';
import { useCrossroads } from './crossroadsStore';
import { crossroadsView } from './crossroadsView';

const CHARACTERS = ['WILLIAM_ADAMA', 'LAURA_ROSLIN', 'GAIUS_BALTAR', 'SAUL_TIGH'];

function player(number: number, trauma: TraumaToken[] | null, count = trauma?.length ?? 0, eliminated = false): PlayerProjection {
  return { number, character: CHARACTERS[number - 1], trauma: { count, revealed: null, cards: trauma }, eliminated } as unknown as PlayerProjection;
}

function seat(playerNumber: number, fields: Partial<CrossroadsSeat> = {}): CrossroadsSeat {
  return { playerNumber, hasCard: true, card: null, playedToken: false, token: null, revealed: false, result: null, shown: [], discarded: [], ...fields };
}

function decide(action: string, player = 2): InputProjection {
  return { kind: 'Decide', player, action, constraints: null, answers: null, topic: null, passToggles: null, pass: null };
}

function game(step: CrossroadsStep | null, seats: CrossroadsSeat[], players: PlayerProjection[], input: InputProjection | null = null): GameProjection {
  return {
    viewer: { kind: 'PlayerViewer', playerNumber: 2 },
    objective: 'IONIAN_NEBULA',
    titles: { president: 'LAURA_ROSLIN', admiral: 'WILLIAM_ADAMA', cag: null },
    turn: { currentPlayer: 1, actingPlayer: 1 },
    players,
    input,
    ionianNebula: {
      traumaPool: 20,
      locationTrauma: [],
      allies: [],
      alliesOut: [],
      crossroads: step ? { step, humanLeaders: [], cylonLeaders: [], seats } : null,
    },
  } as unknown as GameProjection;
}

const PLAYERS = [player(1, null, 2), player(2, ['BENEVOLENT', 'ANTAGONISTIC', 'BENEVOLENT']), player(3, null, 0), player(4, null, 1)];
const PICKS = game('PICKS', [seat(1), seat(2, { card: 'TESTIMONY' }), seat(3), seat(4, { playedToken: true })], PLAYERS, decide('PlayCrossroadsTokenEvent'));
const MOVE = {} as Move;

function offer(keys: string[]): Offer {
  return { ...NO_OFFER, targets: new Map(keys.map((key) => [key, [MOVE]])) };
}

function renderBoard(projection: GameProjection, lit: string[] = [], onTarget = vi.fn()) {
  const view = crossroadsView(projection, false, 2)!;
  render(
    <Table.Provider value={tableContext(projection, false, 2)}>
      <AnsweringContext.Provider value={{ offer: offer(lit), onTarget }}>
        <CrossroadsBoard view={view} />
      </AnsweringContext.Provider>
    </Table.Provider>,
  );
  return onTarget;
}

afterEach(() => {
  useCrossroads.getState().reset();
  vi.useRealTimers();
});

describe('CrossroadsBoard', () => {
  it("plays the viewer's token from its kind's button, and lights the result it picks", () => {
    const onTarget = renderBoard(PICKS, ['card:TraumaToken:BENEVOLENT', 'card:TraumaToken:ANTAGONISTIC']);

    const benevolent = screen.getByRole('button', { name: /Benevolent ×2/ });
    fireEvent.mouseEnter(benevolent);
    expect(document.querySelector('.cr-band.lit.upper')).not.toBeNull();
    fireEvent.click(benevolent);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'card', deck: 'TraumaToken', card: 'BENEVOLENT' }, expect.anything());
  });

  it('shows each seat in turn order from the viewer, with its state, its card and its token', () => {
    renderBoard(PICKS);

    const seats = [...document.querySelectorAll<HTMLElement>('.cr-seat')];
    expect(seats.map((one) => one.dataset.player)).toEqual(['2', '3', '4', '1']);
    // the mats' badges
    expect(seats[0].querySelector('.you')?.textContent).toBe('you');
    expect(seats[0].querySelector('.badge.title')?.textContent).toBe('President');
    expect(seats[3].querySelector('.badge.current')?.textContent).toBe('Current');
    expect(seats[0].querySelector('.cr-card-face')?.getAttribute('data-art')).toBe('CrossroadsCard/TESTIMONY');
    expect(within(seats[1]).getByText('chooses at the reveal')).toBeTruthy();
    expect(within(seats[2]).getByText('ready')).toBeTruthy();
    expect(seats[2].querySelector('.cr-token.down')).not.toBeNull();
    expect(within(seats[3]).getByText('deciding')).toBeTruthy();
    // its buttons answer only what the offer holds
    expect(screen.getByRole('button', { name: /Benevolent ×2/ }).hasAttribute('disabled')).toBe(true);
  });

  it("asks the President to pick among the tied at the Trial's fifth step, on their seats", () => {
    const trial = game(
      'TRIAL',
      [seat(1, { shown: ['ANTAGONISTIC', 'ANTAGONISTIC', 'ANTAGONISTIC'] }), seat(2), seat(3), seat(4, { shown: ['BENEVOLENT', 'BENEVOLENT', 'BENEVOLENT'] })],
      [player(1, null, 3), player(2, []), player(3, []), player(4, null, 3)],
      decide('ChooseTrialEliminationEvent'),
    );
    const onTarget = renderBoard(trial, ['player:1', 'player:4']);

    expect(screen.getByRole('status').textContent).toMatch(/^Tied at 3Saul Tigh and William Adama hold 3 each/);
    expect(document.querySelector('.cr-beats li.now')?.textContent).toMatch(/most tokens left/);
    const pick = within(document.querySelector<HTMLElement>('[data-player="4"]')!).getByRole('button', { name: 'Eliminate' });
    fireEvent.click(pick);
    expect(onTarget).toHaveBeenCalledWith({ type: 'player', playerNumber: 4 }, expect.anything());
    // the stacks' counts are the Trial's, the highest lit
    expect(document.querySelectorAll('.cr-stack.high')).toHaveLength(2);
  });

  it('badges the eliminated after the phase and names them', () => {
    const over = game(
      'OVER',
      [seat(1, { card: 'SCANNED', revealed: true, result: 'ANTAGONISTIC', shown: ['ANTAGONISTIC', 'ANTAGONISTIC', 'ANTAGONISTIC'] }), seat(2), seat(3), seat(4)],
      [player(1, [], 0, true), player(2, []), player(3, []), player(4, [])],
    );
    renderBoard(over);

    expect(document.querySelector('[data-player="1"] .badge.eliminated')?.textContent).toBe('Eliminated');
    expect(document.querySelector('[data-player="1"] .cr-mark.lower')).not.toBeNull();
    expect(screen.getByText('Eliminated: William Adama.')).toBeTruthy();
  });

  it('badges a revealed Cylon, as his mat does', () => {
    const picks = game('PICKS', [seat(1), seat(2), seat(3), seat(4)], [player(1, []), player(2, []), { ...player(3, []), revealedCylon: true }, player(4, [])]);
    renderBoard(picks);

    expect(document.querySelector('[data-player="3"] .badge.cylon')?.textContent).toBe('Cylon');
    expect(document.querySelectorAll('.cr-seat .badge.cylon')).toHaveLength(1);
  });
});

describe('CrossroadsPhase', () => {
  function renderPhase(projection: GameProjection, lit: string[] = [], onTarget = vi.fn()) {
    const tree = (next: GameProjection) => (
      <Table.Provider value={tableContext(next, false, 2)}>
        <AnsweringContext.Provider value={{ offer: offer(lit), onTarget }}>
          <BoardButtons />
          <CrossroadsPhase />
        </AnsweringContext.Provider>
      </Table.Provider>
    );
    const { rerender } = render(tree(projection));
    return (next: GameProjection) => rerender(tree(next));
  }
  const board = () => screen.queryByRole('region', { name: 'The Crossroads' });
  const toggle = () => screen.getByRole('button', { name: 'Crossroads' });

  it("takes the board's place by itself after the battle as the cards are dealt, gives way to the main board, and comes back", () => {
    vi.useFakeTimers();
    const show = renderPhase(game(null, [], PLAYERS));
    expect(board()).toBeNull();

    show(PICKS);
    expect(board()).toBeNull();
    act(() => vi.advanceTimersByTime(AFTER_THE_BATTLE - 1));
    expect(board()).toBeNull();
    act(() => vi.advanceTimersByTime(1));
    expect(board()).not.toBeNull();
    expect(toggle().getAttribute('aria-pressed')).toBe('true');
    expect(within(board()!).getByRole('heading', { name: 'The Crossroads' })).toBeTruthy();

    const reveals = (input: InputProjection | null) => game('REVEALS', [seat(1, { revealed: true, card: 'SCANNED' }), seat(2), seat(3), seat(4)], PLAYERS, input);
    show(reveals(decide('ScanRaidersEvent')));
    expect(board()).toBeNull();
    show(reveals(null));
    expect(board()).not.toBeNull();
  });

  it('switches back to the main board on its button, and comes again by itself as the Trial begins', () => {
    const show = renderPhase(PICKS);
    expect(board()).not.toBeNull();
    fireEvent.click(toggle());
    expect(board()).toBeNull();
    expect(toggle().getAttribute('aria-pressed')).toBe('false');

    show(game('REVEALS', [seat(1, { revealed: true }), seat(2), seat(3), seat(4)], PLAYERS));
    expect(board()).toBeNull();
    show(game('OVER', [seat(1), seat(2), seat(3), seat(4)], PLAYERS));
    expect(board()).not.toBeNull();
    fireEvent.click(toggle());
    expect(board()).toBeNull();
    fireEvent.click(toggle());
    expect(board()).not.toBeNull();
  });

  it('stays after the phase, until its button goes to the main board', () => {
    const show = renderPhase(PICKS);
    show(game('OVER', [seat(1), seat(2), seat(3), seat(4)], PLAYERS));
    expect(board()).not.toBeNull();
    show(game('OVER', [seat(1), seat(2), seat(3), seat(4)], PLAYERS, decide('SomeLaterEvent')));
    expect(board()).not.toBeNull();

    fireEvent.click(within(board()!).getByRole('button', { name: 'Go to main board' }));
    expect(board()).toBeNull();
    expect(toggle().getAttribute('aria-pressed')).toBe('false');
  });

  it('shows nothing by itself for a game joined after the phase', () => {
    renderPhase(game('OVER', [seat(1), seat(2), seat(3), seat(4)], PLAYERS));
    expect(board()).toBeNull();
  });
});
