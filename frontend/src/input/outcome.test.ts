import { describe, expect, it } from 'vitest';
import { CONFIRM_LABELS } from '../labels/overrides';
import { tableContext } from '../table/tableContext';
import { recordNamed } from '../wire/schema';
import type { GameProjection } from '../wire/types';
import type { Followup } from '../wire/types';
import type { Answer, Move } from './answers';
import { confirmLabel } from './moveLabels';
import { OUTCOMES, outcomeOf } from './outcome';

const at = (location: string) => ({ type: 'location', location });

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
    damagedVipers: [
      { id: 6, type: 'VIPER' },
      { id: 5, type: 'VIPER' },
    ],
    boardingParty: [],
    fuel: 1,
    population: 9,
    jumpPreparation: 'POSITION_2',
  },
  titles: { president: 'LAURA_ROSLIN', admiral: 'WILLIAM_ADAMA', cag: null },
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
  return { outcome, button: confirmLabel(move, outcome?.effects[0].act ?? null) };
};
const only = (effect: unknown, whole = true) => ({ effects: [effect], whole });
const effectsOf = (event: Answer) => shown(moveOf(event)).outcome?.effects;

describe('what a move does on the board', () => {
  it('is known for events and fields the wire has', () => {
    const fields = Object.entries(OUTCOMES).flatMap(([kind, { shows }]) => shows.map((field) => [kind, field]));
    expect(fields.filter(([kind, field]) => !recordNamed(kind)?.components.some((component) => component.name === field))).toEqual([]);
    expect(Object.keys(CONFIRM_LABELS).filter((kind) => !recordNamed(kind))).toEqual([]);
  });

  it('tells the four activations of a viper apart (rule 11.1.1)', () => {
    expect(shown(activate({ launchShipType: 'VIPER', launchLocation: 'GALACTICA_SPACE_2' }))).toEqual({
      // one of the Reserves, never a damaged one
      outcome: only({ act: 'launch', from: { type: 'ship', id: 8 }, to: at('GALACTICA_SPACE_2') }),
      button: 'Launch',
    });
    expect(shown(activate({ humanFighterId: 3, moveLocation: 'GALACTICA_SPACE_1' }))).toEqual({
      outcome: only({ act: 'move', from: { type: 'ship', id: 3 }, to: at('GALACTICA_SPACE_1') }),
      button: 'Move',
    });
    expect(shown(activate({ humanFighterId: 3, attackCylonShipId: 1000 }))).toEqual({
      outcome: only({ act: 'attack', from: { type: 'ship', id: 3 }, to: { type: 'ship', id: 1000 } }),
      button: 'Attack',
    });
    expect(shown(activate({ humanFighterId: 3, escortCivilianShipId: 40 }))).toEqual({
      outcome: only({ act: 'escort', from: { type: 'ship', id: 40 }, to: { type: 'pile', pile: 'CIVILIAN' } }),
      button: 'Escort',
    });
  });

  it('needs the words for what the board does not show: a discarded card, a card played', () => {
    const move = (discardCard: unknown) => moveOf({ kind: 'MoveEvent', playerNumber: 1, destination: 'ARMORY', discardCard });
    expect(shown(move(null)).outcome).toEqual(only({ act: 'move', from: { type: 'character', character: 'WILLIAM_ADAMA' }, to: at('ARMORY') }));
    expect(shown(move({ type: 'REPAIR', value: 1 }))).toMatchObject({ outcome: { whole: false }, button: 'Move' });

    const pardon = moveOf({ kind: 'PresidentialPardonEvent', playerNumber: 1, targetPlayerNumber: 2, destination: 'COMMAND' });
    expect(shown(pardon)).toMatchObject({ outcome: { effects: [{ from: { character: 'LAURA_ROSLIN' } }], whole: false }, button: 'Play' });
  });

  it('is all an answer does: the viper activated and the title passed on, the two resources of an option', () => {
    const title = moveOf({ kind: 'PassCagTitleEvent', playerNumber: 1, activation: activation({ humanFighterId: 3, moveLocation: 'GALACTICA_SPACE_1' }), targetPlayerNumber: 2 });
    expect(shown(title).outcome).toEqual({
      effects: [
        { act: 'move', from: { type: 'ship', id: 3 }, to: at('GALACTICA_SPACE_1') },
        { act: 'give', from: { type: 'title', title: 'CAG' }, to: { type: 'mat', playerNumber: 2, character: 'LAURA_ROSLIN' } },
      ],
      whole: true,
    });

    const change = (kind: string, resource: string, amount: number) => ({ kind: 'Single', event: { kind, resource, amount } });
    const option: Move = {
      option: 0,
      event: null,
      followup: { kind: 'AllOf', followups: [change('LoseResourceEvent', 'FUEL', 2), change('GainResourceEvent', 'POPULATION', 1)] } as unknown as Followup,
      submits: false,
      pick: null,
    };
    expect(outcomeOf(option, table)).toEqual({
      effects: [
        // no more than there is
        { act: 'change', from: null, to: { type: 'resource', resource: 'FUEL' }, amount: -1 },
        { act: 'change', from: null, to: { type: 'resource', resource: 'POPULATION' }, amount: 1 },
      ],
      whole: true,
    });
  });

  it('follows what the elements of a picker are, and shows none before they are picked', () => {
    const repair = (viperIds: number[]) => ({ kind: 'RepairEvent', playerNumber: 1, card: { type: 'REPAIR', value: 1 }, viperIds });
    const shape = { ...moveOf(repair([5, 6])), pick: { kind: 'ShipPick', component: 'viperIds', shipIds: [5, 6], min: 1, max: 2 } } as Move;
    expect(outcomeOf(shape, table)).toBeNull();
    expect(effectsOf(repair([6]))).toEqual([{ act: 'repair', from: { type: 'ship', id: 6 }, to: { type: 'reserves' } }]);
    // without vipers it repairs his location
    expect(effectsOf(repair([]))).toEqual([{ act: 'repair', from: null, to: at('COMMAND') }]);
  });

  it('moves the jump preparation track as far as it goes, and gives no title to who holds it', () => {
    const track = (position: string) => ({ type: 'track', track: 'JumpPreparation', position });
    expect(effectsOf({ kind: 'CylonPowerDecreaseJumpTrackEvent', playerNumber: 1, revealerPlayerNumber: 1 })).toEqual([{ act: 'move', from: track('POSITION_2'), to: track('START') }]);
    const order = (targetPlayerNumber: number) => effectsOf({ kind: 'PresidentialOrderEvent', playerNumber: 1, title: 'PRESIDENT', targetPlayerNumber });
    expect(order(1)).toEqual([{ act: 'give', from: { type: 'title', title: 'PRESIDENT' }, to: { type: 'mat', playerNumber: 1, character: 'WILLIAM_ADAMA' } }]);
    expect(order(2)).toBeUndefined();
  });

  it("tells a damage token that hits a location from one that takes a resource (rule 11.7.2.1)", () => {
    expect(effectsOf({ kind: 'ChooseGalacticaDamageEvent', playerNumber: 1, resolved: 'HANGAR_DECK', returned: 'FUEL' })).toEqual([{ act: 'attack', from: null, to: at('HANGAR_DECK') }]);
    expect(effectsOf({ kind: 'ChooseGalacticaDamageEvent', playerNumber: 1, resolved: 'FUEL', returned: 'HANGAR_DECK' })).toEqual([{ act: 'change', from: null, to: { type: 'resource', resource: 'FUEL' }, amount: -1 }]);
  });

  it('sends a character on New Caprica to "Detention" instead of the "Brig" (rule 9.8.2)', () => {
    const brig = (targetPlayerNumber: number) => effectsOf({ kind: 'ChooseCharacterForBrigEvent', playerNumber: 1, targetPlayerNumber })?.[0].to;
    expect(brig(2)).toEqual(at('BRIG'));
    expect(brig(3)).toEqual(at('DETENTION'));
  });

  it('has none for what the board shows nothing of, whose button still says what it does', () => {
    expect(shown(moveOf({ kind: 'AirlockEvent', playerNumber: 1, targetPlayer: 2 }))).toEqual({ outcome: null, button: 'Activate' });
    expect(shown(moveOf({ kind: 'LaunchScoutEvent', playerNumber: 1, card: { type: 'LAUNCH_SCOUT', value: 1 } }))).toEqual({ outcome: null, button: 'Play' });
    // no viper of the type is left to launch
    expect(shown(activate({ launchShipType: 'VIPER_MARK_VII', launchLocation: 'GALACTICA_SPACE_2' })).outcome).toBeNull();
  });

  const mat = (playerNumber: number, character: string) => ({ type: 'mat', playerNumber, character });
  const ship = (id: number) => ({ type: 'ship', id });
  const pile = (name: string) => ({ type: 'pile', pile: name });
  const inGame = (more: Record<string, unknown>) => {
    const other = tableContext({ ...game, ...more }, false, 1);
    return (kind: string, values: Record<string, unknown> = {}) => outcomeOf(moveOf({ kind, playerNumber: 1, ...values }), other)?.effects;
  };

  it('tells what an action of a location is worth before its roll or its choice, and the rest in words', () => {
    const jump = shown(moveOf({ kind: 'FTLControlEvent', playerNumber: 1 }));
    expect(jump).toMatchObject({ outcome: { effects: [{ act: 'move', to: { position: 'JUMP' } }], whole: false }, button: 'Activate' });
  });

  it('places the ships that are left, the last of them from the Cylon Fleet board (rules 11.4.2 and 13.4)', () => {
    const ships = { basestars: 1, raiders: 3, civilianShips: 2, cylonArea: null };
    const few = {
      cylonSupply: { ships: [{ id: 21, type: 'RAIDER' }], centurions: 4 },
      cylonFleet: { ships: [{ id: 31, type: 'RAIDER' }, { id: 32, type: 'BASESTAR' }] },
      decks: [{ deck: 'CIVILIAN_SHIPS', size: 1 }],
    };
    expect(inGame(few)('PlaceShipsEvent', ships)).toEqual([
      { act: 'move', from: ship(32), to: at('GALACTICA_SPACE_7_8') },
      { act: 'move', from: pile('RAIDER'), to: at('GALACTICA_SPACE_7_8'), amount: 1 },
      { act: 'move', from: ship(31), to: at('GALACTICA_SPACE_7_8') },
      { act: 'move', from: pile('CIVILIAN'), to: at('GALACTICA_SPACE_1'), amount: 1 },
    ]);
    // none while Galactica is away (rule 14.4)
    expect(inGame({ ...few, newCaprica: { step: 'OCCUPIED' } })('PlaceShipsEvent', ships)).toBeUndefined();
  });

  it('destroys a raider per unmanned viper of its area, and brings every viper and pilot home with "Clipped Wings"', () => {
    const fighter = (id: number, location: string, pilot: string | null = null, type = 'VIPER') => ({ id, type, location, pilot });
    const ships = [
      fighter(4, 'GALACTICA_SPACE_2', 'SAUL_TIGH'),
      fighter(3, 'GALACTICA_SPACE_1'),
      fighter(2, 'GALACTICA_SPACE_1', null, 'VIPER_MARK_VII'),
      fighter(1, 'GALACTICA_SPACE_1'),
      ...[51, 52, 53].map((id) => fighter(id, id === 53 ? 'GALACTICA_SPACE_2' : 'GALACTICA_SPACE_1', null, 'RAIDER')),
    ];
    const inBattle = inGame({ galactica: { ...game.galactica, ships } });
    expect(inBattle('UnmannedVipersStrikeEvent')).toEqual([
      { act: 'attack', from: ship(1), to: ship(51) },
      { act: 'attack', from: ship(2), to: ship(52) },
    ]);
    const home = inBattle('ClippedWingsEvent')!;
    expect(home.filter(({ to }) => to.type === 'reserves').map(({ from }) => from)).toEqual([5, 6, 1, 2, 3, 4].map(ship));
    expect(home).toContainEqual({ act: 'move', from: { type: 'character', character: 'SAUL_TIGH' }, to: at('HANGAR_DECK') });
  });

  it('moves an occupation force along its track, and destroys a stacked ship with the one that leaves it', () => {
    const occupied = inGame({ newCaprica: { step: 'OCCUPIED', occupationForcesInSupply: 1, lockedShips: { size: 0 }, preparedShips: { size: 2 } } });
    const activate = (location: string) => occupied('ActivateOccupationForceEvent', { location });
    expect(activate('BREEDERS_CANYON')).toEqual([{ act: 'move', from: { type: 'forces', location: 'BREEDERS_CANYON' }, to: at('SHIPYARD') }]);
    expect(activate('SHIPYARD')).toEqual([{ act: 'attack', from: null, to: pile('PREPARED_CIVILIAN_SHIPS') }]);
    expect(occupied('OccupationAuthorityCylonEvent')).toMatchObject([{ act: 'move', from: null, to: at('OCCUPATION_AUTHORITY') }]);
  });

  it('brings the cards drawn to their player face down, no more than are left', () => {
    const decks = (size: number, discardSize: number) => ({ decks: [{ deck: 'SUPER_CRISIS', size, discardSize }] });
    const two = { act: 'give', from: null, to: mat(1, 'WILLIAM_ADAMA'), amount: 2 };
    expect(inGame(decks(1, 4))('DontTrustAnyoneEvent')).toMatchObject([two]);
    expect(inGame(decks(1, 0))('DontTrustAnyoneEvent')).toMatchObject([{ ...two, amount: 1 }]);
    expect(inGame(decks(0, 0))('DontTrustAnyoneEvent')).toBeUndefined();
    // a Quorum Card is the President's, whoever draws it
    expect(inGame({})('PresidentTitleActionEvent')).toMatchObject([{ to: mat(2, 'LAURA_ROSLIN') }]);
  });

  it('hands cards and tokens from mat to mat', () => {
    const players = game.players!.map((player) => ({ ...player, skillCards: { count: player.number, cards: null } }));
    const [he, other] = [mat(1, 'WILLIAM_ADAMA'), mat(2, 'LAURA_ROSLIN')];
    const play = inGame({ players });
    expect(play('CrypticMessageEvent', { targetPlayerNumber: 2 })).toMatchObject([
      { act: 'give', from: he, to: other, amount: 1 },
      { act: 'give', from: other, to: he, amount: 2 },
    ]);
    expect(play('CultLeaderEvent', { targetPlayerNumber: 2, give: false })).toMatchObject([{ from: other, to: he }]);
    // "Probation" may stay with the President himself
    expect(play('ProbationEvent', { holderPlayerNumber: 1 })).toMatchObject([{ from: null, to: he }]);
  });

  it('aims at who is executed, as his hidden cards decide what comes after', () => {
    expect(effectsOf({ kind: 'DischargeOfAFirearmEvent', playerNumber: 1, targetPlayerNumber: 2 })).toEqual([{ act: 'attack', from: null, to: { type: 'character', character: 'LAURA_ROSLIN' } }]);
    expect(shown(moveOf({ kind: 'DischargeOfAFirearmEvent', playerNumber: 1, targetPlayerNumber: 2 })).button).toBe('Execute');
  });

  it('does what the Crisis Card says with the player picked, or with nobody', () => {
    const pick = (card: string, targetPlayerNumber: number | null) => inGame({ turn: { currentPlayer: 2 } })('ChooseCrisisTargetEvent', { card, targetPlayerNumber });
    expect(pick('INTERROGATION', 2)).toEqual([{ act: 'move', from: { type: 'character', character: 'LAURA_ROSLIN' }, to: at('SICKBAY') }]);
    expect(pick('THE_CIRCLE', null)).toMatchObject([{ act: 'attack', to: { character: 'LAURA_ROSLIN' } }]);
    expect(pick('THE_CIRCLE', 1)).toMatchObject([{ act: 'give', from: { title: 'PRESIDENT' }, to: mat(1, 'WILLIAM_ADAMA') }]);
    expect(pick('REQUESTED_RESIGNATION', null)).toMatchObject([{ act: 'move', from: { character: 'WILLIAM_ADAMA' }, to: at('BRIG') }]);
  });
});
