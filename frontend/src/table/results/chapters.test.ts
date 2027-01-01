import { describe, expect, it } from 'vitest';
import type { GameReport, Moment, TitleChange, TurnResources } from '../../wire/types';
import { axisOf, chaptersOf, leastWidths, titleTerms, type Chapter } from './chapters';

const moment = (turn: number, kind: Moment['kind'], of: Partial<Moment> = {}) => ({ turn, kind, early: false, ...of }) as Moment;

const title = (turn: number, of: TitleChange['title'], character: TitleChange['character']) => ({ turn, title: of, playerNumber: 1, character });

// the fleet loses 1 fuel a turn
const resources = (turns: number): TurnResources[] =>
  Array.from({ length: turns + 1 }, (_, index) => ({ turn: Math.min(index + 1, turns), end: index === turns, fuel: 20 - index, food: 8, morale: 8, population: 8, distance: 0 }));

const game = (turns: number, winner: GameReport['winner'], story: Moment[], titles: TitleChange[] = []) =>
  ({ winner, turns, distance: 0, resources: resources(turns), story: [...story, moment(turns, 'GAME_ENDED', { winner })], titles }) as unknown as GameReport;

const told = (chapter: Chapter) => chapter.told.map(({ turn, moment: of, title: change }) => `${turn} ${of?.kind ?? `${change?.title} ${change?.character}`}`);

describe('chaptersOf', () => {
  it('ends a chapter with the turn of its jump, with what the turn told after it and what it cost', () => {
    const chapters = chaptersOf(game(9, 'CYLONS', [moment(2, 'BRIGGED'), moment(4, 'JUMPED'), moment(4, 'SLEEPER_AGENT_PHASE'), moment(5, 'EXECUTED')]));

    expect(chapters.map(({ from, to }) => [from, to])).toEqual([[1, 4], [5, 9]]);
    expect(chapters.map(told)).toEqual([['2 BRIGGED', '4 SLEEPER_AGENT_PHASE'], ['5 EXECUTED', '9 GAME_ENDED']]);
    expect(chapters.map(({ changes }) => changes)).toEqual([[{ resource: 'fuel', change: -4 }], [{ resource: 'fuel', change: -5 }]]);
  });

  it('tells an early jump, but not the other ones, which name their chapters, and the win of the humans after the last', () => {
    const chapters = chaptersOf(game(9, 'HUMANS', [moment(3, 'JUMPED', { early: true }), moment(6, 'JUMPED')]));

    expect(chapters.map(told)).toEqual([['3 JUMPED'], [], ['9 GAME_ENDED']]);
    expect(chapters.at(-1)?.jump).toBeNull();
  });

  it('has the end in the chapter of the jump whose turn lost the game', () => {
    const chapters = chaptersOf(game(6, 'CYLONS', [moment(6, 'JUMPED')]));

    expect(chapters.map(told)).toEqual([['6 GAME_ENDED']]);
  });

  it('has one chapter without a jump', () => {
    expect(chaptersOf(game(3, 'CYLONS', [])).map(({ from, to, jump }) => [from, to, jump])).toEqual([[1, 3, null]]);
  });

  it('keeps what came between two jumps of one turn with the second', () => {
    const chapters = chaptersOf(game(8, 'CYLONS', [moment(4, 'JUMPED'), moment(4, 'NUKE_LAUNCHED'), moment(4, 'JUMPED'), moment(4, 'PEGASUS_DESTROYED')]));

    expect(chapters.map(({ from, to }) => [from, to])).toEqual([[1, 4], [4, 4], [5, 8]]);
    expect(chapters.map(told)).toEqual([['4 NUKE_LAUNCHED'], ['4 PEGASUS_DESTROYED'], ['8 GAME_ENDED']]);
    expect(chapters[1].changes).toEqual([]);
  });

  it('tells the titles of the setup first, and a change after what led to it', () => {
    const chapters = chaptersOf(
      game(9, 'CYLONS', [moment(1, 'BRIGGED'), moment(4, 'JUMPED'), moment(4, 'EXECUTED'), moment(9, 'EXECUTED')], [
        title(0, 'ADMIRAL', 'WILLIAM_ADAMA'),
        title(4, 'ADMIRAL', 'SAUL_TIGH'),
        title(9, 'ADMIRAL', 'LEE_ADAMA'),
      ]),
    );

    expect(chapters.map(told)).toEqual([
      ['1 ADMIRAL WILLIAM_ADAMA', '1 BRIGGED', '4 EXECUTED', '4 ADMIRAL SAUL_TIGH'],
      ['9 EXECUTED', '9 ADMIRAL LEE_ADAMA', '9 GAME_ENDED'],
    ]);
  });
});

describe('titleTerms', () => {
  it('leaves out a title that is back with its holder by the end of the turn', () => {
    const terms = titleTerms([title(0, 'PRESIDENT', 'LAURA_ROSLIN'), title(0, 'CAG', 'LEE_ADAMA'), title(3, 'PRESIDENT', 'ELLEN_TIGH'), title(3, 'PRESIDENT', 'LAURA_ROSLIN'), title(5, 'CAG', null)]);

    expect(terms.map(({ turn, title: of, character }) => [turn, of, character])).toEqual([[0, 'PRESIDENT', 'LAURA_ROSLIN'], [0, 'CAG', 'LEE_ADAMA'], [5, 'CAG', null]]);
  });
});

describe('axisOf', () => {
  const pad = { left: 10, right: 30 };
  const chapters = (turns: number, ...jumps: number[]) => chaptersOf(game(turns, 'CYLONS', jumps.map((turn) => moment(turn, 'JUMPED'))));

  it('spreads the turns evenly where every chapter has the room', () => {
    const axis = axisOf(resources(10), chapters(10, 6), 140, pad, [50, 50]);

    expect(axis.points.filter(({ index }) => index !== 5).map(({ x }) => x)).toEqual([10, 20, 30, 40, 50, 70, 80, 90, 100, 110]);
    expect(axis.edges).toEqual([0, 60, 140]);
  });

  it('gives a short chapter its least width, and the others the rest', () => {
    const axis = axisOf(resources(10), chapters(10, 2), 140, pad, [50, 50]);

    expect(axis.edges).toEqual([0, 50, 140]);
    expect(axis.points[0]).toEqual({ index: 0, x: 10 });
    expect(axis.points.at(-1)).toEqual({ index: 10, x: 110 });
  });

  it('has a turn with two jumps at both ends of the chapter between them', () => {
    const axis = axisOf(resources(10), chapters(10, 5, 5), 340, pad, [60, 60, 60]);

    expect(axis.points.filter(({ index }) => index === 4).map(({ x }) => x)).toEqual([axis.edges[1], axis.edges[1], axis.edges[2], axis.edges[2]]);
    expect(axis.edges[2] - axis.edges[1]).toBe(60);
  });
});

describe('leastWidths', () => {
  const long = { told: Array.from({ length: 9 }) } as Chapter;
  const short = { told: [] as unknown } as Chapter;

  it('gives a long chapter more where there is room', () => {
    expect(leastWidths([long, short], 250, 100)).toEqual([150, 100]);
    expect(leastWidths([long, short], 240, 100)).toEqual([100, 100]);
  });
});
