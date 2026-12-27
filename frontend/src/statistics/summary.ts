import { withEmptyValues } from '../wire/restore';
import { ObjectiveCard_VALUES, type GameFigures, type GamesPlayed, type ObjectiveCard, type PlayerStatistics, type SeatFigures, type SiteFigures, type Statistics } from '../wire/types';

export interface Choice {
  // every objective's games while null
  objective: ObjectiveCard | null;
  practice: boolean;
}

export interface Games extends GamesPlayed {
  table: GameFigures;
  results: SeatFigures;
  play: PlayerStatistics;
  // empty for a person
  site: SiteFigures;
}

/** What a person's games add up to, or the site's, over the ones chosen. */
export interface Summary {
  objective: ObjectiveCard | null;
  games: Games;
  // the ones played to the end
  regular: number;
  practice: number;
  objectives: Partial<Record<ObjectiveCard, number>>;
  sandboxes: number;
}

export function summarize(statistics: Statistics, { objective, practice }: Choice): Summary {
  const sum: Summary = { objective, games: noGames(), regular: 0, practice: 0, objectives: {}, sandboxes: 0 };
  for (const [one, counted] of countedObjectives(statistics)) {
    if (objective !== null && one !== objective) {
      continue;
    }
    sum.sandboxes += counted.sandboxes;
    sum.regular += counted.regular?.table?.games ?? 0;
    addTo(sum.games, counted.regular);
    if (practice) {
      sum.practice += counted.practice?.table?.games ?? 0;
      addTo(sum.games, counted.practice);
    }
    const games = (counted.regular?.table?.games ?? 0) + (practice ? (counted.practice?.table?.games ?? 0) : 0);
    if (games > 0) {
      sum.objectives[one] = games;
    }
  }
  return sum;
}

/** The objectives anything was counted for. */
export function objectivesOf(statistics: Statistics): ObjectiveCard[] {
  return countedObjectives(statistics).map(([objective]) => objective);
}

/** The seats' results: a person's games played to the end, each once, and the site's once for each person. */
export function results({ games }: Summary): number {
  return sumOf(games.results.won) + sumOf(games.results.lost);
}

/** Whether no game counts, neither one played to the end nor one left. */
export function isEmpty({ games, sandboxes }: Summary): boolean {
  return games.table.games === 0 && games.playedIn === 0 && games.left === 0 && games.seatsFilled === 0 && sandboxes === 0;
}

function countedObjectives(statistics: Statistics) {
  return ObjectiveCard_VALUES.flatMap((objective) => {
    const counted = statistics.objectives?.[objective];
    return counted ? [[objective, counted] as const] : [];
  });
}

function sumOf(counts: Partial<Record<string, number>> | null): number {
  return Object.values(counts ?? {}).reduce<number>((sum, count) => sum + (count ?? 0), 0);
}

function noGames(): Games {
  return withEmptyValues({ table: {}, results: {}, play: {}, site: {} } as unknown as Games, 'GamesPlayed');
}

type Tree = { [key: string]: number | Tree | null | undefined };

// every count is a number, at any depth
function addTo(sum: object, added: object | null | undefined) {
  const into = sum as Tree;
  for (const [key, value] of Object.entries((added ?? {}) as Tree)) {
    if (typeof value === 'number') {
      into[key] = ((into[key] as number | undefined) ?? 0) + value;
    } else if (value) {
      into[key] ??= {};
      addTo(into[key] as Tree, value);
    }
  }
}
