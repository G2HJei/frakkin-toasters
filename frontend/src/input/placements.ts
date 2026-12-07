// Cards a player puts back on a deck, each on top or at the bottom, in the order he likes. "Gas Cloud", "Raptor Pilot"
// and a look at the top card offer every placement as a choice; an ordered pick puts its list on top ("Hybrid Tank",
// "Influential", "Glimpse the Face of God") or at the bottom ("Set the Agenda"). The picker takes the whole placement at
// once, and sends the option that is it.
import { recordNamed, type TypeRef } from '../wire/schema';
import { type Move, pickElements } from './answers';

export type Place = 'top' | 'bottom';

interface DeckPlace {
  place: Place;
  deck: string;
}

// the events of a choice that put cards back: the ones on top, the first highest, and the ones at the bottom
const PLACE_EVENTS: Record<string, string> = {
  PlaceCrisisCardsEvent: 'CRISIS',
  PlaceDestinationCardsEvent: 'DESTINATION',
  PlaceMissionCardsEvent: 'MISSION',
};

// the ordered picks whose list goes on a deck: the first card on top, or at the bottom above the next
const PLACE_SHAPES: Record<string, DeckPlace> = {
  ReorderTopCrisisCardsEvent: { place: 'top', deck: 'CRISIS' },
  ReorderTopQuorumCardsEvent: { place: 'top', deck: 'QUORUM' },
  GlimpseTheFaceOfGodPlaceEvent: { place: 'top', deck: 'DESTINY' },
  SetTheAgendaChoiceEvent: { place: 'bottom', deck: 'QUORUM' },
};

export interface Placing {
  // the DeckId the cards go on
  deck: string;
  type: TypeRef;
  // copies apart, as positions pick them
  cards: unknown[];
  // where a card may go
  places: Place[];
  min: number;
  max: number;
}

// the positions of the cards each place takes, from the top of the deck down
export interface Placed {
  top: number[];
  bottom: number[];
}

/**
 * A choice of placements, and its cards: those its first option places, so equal cards count apart. Null for anything
 * else.
 */
export function placingChoice(moves: Move[]): Placing | null {
  const events = moves.map((move) => (move.option !== null && !move.submits ? move.event : null));
  const kind = events[0]?.kind ?? '';
  const deck = PLACE_EVENTS[kind];
  if (!deck || events.some((event) => event?.kind !== kind)) {
    return null;
  }
  const type = recordNamed(kind)?.components.find((component) => component.name === 'top')?.type.of;
  if (!type || typeof type === 'string') {
    return null;
  }
  const cards = [...listOf(events[0]!.top), ...listOf(events[0]!.bottom)];
  return cards.length > 0 ? { deck, type, cards, places: ['top', 'bottom'], min: cards.length, max: cards.length } : null;
}

/** The option that puts the cards where they are placed, each place in its order; null when none does. */
export function placingOption(moves: Move[], placing: Placing, placed: Placed): Move | null {
  const wanted = (place: Place) => JSON.stringify(placed[place].map((at) => placing.cards[at]));
  return (
    moves.find((move) => move.event && JSON.stringify(listOf(move.event.top)) === wanted('top') && JSON.stringify(listOf(move.event.bottom)) === wanted('bottom')) ??
    null
  );
}

function listOf(value: unknown): unknown[] {
  return Array.isArray(value) ? value : [];
}

/** An ordered pick of cards whose list goes on a deck, null for any other move. */
export function placingShape(move: Move): Placing | null {
  const pick = move.pick;
  const shape = PLACE_SHAPES[move.event?.kind ?? ''];
  if (!pick || !shape || !('ordered' in pick) || !pick.ordered) {
    return null;
  }
  const type = recordNamed(move.event!.kind)?.components.find((component) => component.name === pick.component)?.type.of;
  if (!type || typeof type === 'string') {
    return null;
  }
  return { deck: shape.deck, type, cards: pickElements(pick), places: [shape.place], min: pick.min, max: pick.max };
}

/** The list an ordered pick takes: the cards of its one place, the first highest. */
export function placedList(placing: Placing, placed: Placed): unknown[] {
  return placed[placing.places[0]].map((at) => placing.cards[at]);
}
