// The options of a choice that puts cards back, as the engine offers them (PutBack): each card on top or at the bottom,
// in every order, every placement once.
export const placeEvent = (top: string[], bottom: string[], kind = 'PlaceCrisisCardsEvent') => ({ kind, playerNumber: 1, top, bottom });

function orders(cards: string[]): string[][] {
  return cards.length === 0 ? [[]] : cards.flatMap((card, at) => orders(cards.filter((_, other) => other !== at)).map((rest) => [card, ...rest]));
}

export function placements(cards: string[], kind = 'PlaceCrisisCardsEvent'): unknown[] {
  const seen = new Set<string>();
  const all: unknown[] = [];
  for (let mask = 0; mask < 1 << cards.length; mask++) {
    const top = cards.filter((_, at) => (mask & (1 << at)) === 0);
    const bottom = cards.filter((_, at) => (mask & (1 << at)) !== 0);
    for (const topOrder of orders(top)) {
      for (const bottomOrder of orders(bottom)) {
        const key = JSON.stringify([topOrder, bottomOrder]);
        if (!seen.has(key)) {
          seen.add(key);
          all.push({ kind: 'Single', event: placeEvent(topOrder, bottomOrder, kind) });
        }
      }
    }
  }
  return all;
}
