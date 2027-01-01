import { act, fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';
import { moves, type Target } from './answers';
import { AnswerPopover } from './AnswerPopover';
import { AnsweringContext, offerOf, withAsked } from './boardAnswers';
import { clickTarget, useBoardClicks } from './boardClicks';
import { ConfirmMove } from './ConfirmMove';
import { useSelection } from './selection';

const activate = (more: Record<string, unknown>) => ({
  kind: 'ActivateViperEvent',
  playerNumber: 1,
  activation: { launchShipType: null, launchLocation: null, humanFighterId: null, moveLocation: null, attackCylonShipId: null, escortCivilianShipId: null, ...more },
});
const toSpace1 = activate({ humanFighterId: 3, moveLocation: 'GALACTICA_SPACE_1' });
const toSpace2 = activate({ humanFighterId: 3, moveLocation: 'GALACTICA_SPACE_2' });
const launch = activate({ launchShipType: 'VIPER', launchLocation: 'GALACTICA_SPACE_2' });
const attack = activate({ humanFighterId: 3, attackCylonShipId: 1000 });
const ship = (id: number, type: string, location: string | null) => ({ id, type, location, pilot: null, damage: [], cargo: null });
const game = {
  viewer: { kind: 'PlayerViewer', playerNumber: 1 },
  players: [{ number: 1, character: 'WILLIAM_ADAMA', location: 'COMMAND' }],
  galactica: { ships: [ship(3, 'VIPER', 'GALACTICA_SPACE_3'), ship(1000, 'RAIDER', 'GALACTICA_SPACE_3')], reserves: [ship(8, 'VIPER', null)], damagedVipers: [], boardingParty: [] },
  input: { kind: 'Decide', player: 1, action: 'ActivateViperEvent', constraints: [], topic: null, answers: { events: [toSpace1, toSpace2, launch, attack], shapes: [] } },
} as unknown as GameProjection;
const all = moves(game.input);

const space1: Target = { type: 'location', location: 'GALACTICA_SPACE_1' };
const space2: Target = { type: 'location', location: 'GALACTICA_SPACE_2' };
const raider: Target = { type: 'ship', id: 1000 };

const send = vi.fn();
const onMove = vi.fn();
const click = (target: Target) => act(() => clickTarget(all, target, { x: 100, y: 100 }, send));
const question = () => screen.queryByRole('dialog', { name: /^(Move|Attack)/ });

function LiveTable() {
  const picked = useSelection((state) => state.picked);
  return (
    <Table.Provider value={tableContext(game, false, 1)}>
      <AnsweringContext.Provider value={{ offer: offerOf(all, picked), onTarget: vi.fn() }}>
        <button type="button" onClick={() => clickTarget(all, raider, { x: 1, y: 1 }, send)}>
          the raider
        </button>
        <p>the board</p>
        <AnswerPopover onMove={onMove} />
        <ConfirmMove onMove={onMove} />
      </AnsweringContext.Provider>
    </Table.Provider>
  );
}

const renderTable = () => render(<LiveTable />);

beforeEach(() => {
  useSelection.getState().clear();
  useBoardClicks.getState().set('CONFIRM');
  send.mockClear();
  onMove.mockClear();
});

describe('a click on the board that would answer', () => {
  it('asks first and sends once its button is pressed, which has the focus for Enter', () => {
    renderTable();
    click(space1);
    expect(send).not.toHaveBeenCalled();
    expect(question()).toHaveAccessibleName('Move Viper to Space 1');
    const button = screen.getByRole('button', { name: 'Move' });
    expect(button).toHaveFocus();

    fireEvent.click(button);
    expect(onMove).toHaveBeenCalledExactlyOnceWith(expect.objectContaining({ event: toSpace1 }), toSpace1);
    expect(question()).toBeNull();
  });

  it('is taken back by Cancel, Escape and a click anywhere else, with nothing sent and the picks kept', () => {
    renderTable();
    act(() => useSelection.getState().pick({ type: 'ship', id: 3 }));
    const ways = [
      () => fireEvent.click(screen.getByRole('button', { name: 'Cancel' })),
      () => fireEvent.keyDown(window, { key: 'Escape' }),
      () => fireEvent.click(screen.getByText('the board')),
    ];
    for (const takeBack of ways) {
      click(space1);
      expect(question()).not.toBeNull();
      takeBack();
      expect(question()).toBeNull();
    }
    expect(useSelection.getState().picked).toEqual([{ type: 'ship', id: 3 }]);
    expect(onMove).not.toHaveBeenCalled();
  });

  it('asks about the other target clicked instead, and a double click asks once', () => {
    renderTable();
    click(space1);
    fireEvent.click(screen.getByText('the raider'));
    expect(question()).toHaveAccessibleName('Attack Raider with Viper');
    fireEvent.click(screen.getByText('the board'), { detail: 2 });
    expect(question()).not.toBeNull();
    expect(send).not.toHaveBeenCalled();
  });

  it('is asked nothing more where the board asks which action is meant: the answer picked is the confirmation', () => {
    renderTable();
    click(space2);
    expect(question()).toBeNull();
    expect(screen.getByRole('dialog', { name: 'answers here' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /launches/i }));
    expect(onMove).toHaveBeenCalledExactlyOnceWith(expect.objectContaining({ event: launch }), launch);
  });

  it('goes with the question it answers: a new one clears it', () => {
    renderTable();
    click(space1);
    act(() => useSelection.getState().sync(useSelection.getState().version + 1));
    expect(question()).toBeNull();
  });

  it('is sent at once where the player turned the confirmation off', () => {
    useBoardClicks.getState().set('AT_ONCE');
    renderTable();
    click(space1);
    expect(send).toHaveBeenCalledExactlyOnceWith(expect.objectContaining({ event: toSpace1 }));
    expect(question()).toBeNull();
  });
});

it('shows what it asks about as picked, with every target lit for a click on another', () => {
  const offer = offerOf(all, []);
  const asked = withAsked(offer, all[3]);
  expect([...asked.picked]).toEqual(['ship:3', 'ship:1000']);
  expect([...asked.targets.keys()]).toEqual([...offer.targets.keys()]);
  expect(withAsked(offer, null)).toBe(offer);
});
