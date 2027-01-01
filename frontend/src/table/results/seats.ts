import type { GameReport, PlayerReport } from '../../wire/types';

export function playersOf(report: GameReport): PlayerReport[] {
  return report.players ?? [];
}

// who has no character at the end, e.g. eliminated by the Trial, is the last one he had
export function characterOf(player: PlayerReport) {
  return player.character ?? (player.formerCharacters ?? []).at(-1) ?? null;
}

// The characters of the players who ended as Cylons. Not the ones they had before: an executed character was proven
// human (rule 7.1).
export function cylonsOf(report: GameReport): ReadonlySet<string | null> {
  return new Set(playersOf(report).filter((player) => player.cylon).map(characterOf));
}
