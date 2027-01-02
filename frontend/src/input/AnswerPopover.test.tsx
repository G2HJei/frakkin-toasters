import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AnswerPopover } from './AnswerPopover';
import { AnsweringContext, offerOf, type Offer } from './boardAnswers';
import { useCardViewChoice } from './cardView';
import { useSelection } from './selection';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection, InputProjection } from '../wire/types';
import { moves, type Move } from './answers';

const civilian = (id: number, location: string, cargo: unknown = null) => ({ id, type: 'CIVILIAN', location, pilot: null, damage: [], cargo });
const destroy = (option: number, shipId: number) =>
  ({ option, followup: null, event: { kind: 'DestroyCivilianShipEvent', shipId, escortOffered: false }, submits: false, pick: null }) as Move;

const projection = {
  viewer: { kind: 'PlayerViewer', playerNumber: 1 },
  players: [{ number: 1, character: 'WILLIAM_ADAMA', knownCivilianShips: [47] }],
  galactica: {
    ships: [
      civilian(41, 'GALACTICA_SPACE_7_8'),
      civilian(47, 'GALACTICA_SPACE_7_8', { population: 1, morale: 0, fuel: 0 }),
      civilian(52, 'GALACTICA_SPACE_7_8'),
      civilian(60, 'GALACTICA_SPACE_1'),
    ],
    reserves: [],
    damagedVipers: [],
    boardingParty: [],
  },
} as unknown as GameProjection;

beforeEach(() => {
  useSelection.getState().clear();
  useCardViewChoice.getState().set('CAROUSEL');
});

describe('the popover of a stack', () => {
  it('offers only the lit ships of the stack clicked, each picked as a click on it would', () => {
    const offer: Offer = {
      targets: new Map([
        ['ship:52', [destroy(0, 52)]],
        ['ship:47', [destroy(1, 47)]],
        ['ship:60', [destroy(2, 60)]],
      ]),
      acts: new Map(),
      picked: new Set(),
    };
    const onTarget = vi.fn();
    render(
      <Table.Provider value={tableContext(projection, false, 1)}>
        <AnsweringContext.Provider value={{ offer, onTarget }}>
          <AnswerPopover onMove={vi.fn()} />
        </AnsweringContext.Provider>
      </Table.Provider>,
    );
    expect(screen.queryByRole('dialog')).toBeNull();

    const anchor = { x: 10, y: 20 };
    act(() => useSelection.getState().chooseInStack([52, 47], anchor));
    const ships = screen.getByRole('dialog', { name: 'ships of the stack' }).querySelectorAll('.chips button');
    // in the stack's order; the ship in another area isn't offered
    expect(ships).toHaveLength(2);

    fireEvent.click(ships[1]);
    expect(onTarget).toHaveBeenCalledWith({ type: 'ship', id: 52 }, anchor);

    // "Back" closes it, and so does a pick
    act(() => useSelection.getState().back());
    expect(screen.queryByRole('dialog')).toBeNull();
    act(() => useSelection.getState().chooseInStack([52, 47], anchor));
    act(() => useSelection.getState().pick({ type: 'ship', id: 52 }, anchor));
    expect(useSelection.getState().stack).toBeNull();
  });

  it('opens no list of answers after a ship Communications looks at: the board lights the next', () => {
    const comms = (a: number, b: number) => ({ kind: 'CommunicationsEvent', playerNumber: 1, civilianShipId1: a, civilianShipId2: b, anywhere: false });
    const input = {
      kind: 'Choose',
      player: 1,
      options: [{ kind: 'Single', event: { kind: 'PlayerDecisionEvent', playerNumber: 1, action: 'ActionEvent', eventConstraints: [] } }],
      answers: [{ option: 0, answers: { events: [comms(41, 47), comms(41, 52), comms(47, 52)], shapes: [] } }],
    };
    const offer = offerOf(moves(input as unknown as InputProjection), [
      { type: 'kind', kind: 'CommunicationsEvent' },
      { type: 'ship', id: 47 },
    ]);
    render(
      <Table.Provider value={tableContext({ ...projection, input } as unknown as GameProjection, false, 1)}>
        <AnsweringContext.Provider value={{ offer, onTarget: vi.fn() }}>
          <AnswerPopover onMove={vi.fn()} />
        </AnsweringContext.Provider>
      </Table.Provider>,
    );

    act(() => useSelection.getState().pick({ type: 'kind', kind: 'CommunicationsEvent' }));
    act(() => useSelection.getState().pick({ type: 'ship', id: 47 }, { x: 10, y: 20 }));
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('opens no list of answers that do the same while each but a pass is lit on the board, and does for the others', () => {
    const activate = (more: Record<string, unknown>) => ({
      kind: 'ActivateViperEvent',
      playerNumber: 1,
      activation: { launchShipType: null, launchLocation: null, humanFighterId: 3, moveLocation: null, attackCylonShipId: null, escortCivilianShipId: null, ...more },
    });
    const pass = { kind: 'NoOpEvent', playerNumber: 1 };
    const to = (moveLocation: string) => activate({ moveLocation });
    const lit = (keys: string[]): Offer => ({ targets: new Map(keys.map((key) => [key, []])), acts: new Map(), picked: new Set(['ship:3']) });
    const popover = (events: unknown[], offer: Offer) => (
      <Table.Provider
        value={tableContext({ ...projection, input: { kind: 'Decide', player: 1, action: 'ActivateViperEvent', constraints: [], topic: null, answers: { events, shapes: [] } } } as unknown as GameProjection, false, 1)}
      >
        <AnsweringContext.Provider value={{ offer, onTarget: vi.fn() }}>
          <AnswerPopover onMove={vi.fn()} />
        </AnsweringContext.Provider>
      </Table.Provider>
    );
    act(() => useSelection.getState().pick({ type: 'ship', id: 3 }, { x: 1, y: 1 }));

    const areas = [to('GALACTICA_SPACE_2'), to('GALACTICA_SPACE_4'), pass];
    const list = () => screen.queryByRole('dialog', { name: 'answers here' });
    // the pass is in the panel
    const view = render(popover(areas, lit(['location:GALACTICA_SPACE_2', 'location:GALACTICA_SPACE_4'])));
    expect(list()).toBeNull();
    view.rerender(popover(areas, lit(['location:GALACTICA_SPACE_2'])));
    expect(list()).toBeInTheDocument();
    // a move and an attack are lit and listed
    view.rerender(popover([to('GALACTICA_SPACE_2'), activate({ attackCylonShipId: 1016 })], lit(['location:GALACTICA_SPACE_2', 'ship:1016'])));
    expect(list()).toBeInTheDocument();
  });

  it('asks whether a card clicked in the hand is played or discarded for Hotshot, and waits for the confirmation of that', () => {
    const planning = { type: 'STRATEGIC_PLANNING', value: 3 } as const;
    const answer = (more: Record<string, unknown>) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 1, cards: [], calculationsModifier: null, ability: null, discard: null, result: null, ...more });
    const hotshot = answer({ ability: 'HOTSHOT', discard: planning });
    const input = { kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent', constraints: [], topic: null, answers: { events: [answer({}), answer({ cards: [planning] }), hotshot], shapes: [] } };
    const onMove = vi.fn();
    render(
      <Table.Provider value={tableContext({ ...projection, input } as unknown as GameProjection, false, 1)}>
        <AnswerPopover onMove={onMove} />
      </Table.Provider>,
    );

    act(() => useSelection.getState().pick({ type: 'card', deck: 'SkillCard', card: planning }, { x: 10, y: 20 }));
    expect(screen.getByRole('button', { name: 'Play an interrupt card: Strategic Planning 3' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Use an ability on the roll: Hotshot · Strategic Planning 3' }));
    expect(onMove).not.toHaveBeenCalled();
    expect(useSelection.getState().asking?.move.event).toEqual(hotshot);
  });

  it('switches the cards an answer costs to tiles, where the one picked stays picked', () => {
    const [bait, repair] = [{ type: 'BAIT', value: 0 }, { type: 'REPAIR', value: 1 }];
    const give = (targetPlayerNumber: number, card: unknown) => ({ kind: 'PoliticallyAdroitEvent', playerNumber: 1, targetPlayerNumber, card });
    const players = [{ number: 1, character: 'ELLEN_TIGH', skillCards: { count: 2, cards: [bait, repair] } }, { number: 2, character: 'LAURA_ROSLIN' }, { number: 3, character: 'GAIUS_BALTAR' }];
    const events = [2, 3].flatMap((target) => [give(target, bait), give(target, repair)]);
    const input = { kind: 'Decide', player: 1, action: 'PoliticallyAdroitEvent', constraints: [], topic: null, answers: { events, shapes: [] } };
    const onMove = vi.fn();
    render(
      <Table.Provider value={tableContext({ ...projection, players, input } as unknown as GameProjection, false, 1)}>
        <AnswerPopover onMove={onMove} />
      </Table.Provider>,
    );
    act(() => useSelection.getState().pick({ type: 'player', playerNumber: 2 }, { x: 10, y: 20 }));
    const popover = screen.getByRole('dialog', { name: 'answers here' });

    fireEvent.click(within(popover).getByRole('button', { name: 'Repair 1' }));
    fireEvent.click(within(popover).getByRole('button', { name: 'Tiles' }));
    expect(within(popover).getByRole('button', { name: 'Repair 1' })).toHaveAttribute('aria-pressed', 'true');
    fireEvent.click(within(popover).getByRole('button', { name: 'Stacked' }));
    expect(within(popover).getByRole('button', { name: 'Repair 1' })).toHaveAttribute('aria-pressed', 'true');
    fireEvent.click(within(popover).getByRole('button', { name: 'Confirm' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: give(2, repair) }), give(2, repair));
  });

  it("shows the stack's picked ships pressed among its lit ones, a click taking one back", () => {
    const offer: Offer = { targets: new Map([['ship:52', [destroy(0, 52)]]]), acts: new Map(), picked: new Set(['ship:47']), unpicks: new Set(['ship:47']) };
    const onTarget = vi.fn();
    const onUnpick = vi.fn();
    render(
      <Table.Provider value={tableContext(projection, false, 1)}>
        <AnsweringContext.Provider value={{ offer, onTarget, onUnpick }}>
          <AnswerPopover onMove={vi.fn()} />
        </AnsweringContext.Provider>
      </Table.Provider>,
    );

    act(() => useSelection.getState().chooseInStack([52, 47], { x: 1, y: 1 }));
    const ships = screen.getByRole('dialog', { name: 'ships of the stack' }).querySelectorAll('.chips button');
    expect([...ships].map((ship) => ship.getAttribute('aria-pressed'))).toEqual(['true', 'false']);
    fireEvent.click(ships[0]);
    expect(onUnpick).toHaveBeenCalledWith({ type: 'ship', id: 47 });
    expect(onTarget).not.toHaveBeenCalled();
  });
});
