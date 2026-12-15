import { create } from 'zustand';
import { deckCardArt, deckCards } from '../../art/images';
import { cardLabel, constantLabel } from '../../labels/describe';
import type { CivilianShip, DeckProjection, GameProjection } from '../../wire/types';
import type { RevealCard, RevealSection } from '../reveal';
import { cargoText } from './resources';

// the decks whose discard pile lies face down (Disclosure.FACEDOWN_DISCARDS in the core)
export const FACEDOWN_DISCARDS = new Set(['CIVILIAN_SHIPS', 'GALACTICA_DAMAGE', 'PEGASUS_DAMAGE', 'BASESTAR_DAMAGE', 'DESTINATION', 'DESTINY', 'LOYALTY', 'LOYALTY_NOT_CYLON', 'MOTIVE']);

export const SKILL_DECKS = new Set(['POLITICS', 'LEADERSHIP', 'TACTICS', 'PILOTING', 'ENGINEERING', 'TREACHERY']);

// the decks of Skill Cards, which show the Skill Cards' back: the colours and the Destiny deck
export function hasSkillBack(deck: string): boolean {
  return SKILL_DECKS.has(deck) || deck === 'DESTINY';
}

// The decks dialog's rows, as the deck rack laid them out before it left the board: the decks of its top row, then
// the Mission deck and the player cards, then the five skill colours, then the Ionian Nebula's decks.
const DECK_ROWS = [
  ['DESTINATION', 'CRISIS', 'SUPER_CRISIS', 'QUORUM', 'MUTINY'],
  ['MISSION', 'LOYALTY', 'MOTIVE', 'DESTINY', 'TREACHERY'],
  ['POLITICS', 'LEADERSHIP', 'TACTICS', 'PILOTING', 'ENGINEERING'],
  ['ALLY', 'CROSSROADS'],
];

/**
 * The game's decks in the dialog's rows. A deck the game hasn't leaves its row (the Mission deck but under Earth, the
 * Ionian Nebula's under it alone), as does the Motive deck while no card of it is in a pile: a game without Motive
 * Cards keeps it empty. The Crossroads deck shows until the Crossroads phase deals it; a row left empty goes.
 */
export function deckRows(game: GameProjection): DeckProjection[][] {
  const decks = game.decks ?? [];
  const dealt = !!game.ionianNebula?.crossroads;
  return DECK_ROWS.map((row) =>
    row.flatMap((id) => {
      const deck = decks.find((candidate) => candidate.deck === id);
      return deck && (id !== 'MOTIVE' || deck.size > 0 || deck.discarded) && !(id === 'CROSSROADS' && dealt) ? [deck] : [];
    }),
  ).filter((row) => row.length > 0);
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
