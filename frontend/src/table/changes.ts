import { useMemo } from 'react';
import { useShown } from './playback';
import type { FactProjection, GameProjection, Resource } from '../wire/types';

export const RESOURCES = ['fuel', 'food', 'morale', 'population'] as const;

export const TRACKS = ['JumpPreparation', 'Pursuit'] as const;
export type Track = (typeof TRACKS)[number];

export type ResourceKey = (typeof RESOURCES)[number];

export interface Changes {
  resources: { resource: ResourceKey; delta: number }[];
  distance: number;
  nukes: number;
  damaged: string[];
  critical: boolean;
  rolled: boolean;
}

export const NO_CHANGES: Changes = {
  resources: [],
  distance: 0,
  nukes: 0,
  damaged: [],
  critical: false,
  rolled: false,
};

// the damaged Galactica locations from which the board warns of critical damage; at 6 the Cylons win
export const CRITICAL_DAMAGE = 4;

// only Galactica's own locations can be damaged on its board, Colonial One's can't
export function isCriticallyDamaged(game: GameProjection): boolean {
  return (game.galactica?.locations ?? []).filter((location) => location.damaged).length >= CRITICAL_DAMAGE;
}

export function lossReduction(game: GameProjection, resource: ResourceKey): number {
  return game.turn?.lossReductions?.[resource.toUpperCase() as Resource] ?? 0;
}

export function changesBetween(previous: GameProjection | null, next: GameProjection | null, facts: FactProjection[] = []): Changes {
  if (!previous || !next) {
    return NO_CHANGES;
  }
  const resources = RESOURCES.map((resource) => ({ resource, delta: (next.galactica?.[resource] ?? 0) - (previous.galactica?.[resource] ?? 0) })).filter(
    (change) => change.delta !== 0,
  );

  const damagedIn = (game: GameProjection) =>
    new Set([...(game.galactica?.locations ?? []), ...(game.pegasus?.locations ?? [])].filter((location) => location.damaged).map((location) => location.location as string));
  const before = damagedIn(previous);
  const damaged = [...damagedIn(next)].filter((location) => !before.has(location));

  const roll = (game: GameProjection) => game.turn?.dieRoll?.value ?? null;
  // the facts tell a roll of the same value as the last one
  const rolls = facts.some((fact) => fact.kind === 'Shown' && fact.fact?.kind === 'GameFact.DieRolled');
  const rolled = roll(next) !== null && (rolls || roll(previous) !== roll(next) || previous.turn?.number !== next.turn?.number);
  return {
    resources,
    distance: next.distanceTraveled - previous.distanceTraveled,
    nukes: next.nukes - previous.nukes,
    damaged,
    critical: isCriticallyDamaged(next) && !isCriticallyDamaged(previous),
    rolled,
  };
}

export function trackPosition(game: GameProjection, track: Track): string | null {
  return (track === 'JumpPreparation' ? game.galactica?.jumpPreparation : game.cylonFleet?.pursuit) ?? null;
}

export function useChanges(): { changes: Changes; version: number } {
  const { previous, game, facts, version } = useShown();
  const changes = useMemo(() => changesBetween(previous, game, facts), [previous, game, facts]);
  return { changes, version };
}

export function signed(delta: number): string {
  return delta > 0 ? `+${delta}` : `−${Math.abs(delta)}`;
}
