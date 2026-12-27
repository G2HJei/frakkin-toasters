import { describe, expect, it } from 'vitest';
import { numbers } from '../statistics/numbers';
import { summarize } from '../statistics/summary';
import { statisticsOf } from '../test/statistics';
import type { Statistics } from '../wire/types';
import {
  againstAverage,
  checkFigures,
  checkResultBars,
  checkStrengths,
  comparison,
  condemnedFigures,
  dice,
  dieColumns,
  eliminatedBars,
  fleetFigures,
  gameFacts,
  gameHalves,
  headline,
  lengthColumns,
  locationShots,
  lossBars,
  objectiveFigures,
  officeFigures,
  playedCharacters,
  playerCountBars,
  resultFigures,
  SECTORS,
  sideBars,
  skillCardShots,
  spaceFigures,
  titleTurnFigures,
  troubleFigures,
  type Shown,
} from './statistics';

const ALL = { objective: null, practice: true };

function shown(statistics: Statistics, { site = false, perGame = false, against = undefined as Statistics | undefined } = {}): Shown {
  const own = summarize(statistics, ALL);
  return { site, own, numbers: numbers(perGame, own.games.playedIn), average: against ? summarize(against, ALL) : null };
}

const played = (regular: NonNullable<Parameters<typeof statisticsOf>[0]['KOBOL']>['regular']) => statisticsOf({ KOBOL: { regular } });
const told = (figures: { name: string; value: string; detail?: string }[]) => figures.map(({ name, value, detail }) => [name, value, ...(detail ? [detail] : [])].join(' | '));
const sector = (key: string) => SECTORS.find((one) => one.key === key)!;

describe('the results', () => {
  const lone = played({
    playedIn: 8,
    table: { games: 8, humanWins: 5, loneCylonGames: 4, loneCylonWins: 2, comebacks: 3, lostOnGoals: 2 },
    results: { won: { HUMAN: 4, CYLON: 1 }, lost: { HUMAN: 2, CYLON: 1 }, loneCylonWins: 1, comebacks: 1 },
  });

  it('tell a person his own wins, and the site who won', () => {
    expect(headline(shown(lone))).toEqual({ figure: '5', words: 'won and 3 lost, of 8 finished games' });
    expect(headline(shown(lone, { perGame: true }))).toEqual({ figure: '63%', words: 'won of 8 finished games' });
    expect(headline(shown(lone, { site: true }))).toEqual({ figure: '8', words: 'finished games, 5 won by the humans and 3 by the Cylons' });
    expect(sideBars(shown(lone)).map(({ name, end }) => `${name}: ${end}`)).toEqual(['Human: 4 of 6', 'Cylon: 1 of 2']);
  });

  it('tell the lone Cylon games together, and leave out what never happened', () => {
    expect(told(resultFigures(shown(lone)))).toEqual(['Lone Cylon games | 4 | 2 won by the Cylon, 1 by this player', 'Won from 0 of a resource | 1']);
    expect(told(resultFigures(shown(lone, { perGame: true })))).toEqual(['Lone Cylon games | 50% | 50% won by the Cylon, 1 by this player', 'Won from 0 of a resource | 13%']);
  });

  it("count the site's comebacks once for each table", () => {
    expect(told(resultFigures(shown(lone, { site: true })))).toEqual([
      'Lone Cylon games | 4 | 2 won by the Cylon',
      'Won from 0 of a resource | 3',
      'Lost to Personal Goals | 2',
    ]);
  });
});

describe('the games', () => {
  it('have a length for every five turns between the shortest and the longest', () => {
    const columns = lengthColumns(shown(played({ table: { games: 3, lengths: { 15: 1, 30: 2 } } })));
    expect(columns.map(({ at, n }) => [at, n])).toEqual([
      [15, 1],
      [20, 0],
      [25, 0],
      [30, 2],
    ]);
    expect(columns[0].tip).toBe('11 to 15 turns\n1 game, 33%');
    expect(lengthColumns(shown(played({ left: 1 })))).toEqual([]);
  });

  it('tell how many played, and how often the humans won then', () => {
    const counted = played({ table: { games: 4, humanWins: 1, playerCounts: { 4: 1, 5: 3 }, humanWinsByPlayerCount: { 5: 1 } } });
    expect(playerCountBars(shown(counted)).map(({ name, end }) => `${name}: ${end}`)).toEqual(['4 players: 0 of 1', '5 players: 1 of 3']);
  });

  it('tell why the humans lost, a game under each resource that ran out in it', () => {
    const lost = played({ table: { games: 7, humanWins: 2, humansLostBy: { RESOURCES_DEPLETED: 4, GALACTICA_BOARDED: 1 }, ranOut: { MORALE: 4, FOOD: 1 } } });
    const bars = lossBars(shown(lost, { perGame: true }));
    expect(bars.map(({ name, end }) => `${name}: ${end}`)).toEqual(['Out of morale: 80%', 'Out of food: 20%', 'Galactica boarded: 20%']);
    expect(bars[0].tip).toContain('More than one resource can run out in a game');
    const single = played({ table: { games: 1, humansLostBy: { RESOURCES_DEPLETED: 1 }, ranOut: { MORALE: 1 } } });
    expect(lossBars(shown(single))[0].tip).toBe('Out of morale\n1 game, 100% of the ones the humans lost');
  });

  it('tell how the skill checks ended', () => {
    const checked = shown(played({ table: { games: 2, skillChecks: { PASS: 6, FAIL: 2 } } }));
    expect(checkResultBars(checked).map(({ name, end, tip }) => [name, end, tip])).toEqual([
      ['Passed', '6', 'Passed: 75% of the skill checks\n6 in all, 3.0 per game'],
      ['Failed', '2', 'Failed: 25% of the skill checks\n2 in all, 1.0 per game'],
    ]);
  });

  it('tell the practice games apart only where there are any', () => {
    const regular = { live: 1, table: { games: 3 } };
    expect(gameHalves(shown(played(regular))).map(({ tip }) => tip)).toEqual(['2 by email, 67%\n1 live, 33%']);
    const both = statisticsOf({ KOBOL: { regular, practice: { table: { games: 1 } } } });
    expect(gameHalves(shown(both)).map(({ tip }) => tip)).toEqual(['3 by email, 75%\n1 live, 25%', '3 regular, 75%\n1 practice, 25%']);
  });

  it('leave out the facts nothing was counted for, and keep the sandboxes whole per game', () => {
    const left = statisticsOf({ KOBOL: { sandboxes: 3, regular: { left: 1, playedIn: 3, table: { games: 3, distance: 12 }, results: { won: { HUMAN: 3 } } } } });
    expect(told(gameFacts(shown(left)))).toEqual(['Distance traveled | 12', 'Left before the end | 1', 'Sandboxes created | 3']);
    expect(told(gameFacts(shown(left, { perGame: true })))).toEqual(['Distance traveled | 4.0', 'Left before the end | 25%', 'Sandboxes created | 3']);
  });
});

describe("the site's own figures", () => {
  const statistics = statisticsOf({
    KOBOL: { regular: { playedIn: 20, table: { games: 4 }, play: { strengthForChecks: 9 }, site: { shipsLost: { CIVILIAN: 6 }, nukesUsed: 2, destinyForChecks: 4, destinyAgainstChecks: 8, condemned: { ADMIRALS_QUARTERS: 4 }, condemnedCylons: { ADMIRALS_QUARTERS: 3 } } } },
    EARTH: { regular: { table: { games: 2 }, site: { missions: { PASSED: 3, FAILED: 1 } } } },
    IONIAN_NEBULA: { regular: { table: { games: 2 }, site: { eliminated: { HUMAN: 1, CYLON: 4 } } } },
    NEW_CAPRICA: { regular: { table: { games: 2 }, site: { shipsPrepared: 5, shipsLostOnNewCaprica: 4, occupationForcesDestroyed: 6 } } },
  });

  it('tell of the tables, per game of the objective that has them', () => {
    const site = shown(statistics, { site: true, perGame: true });

    expect(told(fleetFigures(site))).toEqual(['Civilian ships lost | 0.60', 'Nukes used | 0.20']);
    expect(told(condemnedFigures(site))).toEqual(["Admiral's Quarters | 75% | of 4"]);
    expect(told(objectiveFigures(site))).toEqual([
      'Missions passed | 75% | of 4',
      'Eliminated at the Crossroads | 2.5',
      'Civilian ships prepared | 2.5',
      'Civilian ships lost on New Caprica | 2.0',
      'Occupation forces destroyed | 3.0',
    ]);
    expect(checkStrengths(site).map(({ whose, helpedBy, hurtBy }) => [whose, helpedBy, hurtBy])).toEqual([
      ['The cards of the players', '0.45', '0'],
      ['The Destiny deck', '0.40', '0.80'],
    ]);
  });

  it("aren't told of a person, whose cards are the only ones", () => {
    const person = shown(statistics);

    expect([...fleetFigures(person), ...condemnedFigures(person), ...objectiveFigures(person)]).toEqual([]);
    expect(checkStrengths(person).map(({ key, whose }) => [key, whose])).toEqual([['PLAYERS', undefined]]);
  });

  it('tell which side the eliminated were on: everyone on the site, and a person himself', () => {
    const trial = statisticsOf({
      IONIAN_NEBULA: { regular: { playedIn: 4, table: { games: 4 }, play: { eliminated: 3 }, results: { eliminated: { CYLON: 1, HUMAN: 2 } }, site: { eliminated: { CYLON_LEADER: 2, CYLON: 4, HUMAN: 2 } } } },
    });
    const sides = (one: Shown) => eliminatedBars(one).map(({ value, colors }) => [value, colors.map(({ name, n, share }) => `${name}: ${n}, ${share}`)]);

    expect(told(troubleFigures(shown(trial)))).toEqual(['Eliminated at the Crossroads | 3']);
    expect(troubleFigures(shown(trial, { site: true }))).toEqual([]);
    expect(sides(shown(trial))).toEqual([['3', ['Human: 2, 67%', 'Cylon: 1, 33%']]]);
    expect(sides(shown(trial, { site: true, perGame: true }))).toEqual([['2.0', ['Human: 2, 25%', 'Cylon: 4, 50%', 'Cylon Leader: 2, 25%']]]);
    expect(eliminatedBars(shown(statistics))).toEqual([]);
  });
});

describe('the play', () => {
  const play = played({
    playedIn: 4,
    play: {
      locationsActivated: { BRIG: 4, AIRLOCK: 1, COMMAND: 7 },
      locationChecksPassed: { BRIG: 3 },
      brigByVote: 1,
      brigOtherwise: 5,
      turnsStartedInBrig: 1,
      executions: { TRAUMA: 3, EMOTIONALLY_FRAGILE: 2, AIRLOCK: 1, CROSSROADS: 1 },
      becameCylon: { SETUP: 2 },
      cylonShipsDestroyed: { BASESTAR: 1, RAIDER: 8 },
      titlesGained: { CAG: 2 },
      titlesLost: { CAG: 1 },
      mutinyCardsDrawn: 4,
      characters: { GAIUS_BALTAR: 1, WILLIAM_ADAMA: 3 },
      abilitiesUsed: { INSPIRATIONAL_LEADER: 6 },
    },
    results: { wonWith: { WILLIAM_ADAMA: 2 } },
  });

  it('names what was counted, with what belongs to it, and nothing else', () => {
    expect(told(troubleFigures(shown(play)))).toEqual([
      'Became a Cylon | 2 | 2 from the start',
      'Sent to the “Brig” | 6 | 1 by a vote, 1 turn begun there',
      'Executed | 7 | 3 trauma disaster, 2 Emotionally Fragile, 2 otherwise',
    ]);
    expect(told(spaceFigures(shown(play)))).toEqual(['Raiders destroyed | 8', 'Basestars destroyed | 1']);
    expect(told(officeFigures(shown(play)))).toEqual(['Times CAG | 2 | lost title 1 time', 'Mutiny Cards played | 0 | of 4 drawn']);
  });

  it('averages what adds up to nothing: the rolls, and the turn of a reveal', () => {
    const revealed = played({ playedIn: 4, play: { dieRolls: { 1: 1, 8: 3 }, rollsChanged: 2, shotDown: 3, revealed: { IN_BRIG: 1, OUTSIDE_BRIG: 1 }, revealTurns: 15, turnsHidden: 12 } });
    const cylon = shown(revealed);

    expect(told(spaceFigures(cylon))).toEqual(['Shot down while piloting | 3', 'Die rolls | 4 | 2 outcomes changed']);
    expect(dieColumns(cylon).map(({ n }) => n)).toEqual([1, 0, 0, 0, 0, 0, 0, 3]);
    expect(dieColumns(shown(play))).toEqual([]);
    expect(dice(cylon)).toMatchObject({ roll: { value: '6.3', n: 6.25, usual: undefined }, halves: { tip: '1 from 1 to 4, 25%\n3 from 5 to 8, 75%' } });
    expect(dice(shown(play))).toBeNull();
    expect(told(troubleFigures(cylon))[1]).toBe('Turns as a hidden Cylon | 12 | revealed on turn 7.5 on average');
    // over the reveals, not the games
    expect(told(troubleFigures(shown(revealed, { perGame: true })))[1]).toBe('Turns as a hidden Cylon | 6.0 | revealed on turn 7.5 on average');
  });

  it('tells how many of the turns with a title were a hidden Cylon’s', () => {
    const held = shown(played({ playedIn: 1, play: { turnsWithTitle: { ADMIRAL: 8, PRESIDENT: 5 }, turnsWithTitleHidden: { ADMIRAL: 2 } } }));

    expect(told(titleTurnFigures(held))).toEqual(['President | 5', 'Admiral | 8 | 2 as a hidden Cylon']);
  });

  it("tells only the locations' skill checks that passed, of the ones begun", () => {
    expect(told(checkFigures(shown(play)))).toEqual(['Brig | 3 | of 4']);
    expect(told(checkFigures(shown(play, { perGame: true })))).toEqual(['Brig | 75% | of 4']);
  });

  it('gives every character his own abilities', () => {
    const [adama, baltar] = playedCharacters(shown(play));
    expect(adama).toMatchObject({ character: 'WILLIAM_ADAMA', n: 3, won: 2, sentence: 'Played in 3 games, 75%. Won 2 of them, 67%.' });
    expect(adama.abilities.map(({ name, end }) => `${name}: ${end}`)).toEqual(['Inspirational Leader: 6']);
    expect(baltar).toMatchObject({ character: 'GAIUS_BALTAR', sentence: 'Played in 1 game, 25%. Won none of them.', abilities: [] });
  });

  it("counts a game of the site once for each of its players, whom a figure of their play is about", () => {
    const everyone = shown(play, { site: true });

    expect(locationShots(everyone)[0].tip).toContain('per player in a game');
    expect(gameFacts(everyone).every(({ tip }) => !tip.includes('per player'))).toBe(true);
    expect(playedCharacters(everyone).map(({ sentence }) => sentence)).toEqual(['Played 3 times, by 75% of the players. Won 2 of them, 67%.', 'Played 1 time, by 25% of the players. Won none of them.']);
  });

  it("compares a person's game with the site's average", () => {
    const site = (activated: number) => summarize(played({ playedIn: 10, play: { locationsActivated: { COMMAND: activated } } }), ALL).games;
    const locations = sector('locations');

    expect(comparison(locations, shown(play), site(20))).toEqual({ figure: '12', words: 'locations activated, 3.0 per game, 50% above the Frakkin Toasters average of 2.0' });
    expect(comparison(locations, shown(play), site(60))?.words).toBe('locations activated, 3.0 per game, 50% below the Frakkin Toasters average of 6.0');
    expect(comparison(locations, shown(play), site(30))?.words).toBe('locations activated, 3.0 per game, like the Frakkin Toasters average');
    expect(comparison(locations, shown(play, { perGame: true }), site(20))).toEqual({ figure: '3.0', words: 'locations activated per game, 50% above the Frakkin Toasters average of 2.0' });
    expect(comparison(locations, shown(play, { site: true }), site(20))?.words).toBe('locations activated, 3.0 per player in a game');
    expect(comparison(locations, shown(play), null)?.words).toBe('locations activated, 3.0 per game');
    expect(comparison(sector('escorts'), shown(play), site(20))).toBeNull();
    expect(againstAverage(locations, shown(play).own.games, site(20))).toBe(1.5);
    expect(againstAverage(locations, shown(play).own.games, null)).toBe(0);
  });

  it("marks the site's average of a count over as many games as the person's", () => {
    const site = played({ playedIn: 40, play: { locationsActivated: { COMMAND: 100, BRIG: 20 }, characters: { WILLIAM_ADAMA: 10 }, abilitiesUsed: { INSPIRATIONAL_LEADER: 40 } } });
    const locations = locationShots(shown(play, { against: site }));

    expect(locations.map(({ key, n, usual }) => [key, n, usual])).toEqual([
      ['COMMAND', 7, 10],
      ['BRIG', 4, 2],
      ['AIRLOCK', 1, 0],
    ]);
    expect(locations[0].tip).toContain('Frakkin Toasters average: 2.5');
    // of the games with the character
    expect(playedCharacters(shown(play, { against: site }))[0].abilities[0]).toMatchObject({ n: 6, usual: 12 });
    expect(locationShots(shown(play))[0].usual).toBeUndefined();
    expect(locationShots(shown(play))[0].tip).not.toContain('average');
    expect(skillCardShots(shown(play, { against: site }))).toEqual([]);
  });

  it("marks the site's average of a part of something as the same part", () => {
    const site = played({
      playedIn: 40,
      table: { games: 10, humanWins: 2, humansLostBy: { RESOURCES_DEPLETED: 2, GALACTICA_BOARDED: 6 }, ranOut: { MORALE: 2 }, skillChecks: { PASS: 30, FAIL: 10 }, playerCounts: { 5: 10 }, humanWinsByPlayerCount: { 5: 2 } },
      results: { won: { HUMAN: 10 }, lost: { HUMAN: 30 } },
      play: { locationsActivated: { BRIG: 10 }, locationChecksPassed: { BRIG: 5 }, dieRolls: { 1: 10, 8: 10 }, mutinyCardsDrawn: 8, mutinyCardsPlayed: 2 },
    });
    const mine = played({
      playedIn: 8,
      table: { games: 8, humanWins: 4, humansLostBy: { RESOURCES_DEPLETED: 4 }, ranOut: { MORALE: 4 }, skillChecks: { PASS: 8 }, playerCounts: { 5: 6, 7: 2 }, humanWinsByPlayerCount: { 5: 3 } },
      results: { won: { HUMAN: 2, CYLON: 1 }, lost: { HUMAN: 2, CYLON: 3 } },
      play: { locationsActivated: { BRIG: 4 }, locationChecksPassed: { BRIG: 3 }, dieRolls: { 1: 6 }, mutinyCardsDrawn: 4, mutinyCardsPlayed: 3 },
    });
    const against = shown(mine, { against: site });

    // the wins of as many games on that side, and none where the site has no such game
    expect(sideBars(against).map(({ name, usual }) => [name, usual])).toEqual([
      ['Human', 1],
      ['Cylon', undefined],
    ]);
    expect(sideBars(against)[0].tip).toContain('Frakkin Toasters average: 25% won');
    expect(playerCountBars(against).map(({ usual }) => usual)).toEqual([expect.closeTo(1.2), undefined]);
    expect(lossBars(against).map(({ name, usual }) => [name, usual])).toEqual([['Out of morale', 1]]);
    expect(checkResultBars(against).map(({ usual }) => usual)).toEqual([6]);
    expect(dieColumns(against).map(({ usual }) => usual)).toEqual([3, 0, 0, 0, 0, 0, 0, 3]);
    expect(dice(against)?.roll).toMatchObject({ n: 1, usual: 4.5 });
    expect(checkFigures(against)[0]).toMatchObject({ part: 0.75, usual: 0.5 });
    expect(officeFigures(against)[0]).toMatchObject({ part: 0.75, usual: 0.25 });
  });
});
