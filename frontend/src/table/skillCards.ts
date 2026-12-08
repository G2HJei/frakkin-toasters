// The order a hand of Skill Cards lies in: by color, in the order of SkillCardColor (Politics, Leadership, Tactics,
// Piloting, Engineering, Treachery), then by value, highest first. The engine compares cards as a multiset, so the order
// is only how they look.
import { enumValues, skillCardColor } from '../wire/schema';
import type { SkillCard } from '../wire/types';

interface CardLike {
  value: number;
  type: string | null;
}

export function compareSkillCards(a: CardLike, b: CardLike): number {
  const colors = enumValues('SkillCardColor');
  const rank = (card: CardLike) => {
    const at = colors.indexOf(skillCardColor(card.type) ?? '');
    return at < 0 ? colors.length : at;
  };
  return rank(a) - rank(b) || b.value - a.value || (a.type ?? '').localeCompare(b.type ?? '');
}

export function sortSkillCards<T extends CardLike = SkillCard>(cards: readonly T[]): T[] {
  return [...cards].sort(compareSkillCards);
}

/** The positions of the cards in the order they lie in, so a picker shows them sorted and answers with the originals. */
export function sortedPositions(cards: readonly CardLike[]): number[] {
  return cards.map((_, position) => position).sort((a, b) => compareSkillCards(cards[a], cards[b]) || a - b);
}

/** Cards of a skill check by who put them in, `null` for nobody known. */
export interface PlayedCards<T> {
  player: number | null;
  cards: T[];
}

/**
 * The cards of a skill check's piles by who put them in, where everyone saw it: a card put in face up ("Investigative
 * Committee") is its player's, while he put in one like it, and the others lie first, under nobody: the Destiny cards,
 * which nobody played, and the ones put in face down, which nobody can tell apart once shuffled. Every pile takes from
 * the same face-up cards, so a card is told once.
 */
export function pilesByPlayer<T extends CardLike>(piles: readonly (readonly T[])[], shown: readonly { player: number; cards: readonly CardLike[] | null }[]): PlayedCards<T>[][] {
  const left = shown.map((one) => ({ player: one.player, cards: [...(one.cards ?? [])] }));
  const ownerOf = (card: CardLike) => {
    for (const one of left) {
      const at = one.cards.findIndex((own) => own.type === card.type && own.value === card.value);
      if (at >= 0) {
        one.cards.splice(at, 1);
        return one.player;
      }
    }
    return null;
  };
  return piles.map((pile) => {
    const groups = new Map<number | null, T[]>([[null, []], ...left.map((one): [number, T[]] => [one.player, []])]);
    pile.forEach((card) => groups.get(ownerOf(card))?.push(card));
    return [...groups].filter(([, cards]) => cards.length > 0).map(([player, cards]) => ({ player, cards }));
  });
}
