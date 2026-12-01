// The Skill Cards an answer names as the hand lies: the engine lists a card once, however many of it the player holds,
// and a picker shows each copy as a tile of its own, which answers alike.
import { recordNamed } from '../wire/schema';
import type { GameProjection, SkillCard } from '../wire/types';
import type { Move } from './answers';

const same = (one: SkillCard, other: SkillCard) => one.type === other.type && one.value === other.value;

/** Who answers a move: its event's player, or the asked one for an event that names none (Quick Thinking). */
export function answeringPlayer(move: Move | undefined, askedPlayer: number | null): number | null {
  const event = move?.event;
  const submitter = event && recordNamed(event.kind)?.interfaces.includes('PlayerEvent');
  return submitter && typeof event.playerNumber === 'number' ? event.playerNumber : askedPlayer;
}

/**
 * How many of each card the player holds, or null when the cards may not come from his hand: one he doesn't hold, or
 * one that lies face up in the skill check, where some answers take theirs ("Quick Fix", "Dogfight").
 */
export function handCopies(cards: SkillCard[], player: number | null, game: GameProjection | null): ((card: SkillCard) => number) | null {
  const hand = game?.players?.find((candidate) => candidate.number === player)?.skillCards?.cards;
  if (!hand || cards.length === 0) {
    return null;
  }
  const check = game?.skillCheck;
  const inCheck = [...(check?.matchingPile ?? []), ...(check?.nonMatchingPile ?? []), ...(check?.cards?.cards ?? [])];
  if (cards.some((card) => !hand.some((held) => same(held, card)) || inCheck.some((lying) => same(lying, card)))) {
    return null;
  }
  return (card) => hand.filter((held) => same(held, card)).length;
}

/**
 * A part's values with each card of the hand as often as the player holds it, beside the others in place: a part of
 * several keeps the copies one answer holds where the hand shows fewer.
 */
export function withCopies(values: unknown[], player: number | null, game: GameProjection | null): unknown[] {
  const cards = values.filter((value): value is SkillCard => value !== null && typeof value === 'object');
  const copies = handCopies(cards, player, game);
  if (!copies) {
    return values;
  }
  const result: unknown[] = [];
  for (const value of values) {
    if (value === null || typeof value !== 'object') {
      result.push(value);
      continue;
    }
    const card = value as SkillCard;
    if (result.some((candidate) => candidate !== null && typeof candidate === 'object' && same(candidate as SkillCard, card))) {
      continue;
    }
    const listed = cards.filter((candidate) => same(candidate, card)).length;
    result.push(...Array.from({ length: Math.max(listed, copies(card)) }, () => card));
  }
  return result;
}
