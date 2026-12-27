import { create } from 'zustand';
import { deckCardArt, deckCards } from '../../art/images';
import { cardLabel, constantLabel } from '../../labels/describe';
import { characterType } from '../../wire/schema';
import type { CivilianShip, CivilianShipStack, DeckProjection, GameProjection, ShipProjection } from '../../wire/types';
import type { RevealCard, RevealSection } from '../reveal';
import { cargoText } from './resources';

// the decks whose discard pile lies face down (Disclosure.FACEDOWN_DISCARDS in the core)
export const FACEDOWN_DISCARDS = new Set(['CIVILIAN_SHIPS', 'GALACTICA_DAMAGE', 'PEGASUS_DAMAGE', 'BASESTAR_DAMAGE', 'DESTINATION', 'DESTINY', 'LOYALTY', 'LOYALTY_NOT_CYLON', 'MOTIVE']);

export const SKILL_DECKS = new Set(['POLITICS', 'LEADERSHIP', 'TACTICS', 'PILOTING', 'ENGINEERING', 'TREACHERY']);

// the decks of Skill Cards, which show the Skill Cards' back: the colors and the Destiny deck
export function hasSkillBack(deck: string): boolean {
  return SKILL_DECKS.has(deck) || deck === 'DESTINY';
}

// The decks dialog's rows, as the deck rack laid them out before it left the board: the decks of its top row, then
// the Mission deck and the player cards, then the five skill colors, then the Ionian Nebula's decks. New Caprica's
// Crisis deck lies set aside beside the Crisis deck until its phase makes it the Crisis deck.
const DECK_ROWS = [
  ['DESTINATION', 'CRISIS', 'NEW_CAPRICA_CRISIS', 'SUPER_CRISIS', 'QUORUM', 'MUTINY'],
  ['MISSION', 'LOYALTY', 'MOTIVE', 'DESTINY', 'TREACHERY'],
  ['POLITICS', 'LEADERSHIP', 'TACTICS', 'PILOTING', 'ENGINEERING'],
  ['ALLY', 'CROSSROADS'],
];

/**
 * The game's decks in the dialog's rows. A deck the game hasn't leaves its row (the Mission deck but under Earth, the
 * Ionian Nebula's under it alone), as does the Motive deck in a game without a Cylon Leader. The Crossroads deck shows
 * until the Crossroads phase deals it; a row left empty goes. The Destination deck has no discard pile here: its only
 * card lies under the objective (distance.ts).
 */
export function deckRows(game: GameProjection): DeckProjection[][] {
  const decks = game.decks ?? [];
  const dealt = !!game.ionianNebula?.crossroads;
  const newCapricaPhase = !!game.newCaprica?.step;
  return DECK_ROWS.map((row) =>
    row.flatMap((id) => {
      const deck = decks.find((candidate) => candidate.deck === id);
      if (!deck || (id === 'MOTIVE' && !hasCylonLeader(game)) || (id === 'CROSSROADS' && dealt) || (id === 'NEW_CAPRICA_CRISIS' && newCapricaPhase)) {
        return [];
      }
      return [id === 'DESTINATION' ? { ...deck, discarded: false, discardSize: null, discardTop: null } : deck];
    }),
  ).filter((row) => row.length > 0);
}

// an eliminated Cylon Leader loses his character, but keeps his Motive Cards
function hasCylonLeader(game: GameProjection): boolean {
  return (game.players ?? []).some(
    ({ character, motiveCards }) => characterType(character) === 'CYLON_LEADER' || (motiveCards?.count ?? 0) > 0 || (motiveCards?.revealed ?? []).length > 0,
  );
}

function pileCards(cards: unknown[], kind: string | null): RevealCard[] {
  return cards.map((card) => ({
    art: deckCardArt(card, kind),
    label: kind === 'CivilianShip' ? `${cardLabel(card)}: ${cargoText(card as CivilianShip)}` : cardLabel(card, kind),
  }));
}

// The draw pile top first, which only a sandbox sees, and the top of the discard pile, face up or not, with the pile's
// size to a sandbox: no one sees the cards under it, and players may not count them (FAQ).
export function deckSections(deck: DeckProjection | undefined): RevealSection[] {
  if (!deck) {
    return [];
  }
  const kind = deckCards(deck.deck);
  const name = constantLabel('DeckId', deck.deck);
  return [
    { title: `${name}: draw pile, top first`, cards: pileCards(deck.drawPile ?? [], kind), hidden: true },
    {
      title: `${name}: top of discard pile`,
      count: deck.discardSize ?? undefined,
      cards: pileCards(deck.discardTop === null ? [] : [deck.discardTop], kind),
      hidden: FACEDOWN_DISCARDS.has(deck.deck ?? ''),
    },
  ];
}

// A New Caprica stack's face-down ships: those the viewer looked at, with what each costs when destroyed (by ship, not by
// place: a Cylon may have moved one since), and the whole stack top first, which only a sandbox sees.
export function stackSections(name: string, stack: CivilianShipStack | null | undefined): RevealSection[] {
  const ship = (one: ShipProjection): RevealCard => ({
    art: deckCardArt(one, 'CivilianShip'),
    label: one.cargo ? `Civilian ship: ${cargoText(one.cargo)}` : 'Civilian ship',
  });
  const known = stack?.known ?? [];
  if (stack?.ships) {
    return [{ title: `${name}: top first`, cards: stack.ships.map(ship), hidden: true }];
  }
  return [
    known.length > 0
      ? { title: `${name}: looked at`, cards: known.map(ship) }
      : { title: '', cards: [{ art: null, label: `${stack?.size ?? 0} face down; you have looked at none of them.` }] },
    { title: `${name}: top first`, cards: (stack?.ships ?? []).map(ship), hidden: true },
  ];
}

interface DecksState {
  open: boolean;
  toggle(): void;
  hide(): void;
}

/** Whether the decks dialog lies over the table: the decks button opens it. */
export const useDecks = create<DecksState>((set) => ({
  open: false,
  toggle: () => set((state) => ({ open: !state.open })),
  hide: () => set({ open: false }),
}));
