// The cards that count as distance lie only with the destinations under the objective, the distance pile: not among
// the Crisis Cards in play, nor on the Bridge, nor among the turn's cards once they count. They fly there (flights.ts).
import { missionDistance } from '../wire/schema';
import type { GameProjection, MissionCard } from '../wire/types';

// "Legendary Discovery": "Place this card next to the Kobol Objective card. It counts as 1 distance."
export function countsAsDistance(type: string): boolean {
  return type === 'LEGENDARY_DISCOVERY';
}

/**
 * The mission on "Active Mission" that already counts as distance: a passed one with a distance counts from its result
 * on (rule 9.9.3.3), though the card leaves the Bridge only at the jump. Null when there is none.
 */
export function activeMissionReached(game: GameProjection): MissionCard | null {
  const missions = game.missions;
  const active = missions?.active ?? null;
  return active && missions?.outcome === 'PASSED' && !missions.activeFaceDown && missionDistance(active) > 0 ? active : null;
}
