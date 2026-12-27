import { describe, expect, it } from 'vitest';
import { numbers } from '../statistics/numbers';
import { summarize } from '../statistics/summary';
import { statisticsOf } from '../test/statistics';
import type { Statistics } from '../wire/types';
import {
  againstAverage,
  checkFigures,
  comparison,
  gameFacts,
  gameHalves,
  headline,
  lengthColumns,
  locationShots,
  officeFigures,
  playedCharacters,
  resultFigures,
  SECTORS,
  sideBars,
  spaceFigures,
  troubleFigures,
  type Shown,
} from './statistics';

const ALL = { objective: null, practice: true };

function shown(statistics: Statistics, { site = false, perGame = false } = {}): Shown {
  const own = summarize(statistics, ALL);
  return { site, own, numbers: numbers(perGame, own.games.playedIn) };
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
    expect(columns.map(({ turns, n }) => [turns, n])).toEqual([
      [15, 1],
      [20, 0],
      [25, 0],
      [30, 2],
    ]);
    expect(columns[0].tip).toBe('11 to 15 turns\n1 game, 33%');
    expect(lengthColumns(shown(played({ left: 1 })))).toEqual([]);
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
    expect(told(officeFigures(shown(play)))).toEqual(['CAG | 2 | lost 1', 'Mutiny Cards played | 0 | of 4 drawn']);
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

    expect(comparison(locations, shown(play), site(20))).toEqual({ figure: '12', words: 'locations activated, 3.0 per game, 50% above the site’s average of 2.0' });
    expect(comparison(locations, shown(play), site(60))?.words).toBe('locations activated, 3.0 per game, 50% below the site’s average of 6.0');
    expect(comparison(locations, shown(play), site(30))?.words).toBe('locations activated, 3.0 per game, like the site’s average');
    expect(comparison(locations, shown(play, { perGame: true }), site(20))).toEqual({ figure: '3.0', words: 'locations activated per game, 50% above the site’s average of 2.0' });
    expect(comparison(locations, shown(play, { site: true }), site(20))?.words).toBe('locations activated, 3.0 per player in a game');
    expect(comparison(locations, shown(play), null)?.words).toBe('locations activated, 3.0 per game');
    expect(comparison(sector('escorts'), shown(play), site(20))).toBeNull();
    expect(againstAverage(locations, shown(play).own.games, site(20))).toBe(1.5);
    expect(againstAverage(locations, shown(play).own.games, null)).toBe(0);
  });
});
