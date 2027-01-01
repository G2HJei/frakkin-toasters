import { describe, expect, it } from 'vitest';
import { CONFIRM_LABELS } from '../labels/overrides';
import { tableContext } from '../table/tableContext';
import { recordNamed } from '../wire/schema';
import type { GameProjection } from '../wire/types';
import type { Answer, Move } from './answers';
import { confirmLabel } from './moveLabels';
import { OUTCOMES, outcomeOf } from './outcome';

const game = {
  viewer: { kind: 'PlayerViewer', playerNumber: 1 },
  players: [
    { number: 1, character: 'WILLIAM_ADAMA', location: 'COMMAND' },
    { number: 2, character: 'LAURA_ROSLIN', location: 'PRESIDENTS_OFFICE' },
    { number: 3, character: 'SAUL_TIGH', location: 'RESISTANCE_HQ' },
  ],
  galactica: {
    ships: [],
    reserves: [
      { id: 7, type: 'RAPTOR' },
      { id: 8, type: 'VIPER' },
    ],
    damagedVipers: [{ id: 6, type: 'VIPER' }],
    boardingParty: [],
  },
} as unknown as GameProjection;
const table = tableContext(game, false, 1);

const moveOf = (event: Answer) => ({ option: null, followup: null, event, submits: true, pick: null }) as Move;
const activation = (more: Record<string, unknown>) => ({
  launchShipType: null,
  launchLocation: null,
  humanFighterId: null,
  moveLocation: null,
  attackCylonShipId: null,
  escortCivilianShipId: null,
  ...more,
});
const activate = (more: Record<string, unknown>) => moveOf({ kind: 'ActivateViperEvent', playerNumber: 1, activation: activation(more) });
const shown = (move: Move) => {
  const outcome = outcomeOf(move, table);
  return { outcome, button: confirmLabel(move, outcome?.act ?? null) };
};

describe('what a move does on the board', () => {
  it('is known for events and fields the wire has', () => {
    const fields = Object.entries(OUTCOMES).flatMap(([kind, { shows }]) => shows.map((field) => [kind, field]));
    expect(fields.filter(([kind, field]) => !recordNamed(kind)?.components.some((component) => component.name === field))).toEqual([]);
    expect(Object.keys(CONFIRM_LABELS).filter((kind) => !recordNamed(kind))).toEqual([]);
  });

  it('tells the four activations of a viper apart (rule 11.1.1)', () => {
    expect(shown(activate({ launchShipType: 'VIPER', launchLocation: 'GALACTICA_SPACE_2' }))).toEqual({
      // one of the Reserves, never a damaged one
      outcome: { act: 'launch', from: { type: 'ship', id: 8 }, to: { type: 'location', location: 'GALACTICA_SPACE_2' }, whole: true },
      button: 'Launch',
    });
    expect(shown(activate({ humanFighterId: 3, moveLocation: 'GALACTICA_SPACE_1' }))).toEqual({
      outcome: { act: 'move', from: { type: 'ship', id: 3 }, to: { type: 'location', location: 'GALACTICA_SPACE_1' }, whole: true },
      button: 'Move',
    });
    expect(shown(activate({ humanFighterId: 3, attackCylonShipId: 1000 }))).toEqual({
      outcome: { act: 'attack', from: { type: 'ship', id: 3 }, to: { type: 'ship', id: 1000 }, whole: true },
      button: 'Attack',
    });
    expect(shown(activate({ humanFighterId: 3, escortCivilianShipId: 40 }))).toEqual({
      outcome: { act: 'escort', from: { type: 'ship', id: 40 }, to: { type: 'pile', pile: 'CIVILIAN' }, whole: true },
      button: 'Escort',
    });
  });

  it('needs the words for what the board does not show: a discarded card, a title passed on, a card played', () => {
    const move = (discardCard: unknown) => moveOf({ kind: 'MoveEvent', playerNumber: 1, destination: 'ARMORY', discardCard });
    expect(shown(move(null)).outcome).toEqual({ act: 'move', from: { type: 'character', character: 'WILLIAM_ADAMA' }, to: { type: 'location', location: 'ARMORY' }, whole: true });
    expect(shown(move({ type: 'REPAIR', value: 1 }))).toMatchObject({ outcome: { whole: false }, button: 'Move' });

    const title = moveOf({ kind: 'PassCagTitleEvent', playerNumber: 1, activation: activation({ humanFighterId: 3, moveLocation: 'GALACTICA_SPACE_1' }), targetPlayerNumber: 2 });
    expect(shown(title).outcome?.whole).toBe(false);

    const pardon = moveOf({ kind: 'PresidentialPardonEvent', playerNumber: 1, targetPlayerNumber: 2, destination: 'COMMAND' });
    expect(shown(pardon)).toMatchObject({ outcome: { from: { character: 'LAURA_ROSLIN' }, whole: false }, button: 'Play' });
  });

  it('sends a character on New Caprica to "Detention" instead of the "Brig" (rule 9.8.2)', () => {
    const brig = (targetPlayerNumber: number) => shown(moveOf({ kind: 'ChooseCharacterForBrigEvent', playerNumber: 1, targetPlayerNumber })).outcome?.to;
    expect(brig(2)).toEqual({ type: 'location', location: 'BRIG' });
    expect(brig(3)).toEqual({ type: 'location', location: 'DETENTION' });
  });

  it('has none for what the board shows nothing of, whose button still says what it does', () => {
    expect(shown(moveOf({ kind: 'PressRoomEvent', playerNumber: 1, targetPlayer: 2 }))).toEqual({ outcome: null, button: 'Activate' });
    expect(shown(moveOf({ kind: 'LaunchScoutEvent', playerNumber: 1, card: { type: 'LAUNCH_SCOUT', value: 1 } }))).toEqual({ outcome: null, button: 'Play' });
    // no viper of the type is left to launch
    expect(shown(activate({ launchShipType: 'VIPER_MARK_VII', launchLocation: 'GALACTICA_SPACE_2' })).outcome).toBeNull();
  });
});
