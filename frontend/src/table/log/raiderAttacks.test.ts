import { describe, expect, it } from 'vitest';
import { partArt, partIcon } from '../../art/Words';
import { partsText } from '../../labels/describe';
import { journal, rolls, scopeOf, shown, type PlayedCard, type Scope } from '../../test/journal';
import { storyLines } from '../playback';
import { foldAttacks, keysOf, scopesOf } from './raiderAttacks';
import { logStory, type LogLine } from './story';

const TYPES: Record<number, string> = { 1: 'VIPER', 2: 'ASSAULT_RAPTOR', 1000: 'BASESTAR' };

const CONTEXT = {
  playerName: (playerNumber: number) => `Player ${playerNumber}`,
  shipName: (id: number) => ({ VIPER: 'Viper', ASSAULT_RAPTOR: 'Assault Raptor', BASESTAR: 'Basestar' })[TYPES[id]] ?? 'Raider',
  shipType: (id: number) => TYPES[id] ?? 'RAIDER',
  artOf: partArt,
  iconOf: partIcon,
};

function told(line: LogLine): string {
  return (line.actor === null ? '' : `Player ${line.actor} `) + partsText(line.words) + (line.source ? ` [${line.source.text}]` : '');
}

// the lines of the log once all have played out, or while some wait
function linesOf(scopes: Scope[], waits: (lines: LogLine[]) => LogLine[] = () => []): LogLine[] {
  const log = journal(...scopes);
  const story = logStory(log, CONTEXT);
  return storyLines(foldAttacks(story, new Set(waits(storyLines(story)).map((line) => line.key)), scopesOf(log), CONTEXT));
}

const folded = (...scopes: Scope[]) => linesOf(scopes).map(told);

const RAIDER = { kind: 'RAIDER_ATTACK', steps: [8], source: null };
const ON_A_VIPER = { kind: 'RAIDER_ATTACK', steps: [5, 8], source: null };

const attacks = (face: number, ...results: Scope[]) => scopeOf(1, { kind: 'AttackGalacticaEvent', cylonShipId: 1001 }, [], [...rolls(1, RAIDER, face), ...results]);
const attacksViper = (face: number, after: PlayedCard[] = [], ...results: Scope[]) =>
  scopeOf(1, { kind: 'AttackViperEvent', raiderId: 1001, humanFighterId: 1 }, [], [...rolls(1, ON_A_VIPER, face, [], after), ...results]);
const rollsAgain = (face: number) => scopeOf(1, { kind: 'RollDieEvent' }, [shown({ kind: 'GameFact.DieRolled', value: face })]);
const hits = (location: string) =>
  scopeOf(1, { kind: 'DamageGalacticaEvent' }, [shown({ kind: 'DeckFact.CardsDrawn', deck: 'GALACTICA_DAMAGE', cards: [location] }), shown({ kind: 'BoardFact.LocationDamaged', location })]);
const losesFuel = scopeOf(1, { kind: 'LoseResourceEvent', resource: 'FUEL', amount: 1 }, [shown({ kind: 'BoardFact.ResourceDecreased', resource: 'FUEL', amount: 1 })]);

describe('foldAttacks', () => {
  it('tells the attacks alike in a row in one line, up to the first that does more than miss', () => {
    expect(folded(attacks(4), attacks(6), attacks(8, hits('ARMORY')), attacks(3), attacks(1))).toEqual([
      'Raiders attack Galactica: 4 and 6 miss, 8 hits the Armory',
      'Raiders attack Galactica: 3 and 1, both miss',
    ]);
  });

  it('tells one alone, and those on something else apart', () => {
    expect(folded(attacks(4), attacksViper(2), attacks(8, hits('ARMORY')))).toEqual([
      'Raider attacks Galactica: 4 misses',
      'Raider attacks Viper: 2 misses',
      'Raider attacks Galactica: 8 hits the Armory',
    ]);
  });

  it('keeps the cards played on a roll and by whom, apart from the attacks beside it', () => {
    expect(folded(attacksViper(2), attacksViper(6, [[2, 'EVASIVE_MANOEUVRES', 2, 0]], rollsAgain(3)), attacksViper(1))).toEqual([
      'Raider attacks Viper: 2 misses',
      'Raider attacks Viper: 6, damaged; Player 2 plays Evasive Maneuvers 2: 3 misses',
      'Raider attacks Viper: 1 misses',
    ]);
    expect(folded(attacks(8, ...rolls(1, RAIDER, 8, [], [[2, 'CALCULATIONS', 5, -1]]).slice(2)))).toEqual(['Raider attacks Galactica: 8, 7 with Calculations 5 (Player 2): miss']);
  });

  it('names what a hit destroys', () => {
    const destroyed = scopeOf(1, { kind: 'AttackViperResultEvent', humanFighterId: 1 }, [shown({ kind: 'ShipFact.ShipMoved', shipId: 1, from: 'GALACTICA_SPACE', to: 'REMOVED', location: null })]);

    expect(folded(attacksViper(8, [], destroyed))).toEqual(['Raider attacks Viper: 8 destroys it']);
  });

  it("leaves a basestar's attack and every other line as they are", () => {
    const basestar = scopeOf(1, { kind: 'AttackGalacticaEvent', cylonShipId: 1000 }, [], rolls(1, { kind: 'BASESTAR_ATTACK', steps: [4], source: null }, 2));

    expect(folded(basestar, losesFuel)).toEqual(['Basestar attacks Galactica', 'The die shows 2: miss', 'The fleet loses 1 fuel']);
  });

  it('holds the lines it stands for, by whose keys it is found', () => {
    const lines = linesOf([attacks(4), attacks(6), losesFuel]);
    const [row] = lines;

    expect(row.folded!.map(told)).toEqual(['Raider attacks Galactica', 'The die shows 4: miss', 'Raider attacks Galactica', 'The die shows 6: miss']);
    expect(row.key).toBe(row.folded![0].key);
    expect(keysOf(row)).toEqual(row.folded!.map((line) => line.key));
    expect(keysOf(lines[1])).toEqual([lines[1].key]);
  });

  it('waits for an attack to play out, with what its hit does', () => {
    const waiting = (from: number) => linesOf([attacks(4), attacks(8, hits('ARMORY'))], (lines) => lines.slice(from)).map(told);

    expect(waiting(1)).toEqual(['Raider attacks Galactica', 'The die shows 4: miss', 'Raider attacks Galactica', 'The die shows 8: hit', 'The Armory is hit']);
    expect(waiting(4)).toEqual(['Raider attacks Galactica: 4 misses', 'Raider attacks Galactica', 'The die shows 8: hit', 'The Armory is hit']);
    expect(waiting(5)).toEqual(['Raiders attack Galactica: 4 misses, 8 hits the Armory']);
  });
});
