import { describe, expect, it } from 'vitest';
import type { LogLine } from './log/story';
import { attackOf, spotsOf } from './spotlight';

const line = (details: Record<string, unknown> | null, ...facts: Record<string, unknown>[]) =>
  ({
    entry: { kind: 'ScopeLog', details },
    told: facts.map((fact) => (fact.kind === 'Hidden' ? fact : { kind: 'Shown', fact })),
  }) as unknown as LogLine;

const ship = (id: number) => `.board-svg [data-motion="ship:${id}"]`;
const portrait = (player: number) => `.mat[data-player="${player}"] .avatar-frame`;

describe('spotsOf', () => {
  it('takes the player and the place an event names, and the target player', () => {
    expect(spotsOf(line({ kind: 'MoveEvent', playerNumber: 2, destination: 'ARMORY', discard: null }))).toEqual([
      portrait(2),
      '.board-svg [data-location="ARMORY"] .frame',
    ]);
    expect(spotsOf(line({ kind: 'AdmiralsQuartersEvent', playerNumber: 1, targetPlayer: 3 }))).toEqual([portrait(1), portrait(3)]);
  });

  it('takes the ships, standees, resources and tracks the facts change, each once', () => {
    const moved = (shipId: number) => ({ kind: 'ShipFact.ShipMoved', shipId, from: 'RESERVES', to: 'AREA', location: 'SPACE_3' });
    expect(spotsOf(line({ kind: 'ActivateRaiderAreaEvent', area: 'SPACE_3', raiderShipIds: [4, 5] }, moved(4), moved(4)))).toEqual([
      '.board-svg [data-location="SPACE_3"] .frame',
      ship(4),
    ]);
    expect(
      spotsOf(
        line(
          null,
          { kind: 'PlayerFact.CharacterMoved', character: 'GAIUS_BALTAR', to: 'BRIG' },
          { kind: 'BoardFact.ResourceDecreased', resource: 'FOOD', amount: 1 },
          { kind: 'BoardFact.PursuitAdvanced' },
        ),
      ),
    ).toEqual(['.board-svg [data-motion="character:GAIUS_BALTAR"]', '.board-svg [data-gauge="food"]', '.board-svg [data-track="Pursuit"]']);
  });

  it('names whose cards the viewer does not see', () => {
    expect(spotsOf(line(null, { kind: 'Hidden', fact: 'PlayerFact.CardsGained', playerNumber: 4, otherPlayerNumber: null, count: 2 }))).toEqual([portrait(4)]);
  });

  it('finds nothing in a choice or an undo', () => {
    expect(spotsOf({ entry: { kind: 'ChoiceLog', option: null }, told: [] } as unknown as LogLine)).toEqual([]);
  });
});

describe('attackOf', () => {
  it('knows the attacker and the target of each attack', () => {
    const galactica = '.board-svg [data-piece="galactica"]';
    expect(attackOf(line({ kind: 'AttackViperEvent', raiderId: 4, humanFighterId: 9 }))).toEqual({ from: ship(4), to: ship(9) });
    expect(attackOf(line({ kind: 'AttackGalacticaEvent', cylonShipId: 4 }))).toEqual({ from: ship(4), to: galactica });
    expect(attackOf(line({ kind: 'AttackCylonShipEvent', humanFighterId: 9, cylonShipId: 4 }))).toEqual({ from: ship(9), to: ship(4) });
    expect(attackOf(line({ kind: 'AttackCylonShipEvent', humanFighterId: null, cylonShipId: 4 }))).toEqual({ from: galactica, to: ship(4) });
    expect(attackOf(line({ kind: 'LaunchNukeEvent', playerNumber: 1, area: 'SPACE_3' }))).toEqual({ from: galactica, to: '.board-svg [data-location="SPACE_3"]', nuke: true });
    expect(attackOf(line({ kind: 'MoveEvent', playerNumber: 1, destination: 'ARMORY' }))).toBeNull();
  });
});
