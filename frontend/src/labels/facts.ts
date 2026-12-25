// The facts of a scope as sentences. The journal records the mechanics one card move at a time (a card leaves a deck,
// then a hand gets it); here a move that takes two facts is one sentence ("Laura Roslin draws Consolidate Power 2"),
// moves of the same kind in a row are one ("discards A, B and C"), and what only keeps the books is left out.
import {
  cardParts,
  cardType,
  capitalizedParts,
  deckNamePart,
  deckParts,
  factParts,
  hiddenCardsParts,
  joinParts,
  partsText,
  playerPart,
  shipMove,
  shipMovesParts,
  countedShips,
  signed,
  SKILL_COLORS,
  titlePart,
  withoutSubject,
  type LabelContext,
  type Part,
  type ShipMove,
} from './describe';
import { printsJumpIcon, recordNamed, type TypeRef } from '../wire/schema';
import type { FactProjection } from '../wire/types';

export interface Sentence {
  parts: Part[];
  // the player it is about, whom a line under his name leaves out
  subject: number | null;
  // the cards it moves out of a hand or into a skill check, to drop it when the event names them already
  given: unknown[];
  // the facts it tells, for what changed on the table first
  facts: FactProjection[];
  // ships that moved alike, which the next such sentence may join
  ships?: { names: Part[]; move: ShipMove };
  // the civilian ship destroyed right before it carried nothing, which no fact tells
  nothingLost?: boolean;
}

export type FactContext = LabelContext;

// Facts that only keep the books, or that a header or the event's line says already.
const QUIET = new Set([
  'GameFact.TurnStarted',
  'GameFact.StepChanged',
  'GameFact.CurrentPlayerChanged',
  // the line under him says what he does
  'GameFact.ActingPlayerChanged',
  'GameFact.DieRollStarted',
  // the portrait of the roll's line says who rolls
  'GameFact.DieRollerChanged',
  'GameFact.CrisisCardsCleared',
  'GameFact.TurnLimitUsed',
  'GameFact.StartLocationNoted',
  'GameFact.ActionCostPaid',
  // everyone's discards are told as they leave the hands
  'GameFact.DiscardOwed',
  'GameFact.DiscardPicked',
  'GameFact.DiscardsSettled',
  // and the draws picked at once as the cards come
  'GameFact.DrawOwed',
  'GameFact.DrawPicked',
  'GameFact.DrawResolved',
  'GameFact.DrawsSettled',
  'GameFact.MoraleLostToExecution',
  'PlayerFact.OwnTurnStarted',
  'PlayerFact.CharacterSelected',
  'GameFact.CharacterBanned',
  'PlayerFact.AbilityTriggered',
  'PlayerFact.AbilityTriggerCleared',
  'PlayerFact.CivilianShipForgotten',
  'ShipFact.BasestarDamageCleared',
  'InterruptFact.InterruptWindowOpened',
  // "uses Hotshot" says it: the window records the ability's use with it, and once more on the roll
  'InterruptFact.RollAbilityResolved',
  'GameFact.DieRollAbilityUsed',
  'InterruptFact.InterruptWindowClosed',
  'SkillCheckFact.CardsDivided',
  'SkillCheckFact.AbilityResolved',
  'SkillCheckFact.EmergencyDeclared',
  'SkillCheckFact.SkillCheckEnded',
]);

// The damage token piles: the damage a token does says what it was.
const DAMAGE_DECKS = new Set(['GALACTICA_DAMAGE', 'PEGASUS_DAMAGE', 'BASESTAR_DAMAGE']);

const DESTINY = 'DESTINY';

export function isQuiet(fact: FactProjection): boolean {
  const kind = factKind(fact);
  if (kind.startsWith('DeckFact.')) {
    const deck = fact.kind === 'Hidden' ? fact.deck : ((fact.fact as unknown as { deck?: string }).deck ?? null);
    if (DAMAGE_DECKS.has(deck ?? '')) {
      return true;
    }
  }
  // a pilot leaves his ship only as it leaves space, which its move says: "Viper returns to the Reserves", "Viper is damaged"
  if (kind === 'ShipFact.PilotChanged' && fact.kind === 'Shown') {
    return (fact.fact as unknown as { pilot: string | null }).pilot === null;
  }
  // the "Engine Room" is used up on a card that prints the icon already, which gains nothing
  if (kind === 'GameFact.JumpIconGiven' && fact.kind === 'Shown') {
    return printsJumpIcon((fact.fact as unknown as { card: string | null }).card);
  }
  return QUIET.has(kind);
}

export function factKind(fact: FactProjection): string {
  return fact.kind === 'Shown' ? String((fact.fact as unknown as { kind: string } | null)?.kind ?? '') : (fact.fact ?? '');
}

/** How many cards the facts put into the skill check, face down too: everyone sees how many a player puts in. */
export function cardsIntoSkillCheck(facts: FactProjection[]): number {
  return facts.map(moveOf).reduce((sum, move) => sum + (move.t === 'placed' ? move.cards.count : 0), 0);
}

/** How many cards the facts put on top of a deck and at its bottom: everyone sees how many go where. */
export function cardsPutBack(facts: FactProjection[]): { onTop: number; toBottom: number } {
  const moved = facts.map(moveOf);
  const count = (t: string) => moved.reduce((sum, move) => sum + (move.t === t && 'cards' in move ? move.cards.count : 0), 0);
  return { onTop: count('onTop'), toBottom: count('toBottom') };
}

// Cards a fact moves: the list where the viewer sees them, otherwise how many, and the colors of a draw by its decks.
interface Cards {
  list: unknown[] | null;
  count: number;
  colors: Record<string, number> | null;
  type: TypeRef;
  deck: string | null;
  pile: string | null;
}

interface DeckMove {
  t: 'drawn' | 'discarded' | 'onTop' | 'toBottom' | 'pulled' | 'removedFromGame';
  deck: string | null;
  cards: Cards;
}

type Move =
  | DeckMove
  | { t: 'gained' | 'lost' | 'seen' | 'revealed' | 'playedBefore' | 'played' | 'interruptResolved' | 'interruptReturned'; who: number | null; cards: Cards }
  | { t: 'placed'; pile: string | null; cards: Cards }
  | { t: 'checkDrawn' }
  | { t: 'removed'; who: number | null; cards: Cards }
  | { t: 'presidentGained' | 'presidentLost' | 'crisis'; cards: Cards }
  | { t: 'shuffled'; deck: string | null; count: number }
  | { t: 'shipSeen'; who: number | null; ship: number }
  | { t: 'other' };

const SKILL_CARD: TypeRef = { t: 'ref', nullable: false, name: 'SkillCard' };

function cardsOf(fact: FactProjection, list: unknown, type: TypeRef, deck: string | null, pile: string | null): Cards {
  if (fact.kind === 'Hidden') {
    return { list: null, count: fact.count, colors: null, type, deck, pile };
  }
  const cards = Array.isArray(list) ? list : list === null || list === undefined ? [] : [list];
  return { list: cards, count: cards.length, colors: null, type, deck, pile };
}

function moveOf(fact: FactProjection): Move {
  const kind = factKind(fact);
  const shown = fact.kind === 'Shown' ? (fact.fact as unknown as Record<string, unknown>) : null;
  const field = (name: string) => (shown ? shown[name] : null);
  const deck = (fact.kind === 'Hidden' ? fact.deck : (field('deck') as string | null)) ?? null;
  const pile = (fact.kind === 'Hidden' ? fact.pile : (field('pile') as string | null)) ?? null;
  const who = (fact.kind === 'Hidden' ? fact.playerNumber : (field('playerNumber') as number | null)) ?? null;
  const deckCards = () => cardsOf(fact, field('cards') ?? field('drawOrder'), cardType(deck), deck, null);
  switch (kind) {
    case 'DeckFact.CardsDrawn':
      return { t: 'drawn', deck, cards: deckCards() };
    case 'DeckFact.CardsDiscarded':
      return { t: 'discarded', deck, cards: deckCards() };
    case 'DeckFact.CardsAddedOnTop':
      return { t: 'onTop', deck, cards: deckCards() };
    case 'DeckFact.CardsAddedToBottom':
      return { t: 'toBottom', deck, cards: deckCards() };
    case 'DeckFact.CardsPulled':
    case 'DeckFact.DiscardsPulled':
      return { t: 'pulled', deck, cards: deckCards() };
    case 'DeckFact.CardsRemovedFromGame':
      return { t: 'removedFromGame', deck, cards: deckCards() };
    case 'DeckFact.DeckShuffled':
      return { t: 'shuffled', deck, count: deckCards().count };
    case 'PlayerFact.CardsGained':
      return { t: 'gained', who, cards: cardsOf(fact, field('cards'), cardType(null, pile), null, pile) };
    case 'PlayerFact.CardsLost':
      return { t: 'lost', who, cards: cardsOf(fact, field('cards'), cardType(null, pile), null, pile) };
    case 'PlayerFact.CardsSeen':
      return { t: 'seen', who, cards: cardsOf(fact, field('cards'), cardType(deck), deck, null) };
    case 'PlayerFact.LoyaltyCardRevealed':
      return { t: 'revealed', who, cards: cardsOf(fact, field('card'), cardType(null, 'LOYALTY'), null, 'LOYALTY') };
    case 'GameFact.SkillCardPlayed':
      return { t: 'played', who, cards: cardsOf(fact, field('card'), SKILL_CARD, null, 'SKILL') };
    case 'InterruptFact.InterruptCardResolved':
    case 'InterruptFact.InterruptCardReturned': {
      const played = field('card') as { playerNumber: number; card: unknown } | null;
      const t = kind === 'InterruptFact.InterruptCardResolved' ? 'interruptResolved' : 'interruptReturned';
      return { t, who: played?.playerNumber ?? who, cards: cardsOf(fact, played?.card, SKILL_CARD, null, 'SKILL') };
    }
    case 'GameFact.CrisisCardPlayed':
      return { t: 'crisis', cards: cardsOf(fact, field('card'), cardType('CRISIS'), 'CRISIS', null) };
    case 'SkillCheckFact.CardsPlaced':
      return { t: 'placed', pile: (fact.kind === 'Hidden' ? fact.skillCheckPile : (field('pile') as string | null)) ?? null, cards: cardsOf(fact, field('cards'), SKILL_CARD, null, 'SKILL') };
    case 'SkillCheckFact.CardsDrawn':
      return { t: 'checkDrawn' };
    case 'SkillCheckFact.CardRemoved':
      return { t: 'removed', who, cards: cardsOf(fact, field('card'), SKILL_CARD, null, 'SKILL') };
    case 'SkillCheckFact.CardsPlayedBefore':
      return { t: 'playedBefore', who, cards: cardsOf(fact, field('cards'), SKILL_CARD, null, 'SKILL') };
    case 'TitleFact.PresidentQuorumCardGained':
      return { t: 'presidentGained', cards: cardsOf(fact, field('card'), cardType('QUORUM'), 'QUORUM', null) };
    case 'TitleFact.PresidentQuorumCardsLost':
      return { t: 'presidentLost', cards: cardsOf(fact, field('cards'), cardType('QUORUM'), 'QUORUM', null) };
    case 'PlayerFact.CivilianShipRevealed':
      return { t: 'shipSeen', who, ship: field('shipId') as number };
    default:
      return { t: 'other' };
  }
}

// A sentence before it is worded, so that the ones of a kind in a row can take each other's cards.
interface Draft {
  verb: string;
  who: number | null;
  target: number | null;
  deck: string | null;
  cards: Cards | null;
  decks: string[];
  facts: FactProjection[];
  ships?: { names: Part[]; move: ShipMove };
  seen?: number[];
  modifier?: number;
}

const draft = (verb: string, facts: FactProjection[], fields: Partial<Draft> = {}): Draft => ({ verb, who: null, target: null, deck: null, cards: null, decks: [], facts, ...fields });

export function factSentences(facts: FactProjection[], context: FactContext): Sentence[] {
  const { rest: shown, rebuilds } = apartFromRebuilds(facts.filter((fact) => !isQuiet(fact) && !emptyCards(fact)));
  const moves = shown.map(moveOf);
  const drafts: Draft[] = [];
  let at = 0;
  while (at < shown.length) {
    at += pair(moves, shown, at, drafts, context);
  }
  // a reshuffle in the middle of draws is told after them, and so is the Destiny deck rebuilt between them
  const later = (one: Draft) => one.verb === 'shuffled' || one.verb === 'rebuilt';
  const all = [...drafts, ...rebuilds];
  const reordered = [...all.filter((one) => !later(one)), ...all.filter(later)];
  return combine(reordered).map((one) => sentence(one, context));
}

// The Destiny deck is built anew as soon as a draw empties it, also between the two cards a skill check gets from it:
// one sentence, apart from the facts around it, so that the cards drawn before and after it go where they went. A Skill
// Card deck reshuffled to build it still says so.
function apartFromRebuilds(facts: FactProjection[]): { rest: FactProjection[]; rebuilds: Draft[] } {
  const moves = facts.map(moveOf);
  const rest: FactProjection[] = [];
  const rebuilds: Draft[] = [];
  let at = 0;
  while (at < facts.length) {
    const length = rebuildLength(moves, at);
    if (length === 0) {
      rest.push(facts[at]);
      at++;
      continue;
    }
    const told: FactProjection[] = [];
    const reshuffles: Draft[] = [];
    for (let index = at; index < at + length; index++) {
      const move = moves[index];
      if (move.t === 'shuffled' && move.deck !== DESTINY) {
        reshuffles.push(draft('shuffled', [facts[index]], { decks: [move.deck ?? ''] }));
      } else {
        told.push(facts[index]);
      }
    }
    rebuilds.push(draft('rebuilt', told, { deck: DESTINY }), ...reshuffles);
    at += length;
  }
  return { rest, rebuilds };
}

// How many facts from `at` on build the Destiny deck anew, 0 when they don't: the shuffle of the deck a discard emptied
// maybe, the cards of each Skill Card deck put on top of it, then its shuffle of those cards alone. Cards shuffled into
// a deck that still holds some ("A Better Machine") build none.
function rebuildLength(moves: Move[], at: number): number {
  let end = at;
  const emptied = moves[end];
  if (emptied?.t === 'shuffled' && emptied.deck === DESTINY && emptied.count === 0) {
    end++;
  }
  let added = 0;
  for (let stacked = stackedOnDestiny(moves, end); stacked; stacked = stackedOnDestiny(moves, end)) {
    added += stacked.count;
    end = stacked.end;
  }
  const shuffled = moves[end];
  return added > 0 && shuffled?.t === 'shuffled' && shuffled.deck === DESTINY && shuffled.count === added ? end + 1 - at : 0;
}

// The cards of one Skill Card deck drawn one at a time, with its reshuffles, and put on top of the Destiny deck.
function stackedOnDestiny(moves: Move[], at: number): { end: number; count: number } | null {
  const first = moves[at];
  const deck = first?.t === 'drawn' || first?.t === 'shuffled' ? first.deck : null;
  if (!deck || !SKILL_COLORS.has(deck)) {
    return null;
  }
  let end = at;
  let drawn = 0;
  for (let move = moves[end]; (move?.t === 'drawn' || move?.t === 'shuffled') && move.deck === deck; move = moves[end]) {
    drawn += move.t === 'drawn' ? move.cards.count : 0;
    end++;
  }
  const onTop = moves[end];
  return drawn > 0 && onTop?.t === 'onTop' && onTop.deck === DESTINY && onTop.cards.count === drawn ? { end: end + 1, count: drawn } : null;
}

// A move of no cards, e.g. a player who played none before a skill check.
function emptyCards(fact: FactProjection): boolean {
  if (fact.kind === 'Hidden') {
    return fact.count === 0 && fact.fact !== 'DeckFact.DeckShuffled';
  }
  const shown = fact.fact as unknown as Record<string, unknown> | null;
  const cards = shown?.cards;
  return Array.isArray(cards) && cards.length === 0;
}

// Words the moves from `at` on, as one draft or several, and says how many facts it took.
function pair(moves: Move[], facts: FactProjection[], at: number, out: Draft[], context: LabelContext): number {
  const move = moves[at];
  const next = moves[at + 1];
  const third = moves[at + 2];
  switch (move.t) {
    case 'drawn': {
      // the cards drawn in a row, also on both sides of the reshuffle of a pile they emptied, and where they went
      const drawnAt: number[] = [];
      let target = at;
      while (moves[target]?.t === 'drawn') {
        drawnAt.push(target);
        target++;
        while (moves[target]?.t === 'shuffled') {
          target++;
        }
      }
      const drawn = drawnAt.map((index) => moves[index] as DeckMove);
      const count = drawn.reduce((sum, one) => sum + one.cards.count, 0);
      const into = moves[target];
      const reshuffledAt = Array.from({ length: target - at }, (_, offset) => at + offset).filter((index) => moves[index].t === 'shuffled');
      const used = [...drawnAt.map((index) => facts[index]), ...(into ? [facts[target]] : [])];
      const taken = target - at + 1;
      const told = (one: Draft) => {
        out.push(one, ...reshuffledAt.map((index) => draft('shuffled', [facts[index]], { decks: [(moves[index] as { deck: string | null }).deck ?? ''] })));
        return taken;
      };
      const fits = into && 'cards' in into && into.cards.count === count;
      const list = drawnList(drawn, fits ? into.cards : null);
      const deck = drawn[0].deck;
      if (fits && into.t === 'gained') {
        // a face down card doesn't show its color, the decks drawn from do
        return told(draft('draws', used, { who: into.who, cards: { ...into.cards, list, deck, colors: deckColors(drawn) } }));
      }
      if (fits && (into.t === 'onTop' || into.t === 'toBottom')) {
        return told(draft(into.t, used, { deck: into.deck, cards: { ...into.cards, list } }));
      }
      if (fits && into.t === 'placed' && into.pile === 'CARDS') {
        return told(draft('intoCheck', used, { deck, cards: { ...into.cards, list, deck } }));
      }
      if (fits && into.t === 'presidentGained') {
        return told(draft('presidentDraws', used, { cards: into.cards }));
      }
      if (fits && into.t === 'crisis') {
        return told(draft('crisis', used, { cards: into.cards }));
      }
      if (fits && into.t === 'seen') {
        return told(draft('sees', used, { who: into.who, deck, cards: { ...into.cards, list } }));
      }
      if (fits && into.t === 'discarded') {
        return told(draft('drawnAndDiscarded', used, { deck, cards: { ...into.cards, list } }));
      }
      // the draws before the first reshuffle, each on its own: the facts after them pair anew
      let end = at;
      while (moves[end]?.t === 'drawn') {
        const one = moves[end] as DeckMove;
        out.push(draft('drawn', [facts[end]], { deck: one.deck, cards: one.cards }));
        end++;
      }
      return end - at;
    }
    case 'lost': {
      if (next?.t === 'played' && third?.t === 'discarded') {
        out.push(draft('plays', facts.slice(at, at + 3), { who: move.who, cards: known(move.cards, next.cards, third.cards) }));
        return 3;
      }
      // the cards he lost, discarded one pile at a time
      let end = at + 1;
      let discarded = 0;
      while (moves[end]?.t === 'discarded' && discarded < move.cards.count) {
        discarded += (moves[end] as DeckMove).cards.count;
        end++;
      }
      if (end > at + 1 && discarded === move.cards.count) {
        const piles = (moves.slice(at + 1, end) as DeckMove[]).map((one) => one.cards);
        const list = piles.every((cards) => cards.list !== null) ? piles.flatMap((cards) => cards.list ?? []) : null;
        out.push(draft('discards', facts.slice(at, end), { who: move.who, cards: known(move.cards, { ...move.cards, list: move.cards.list ?? list }) }));
        return end - at;
      }
      // only a revealed Final Five card leaves a hand and the game (rule 5.4.1.2), face up for everyone
      if (next?.t === 'removedFromGame' && move.cards.pile === 'LOYALTY' && next.cards.count === move.cards.count) {
        out.push(draft('reveals', facts.slice(at, at + 2), { who: move.who, cards: known(move.cards, next.cards) }));
        return 2;
      }
      if (next?.t === 'placed' && next.pile === 'CARDS') {
        out.push(draft('putsIn', facts.slice(at, at + 2), { who: move.who, cards: known(move.cards, next.cards) }));
        return 2;
      }
      if (next?.t === 'playedBefore' && next.who === move.who) {
        out.push(draft('playsBefore', facts.slice(at, at + 2), { who: move.who, cards: known(move.cards, next.cards) }));
        return 2;
      }
      if (next?.t === 'gained' && next.who !== move.who && next.cards.count === move.cards.count) {
        out.push(draft('gives', facts.slice(at, at + 2), { who: move.who, target: next.who, cards: known(move.cards, next.cards) }));
        return 2;
      }
      if (next?.t === 'played') {
        out.push(draft('plays', facts.slice(at, at + 2), { who: move.who, cards: known(move.cards, next.cards) }));
        return 2;
      }
      out.push(draft('loses', [facts[at]], { who: move.who, cards: move.cards }));
      return 1;
    }
    case 'removed': {
      if (next?.t === 'discarded') {
        out.push(draft('discarded', facts.slice(at, at + 2), { cards: known(move.cards, next.cards) }));
        return 2;
      }
      if (next?.t === 'gained' && move.who !== null && next.who === move.who) {
        out.push(draft('takesBack', facts.slice(at, at + 2), { who: move.who, cards: known(move.cards, next.cards) }));
        return 2;
      }
      // an ability changed the pile a card belongs on: All Hands on Deck, Establish Network
      if (next?.t === 'placed' && (next.pile === 'MATCHING' || next.pile === 'NON_MATCHING')) {
        out.push(draft(next.pile === 'MATCHING' ? 'toMatching' : 'toNotMatching', facts.slice(at, at + 2), { cards: known(move.cards, next.cards) }));
        return 2;
      }
      out.push(draft('leavesCheck', [facts[at]], { cards: move.cards }));
      return 1;
    }
    case 'presidentLost':
      if (next?.t === 'discarded') {
        out.push(draft('presidentDiscards', facts.slice(at, at + 2), { cards: known(move.cards, next.cards) }));
        return 2;
      }
      out.push(draft('presidentLoses', [facts[at]], { cards: move.cards }));
      return 1;
    case 'checkDrawn':
      // the shuffle of the skill check: its piles say where each card went
      return 1;
    case 'placed':
      out.push(draft(move.pile === 'MATCHING' ? 'matching' : move.pile === 'NON_MATCHING' ? 'notMatching' : 'intoCheck', [facts[at]], { cards: move.cards }));
      return 1;
    case 'shuffled':
      out.push(draft('shuffled', [facts[at]], { decks: [move.deck ?? ''] }));
      return 1;
    case 'gained':
      out.push(draft('gets', [facts[at]], { who: move.who, cards: move.cards }));
      return 1;
    case 'played':
      out.push(draft('plays', [facts[at]], { who: move.who, cards: move.cards }));
      return 1;
    // the cards of an interrupt window, played face down, are told as played once it closes: into the discard pile,
    // or back to the hand where another card stands instead
    case 'interruptResolved': {
      const discarded = next?.t === 'discarded' && next.cards.count === move.cards.count;
      const cards = discarded ? known(move.cards, next.cards) : move.cards;
      const end = at + (discarded ? 2 : 1);
      // the change a card makes to a roll follows its play, which tells it: "plays Strategic Planning 4 for +2"; the
      // die's line says what the roll comes to
      const modifier = rollModifier(facts[end], cards);
      if (modifier !== null) {
        out.push(draft('playsOnRoll', facts.slice(at, end + 1), { who: move.who, cards, modifier }));
        return end + 1 - at;
      }
      out.push(draft('plays', facts.slice(at, end), { who: move.who, cards }));
      return end - at;
    }
    case 'interruptReturned': {
      const gained = next?.t === 'gained' && next.who === move.who;
      out.push(draft('playsBack', facts.slice(at, at + (gained ? 2 : 1)), { who: move.who, cards: gained ? known(move.cards, next.cards) : move.cards }));
      return gained ? 2 : 1;
    }
    case 'playedBefore':
      out.push(draft('playsBefore', [facts[at]], { who: move.who, cards: move.cards }));
      return 1;
    case 'seen':
      out.push(draft('sees', [facts[at]], { who: move.who, cards: move.cards }));
      return 1;
    case 'revealed':
      out.push(draft('revealsLoyalty', [facts[at]], { who: move.who, cards: move.cards }));
      return 1;
    case 'discarded':
    case 'onTop':
    case 'toBottom':
    case 'pulled':
    case 'removedFromGame':
      out.push(draft(move.t, [facts[at]], { deck: move.deck, cards: move.cards }));
      return 1;
    case 'presidentGained':
      out.push(draft('presidentGets', [facts[at]], { cards: move.cards }));
      return 1;
    case 'shipSeen':
      out.push(draft('seesShips', [facts[at]], { who: move.who, seen: [move.ship] }));
      return 1;
    case 'crisis':
      out.push(draft('crisis', [facts[at]], { cards: move.cards }));
      return 1;
    default: {
      const fact = facts[at];
      if (boardsGalactica(fact, facts[at + 1])) {
        // the heavy raider leaves space to put its centurion aboard: "Centurion boards Galactica" says it
        const one = shipMove(facts[at + 1].fact as unknown as Record<string, unknown>, context);
        out.push(draft('ship', facts.slice(at, at + 2), { ships: { names: [one.ship], move: one } }));
        return 2;
      }
      if (factKind(fact) === 'ShipFact.ShipMoved' && fact.kind === 'Shown') {
        const one = shipMove(fact.fact as unknown as Record<string, unknown>, context);
        out.push(draft('ship', [fact], { ships: { names: [one.ship], move: one } }));
        if (carriedNothing(fact.fact as unknown as { shipId: number; to: string | null }, context)) {
          out.push(draft('losesNothing', []));
        }
        return 1;
      }
      out.push(draft('other', [fact]));
      return 1;
    }
  }
}

// Whether a ship's move destroys a civilian ship that costs nothing (rule 13.6): the journal records only what is lost.
function carriedNothing(moved: { shipId: number; to: string | null }, context: LabelContext): boolean {
  const cargo = moved.to === 'REMOVED' ? context.ship?.(moved.shipId)?.cargo : null;
  return !!cargo && cargo.fuel === 0 && cargo.morale === 0 && cargo.population === 0;
}

// A Cylon ship back in the supply from space and a centurion on the boarding party track right after it: the heavy
// raider that boards Galactica, the only move that does both.
function boardsGalactica(fact: FactProjection, next: FactProjection | undefined): boolean {
  const moved = (one: FactProjection | undefined) =>
    one?.kind === 'Shown' && factKind(one) === 'ShipFact.ShipMoved' ? (one.fact as unknown as { from: string | null; to: string | null }) : null;
  const leaving = moved(fact);
  const boarding = moved(next);
  return leaving?.from === 'GALACTICA_SPACE' && leaving.to === 'CYLON_SUPPLY' && boarding?.from === 'CENTURION_SUPPLY' && boarding.to === 'BOARDING_PARTY';
}

// The modifier of a "GameFact.DieRollCardPlayed" for the interrupt card just resolved, null when the fact is another.
function rollModifier(fact: FactProjection | undefined, cards: Cards): number | null {
  if (!fact || fact.kind !== 'Shown' || factKind(fact) !== 'GameFact.DieRollCardPlayed') {
    return null;
  }
  const played = fact.fact as unknown as { card: string; modifier: number };
  const card = cards.list?.[0] as { type?: string } | undefined;
  return !card || card.type === played.card ? played.modifier : null;
}

// The cards of a move told by several facts: the list where one of them shows it, the colors where one counts them.
function known(...all: Cards[]): Cards {
  const list = all.find((cards) => cards.list !== null)?.list ?? null;
  const colors = all.find((cards) => cards.colors !== null)?.colors ?? null;
  return { ...all[0], list, colors, count: list ? list.length : all[0].count };
}

// The colors of cards drawn from the Skill Card decks, which their decks name; none when one of them is another deck.
function deckColors(drawn: DeckMove[]): Record<string, number> | null {
  if (!drawn.every((one) => SKILL_COLORS.has(one.deck ?? ''))) {
    return null;
  }
  const colors: Record<string, number> = {};
  for (const one of drawn) {
    colors[one.deck!] = (colors[one.deck!] ?? 0) + one.cards.count;
  }
  return colors;
}

function drawnList(drawn: DeckMove[], into: Cards | null): unknown[] | null {
  if (into?.list) {
    return into.list;
  }
  return drawn.every((one) => one.cards.list !== null) ? drawn.flatMap((one) => one.cards.list ?? []) : null;
}

// Drafts of a kind in a row as one: "draws A and B" for two draws, every shuffled deck in one sentence, all the Loyalty
// Cards an executed player reveals.
function combine(drafts: Draft[]): Draft[] {
  const out: Draft[] = [];
  const joins = new Set(['draws', 'discards', 'plays', 'putsIn', 'playsBefore', 'gets', 'loses', 'revealsLoyalty', 'discarded', 'matching', 'notMatching', 'toMatching', 'toNotMatching', 'intoCheck', 'presidentDraws', 'presidentDiscards']);
  for (const one of drafts) {
    const last = out[out.length - 1];
    if (last?.seen && one.seen && last.who === one.who) {
      last.seen = [...last.seen, ...one.seen];
      last.facts.push(...one.facts);
      continue;
    }
    if (last?.ships && one.ships && sameShipMove(last.ships.move, one.ships.move)) {
      last.ships = { ...last.ships, names: [...last.ships.names, ...one.ships.names] };
      last.facts.push(...one.facts);
      continue;
    }
    // a skill check's piles, however its cards were sorted into them
    const pile = (one.verb === 'matching' || one.verb === 'notMatching') && one.cards ? out.find((other) => other.verb === one.verb && other.cards) : undefined;
    if (pile?.cards && one.cards && (pile.cards.list === null) === (one.cards.list === null)) {
      pile.cards = { ...pile.cards, list: pile.cards.list ? [...pile.cards.list, ...(one.cards.list ?? [])] : null, count: pile.cards.count + one.cards.count };
      pile.facts.push(...one.facts);
      continue;
    }
    if (last && one.verb === 'shuffled' && last.verb === 'shuffled') {
      last.decks.push(...one.decks);
      last.facts.push(...one.facts);
      continue;
    }
    const sameDeck = one.verb !== 'intoCheck' || last?.deck === one.deck;
    if (last && joins.has(one.verb) && last.verb === one.verb && last.who === one.who && last.target === one.target && sameDeck && last.cards && one.cards) {
      const bothShown = last.cards.list !== null && one.cards.list !== null;
      const bothHidden = last.cards.list === null && one.cards.list === null;
      if (bothShown || bothHidden) {
        last.cards = {
          ...last.cards,
          list: bothShown ? [...(last.cards.list ?? []), ...(one.cards.list ?? [])] : null,
          count: last.cards.count + one.cards.count,
          colors: mergeColors(last.cards.colors, one.cards.colors),
          deck: last.cards.deck === one.cards.deck ? last.cards.deck : null,
        };
        last.facts.push(...one.facts);
        continue;
      }
    }
    out.push({ ...one, decks: [...one.decks], facts: [...one.facts], seen: one.seen ? [...one.seen] : undefined });
  }
  return out;
}

export function sameShipMove(first: ShipMove, second: ShipMove): boolean {
  return first.one === second.one && partsText(first.tail) === partsText(second.tail);
}

function mergeColors(first: Record<string, number> | null, second: Record<string, number> | null): Record<string, number> | null {
  if (!first && !second) {
    return null;
  }
  const merged: Record<string, number> = { ...(first ?? {}) };
  for (const [color, count] of Object.entries(second ?? {})) {
    merged[color] = (merged[color] ?? 0) + count;
  }
  return merged;
}

function cardsParts(cards: Cards, context: LabelContext): Part[] {
  if (cards.list === null) {
    return hiddenCardsParts(cards.count, cards.deck, cards.pile, cards.colors);
  }
  if (cards.list.length === 0) {
    return [{ text: 'nothing' }];
  }
  // the same card three times or more is counted: "You Are Not a Cylon ×19"
  const counted: { card: unknown; times: number }[] = [];
  for (const card of cards.list) {
    const same = counted.find((entry) => sameCard(entry.card, card));
    if (same) {
      same.times++;
    } else {
      counted.push({ card, times: 1 });
    }
  }
  const items = counted.flatMap(({ card, times }) => {
    const parts = cardParts(card, cards.type, context);
    if (times >= 3) {
      return [[...parts, { text: ` ×${times}` }]];
    }
    return Array.from({ length: times }, () => parts);
  });
  const parts: Part[] = [];
  items.forEach((item, index) => {
    if (index > 0) {
      parts.push({ text: index === items.length - 1 ? ' and ' : ', ' });
    }
    parts.push(...item);
  });
  return parts;
}

function sentence(one: Draft, context: FactContext): Sentence {
  const name = (player: number | null): Part[] => [player !== null ? playerPart(player, context) : { text: 'Someone' }];
  const cards = one.cards ? cardsParts(one.cards, context) : [];
  const many = (one.cards?.count ?? 0) !== 1;
  const words = (...parts: (string | Part[])[]): Part[] => parts.flatMap((part) => (typeof part === 'string' ? [{ text: part }] : part));
  const given = one.cards?.list ?? [];
  const make = (parts: Part[], subject: number | null, moves = false): Sentence => ({ parts, subject, given: moves ? given : [], facts: one.facts });
  switch (one.verb) {
    case 'draws':
      return make(words(name(one.who), ` draws `, cards), one.who);
    case 'gets':
      return make(words(name(one.who), ` gets `, cards), one.who);
    case 'loses':
      return make(words(name(one.who), ` loses `, cards), one.who, true);
    case 'discards':
      return make(words(name(one.who), ` discards `, cards), one.who, true);
    case 'plays':
      return make(words(name(one.who), ` plays `, cards), one.who, true);
    // "Best of the Best" changes no roll, nor does "Evasive Maneuvers" for an unpiloted viper
    case 'playsOnRoll':
      return make(words(name(one.who), ` plays `, cards, one.modifier ? ` for ${signed(one.modifier)}` : ''), one.who, true);
    case 'playsBack':
      return make(words(name(one.who), ` plays `, cards, `, which ${many ? 'go' : 'goes'} back to the hand`), one.who);
    case 'putsIn':
      return make(words(name(one.who), ` puts `, cards, ' into the skill check'), one.who, true);
    case 'playsBefore':
      return make(words(name(one.who), ` plays `, cards, ' before the skill check'), one.who, true);
    case 'gives':
      return make(words(name(one.who), ` gives `, cards, ` to `, name(one.target)), one.who, true);
    case 'reveals':
      return make(words(name(one.who), ` reveals `, cards, `, which ${many ? 'leave' : 'leaves'} the game`), one.who, true);
    case 'revealsLoyalty':
      return make(words(name(one.who), ` reveals `, cards), one.who, true);
    case 'takesBack':
      return make(words(name(one.who), ` takes `, cards, ' back'), one.who);
    case 'sees':
      return make(words(name(one.who), ` looks at `, cards), one.who);
    case 'drawn':
      return make(words(cards, ` ${many ? 'are' : 'is'} drawn from `, deckParts(one.deck)), null);
    case 'discarded':
      return make(words(cards, ` ${many ? 'are' : 'is'} discarded`), null);
    case 'onTop':
      return make(words(cards, ` ${many ? 'go' : 'goes'} on top of `, deckParts(one.deck)), null);
    case 'toBottom':
      return make(words(cards, ` ${many ? 'go' : 'goes'} to the bottom of `, deckParts(one.deck)), null);
    case 'pulled':
      return make(words(cards, ` ${many ? 'are' : 'is'} taken out of `, deckParts(one.deck)), null);
    case 'removedFromGame':
      return make(words(cards, ` ${many ? 'leave' : 'leaves'} the game`), null);
    case 'intoCheck':
      // a hidden card's kind names its deck already
      return make(words(cards, one.deck && one.cards?.list ? words(' from ', deckParts(one.deck)) : [], ` ${many ? 'go' : 'goes'} into the skill check`), null);
    case 'seesShips':
      return make(words(name(one.who), ` looks at `, countedShips(one.seen ?? [], context, true)), one.who);
    case 'drawnAndDiscarded':
      return make(words(cards, ` ${many ? 'are' : 'is'} drawn from `, deckParts(one.deck), ' and discarded'), null);
    case 'ship': {
      const ships = one.ships!;
      return { parts: shipMovesParts(ships.names, ships.move), subject: null, given: [], facts: one.facts, ships };
    }
    case 'losesNothing':
      return { ...make(words('The fleet loses nothing'), null), nothingLost: true };
    case 'leavesCheck':
      return make(words(cards, ` ${many ? 'leave' : 'leaves'} the skill check`), null);
    case 'matching':
      return make(words('Matching: ', cards), null);
    case 'notMatching':
      return make(words('Not matching: ', cards), null);
    case 'toMatching':
      return make(words(cards, ` ${many ? 'move' : 'moves'} to the matching pile`), null);
    case 'toNotMatching':
      return make(words(cards, ` ${many ? 'move' : 'moves'} to the non-matching pile`), null);
    case 'presidentDraws':
      return make(words('The ', [titlePart('PRESIDENT', context)], ' draws ', cards), null);
    case 'presidentGets':
      return make(words('The ', [titlePart('PRESIDENT', context)], ' gets ', cards), null);
    case 'presidentLoses':
      return make(words('The ', [titlePart('PRESIDENT', context)], ' loses ', cards), null);
    case 'presidentDiscards':
      return make(words('The ', [titlePart('PRESIDENT', context)], ' discards ', cards), null);
    case 'crisis':
      return make(words('The Crisis Card is ', cards), null);
    case 'rebuilt':
      return make(capitalizedParts(words(deckParts(one.deck), ' is rebuilt')), null);
    case 'shuffled':
      return make(
        one.decks.length === 1 ? capitalizedParts(words(deckParts(one.decks[0]), ' is shuffled')) : words('The ', joinParts(one.decks.map((deck) => [deckNamePart(deck)])), ' decks are shuffled'),
        null,
      );
    default: {
      const fact = one.facts[0];
      return make(factParts(fact, context), subjectOf(fact, context));
    }
  }
}


// The player a fact is about: the one it names first, by number or by character, or who played the interrupt card or
// the ability it holds.
function subjectOf(fact: FactProjection, context: FactContext): number | null {
  if (fact.kind === 'Hidden') {
    return fact.playerNumber;
  }
  const shown = fact.fact as unknown as Record<string, unknown> | null;
  if (typeof shown?.playerNumber === 'number') {
    return shown.playerNumber;
  }
  const played = (shown?.card ?? shown?.ability) as { playerNumber?: unknown } | null | undefined;
  if (typeof played === 'object' && typeof played?.playerNumber === 'number') {
    return played.playerNumber;
  }
  return typeof shown?.character === 'string' ? (context.playerOf?.(shown.character) ?? null) : null;
}

export function sentenceParts(one: Sentence, actor: number | null, context: LabelContext): Part[] {
  if (actor === null) {
    return one.parts;
  }
  return withoutSubject(one.parts, context.playerName(actor)) ?? one.parts;
}

/** The cards an event names, the ones its player moves: a fact that moves only those says what its line says. */
export function namedCards(details: Record<string, unknown> | null): unknown[] {
  if (!details) {
    return [];
  }
  // a Quorum or a Mutiny Card's record is its card
  const record = recordNamed(String(details.kind));
  const cards: unknown[] = [record?.quorumCard, record?.mutinyCard].filter((card) => card);
  for (const [name, value] of Object.entries(details)) {
    if (name === 'kind') continue;
    for (const element of Array.isArray(value) ? value : [value]) {
      if (element && typeof element === 'object' && 'type' in element && 'value' in element) {
        cards.push(element);
      } else if (typeof element === 'string' && /^[A-Z0-9_]+$/.test(element)) {
        cards.push(element);
      }
    }
  }
  return cards;
}

export function sameCard(first: unknown, second: unknown): boolean {
  if (typeof first === 'string' || typeof second === 'string') {
    return first === second;
  }
  const a = first as { type?: unknown; value?: unknown } | null;
  const b = second as { type?: unknown; value?: unknown } | null;
  return !!a && !!b && a.type === b.type && a.value === b.value;
}

export function repeats(one: Sentence, line: Part[], named: unknown[], actor: number | null, context: LabelContext): boolean {
  const text = partsText(sentenceParts(one, actor, context)).toLowerCase();
  const said = partsText(line).toLowerCase();
  if (text === said || said.startsWith(text)) {
    return true;
  }
  return one.given.length > 0 && one.subject === actor && one.given.every((card) => named.some((other) => sameCard(card, other)));
}

