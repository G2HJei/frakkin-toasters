import { describe, expect, it } from 'vitest';
import { tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';
import { moves } from './answers';
import { inBoardOrder, shipsApart, shipsOf, withoutAlike } from './shipsApart';

const ship = (id: number, type: string, location: string | null, more: Record<string, unknown> = {}) => ({ id, type, location, pilot: null, damage: [], cargo: null, ...more });

function game(ships: unknown[], { reserves = [] as unknown[], known = [] as number[], sandbox = false } = {}): GameProjection {
  return {
    viewer: sandbox ? { kind: 'Sandbox' } : { kind: 'PlayerViewer', playerNumber: 1 },
    players: [
      { number: 1, character: 'WILLIAM_ADAMA', knownCivilianShips: known },
      { number: 2, character: 'KARA_STARBUCK_THRACE', knownCivilianShips: [] },
    ],
    galactica: { ships, reserves, damagedVipers: [], boardingParty: [] },
  } as unknown as GameProjection;
}

const namesOf = (projection: GameProjection, ids: number[], sandbox = false) => {
  const table = shipsApart(tableContext(projection, sandbox, 1), ids);
  return ids.map((id) => table.shipName?.(id));
};

describe('ships named apart in the answers', () => {
  it('tell two ships of one type apart by where they are, and leave a ship alone of its type as it is', () => {
    const projection = game([ship(1016, 'RAIDER', 'GALACTICA_SPACE_7_OCLOCK'), ship(1017, 'RAIDER', 'GALACTICA_SPACE_9_OCLOCK'), ship(1021, 'HEAVY_RAIDER', 'GALACTICA_SPACE_7_OCLOCK')], {
      reserves: [ship(3, 'VIPER', null)],
    });

    expect(namesOf(projection, [1016, 1017, 1021])).toEqual(["Raider · Space 7 o'clock", "Raider · Space 9 o'clock", 'Heavy Raider']);
    // only the ships of the list count
    expect(namesOf(projection, [1016, 1021])).toEqual(['Raider', 'Heavy Raider']);
  });

  it('leave ships of one area alike, but for a pilot or damage', () => {
    const projection = game(
      [
        ship(1, 'VIPER', 'GALACTICA_SPACE_3_OCLOCK'),
        ship(2, 'VIPER', 'GALACTICA_SPACE_3_OCLOCK'),
        ship(4, 'VIPER', 'GALACTICA_SPACE_3_OCLOCK', { pilot: 'KARA_STARBUCK_THRACE' }),
        ship(1001, 'BASESTAR', 'GALACTICA_SPACE_3_OCLOCK'),
        ship(1002, 'BASESTAR', 'GALACTICA_SPACE_3_OCLOCK', { damage: ['DISABLED_HANGAR_BAY'] }),
      ],
      { reserves: [ship(3, 'VIPER', null)] },
    );

    expect(namesOf(projection, [1, 2, 3, 4])).toEqual(["Viper · Space 3 o'clock", "Viper · Space 3 o'clock", 'Viper · Reserves', "Viper · Space 3 o'clock · Starbuck"]);
    expect(namesOf(projection, [1001, 1002])).toEqual(["Basestar · Space 3 o'clock", "Basestar · Space 3 o'clock · Disabled Hangar Bay"]);
  });

  it("show what a civilian ship holds to the player who decides, when he looked at it", () => {
    const cargo = { population: 1, morale: 1, fuel: 0 };
    const ships = [ship(40, 'CIVILIAN', 'GALACTICA_SPACE_5_OCLOCK', { cargo }), ship(41, 'CIVILIAN', 'GALACTICA_SPACE_5_OCLOCK')];

    expect(namesOf(game(ships, { known: [40] }), [40, 41])).toEqual(["1. Civilian ship · Space 5 o'clock · 1 population, 1 morale", "2. Civilian ship · Space 5 o'clock"]);
    // a sandbox's projection holds every cargo: only what the asked player looked at shows
    const both = [ship(40, 'CIVILIAN', 'GALACTICA_SPACE_5_OCLOCK', { cargo }), ship(41, 'CIVILIAN', 'GALACTICA_SPACE_5_OCLOCK', { cargo: { population: 0, morale: 0, fuel: 0 } })];
    expect(namesOf(game(both, { known: [40], sandbox: true }), [40, 41], true)).toEqual(["1. Civilian ship · Space 5 o'clock · 1 population, 1 morale", "2. Civilian ship · Space 5 o'clock"]);
    expect(namesOf(game(both, { known: [40, 41] }), [40, 41])).toEqual(["1. Civilian ship · Space 5 o'clock · 1 population, 1 morale", "2. Civilian ship · Space 5 o'clock · nothing"]);
  });

  it('number the civilian ships of an area as its pile lies, by id, whichever of them the list names', () => {
    const projection = game([
      ship(52, 'CIVILIAN', 'GALACTICA_SPACE_9_OCLOCK'),
      ship(1016, 'RAIDER', 'GALACTICA_SPACE_9_OCLOCK'),
      ship(47, 'CIVILIAN', 'GALACTICA_SPACE_9_OCLOCK'),
      ship(44, 'CIVILIAN', 'GALACTICA_SPACE_3_OCLOCK'),
      ship(49, 'CIVILIAN', 'GALACTICA_SPACE_9_OCLOCK'),
    ]);

    expect(namesOf(projection, [52, 47, 44, 49])).toEqual([
      "3. Civilian ship · Space 9 o'clock",
      "1. Civilian ship · Space 9 o'clock",
      "1. Civilian ship · Space 3 o'clock",
      "2. Civilian ship · Space 9 o'clock",
    ]);
    // alone in the list it keeps its number, and the raider beside it is a raider
    expect(namesOf(projection, [49, 1016])).toEqual(["2. Civilian ship · Space 9 o'clock", 'Raider']);
  });

  it('list the answers naming one civilian ship each as the board lays them out, by area, then number', () => {
    const projection = game([
      ship(52, 'CIVILIAN', 'GALACTICA_SPACE_9_OCLOCK'),
      ship(47, 'CIVILIAN', 'GALACTICA_SPACE_9_OCLOCK'),
      ship(44, 'CIVILIAN', 'GALACTICA_SPACE_11_OCLOCK'),
      ship(45, 'CIVILIAN', 'GALACTICA_SPACE_3_OCLOCK'),
    ]);
    const destroy = (shipId: number) => ({ kind: 'Single', event: { kind: 'DestroyCivilianShipEvent', shipId, escortOffered: false } });
    const all = moves({
      kind: 'Choose',
      player: 1,
      options: [{ kind: 'Single', event: { kind: 'NoOpEvent', playerNumber: 1 } }, destroy(44), destroy(45), destroy(47), destroy(52)],
      answers: [],
    } as never);

    const ordered = inBoardOrder(all, tableContext(projection, false, 1));
    // the pass keeps its place
    expect(ordered.map((move) => move.option)).toEqual([0, 2, 3, 4, 1]);
  });

  it('find the ships the answers name, nested ones and a shape\'s ships to pick too', () => {
    const activation = (fighter: number, target: number | null) => ({ launchShipType: null, launchLocation: null, humanFighterId: fighter, moveLocation: null, attackCylonShipId: target, escortCivilianShipId: null });
    const all = moves({
      kind: 'Decide',
      player: 1,
      action: 'ActivateViperEvent',
      constraints: [],
      topic: null,
      answers: {
        events: [
          { kind: 'ActivateViperEvent', playerNumber: 1, activation: activation(1, 1016) },
          { kind: 'RepairEvent', playerNumber: 1, card: { type: 'REPAIR', value: 1 }, viperIds: [7, 8] },
        ],
        shapes: [{ example: { kind: 'SacrificeEvent', playerNumber: 1, shipIds: [1017] }, pick: { kind: 'ShipPick', component: 'shipIds', shipIds: [1017, 1018], min: 1, max: 2 } }],
      },
    } as never);

    expect(shipsOf(all).sort((a, b) => a - b)).toEqual([1, 7, 8, 1016, 1017, 1018]);
  });
  it("show an answer once that reads as an earlier one, as two raiders of an area are alike, but never a civilian ship's", () => {
    const projection = game([
      ship(3, 'VIPER', 'GALACTICA_SPACE_7_OCLOCK'),
      ship(1016, 'RAIDER', 'GALACTICA_SPACE_7_OCLOCK'),
      ship(1017, 'RAIDER', 'GALACTICA_SPACE_7_OCLOCK'),
      ship(1018, 'RAIDER', 'GALACTICA_SPACE_9_OCLOCK'),
      ship(40, 'CIVILIAN', 'GALACTICA_SPACE_7_OCLOCK'),
      ship(41, 'CIVILIAN', 'GALACTICA_SPACE_7_OCLOCK'),
    ]);
    const activate = (more: Record<string, unknown>) => ({
      kind: 'ActivateViperEvent',
      playerNumber: 1,
      activation: { launchShipType: null, launchLocation: null, humanFighterId: 3, moveLocation: null, attackCylonShipId: null, escortCivilianShipId: null, ...more },
    });
    const all = moves({
      kind: 'Decide',
      player: 1,
      action: 'ActivateViperEvent',
      constraints: [],
      topic: null,
      answers: {
        events: [
          activate({ moveLocation: 'GALACTICA_SPACE_5_OCLOCK' }),
          activate({ attackCylonShipId: 1016 }),
          activate({ attackCylonShipId: 1017 }),
          activate({ attackCylonShipId: 1018 }),
          activate({ escortCivilianShipId: 40 }),
          activate({ escortCivilianShipId: 41 }),
        ],
        shapes: [],
      },
    } as never);

    // the first raider of 7 o'clock stays, the other reads the same; the one of 9 o'clock and each civilian ship don't
    const kept = withoutAlike(all, tableContext(projection, false, 1)).map((move) => (move.event?.activation as Record<string, unknown>));
    expect(kept.map((activation) => activation.moveLocation ?? activation.attackCylonShipId ?? activation.escortCivilianShipId)).toEqual(['GALACTICA_SPACE_5_OCLOCK', 1016, 1018, 40, 41]);
  });
});
