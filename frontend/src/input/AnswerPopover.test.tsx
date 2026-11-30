import { act, fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AnswerPopover } from './AnswerPopover';
import { AnsweringContext, type Offer } from './boardAnswers';
import { useSelection } from './selection';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';
import type { Move } from './answers';

const civilian = (id: number, location: string, cargo: unknown = null) => ({ id, type: 'CIVILIAN', location, pilot: null, damage: [], cargo });
const destroy = (option: number, shipId: number) =>
  ({ option, followup: null, event: { kind: 'DestroyCivilianShipEvent', shipId, escortOffered: false }, submits: false, pick: null }) as Move;

const projection = {
  viewer: { kind: 'PlayerViewer', playerNumber: 1 },
  players: [{ number: 1, character: 'WILLIAM_ADAMA', knownCivilianShips: [47] }],
  galactica: {
    ships: [
      civilian(41, 'GALACTICA_SPACE_9_OCLOCK'),
      civilian(47, 'GALACTICA_SPACE_9_OCLOCK', { population: 1, morale: 0, fuel: 0 }),
      civilian(52, 'GALACTICA_SPACE_9_OCLOCK'),
      civilian(60, 'GALACTICA_SPACE_3_OCLOCK'),
    ],
    reserves: [],
    damagedVipers: [],
    boardingParty: [],
  },
} as unknown as GameProjection;

beforeEach(() => useSelection.getState().clear());

describe('the popover of a stack', () => {
  it('offers only the lit ships of the stack clicked, by their numbers in it, each picked as a click on it would', () => {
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
    // in the stack's order, with what the viewer knows of them; the ship in another area isn't offered
    expect([...ships].map((ship) => ship.getAttribute('aria-label'))).toEqual(["2. Civilian ship · Space 9 o'clock · 1 population", "3. Civilian ship · Space 9 o'clock"]);
    expect(ships[1].getAttribute('title')).toBe("3. Civilian ship · Space 9 o'clock is destroyed");

    fireEvent.click(ships[1]);
    expect(onTarget).toHaveBeenCalledWith({ type: 'ship', id: 52 }, anchor);

    // "Back" closes it, and so does a pick
    act(() => useSelection.getState().back());
    expect(screen.queryByRole('dialog')).toBeNull();
    act(() => useSelection.getState().chooseInStack([52, 47], anchor));
    act(() => useSelection.getState().pick({ type: 'ship', id: 52 }, anchor));
    expect(useSelection.getState().stack).toBeNull();
  });

  it("opens no list of answers after a ship Communications looks at: the panel's picker holds it, the board the next", () => {
    const comms = (a: number, b: number) => ({ kind: 'CommunicationsEvent', playerNumber: 1, civilianShipId1: a, civilianShipId2: b, anywhere: false });
    const input = {
      kind: 'Choose',
      player: 1,
      options: [{ kind: 'Single', event: { kind: 'PlayerDecisionEvent', playerNumber: 1, action: 'ActionEvent', eventConstraints: [] } }],
      answers: [{ option: 0, answers: { events: [comms(41, 47), comms(41, 52), comms(47, 52)], shapes: [] } }],
    };
    render(
      <Table.Provider value={tableContext({ ...projection, input } as unknown as GameProjection, false, 1)}>
        <AnswerPopover onMove={vi.fn()} />
      </Table.Provider>,
    );

    act(() => useSelection.getState().pick({ type: 'kind', kind: 'CommunicationsEvent' }));
    act(() => useSelection.getState().pick({ type: 'ship', id: 47 }, { x: 10, y: 20 }));
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('opens no list of answers when every one but a pass is lit on the board, and does when one is not', () => {
    const activate = (more: Record<string, unknown>) => ({
      kind: 'ActivateViperEvent',
      playerNumber: 1,
      activation: { launchShipType: null, launchLocation: null, humanFighterId: 3, moveLocation: null, attackCylonShipId: null, escortCivilianShipId: null, ...more },
    });
    const input = {
      kind: 'Decide',
      player: 1,
      action: 'ActivateViperEvent',
      constraints: [],
      topic: null,
      answers: { events: [activate({ moveLocation: 'GALACTICA_SPACE_5_OCLOCK' }), activate({ attackCylonShipId: 1016 }), { kind: 'NoOpEvent', playerNumber: 1 }], shapes: [] },
    };
    const game = { ...projection, input } as unknown as GameProjection;
    const lit = (keys: string[]): Offer => ({ targets: new Map(keys.map((key) => [key, []])), acts: new Map(), picked: new Set(['ship:3']) });
    const popover = (offer: Offer) => (
      <Table.Provider value={tableContext(game, false, 1)}>
        <AnsweringContext.Provider value={{ offer, onTarget: vi.fn() }}>
          <AnswerPopover onMove={vi.fn()} />
        </AnsweringContext.Provider>
      </Table.Provider>
    );
    act(() => useSelection.getState().pick({ type: 'ship', id: 3 }, { x: 1, y: 1 }));

    // the area and the raider are lit, the pass is in the panel
    const view = render(popover(lit(['location:GALACTICA_SPACE_5_OCLOCK', 'ship:1016'])));
    expect(screen.queryByRole('dialog')).toBeNull();
    view.rerender(popover(lit(['location:GALACTICA_SPACE_5_OCLOCK'])));
    expect(screen.getByRole('dialog', { name: 'answers here' })).toBeInTheDocument();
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
