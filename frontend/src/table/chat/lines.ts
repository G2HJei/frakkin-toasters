// The lines the bots say and understand in the chat (agents/bots.md, "Talk"), which the chat's helper writes for a
// person. Their wording is core's (LineText, the wire schema's `talk`), as the bots read it back.
import { answeredIntoCheck, CARDS_INTO } from '../../input/SkipCheckCards';
import { factKind } from '../../labels/facts';
import { enumValues, schema } from '../../wire/schema';
import type { ChatLine, GameProjection, LogEntry, LoyaltyCard, PlayerProjection, SkillCard, SkillCheckProjection } from '../../wire/types';

export const TALK = schema.talk ?? { templates: {}, brackets: {}, cards: {}, soloCards: [], locations: {}, characters: {}, samples: [] };

/** How many cards of each kind a player puts into the skill check, or means to. */
export interface Pledged {
  high: number;
  mid: number;
  low: number;
}

export type SimpleTemplate =
  | 'SOLO'
  | 'SAVE_CANT_PASS'
  | 'SAVE_COSTS_LITTLE'
  | 'ORDER'
  | 'ORDER_ESCORT'
  | 'ORDER_ATTACK'
  | 'ORDER_PLAY_CARD'
  | 'ORDER_LEAVE_SICKBAY'
  | 'ROLL'
  | 'DENIAL';

export type TalkLine =
  | ({ template: 'PLEDGE' | 'PLAYING' } & Pledged)
  | { template: 'SOLO_WITH' | 'OFFER'; card: string }
  | { template: 'ORDER_USE_LOCATION'; location: string }
  | { template: 'CYLON' | 'HUMAN'; character: string }
  | { template: SimpleTemplate };

export function lineText(line: TalkLine): string {
  return (TALK.templates[line.template] ?? '').replace(/\{\w+}/, () => named(line));
}

function named(line: TalkLine): string {
  switch (line.template) {
    case 'PLEDGE':
    case 'PLAYING':
      return (['high', 'mid', 'low'] as const).flatMap((kind) => (line[kind] > 0 ? [`${line[kind]} ${kind}`] : [])).join(', ');
    case 'SOLO_WITH':
    case 'OFFER':
      return TALK.cards[line.card] ?? '';
    case 'ORDER_USE_LOCATION':
      return TALK.locations[line.location] ?? '';
    case 'CYLON':
    case 'HUMAN':
      return TALK.characters[line.character] ?? '';
    default:
      return '';
  }
}

/**
 * What the cards he picked for the skill check come to.
 *
 * @param check he promises only the cards that count for it; null for all he picked
 */
export function pledgeOf(cards: SkillCard[], check: SkillCheckProjection | null): Pledged {
  const type = schema.types.SkillCardType;
  const colors = type?.kind === 'enum' ? (type.colors ?? {}) : {};
  const pledged: Pledged = { high: 0, mid: 0, low: 0 };
  for (const card of cards) {
    if (!check || (check.colors ?? []).some((color) => color === colors[card.type ?? ''])) {
      pledged[card.value >= TALK.brackets.HIGH ? 'high' : card.value >= TALK.brackets.MID ? 'mid' : 'low']++;
    }
  }
  return pledged;
}

export type LineKind = 'PLEDGE' | 'PLAYING' | 'SOLO' | 'OFFER' | 'SAVE' | 'ORDER' | 'ROLL' | 'CLAIM' | 'DENIAL';

export const LINE_KINDS: LineKind[] = ['PLEDGE', 'PLAYING', 'SOLO', 'OFFER', 'SAVE', 'ORDER', 'ROLL', 'CLAIM', 'DENIAL'];

export interface Moment {
  // the lines that fit now, the most likely one first
  fits: LineKind[];
  // a card somebody asked for, which he holds
  asked: string | null;
  // whose Loyalty Card he saw last
  seen: { character: string; cylon: boolean } | null;
}

/**
 * What a player may want to say now. A line about a skill check fits from its Crisis Card on until his cards are in, as
 * the bots hear it from there on, and he names the cards he plays once he is asked for them; one for an "Executive Order"
 * fits while another player moves and acts.
 */
export function momentOf(game: GameProjection, me: PlayerProjection, log: LogEntry[], messages: ChatLine[]): Moment {
  const start = startOf(log);
  const others = messages.filter((line) => said(line) && line.playerNumber !== me.number);
  const own = messages.filter((line) => said(line) && line.playerNumber === me.number);
  const card = askedCard(messages.filter((line) => said(line) && isAfter(line, start.talk)), me);
  const check = game.skillCheck;
  const step = game.turn?.step;
  const fits: LineKind[] = [];

  const accusation = me.character ? lineText({ template: 'CYLON', character: me.character }) : null;
  const accused = others.findLast((line) => line.text === accusation && isAfter(line, start.turn));
  if (accused && !own.some((line) => line.id > accused.id && line.text === lineText({ template: 'DENIAL' }))) {
    fits.push('DENIAL');
  }
  const seen = lastSeen(game, me);
  if (seen && sawOne(log.slice(start.turn), me.number) && !own.some((line) => isClaim(line, seen.character))) {
    fits.push('CLAIM');
  }
  if (check ? takesCards(check) && !answeredIntoCheck(log).has(me.number) : step === 'CRISIS' && start.checkComes) {
    if (game.input?.kind === 'Decide' && game.input.action === CARDS_INTO) {
      fits.push('PLAYING', 'SOLO', 'SAVE');
    } else if (check !== null && answeredIntoCheck(log).size > 0) {
      fits.push('PLEDGE', 'SOLO', 'SAVE');
    } else {
      fits.push(...(card ? (['OFFER'] as const) : []), 'SOLO', 'SAVE', 'PLEDGE');
    }
  } else if (step === 'MOVEMENT' || step === 'ACTION') {
    fits.push(...(card ? (['OFFER'] as const) : []), game.turn?.actingPlayer === me.number ? 'ROLL' : 'ORDER');
  }
  return { fits, asked: card, seen };
}

// Where in the log the turn began, and the talk about the skill check that is on or comes next; and whether a Crisis Card
// was drawn whose check is still to come.
function startOf(log: LogEntry[]): { turn: number; talk: number; checkComes: boolean } {
  let talk: number | null = null;
  let checkComes: boolean | null = null;
  for (let at = log.length - 1; at >= 0; at--) {
    const entry = log[at];
    for (const fact of entry.kind === 'ScopeLog' ? [...(entry.facts ?? [])].reverse() : []) {
      switch (factKind(fact)) {
        case 'SkillCheckFact.SkillCheckEnded':
          talk ??= at + 1;
          checkComes ??= false;
          break;
        case 'GameFact.CrisisCardPlayed':
          checkComes ??= hasCheck(fact.fact as { card?: string | null } | null);
          break;
        case 'GameFact.TurnStarted':
          return { turn: at, talk: talk ?? at, checkComes: checkComes ?? false };
      }
    }
  }
  return { turn: 0, talk: talk ?? 0, checkComes: checkComes ?? false };
}

function hasCheck(fact: { card?: string | null } | null): boolean {
  return !!fact?.card && enumValues('SkillCheckType').includes(fact.card);
}

// The cards that go into it aren't known yet.
function takesCards(check: SkillCheckProjection): boolean {
  return check.result === null && check.strength === null;
}

// The last card another player asked for and nobody has offered since, where the player holds it.
function askedCard(messages: ChatLine[], me: PlayerProjection): string | null {
  const held = new Set((me.skillCards?.cards ?? []).map((card) => card.type as string));
  const asks = new Map(TALK.soloCards.map((card) => [lineText({ template: 'SOLO_WITH', card }), card]));
  asks.set(lineText({ template: 'ROLL' }), 'STRATEGIC_PLANNING');
  const at = messages.findLastIndex((line) => line.playerNumber !== me.number && asks.has(line.text ?? ''));
  const card = at < 0 ? null : (asks.get(messages[at].text ?? '') ?? null);
  const offered = card !== null && messages.slice(at + 1).some((line) => line.text === lineText({ template: 'OFFER', card }));
  return card !== null && held.has(card) && !offered ? card : null;
}

function lastSeen(game: GameProjection, me: PlayerProjection): Moment['seen'] {
  const looks = (me.seenLoyaltyCards ?? []).flatMap(({ ownerPlayerNumber, card }) => {
    const owner = (game.players ?? []).find((player) => player.number === ownerPlayerNumber);
    return owner?.character && !owner.revealedCylon && card ? [{ character: owner.character, cylon: isCylonCard(card) }] : [];
  });
  return looks.at(-1) ?? null;
}

function sawOne(log: LogEntry[], player: number): boolean {
  return log.some(
    (entry) =>
      entry.kind === 'ScopeLog' &&
      (entry.facts ?? []).some((fact) => factKind(fact) === 'PlayerFact.LoyaltyCardSeen' && (fact.fact as { playerNumber?: number } | null)?.playerNumber === player),
  );
}

function isClaim(line: ChatLine, character: string): boolean {
  return line.text === lineText({ template: 'CYLON', character }) || line.text === lineText({ template: 'HUMAN', character });
}

function isCylonCard(card: LoyaltyCard): boolean {
  return card.startsWith('CYLON_');
}

function said(line: ChatLine): boolean {
  return line.playerNumber !== null && line.seatChange === null && !line.admin;
}

// a line that lost its place to an undo counts no more, as for the bots
function isAfter(line: ChatLine, entries: number): boolean {
  return line.after !== null && line.after >= entries;
}
