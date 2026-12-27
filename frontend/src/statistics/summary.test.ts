import { describe, expect, it } from 'vitest';
import { statisticsOf } from '../test/statistics';
import { isEmpty, objectivesOf, results, summarize } from './summary';

const statistics = statisticsOf({
  KOBOL: {
    sandboxes: 2,
    regular: { live: 1, playedIn: 3, table: { games: 3, lengths: { 20: 2, 25: 1 } }, results: { won: { HUMAN: 2 }, lost: { CYLON: 1 } }, play: { crisisCards: 9, titlesGained: { ADMIRAL: 1 } } },
    practice: { playedIn: 1, table: { games: 1, lengths: { 20: 1 } }, results: { lost: { HUMAN: 1 } }, play: { crisisCards: 4, titlesGained: { ADMIRAL: 2, CAG: 1 } } },
  },
  EARTH: { regular: { left: 1 } },
});

describe('summarize', () => {
  it('adds up the games of every objective, the practice ones too', () => {
    const summary = summarize(statistics, { objective: null, practice: true });

    expect(summary).toMatchObject({ regular: 3, practice: 1, sandboxes: 2, objectives: { KOBOL: 4 } });
    expect(summary.games).toMatchObject({ live: 1, left: 1, playedIn: 4, bots: 0 });
    expect(summary.games.table).toMatchObject({ games: 4, humanWins: 0, lengths: { 20: 3, 25: 1 } });
    expect(summary.games.play).toMatchObject({ crisisCards: 13, titlesGained: { ADMIRAL: 3, CAG: 1 } });
    expect(results(summary)).toBe(4);
  });

  it('leaves out the practice games, and the other objectives', () => {
    expect(summarize(statistics, { objective: 'KOBOL', practice: false })).toMatchObject({ regular: 3, practice: 0, objectives: { KOBOL: 3 }, games: { left: 0, playedIn: 3, play: { crisisCards: 9 } } });
    expect(summarize(statistics, { objective: 'EARTH', practice: true })).toMatchObject({ sandboxes: 0, objectives: {}, games: { left: 1, table: { games: 0 } } });
  });

  it('leaves the statistics it adds up as they are', () => {
    const before = JSON.stringify(statistics);
    summarize(statistics, { objective: null, practice: true });
    expect(JSON.stringify(statistics)).toBe(before);
  });

  it('knows the objectives anything was counted for, and whether nothing was', () => {
    expect(objectivesOf(statistics)).toEqual(['KOBOL', 'EARTH']);
    expect(isEmpty(summarize(statistics, { objective: 'EARTH', practice: true }))).toBe(false);
    expect(isEmpty(summarize(statistics, { objective: 'NEW_CAPRICA', practice: true }))).toBe(true);
    expect(isEmpty(summarize({ objectives: null }, { objective: null, practice: true }))).toBe(true);
  });
});
