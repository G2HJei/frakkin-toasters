// The story of a finished game told jump by jump, and the axis that puts each chapter over its turns of the chart.
import type { GameReport, Moment, TitleChange, TurnResources } from '../../wire/types';

export const RESOURCES = ['fuel', 'food', 'morale', 'population'] as const;

export type ResourceKey = (typeof RESOURCES)[number];

export type Told = { turn: number; moment: Moment; title?: undefined } | { turn: number; title: TitleChange; moment?: undefined };

export interface Chapter {
  from: number;
  to: number;
  // the one that closes it, null for the turns after the last jump
  jump: Moment | null;
  told: Told[];
  changes: { resource: ResourceKey; change: number }[];
}

/**
 * A chapter ends with the turn of its jump, and keeps what that turn told after it. It is named by where its jump went, so
 * the jump is told only where it was an early one, which cost something; the last one is named by what the humans reached,
 * so their win isn't told either.
 */
export function chaptersOf(report: GameReport): Chapter[] {
  const story = report.story ?? [];
  const jumps = story.filter(({ kind }) => kind === 'JUMPED');
  const ends: (Moment | null)[] = [...jumps];
  // the Cylons can win on the turn of the last jump, which then closes the game
  if (jumps.length === 0 || report.winner === 'HUMANS' || jumps[jumps.length - 1].turn < report.turns) {
    ends.push(null);
  }
  const resources = report.resources ?? [];
  const chapters: Chapter[] = [];
  let last = 0;
  for (const jump of ends) {
    const to = jump?.turn ?? report.turns;
    chapters.push({ from: Math.min(last + 1, to), to, jump, told: [], changes: changesBetween(atTurn(resources, last + 1), atTurn(resources, to + 1)) });
    last = to;
  }

  let open = 0;
  for (const moment of story) {
    if (moment.kind === 'JUMPED') {
      open = jumps.indexOf(moment);
    } else if (moment.kind === 'GAME_ENDED') {
      open = chapters.length - 1;
    } else {
      while (moment.turn > chapters[open].to && open < chapters.length - 1) {
        open++;
      }
    }
    const isInTheName = moment.kind === 'JUMPED' ? !moment.early : moment.kind === 'GAME_ENDED' && moment.winner === 'HUMANS';
    if (!isInTheName) {
      chapters[open].told.push({ turn: moment.turn, moment });
    }
  }
  for (const title of titleTerms(report.titles ?? [])) {
    const turn = Math.max(1, title.turn);
    (chapters.find(({ to }) => to >= turn) ?? chapters[chapters.length - 1]).told.push({ turn, title });
  }
  for (const { told } of chapters) {
    told.sort((a, b) => a.turn - b.turn || placeInTurn(a) - placeInTurn(b));
  }
  return chapters;
}

// The setup's titles are there before anything happens, a change follows what led to it, and nothing follows the end.
function placeInTurn({ moment, title }: Told): number {
  if (title) {
    return title.turn === 0 ? 0 : 2;
  }
  return moment.kind === 'GAME_ENDED' ? 3 : 1;
}

/**
 * Who held each title from which turn on: the last to take it in a turn, where he isn't the one who had it before, e.g.
 * after "Manipulative", which gives it back at the end of the turn.
 */
export function titleTerms(titles: TitleChange[]): TitleChange[] {
  const held = new Map<string | null, TitleChange>();
  return titles.filter((change, index) => {
    const isLastOfTurn = !titles.slice(index + 1).some((later) => later.title === change.title && later.turn === change.turn);
    if (!isLastOfTurn || held.get(change.title)?.character === change.character) {
      return false;
    }
    held.set(change.title, change);
    return true;
  });
}

function atTurn(resources: TurnResources[], turn: number): TurnResources | undefined {
  return resources.find((point) => point.end || point.turn >= turn) ?? resources.at(-1);
}

function changesBetween(before: TurnResources | undefined, after: TurnResources | undefined): Chapter['changes'] {
  if (!before || !after) {
    return [];
  }
  return RESOURCES.map((resource) => ({ resource, change: after[resource] - before[resource] })).filter(({ change }) => change !== 0);
}

export interface Axis {
  width: number;
  // where each chapter begins, and where the last one ends: one more than the chapters
  edges: number[];
  // the points of the resources from left to right. One between two chapters that is all there is of a chapter, e.g. two
  // jumps on one turn, is at both of its ends.
  points: { index: number; x: number }[];
}

const MUCH_TO_TELL = 6;

/** How narrow each chapter may get: a long one less, or it would run far down its column, where the width has room for it. */
export function leastWidths(chapters: Chapter[], width: number, least: number): number[] {
  const widths = chapters.map(({ told }) => (told.length > MUCH_TO_TELL ? least * 1.5 : least));
  return sum(widths) > width ? chapters.map(() => least) : widths;
}

/**
 * The turns spread evenly, but for the chapters that would be narrower than their least width with their part of the
 * padding: those are as wide as that, and the others share the rest.
 */
export function axisOf(resources: TurnResources[], chapters: Chapter[], width: number, pad: { left: number; right: number }, leasts: number[]): Axis {
  const end = resources.length - 1;
  const borders = [0, ...chapters.slice(0, -1).map(({ to }) => Math.max(0, resources.findIndex(({ turn }) => turn === to))), end];
  const spans = chapters.map((_, index) => ({
    turns: borders[index + 1] - borders[index],
    least: Math.max(0, leasts[index] - (index === 0 ? pad.left : 0) - (index === chapters.length - 1 ? pad.right : 0)),
  }));
  const widths = spread(spans, width - pad.left - pad.right);
  const points: Axis['points'] = [];
  const edges = [0];
  let x = pad.left;
  spans.forEach(({ turns }, chapter) => {
    for (let step = 0; step <= Math.max(1, turns); step++) {
      points.push({ index: borders[chapter] + Math.min(step, turns), x: x + (widths[chapter] * step) / Math.max(1, turns) });
    }
    x += widths[chapter];
    edges.push(x);
  });
  edges[edges.length - 1] = width;
  return { width, edges, points };
}

function sum(numbers: number[]): number {
  return numbers.reduce((all, one) => all + one, 0);
}

function spread(spans: { turns: number; least: number }[], width: number): number[] {
  const narrow = new Set<number>();
  const shareOf = (index: number) => {
    const turns = sum(spans.map((span, other) => (narrow.has(other) ? 0 : span.turns)));
    const left = width - sum(spans.map((span, other) => (narrow.has(other) ? span.least : 0)));
    return turns === 0 ? 0 : (left * spans[index].turns) / turns;
  };
  for (;;) {
    const found = spans.flatMap((span, index) => (!narrow.has(index) && shareOf(index) < span.least ? [index] : []));
    if (found.length === 0) {
      break;
    }
    found.forEach((index) => narrow.add(index));
  }
  const widths = spans.map((span, index) => (narrow.has(index) ? span.least : shareOf(index)));
  const used = sum(widths);
  return used === 0 ? widths.map(() => width / widths.length) : widths.map((one) => (one * width) / used);
}
