// What the chat's message box completes to: the line that fits now and that he most likely began to type
// (agents/frontend-table.md, "The type-ahead").
import type { SkillCard } from '../../wire/types';
import { countsText, holds, lineText, locationsOf, othersOf, pledgeOf, promisesOf, TALK, type LineKind, type Moment, type Pledged, type TalkLine } from './lines';
import { questionsNow, type Question } from './replies';
import type { Speaker } from './tableTalk';

export interface Typing extends Speaker {
  moment: Moment;
  // the characters of the bots he can ask
  bots: string[];
  // the cards he picked for the skill check
  picked: SkillCard[];
}

/** The line the draft is the beginning, some words or the short form of, e.g. "hi 1"; null for anything else. */
export function completionOf(draft: string, typing: Typing): string | null {
  const typed = wordsOf(draft);
  const asks = draft.includes('?');
  const counted = asks ? null : countsLine(typed, typing.moment.fits);
  if (counted) {
    return isSame(typed, counted) ? null : counted;
  }
  if (typed.join('').length < LEAST) {
    return null;
  }
  let best: { text: string; score: number } | null = null;
  for (const line of linesNow(typing)) {
    const text = lineText(line);
    if (isSame(typed, text)) {
      return null;
    }
    // to the bots a statement with a question mark says nothing
    const score = asks && !text.endsWith('?') ? 0 : scoreOf(typed, text);
    if (score > (best?.score ?? 0)) {
      best = { text, score };
    }
  }
  return best?.text ?? null;
}

/**
 * Every line that fits now, spelled out with all it can name, the likelier one first. An accusation, a suspicion and a
 * denial fit at any time: what he learned of a player stays worth saying.
 */
export function linesNow({ game, me, moment, bots, picked }: Typing): TalkLine[] {
  const others = othersOf(game, me);
  const linesOf = (kind: LineKind): TalkLine[] => {
    switch (kind) {
      case 'PLEDGE':
      case 'PLAYING': {
        const counts = pledgeOf(picked, kind === 'PLEDGE' ? game.skillCheck : null);
        return countsText(counts) === '' ? [] : [{ template: kind, ...counts }];
      }
      case 'SOLO':
        return [{ template: 'SOLO' }, ...soloCards(moment).map((card) => ({ template: 'SOLO_WITH', card }) as const)];
      case 'OFFER':
        return moment.playable.filter((card) => holds(me, card)).map((card) => ({ template: 'OFFER', card }));
      case 'SAVE':
        return [{ template: 'SAVE_CANT_PASS' }, { template: 'SAVE_COSTS_LITTLE' }, { template: 'CAN_PASS' }];
      case 'ORDER':
        return promisesOf(me).flatMap((template): TalkLine[] =>
          template === 'ORDER_USE_LOCATION' ? locationsOf(game).map((location) => ({ template, location })) : [{ template }],
        );
      case 'ROLL':
        return [{ template: 'ROLL' }];
      case 'CLAIM':
      case 'DENIAL':
        return [];
    }
  };
  const { actingPlayer, currentPlayer } = game.turn ?? {};
  const mayOrder = moment.fits.includes('ROLL') && actingPlayer === currentPlayer && holds(me, 'EXECUTIVE_ORDER');
  const claims = others.flatMap((character): TalkLine[] => {
    const both: TalkLine[] = [{ template: 'CYLON', character }, { template: 'HUMAN', character }];
    return moment.seen?.character === character && !moment.seen.cylon ? both.reverse() : both;
  });
  return [
    ...moment.fits.flatMap(linesOf),
    ...(moment.fits.includes('SAVE') ? [{ template: 'WONT_ADD' } as const] : []),
    ...(moment.asked ? [{ template: 'WONT_PLAY', card: moment.asked } as const] : []),
    ...(mayOrder ? [...others.map((character) => ({ template: 'GIVE_ORDER', character }) as const), { template: 'WONT_GIVE_ORDER' } as const] : []),
    ...(bots.length > 0 ? questionsNow(game).flatMap((question) => [null, ...bots].flatMap((bot) => questionLines(question, bot))) : []),
    ...claims,
    ...others.map((character) => ({ template: 'SUSPECT', character }) as const),
    { template: 'SUSPECT_NOBODY' },
    { template: 'DENIAL' },
  ];
}

/** The cards he may make his solo pass depend on: none once those before the skill check are revealed. */
export function soloCards({ playable }: Moment): string[] {
  return TALK.soloCards.filter((card) => playable.includes(card));
}

function questionLines(question: Question, bot: string | null): TalkLine[] {
  return question === 'PLAY' ? TALK.soloCards.map((card) => questionLine(question, bot, card)) : [questionLine(question, bot, '')];
}

/** @param character the bot it names, null for everyone */
export function questionLine(question: Question, character: string | null, card: string): TalkLine {
  if (question === 'PLAY') {
    return character === null ? { template: 'ASK_PLAY', card } : { template: 'ASK_PLAY_TO', character, card };
  }
  return character === null ? { template: `ASK_${question}` } : { template: `ASK_${question}_TO`, character };
}

// fewer letters begin too many other words
const LEAST = 3;

// "I'll add 1high" is ill, add, 1, high; an "XO" is an Executive Order
function wordsOf(text: string): string[] {
  const words = text.toLowerCase().replace(/['’‘`´]/g, '').match(/\p{L}+|\d+/gu) ?? [];
  return words.flatMap((word) => (word === 'xo' ? ['executive', 'order'] : [word]));
}

function isSame(typed: string[], text: string): boolean {
  return typed.join(' ') === wordsOf(text).join(' ');
}

// the words that tell no line from another: one of them alone completes to nothing
const COMMON = new Set('i ill im a an is the of our we can you your this to if on my me give lets do who should play playing'.split(' '));
const ANYBODY = ['anyone', 'anybody', 'someone', 'somebody'];

/**
 * How much of the line he typed, 0 where a word of his isn't in it: it says something else then. His words stand in the
 * line's order, as "can we pass" asks what "we can pass" states. What follows a colon counts for nothing until he
 * types it, and the beginning of a line goes before words from its middle.
 */
function scoreOf(typed: string[], text: string): number {
  const words = wordsOf(text);
  let at = -1;
  let letters = 0;
  for (const word of typed) {
    at = words.findIndex((other, position) => position > at && begins(word, other));
    if (at < 0) {
      return 0;
    }
    letters += COMMON.has(words[at]) || word.length < LEAST ? 0 : word.length;
  }
  const share = letters / lettersOf(wordsOf(text.split(':')[0]).filter((word) => !COMMON.has(word)));
  return words.join(' ').startsWith(typed.join(' ')) ? 2 + share : share;
}

function lettersOf(words: string[]): number {
  return words.reduce((sum, word) => sum + word.length, 0);
}

function begins(typed: string, word: string): boolean {
  if (ANYBODY.includes(word) && ANYBODY.some((other) => other.startsWith(typed))) {
    return true;
  }
  return word.startsWith(typed) || (typed.length >= 5 && [-1, 0, 1].some((more) => oneSlip(typed, word.slice(0, typed.length + more))));
}

// a letter wrong, missing, too many, or swapped with the next
function oneSlip(typed: string, word: string): boolean {
  const most = Math.min(typed.length, word.length);
  let start = 0;
  while (start < most && typed[start] === word[start]) {
    start++;
  }
  let end = 0;
  while (end < most - start && typed.at(-1 - end) === word.at(-1 - end)) {
    end++;
  }
  const [one, other] = [typed.slice(start, typed.length - end), word.slice(start, word.length - end)];
  return Math.max(one.length, other.length) <= 1 || (one.length === 2 && one === `${other[1]}${other[0]}`);
}

const KINDS = ['high', 'mid', 'low'] as const;
const KIND_WORDS: Record<(typeof KINDS)[number], string[]> = { high: ['highs'], mid: ['mids', 'medium'], low: ['lows'] };
const PUTS_IN = ['add', 'adding', 'play', 'playing', 'put', 'putting'];
const AROUND_COUNTS = new Set([...PUTS_IN, 'i', 'ill', 'im', 'will', 'can', 'a', 'and', 'in', 'card', 'cards']);
// more than a hand holds
const MOST = 10;

/** The cards he counts, in either order and as short as he likes: "hi 1", "1h 2m", "I'll play 2 low". */
function countsLine(typed: string[], fits: LineKind[]): string | null {
  const template = fits.find((kind) => kind === 'PLEDGE' || kind === 'PLAYING');
  const counts = template ? countsIn(typed) : null;
  return template && counts ? lineText({ template, ...counts }) : null;
}

function countsIn(typed: string[]): Pledged | null {
  const words = typed.filter((word) => !AROUND_COUNTS.has(word));
  const named = words.filter((word) => !isNumber(word));
  const numbers = words.length - named.length;
  // "hi" alone greets, and a number alone may count anything
  if (named.some((word) => kindOf(word) === null) || (numbers === 0 && !named.some((word) => word.length >= LEAST)) || (named.length === 0 && !typed.some((word) => PUTS_IN.includes(word)))) {
    return null;
  }
  const counts: Pledged = { high: 0, mid: 0, low: 0 };
  let number: number | null = null;
  // read so that a number comes before its kind
  for (const word of [...(isNumber(words[0]) ? words : words.reverse()), null]) {
    if (word !== null && isNumber(word)) {
      if (number !== null) {
        return null;
      }
      number = Number(word);
      continue;
    }
    if (word === null && number === null) {
      break;
    }
    // a number without a kind yet counts the next one
    const kind = word === null ? KINDS.find((one) => counts[one] === 0) : kindOf(word);
    const count: number = number ?? 1;
    if (!kind || counts[kind] > 0 || count < 1 || count > MOST) {
      return null;
    }
    counts[kind] = count;
    number = null;
  }
  return counts;
}

function isNumber(word: string): boolean {
  return /^\d+$/.test(word);
}

function kindOf(word: string): (typeof KINDS)[number] | null {
  return KINDS.find((kind) => KIND_WORDS[kind].some((form) => form.startsWith(word))) ?? null;
}
