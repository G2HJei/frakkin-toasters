import { describe, expect, it } from 'vitest';
import { activationLabel, optionLabel } from '../labels/describe';
import { tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';
import { moves } from './answers';
import { shipsApart, shipsOf, withoutAlike } from './shipsApart';

const ship = (id: number, type: string, location: string | null, more: Record<string, unknown> = {}) => ({ id, type, location, pilot: null, damage: [], cargo: null, ...more });

function game(ships: unknown[]): GameProjection {
  return {
    viewer: { kind: 'PlayerViewer', playerNumber: 1 },
    players: [
      { number: 1, character: 'WILLIAM_ADAMA', knownCivilianShips: [] },
      { number: 2, character: 'KARA_STARBUCK_THRACE', knownCivilianShips: [] },
    ],
    galactica: { ships, reserves: [], damagedVipers: [], boardingParty: [] },
  } as unknown as GameProjection;
}

describe('the ships of the answers', () => {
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
      ship(3, 'VIPER', 'GALACTICA_SPACE_4'),
      ship(1016, 'RAIDER', 'GALACTICA_SPACE_4'),
      ship(1017, 'RAIDER', 'GALACTICA_SPACE_4'),
      ship(1018, 'RAIDER', 'GALACTICA_SPACE_7_8'),
      ship(40, 'CIVILIAN', 'GALACTICA_SPACE_4'),
      ship(41, 'CIVILIAN', 'GALACTICA_SPACE_4'),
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
          activate({ moveLocation: 'GALACTICA_SPACE_2' }),
          activate({ attackCylonShipId: 1016 }),
          activate({ attackCylonShipId: 1017 }),
          activate({ attackCylonShipId: 1018 }),
          activate({ escortCivilianShipId: 40 }),
          activate({ escortCivilianShipId: 41 }),
        ],
        shapes: [],
      },
    } as never);

    // the first raider of Space 4 stays, the other reads the same; the one of Space 7–8 and each civilian ship don't
    const kept = withoutAlike(all, tableContext(projection, false, 1)).map((move) => (move.event?.activation as Record<string, unknown>));
    expect(kept.map((activation) => activation.moveLocation ?? activation.attackCylonShipId ?? activation.escortCivilianShipId)).toEqual(['GALACTICA_SPACE_2', 1016, 1018, 40, 41]);
  });

  it('name a civilian ship by its number where the words say the area it leaves', () => {
    const projection = game([ship(3, 'VIPER', 'GALACTICA_SPACE_3'), ship(40, 'CIVILIAN', 'GALACTICA_SPACE_2'), ship(41, 'CIVILIAN', 'GALACTICA_SPACE_2'), ship(42, 'CIVILIAN', 'GALACTICA_SPACE_3')]);
    const apart = shipsApart(tableContext(projection, false, 1), [40, 41, 42]);
    const move = (civilianShipId: number, location: string) => ({ kind: 'Single', event: { kind: 'MoveCivilianShipEvent', civilianShipId, location } });
    const movesLeft = { kind: 'Single', event: { kind: 'ArrangeCivilianShipsEvent', playerNumber: 1, movedShipIds: [41] } };
    const escort = { launchShipType: null, launchLocation: null, humanFighterId: 3, moveLocation: null, attackCylonShipId: null, escortCivilianShipId: 42 };

    // Dee's: a move, then the moves left, which the next offer asks
    expect(optionLabel({ kind: 'AllOf', followups: [move(41, 'GALACTICA_SPACE_1'), movesLeft] } as never, apart)).toBe('Civilian ship #2 moves from Space 2 to Space 1');
    // Communications'
    expect(optionLabel(move(42, 'GALACTICA_SPACE_4') as never, apart)).toBe('Civilian ship #1 moves from Space 3 to Space 4');
    expect(activationLabel(escort, apart)).toBe('Escort Civilian ship #1 from Space 3 with Viper');
    // where nothing says it, the area stays in the name
    expect(apart.shipName?.(41)).toBe('Civilian ship #2 in Space 2');
  });
});
