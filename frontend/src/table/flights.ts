// The cards a game message moved from one place to another, for the table's card flights (cardFlights.ts), read from
// the message's facts in their order. A fact that takes cards from a place (a draw, a loss from a hand, the skill
// check's or the turn's cards cleared) waits for the next fact that puts cards of its kind somewhere, which takes as
// many of them as it puts. The cards that move one after another from or to the same place fly together. The facts
// say what the viewer saw: a card the viewer saw shows its face, and a card he didn't see shows the back of its deck,
// in its color for a Skill Card drawn or discarded.
import { deckBackArt, deckCardArt, deckCards, skillBackArt, skillColorBackArt, type ArtRef } from '../art/images';
import { factKind } from '../labels/facts';
import { missionDistance } from '../wire/schema';
import type { FactProjection, LogEntry } from '../wire/types';
import { FACEDOWN_DISCARDS } from './board/decks';
import { countsAsDistance, MISJUMP } from './distance';

// Where a card is: a deck's draw or discard pile on the board, one of a player's piles on his mat (SKILL is his hand,
// PRESIDENT the President's Quorum Cards, IN_PLAY the Quorum Cards in play before him), the skill check, the
// interrupt window, the turn's Crisis Cards, the active mission (on the Bridge), FTL Control, which the fleet jumps
// from, the distance reached (the strips under the objective) or the Crisis Cards kept in play (the board's free space).
export type Spot =
  | { at: 'draw' | 'discard'; deck: string }
  | { at: 'pile'; player: number; pile: string }
  | { at: 'check' | 'window'; open: boolean }
  | { at: 'crisis' | 'mission' | 'ftl-control' | 'distance' | 'in-play' };

export interface FlyingCard {
  from: Spot;
  to: Spot;
  // the face the viewer saw, or null: the back then
  face: ArtRef | null;
  back: ArtRef | null;
  // the fact that took it and the one that put it, and the entry of the latter: the log line that tells them flies it
  took: FactProjection;
  put: FactProjection;
  entry: LogEntry;
}

export interface FlightOptions {
  sandbox: boolean;
  // the players a sandbox answered for, before the message and after it, whose cards it shows face up: who just drew
  // sees what he drew
  asked: number[];
  // the President, whose Quorum Cards the facts don't name him for
  president: number | null;
  // the card on "Active Mission" before the message, else after it, which the fact of its result doesn't name
  mission: string | null;
}

// the kinds of cards that fly from and to their decks: a deck's other pieces (ships, damage tokens) move on the board,
// and of the Destination Cards drawn only the one chosen flies, once the fleet reaches it
const CARD_KINDS = new Set(['SkillCard', 'CrisisCard', 'SuperCrisisCard', 'QuorumCard', 'LoyaltyCard', 'MutinyCard', 'MotiveCard', 'MissionCard']);

const PILE_KINDS: Record<string, string> = {
  SKILL: 'SkillCard',
  LOYALTY: 'LoyaltyCard',
  MOTIVE: 'MotiveCard',
  MUTINY: 'MutinyCard',
  SUPER_CRISIS: 'SuperCrisisCard',
  QUORUM: 'QuorumCard',
};

const KIND_DECKS: Record<string, string> = {
  CrisisCard: 'CRISIS',
  SuperCrisisCard: 'SUPER_CRISIS',
  QuorumCard: 'QUORUM',
  LoyaltyCard: 'LOYALTY',
  MutinyCard: 'MUTINY',
  MotiveCard: 'MOTIVE',
  DestinationCard: 'DESTINATION',
  MissionCard: 'MISSION',
};

const SKILL_DECKS = new Set(['POLITICS', 'LEADERSHIP', 'TACTICS', 'PILOTING', 'ENGINEERING', 'TREACHERY']);

interface Move {
  way: 'from' | 'to';
  spot: Spot;
  kind: string;
  // a card the fact shows, or null for one it hides
  cards: unknown[];
  deck: string | null;
}

interface Waiting {
  from: Spot;
  kind: string;
  card: unknown;
  deck: string | null;
  fact: FactProjection;
}

export function spotKey(spot: Spot): string {
  switch (spot.at) {
    case 'draw':
    case 'discard':
      return `${spot.at}-${spot.deck}`;
    case 'pile':
      return `pile-${spot.player}-${spot.pile}`;
    default:
      return spot.at;
  }
}

/** The cards that fly, in the order the facts moved them. */
export function flyingCards(entries: LogEntry[], options: FlightOptions): FlyingCard[] {
  const waiting: Waiting[] = [];
  const flying: FlyingCard[] = [];
  for (const entry of entries) {
    for (const fact of entry.kind === 'ScopeLog' ? (entry.facts ?? []) : []) {
      for (const move of movesOf(fact, options)) {
        if (move.way === 'from') {
          move.cards.forEach((card) => waiting.push({ from: move.spot, kind: move.kind, card, deck: move.deck, fact }));
          continue;
        }
        for (const card of move.cards) {
          const at = waiting.findIndex((candidate) => candidate.kind === move.kind);
          if (at < 0) {
            break;
          }
          const [source] = waiting.splice(at, 1);
          const one = flyingCard(source, move, card ?? source.card, options);
          // a deck's cards that go to a deck (the Destiny deck built anew, a card revealed and discarded) or stay in
          // their place (a skill check's card that changes its pile) don't fly
          if (one) {
            flying.push({ ...one, took: source.fact, put: fact, entry });
          }
        }
      }
    }
  }
  return flying;
}

/** The cards that fly together: those that move one after another from or to the same place. */
export function flightGroups(cards: FlyingCard[]): FlyingCard[][] {
  const groups: FlyingCard[][] = [];
  cards.forEach((card, at) => {
    const last = cards[at - 1];
    if (last && (spotKey(last.from) === spotKey(card.from) || spotKey(last.to) === spotKey(card.to))) {
      groups[groups.length - 1].push(card);
    } else {
      groups.push([card]);
    }
  });
  return groups;
}

function flyingCard(source: Waiting, move: Move, card: unknown, options: FlightOptions): Pick<FlyingCard, 'from' | 'to' | 'face' | 'back'> | null {
  const decks = [source.from, move.spot].every((spot) => spot.at === 'draw' || spot.at === 'discard');
  if (decks || spotKey(source.from) === spotKey(move.spot)) {
    return null;
  }
  // a sandbox's facts show every card, and it shows face up what the table does: the asked player's, the open piles'
  const seen = card !== null && card !== undefined && (!options.sandbox || isOpen(source.from, options) || isOpen(move.spot, options));
  return {
    from: source.from,
    to: move.spot,
    face: seen ? deckCardArt(card, move.kind) : null,
    back: backOf(move.kind, move.deck ?? source.deck),
  };
}

function backOf(kind: string, deck: string | null): ArtRef | null {
  if (kind === 'SkillCard') {
    return deck && SKILL_DECKS.has(deck) ? skillColorBackArt(deck) : skillBackArt();
  }
  return deckBackArt(deck ?? KIND_DECKS[kind] ?? null);
}

function isOpen(spot: Spot, options: FlightOptions): boolean {
  switch (spot.at) {
    case 'draw':
      return false;
    case 'discard':
      return !FACEDOWN_DISCARDS.has(spot.deck);
    case 'pile':
      return spot.pile === 'IN_PLAY' || options.asked.includes(spot.player);
    case 'check':
    case 'window':
      return spot.open;
    case 'crisis':
    case 'mission':
    case 'ftl-control':
    case 'distance':
    case 'in-play':
      return true;
  }
}

// A fact that moves a card from one place to another on its own, as the jump does with the active mission and with the
// destination, drawn a message ago, is both moves.
function movesOf(fact: FactProjection, options: FlightOptions): Move[] {
  const move = moveOf(fact, options);
  return move === null ? [] : Array.isArray(move) ? move : [move];
}

function moveOf(fact: FactProjection, options: FlightOptions): Move | Move[] | null {
  const shown = fact.kind === 'Shown' ? (fact.fact as unknown as Record<string, unknown> | null) : null;
  const field = (name: string) => shown?.[name] ?? null;
  const deck = ((fact.kind === 'Hidden' ? fact.deck : field('deck')) as string | null) ?? null;
  const pile = ((fact.kind === 'Hidden' ? fact.pile : field('pile')) as string | null) ?? null;
  const player = ((fact.kind === 'Hidden' ? fact.playerNumber : field('playerNumber')) as number | null) ?? null;
  const cards = (name: string): unknown[] => {
    if (fact.kind === 'Hidden') {
      return Array.from({ length: fact.count }, () => null);
    }
    const value = field(name);
    return Array.isArray(value) ? value : value === null ? [] : [value];
  };
  const ofDeck = (way: Move['way'], at: 'draw' | 'discard'): Move | null => {
    const kind = deckCards(deck);
    return deck && kind && CARD_KINDS.has(kind) ? { way, spot: { at, deck }, kind, cards: cards('cards'), deck } : null;
  };
  const ofPlayer = (way: Move['way'], number: number | null, pileName: string, kind: string, list: unknown[]): Move | null =>
    number === null ? null : { way, spot: { at: 'pile', player: number, pile: pileName }, kind, cards: list, deck: null };
  const played = field('card') as { playerNumber: number; card: unknown } | null;
  switch (factKind(fact)) {
    case 'DeckFact.CardsDrawn':
    case 'DeckFact.CardsPulled':
      return ofDeck('from', 'draw');
    case 'DeckFact.CardsDiscarded':
      // of the Destination Cards only "Misjump" is, which the fact hides as a face-down discard (distance.ts)
      return deck === 'DESTINATION' ? bothMoves({ at: 'ftl-control' }, { at: 'distance' }, 'DestinationCard', [MISJUMP], deck) : ofDeck('to', 'discard');
    case 'DeckFact.CardsAddedOnTop':
    case 'DeckFact.CardsAddedToBottom':
      return ofDeck('to', 'draw');
    case 'PlayerFact.CardsLost':
    case 'PlayerFact.CardsGained':
      return pile && PILE_KINDS[pile] ? ofPlayer(factKind(fact) === 'PlayerFact.CardsLost' ? 'from' : 'to', player, pile, PILE_KINDS[pile], cards('cards')) : null;
    case 'SkillCheckFact.CardsPlaced': {
      // face down until the shuffle, face up on the piles it divides them into
      const into = (fact.kind === 'Hidden' ? fact.skillCheckPile : field('pile')) ?? 'CARDS';
      return { way: 'to', spot: { at: 'check', open: into !== 'CARDS' }, kind: 'SkillCard', cards: cards('cards'), deck: null };
    }
    // the shuffle takes the face down cards to divide them, the end of the check takes the cards off its piles
    case 'SkillCheckFact.CardsDrawn': {
      const from = (fact.kind === 'Hidden' ? fact.skillCheckPile : field('pile')) ?? 'CARDS';
      return { way: 'from', spot: { at: 'check', open: from !== 'CARDS' }, kind: 'SkillCard', cards: cards('cards'), deck: null };
    }
    case 'SkillCheckFact.CardsPlayedBefore':
      return { way: 'to', spot: { at: 'check', open: false }, kind: 'SkillCard', cards: cards('cards'), deck: null };
    case 'SkillCheckFact.CardRemoved':
      return { way: 'from', spot: { at: 'check', open: true }, kind: 'SkillCard', cards: cards('card'), deck: null };
    case 'InterruptFact.InterruptCardPlayed':
      return { way: 'to', spot: { at: 'window', open: false }, kind: 'SkillCard', cards: fact.kind === 'Hidden' ? cards('card') : [played?.card ?? null], deck: null };
    // the window shows its cards once it closes
    case 'InterruptFact.InterruptCardResolved':
    case 'InterruptFact.InterruptCardReturned':
      return { way: 'from', spot: { at: 'window', open: true }, kind: 'SkillCard', cards: fact.kind === 'Hidden' ? cards('card') : [played?.card ?? null], deck: null };
    case 'GameFact.CrisisCardPlayed':
      return { way: 'to', spot: { at: 'crisis' }, kind: 'CrisisCard', cards: cards('card'), deck: 'CRISIS' };
    case 'GameFact.CrisisCardsCleared':
      return { way: 'from', spot: { at: 'crisis' }, kind: 'CrisisCard', cards: cards('cards'), deck: 'CRISIS' };
    // the fleet jumps from FTL Control to the destination
    case 'GameFact.DestinationReached':
      return bothMoves({ at: 'ftl-control' }, { at: 'distance' }, 'DestinationCard', cards('card'), 'DESTINATION');
    // a card kept in play flies from the turn to the board's free space, one that counts as distance to the distance
    // pile (distance.ts)
    case 'GameFact.CrisisCardKeptInPlay':
      return bothMoves(
        { at: 'crisis' },
        { at: cards('type').some((type) => typeof type === 'string' && countsAsDistance(type)) ? 'distance' : 'in-play' },
        'CrisisCard',
        cards('type'),
        'CRISIS',
      );
    // the Bridge draws a mission into the turn, where its check runs as a Crisis Card's does; the card then lies on
    // the Bridge until the jump's step 3 takes it to the discard pile or back into the deck. One that counts as
    // distance flies to the distance pile at its result, so its move there at the jump flies nothing
    case 'MissionFact.Activated':
      return { way: 'to', spot: { at: 'crisis' }, kind: 'MissionCard', cards: cards('card'), deck: 'MISSION' };
    case 'MissionFact.Resolved':
      return field('outcome') === 'PASSED' && missionDistance(options.mission) > 0
        ? bothMoves({ at: 'crisis' }, { at: 'distance' }, 'MissionCard', [options.mission], 'MISSION')
        : null;
    case 'MissionFact.Reached':
      return null;
    case 'MissionFact.Discarded':
      return fromMission(cards('card'), { at: 'discard', deck: 'MISSION' });
    case 'MissionFact.ShuffledBack':
      return fromMission(cards('card'), { at: 'draw', deck: 'MISSION' });
    case 'TitleFact.PresidentQuorumCardGained':
      return ofPlayer('to', options.president, 'PRESIDENT', 'QuorumCard', cards('card'));
    case 'TitleFact.PresidentQuorumCardsLost':
      return ofPlayer('from', options.president, 'PRESIDENT', 'QuorumCard', cards('cards'));
    // one without a holder lies before the President
    case 'TitleFact.QuorumCardPutInPlay':
      return ofPlayer('to', (field('holderPlayerNumber') as number | null) ?? options.president, 'IN_PLAY', 'QuorumCard', cards('card'));
    default:
      return null;
  }
}

function fromMission(cards: unknown[], to: Spot): Move[] {
  return bothMoves({ at: 'mission' }, to, 'MissionCard', cards, 'MISSION');
}

function bothMoves(from: Spot, to: Spot, kind: string, cards: unknown[], deck: string): Move[] {
  return [
    { way: 'from', spot: from, kind, cards, deck },
    { way: 'to', spot: to, kind, cards, deck },
  ];
}
