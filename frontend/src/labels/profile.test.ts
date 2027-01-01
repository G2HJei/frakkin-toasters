import { describe, expect, it } from 'vitest';
import { sentStatistics } from '../test/statistics';
import { Achievement_VALUES, type ProfileStatistic } from '../wire/types';
import { factsOf, localTime, nextAchievementSlot, nextStatistic, slotsLine, timeZones } from './profile';

describe('the time where someone is', () => {
  const winter = Date.UTC(2026, 11, 28, 21, 40);

  it.each([
    ['America/Toronto', '16:40 in Toronto, 6\u00a0h behind you'],
    ['Asia/Kolkata', '03:10 in Kolkata, 4\u00a0h 30\u00a0min ahead of you'],
    ['Europe/Paris', '22:40 in Paris, same time as you'],
    ['America/Argentina/Buenos_Aires', '18:40 in Buenos Aires, 4\u00a0h behind you'],
  ])('reads %s as %s', (zone, text) => expect(localTime(zone, winter, 'Europe/Berlin')).toBe(text));

  it('compares him with nobody on his own page', () => expect(localTime('America/Toronto', winter)).toBe('16:40 in Toronto'));

  it('names the place of a zone the browser does not know', () => expect(localTime('Colonies/New_Caprica', winter, 'Europe/Berlin')).toBe('New Caprica'));
});

it('offers every time zone by its region, with the one he has', () => {
  const regions = timeZones('Colonies/New_Caprica');
  expect(regions[0]).toEqual({ region: 'Colonies', zones: [{ id: 'Colonies/New_Caprica', name: 'New Caprica' }] });
  expect(regions.find(({ region }) => region === 'Europe')?.zones).toContainEqual({ id: 'Europe/Berlin', name: 'Berlin' });
});

describe('the locked slots', () => {
  it('open every ten achievements, the last with all of them', () => {
    expect(nextAchievementSlot({ open: 0, nextAt: 10, have: 4 })).toBe('Slot 1 is locked\nIt opens at 10 achievements.\nYou have 4.');
    expect(nextAchievementSlot({ open: 9, nextAt: Achievement_VALUES.length, have: 92 })).toBe('Slot 10 is locked\nIt opens with all 96 achievements.\nYou have 92.');
    expect(nextAchievementSlot({ open: 10, nextAt: null, have: 96 })).toBeNull();
  });

  it('tell how many games the next statistic takes', () => {
    expect(nextStatistic({ open: 0, nextAt: 5, have: 0 })?.line).toBe('Finish 5 games to show a statistic');
    expect(nextStatistic({ open: 2, nextAt: 15, have: 11 })?.line).toBe('Finish 15 games to show a third statistic');
    expect(nextStatistic({ open: 3, nextAt: null, have: 20 })).toBeNull();
  });

  it('are counted beside the filled ones', () => {
    expect(slotsLine(0, { open: 0, nextAt: 5, have: 2 }, 'finished games')).toBe('No slot is open yet. The first slot opens at 5 finished games, you have 2.');
    expect(slotsLine(3, { open: 3, nextAt: null, have: 20 }, 'finished games')).toBe('3 of 3 slots filled.');
  });
});

it('gives a statistic over all his games, the practice games too, and none for what never happened', () => {
  const play = (raiders: number) => ({ playedIn: 1, table: { games: 1, humanWins: 1 }, results: { won: { HUMAN: 1 } }, play: { cylonShipsDestroyed: { RAIDER: raiders } } });
  const fact = factsOf(sentStatistics({ KOBOL: { regular: play(4) }, EARTH: { practice: play(3) } }));

  expect(fact('RAIDERS_DESTROYED')).toMatchObject({ value: '7' });
  expect(fact('GAMES_WON')).toMatchObject({ name: 'Games won', value: '2' });
  expect(fact('WON_AS_HUMAN')?.value).toBe('2');
  expect(fact('WON_AS_CYLON')).toBeUndefined();
  expect(fact('SENT_TO_BRIG')).toBeUndefined();
  expect(fact('RAIDERS_DESTROYED')).not.toHaveProperty('times');
});

describe("the site's average beside a statistic", () => {
  // 2 games of his, and on the site 5 with 4 people each
  const own = sentStatistics({
    KOBOL: { regular: { playedIn: 2, table: { games: 2 }, results: { won: { HUMAN: 1 }, lost: { HUMAN: 1 }, comebacks: 1 }, play: { cylonShipsDestroyed: { RAIDER: 12 }, turnsHidden: 6, revealed: { OUTSIDE_BRIG: 1 } } } },
  });
  const site = sentStatistics({
    KOBOL: {
      regular: { playedIn: 20, table: { games: 5, comebacks: 4 }, results: { won: { HUMAN: 4, CYLON: 1 }, lost: { HUMAN: 12, CYLON: 3 }, comebacks: 5 }, play: { cylonShipsDestroyed: { RAIDER: 30 }, turnsHidden: 48, revealed: { OUTSIDE_BRIG: 4 } } },
      practice: { playedIn: 10, play: { cylonShipsDestroyed: { RAIDER: 30 } } },
    },
  });
  const fact = factsOf(own, site);
  const usualOf = (statistic: ProfileStatistic) => Number(fact(statistic)!.value) / fact(statistic)!.times!;

  it('is over as many games as his, or what else it is counted over', () => {
    expect(usualOf('RAIDERS_DESTROYED')).toBeCloseTo(4);
    expect(usualOf('GAMES_WON')).toBeCloseTo(0.5);
    expect(usualOf('WON_AS_HUMAN')).toBeCloseTo(0.5);
    // of a person's results, and not of the tables'
    expect(usualOf('WON_FROM_ZERO')).toBeCloseTo(0.5);
    expect(usualOf('TURNS_AS_HIDDEN_CYLON')).toBeCloseTo(12);
  });

  it('is told with it', () => {
    expect(fact('RAIDERS_DESTROYED')?.tip).toMatch(/\nFrakkin Toasters average: 2\.0$/);
    expect(fact('GAMES_WON')?.tip).toMatch(/\nFrakkin Toasters average: 25% won$/);
  });

  it('is missing where the site counted nothing', () => {
    const { times, tip } = factsOf(own, sentStatistics({}))('RAIDERS_DESTROYED')!;
    expect(times).toBeUndefined();
    const revealedAtOnce = sentStatistics({ KOBOL: { regular: { playedIn: 1, play: { revealed: { OUTSIDE_BRIG: 1 } } } } });
    expect(factsOf(revealedAtOnce, revealedAtOnce)('TURNS_AS_HIDDEN_CYLON')).not.toHaveProperty('times');
    expect(tip).not.toContain('average');
  });
});
