// The lines the bots say and understand in the chat (agents/bots.md, "Talk"), which the chat's helper writes for a
// person. Their wording is core's (LineText, the wire schema's `talk`), as the bots read it back.
import { answeredIntoCheck, CARDS_INTO } from '../../input/SkipCheckCards';
import { factKind } from '../../labels/facts';
import { characterType, enumValues, isCylonCard, schema } from '../../wire/schema';
import type { ChatLine, GameProjection, LogEntry, PlayerProjection, SkillCard, SkillCheckProjection } from '../../wire/types';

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
  | 'CAN_PASS'
  | 'ORDER'
  | 'ORDER_ESCORT'
  | 'ORDER_ATTACK'
  | 'ORDER_PLAY_CARD'
  | 'ORDER_LEAVE_SICKBAY'
  | 'ORDER_LEAVE_MEDICAL_CENTER'
  | 'ROLL'
  | 'DENIAL'
  | 'ASK_ADD'
  | 'ASK_SAVE'
  | 'ASK_SUSPECT'
  | 'SUSPECT_NOBODY'
  | 'WONT_ADD'
  | 'WONT_GIVE_ORDER';

export type TalkLine =
  | ({ template: 'PLEDGE' | 'PLAYING' } & Pledged)
  | { template: 'SOLO_WITH' | 'OFFER' | 'ASK_PLAY' | 'WONT_PLAY'; card: string }
  | { template: 'ORDER_USE_LOCATION'; location: string }
  | { template: 'CYLON' | 'HUMAN' | 'SUSPECT' | 'GIVE_ORDER' | 'ASK_ADD_TO' | 'ASK_SAVE_TO' | 'ASK_SUSPECT_TO'; character: string }
  | { template: 'ASK_PLAY_TO'; character: string; card: string }
  | { template: SimpleTemplate };

export function lineText(line: TalkLine): string {
  return (TALK.templates[line.template] ?? '').replace(/\{(\w+)}/g, (_, name: string) => {
    if (name === 'card' && 'card' in line) {
      return TALK.cards[line.card] ?? '';
    }
    if (name === 'location' && 'location' in line) {
      return TALK.locations[line.location] ?? '';
    }
    if (name === 'character' && 'character' in line) {
      return TALK.characters[line.character] ?? '';
    }
    return 'high' in line ? countsText(line) : '';
  });
}

const KINDS = ['high', 'mid', 'low'] as const;

/** "1 high, 2 low", empty for no card. */
export function countsText(counts: Pledged): string {
  return KINDS.flatMap((kind) => (counts[kind] > 0 ? [`${counts[kind]} ${kind}`] : [])).join(', ');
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

export interface Moment {
  // the lines that fit now, the most likely one first
  fits: LineKind[];
  // the cards somebody may play now for another player: those before a skill check, or "Strategic Planning" on a roll
  playable: string[];
  // one of them somebody asked for, which he holds
  asked: string | null;
  // whose Loyalty Card he saw last
  seen: { character: string; cylon: boolean } | null;
}

/**
 * What a player may want to say now. A line about a skill check fits from its Crisis Card on until his cards are in, as
 * the bots hear it from there on, and he names the cards he plays once he is asked for them; a card before the check fits
 * until those are revealed. An "Executive Order" he can ask for at any time: too late for the current player, the bots take
 * it as asked of the next one.
 */
export function momentOf(game: GameProjection, me: PlayerProjection, log: LogEntry[], messages: ChatLine[]): Moment {
  const start = startOf(log);
  const others = messages.filter((line) => said(line) && line.playerNumber !== me.number);
  const own = messages.filter((line) => said(line) && line.playerNumber === me.number);
  const check = game.skillCheck;
  const step = game.turn?.step;
  const fits: LineKind[] = [];
  const checkOn = check ? takesCards(check) && !answeredIntoCheck(log).has(me.number) : step === 'CRISIS' && start.checkComes;
  const asksCards = game.input?.kind === 'Decide' && game.input.action === CARDS_INTO;
  const beforeCheck = checkOn && !asksCards && !check?.playedBeforeRevealed && (check === null || answeredIntoCheck(log).size === 0);
  const acts = !check && (step === 'MOVEMENT' || step === 'ACTION');
  const playable = beforeCheck ? TALK.soloCards : acts ? ['STRATEGIC_PLANNING'] : [];
  const asked = askedCard(messages.filter((line) => said(line) && isAfter(line, start.talk)), me, playable);

  const accusation = me.character ? lineText({ template: 'CYLON', character: me.character }) : null;
  const accused = others.findLast((line) => line.text === accusation && isAfter(line, start.turn));
  if (accused && !own.some((line) => line.id > accused.id && line.text === lineText({ template: 'DENIAL' }))) {
    fits.push('DENIAL');
  }
  const seen = lastSeen(game, me);
  if (seen && sawOne(log.slice(start.turn), me.number) && !own.some((line) => isClaim(line, seen.character))) {
    fits.push('CLAIM');
  }
  if (asked) {
    fits.push('OFFER');
  }
  if (checkOn) {
    if (asksCards) {
      fits.push('PLAYING', 'SOLO', 'SAVE');
    } else if (beforeCheck) {
      fits.push('SOLO', 'SAVE', 'PLEDGE');
      if (!asked && playable.some((card) => holds(me, card))) {
        fits.push('OFFER');
      }
    } else {
      fits.push('PLEDGE', 'SOLO', 'SAVE');
    }
  } else if (acts) {
    if (game.turn?.actingPlayer === me.number) {
      fits.push('ROLL');
    }
  }
  fits.push('ORDER');
  return { fits, playable, asked, seen };
}

export function holds(me: PlayerProjection, type: string): boolean {
  return (me.skillCards?.cards ?? []).some((card) => card.type === type);
}

/** Who talks at the table, and may be a hidden Cylon: no revealed one, no eliminated player and no Cylon Leader. */
export function speaks(player: PlayerProjection): boolean {
  return player.character !== null && !player.revealedCylon && !player.eliminated && characterType(player.character) !== 'CYLON_LEADER';
}

/** The characters of the others who speak, whom he may accuse, clear or suspect. */
export function othersOf(game: GameProjection, me: PlayerProjection): string[] {
  return (game.players ?? []).filter((player) => player.number !== me.number && speaks(player)).map((player) => player.character as string);
}

const PROMISES: (SimpleTemplate | 'ORDER_USE_LOCATION')[] = ['ORDER', 'ORDER_ESCORT', 'ORDER_ATTACK', 'ORDER_PLAY_CARD', 'ORDER_USE_LOCATION'];

/** The promise to leave "Sickbay" or the "Medical Center", null for whoever is in neither. */
export function leavesInjured(me: PlayerProjection): SimpleTemplate | null {
  return me.location === 'SICKBAY' ? 'ORDER_LEAVE_SICKBAY' : me.location === 'MEDICAL_CENTER' ? 'ORDER_LEAVE_MEDICAL_CENTER' : null;
}

/** What he can promise for an "Executive Order", the first without a promise. */
export function promisesOf(me: PlayerProjection): (SimpleTemplate | 'ORDER_USE_LOCATION')[] {
  const leaves = leavesInjured(me);
  return leaves ? [...PROMISES, leaves] : PROMISES;
}

/** The locations a promise may name, of the boards of this game. */
export function locationsOf(game: GameProjection): string[] {
  return [
    ...(game.galactica?.locations ?? []),
    ...(game.pegasus?.locations ?? []),
    ...(game.demetrius ?? []),
    ...(game.rebelBasestar?.locations ?? []),
    ...(game.newCaprica?.locations ?? []),
  ].flatMap(({ location }) => (location && TALK.locations[location] ? [location as string] : []));
}

// Where in the log the turn began, and the talk about the skill check that is on or comes next; and whether a Crisis Card
// was drawn whose check is still to come.
export function startOf(log: LogEntry[]): { turn: number; talk: number; checkComes: boolean } {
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
export function takesCards(check: SkillCheckProjection): boolean {
  return check.result === null && check.strength === null;
}

const CARDS_ASKED = new Map([
  ...TALK.soloCards.flatMap((card) => (['SOLO_WITH', 'ASK_PLAY'] as const).map((template) => [lineText({ template, card }), card] as const)),
  [lineText({ template: 'ROLL' }), 'STRATEGIC_PLANNING'] as const,
]);

/** The card a line asks everyone for, null for one that asks for none. */
export function cardAskedBy(text: string): string | null {
  return CARDS_ASKED.get(text) ?? null;
}

// The last of the cards another player asked for and nobody has offered since, where the player holds it.
function askedCard(messages: ChatLine[], me: PlayerProjection, cards: string[]): string | null {
  const at = messages.findLastIndex((line) => line.playerNumber !== me.number && cards.includes(cardAskedBy(line.text ?? '') ?? ''));
  const card = at < 0 ? null : cardAskedBy(messages[at].text ?? '');
  const offered = card !== null && messages.slice(at + 1).some((line) => line.text === lineText({ template: 'OFFER', card }));
  return card !== null && holds(me, card) && !offered ? card : null;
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

export function said(line: ChatLine): boolean {
  return line.playerNumber !== null && line.seatChange === null && !line.admin;
}

// a line that lost its place to an undo counts no more, as for the bots
export function isAfter(line: ChatLine, entries: number): boolean {
  return line.after !== null && line.after >= entries;
}
