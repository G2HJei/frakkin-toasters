import { withEmptyValues } from '../wire/restore';
import type { GameFigures, GamesPlayed, ObjectiveCard, PlayerStatistics, SeatFigures, SiteFigures, Statistics } from '../wire/types';

interface Played extends Partial<Omit<GamesPlayed, 'table' | 'results' | 'play' | 'site'>> {
  table?: Partial<GameFigures>;
  results?: Partial<SeatFigures>;
  play?: Partial<PlayerStatistics>;
  site?: Partial<SiteFigures>;
}

type Counted = Partial<Record<ObjectiveCard, { sandboxes?: number; regular?: Played; practice?: Played }>>;

/** Statistics as the server sends them, which leaves out what is 0 or empty. */
export function sentStatistics(objectives: Counted): Statistics {
  return { objectives } as unknown as Statistics;
}

export function statisticsOf(objectives: Counted): Statistics {
  return withEmptyValues(sentStatistics(objectives), 'Statistics');
}
