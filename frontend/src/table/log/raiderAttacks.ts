// The raiders' attacks of the log, each told in one line with its roll once it has played out, and the ones alike in a
// row together; the line opens the lines it stands for. The story keeps those as they are (`story.ts`), and so does the
// playback: the log folds what it shows, each time anew. An attack waits until a line after it shows, so nothing folds
// while more of it may come. Whether a player was asked for a card in between is hidden from the others, so a fold goes
// by the lines alone.
import { mergedArt } from '../../art/refs';
import { isDestroyed, LOSS_CAUSES, partsText, playerLabel, playerPart, shipMovesParts, type LabelContext, type Part } from '../../labels/describe';
import { factKind } from '../../labels/facts';
import {
  attacksInRowParts,
  clauseParts,
  clausesParts,
  destroysParts,
  outcomeWord,
  rollStepsParts,
  taggedParts,
  verdictParts,
  type RollStep,
} from '../../labels/raiderAttacks';
import type { LogEntry, ScopeLog } from '../../wire/types';
import { comesOf, eventOf, type Scopes } from './joins';
import type { LogLine, TurnStory } from './story';

interface Attack {
  // how many lines tell it
  count: number;
  words: Part[];
  // an attack that nothing but its die decided, which the ones alike beside it join
  alone: Alone | null;
}

interface Alone {
  words: Part[];
  face: number;
  outcome: Part[] | null;
  // the die and what it does, which ends the row; null for a miss
  hit: Part[] | null;
}

/** The scopes of the log, those without a line too, by which a line knows what it comes of. */
export function scopesOf(log: LogEntry[]): Scopes {
  return new Map(log.flatMap((entry) => (entry.kind === 'ScopeLog' ? [[entry.scopeId, entry] as const] : [])));
}

/** The keys of the lines a line tells: those it folds, or its own. */
export function keysOf(line: LogLine): string[] {
  return line.folded ? line.folded.map((one) => one.key) : [line.key];
}

/**
 * The turns with the raiders' attacks that played out folded, but for those of a skill check, which its own group folds.
 *
 * @param waiting the lines that have yet to play out: those still to come, and the last one that shows
 */
export function foldAttacks(turns: TurnStory[], waiting: ReadonlySet<string>, scopes: Scopes, context: LabelContext): TurnStory[] {
  return turns.map((turn) => ({ ...turn, steps: turn.steps.map((step) => ({ ...step, lines: foldLines(step.lines, waiting, scopes, context) })) }));
}

function foldLines(lines: LogLine[], waiting: ReadonlySet<string>, scopes: Scopes, context: LabelContext): LogLine[] {
  const out: LogLine[] = [];
  for (let at = 0; at < lines.length; ) {
    const attacks = attacksInRow(lines, at, waiting, scopes, context);
    const count = attacks.reduce((sum, attack) => sum + attack.count, 0);
    out.push(count > 0 ? foldedLine(lines.slice(at, at + count), rowParts(attacks, context)) : lines[at]);
    at += Math.max(count, 1);
  }
  return out;
}

// The attacks from a line on that go in one line: those alike, up to the first that does more than miss, or one alone.
function attacksInRow(lines: LogLine[], from: number, waiting: ReadonlySet<string>, scopes: Scopes, context: LabelContext): Attack[] {
  const attacks: Attack[] = [];
  for (let at = from; at < lines.length; ) {
    const attack = attackAt(lines, at, scopes, context);
    if (!attack || lines.slice(at, at + attack.count).some((line) => waiting.has(line.key)) || (attacks.length > 0 && !alike(attacks[0], attack))) {
      break;
    }
    attacks.push(attack);
    at += attack.count;
    if (attack.alone?.hit !== null) {
      break;
    }
  }
  return attacks;
}

function alike({ alone: first }: Attack, { alone: other }: Attack): boolean {
  return first !== null && other !== null && partsText(first.words) === partsText(other.words);
}

function rowParts(attacks: Attack[], context: LabelContext): Part[] {
  const alone = attacks.flatMap((attack) => attack.alone ?? []);
  if (attacks.length < 2) {
    return attacks[0].words;
  }
  const misses = alone.filter((one) => one.hit === null);
  return [...alone[0].words, { text: ': ' }, ...attacksInRowParts(misses.map((one) => one.face), alone[alone.length - 1].hit, outcomeWord(misses[0].outcome).tone, context)];
}

function foldedLine(lines: LogLine[], words: Part[]): LogLine {
  const [first] = lines;
  const shown = new Set(words.flatMap((part) => [part.art?.key, part.icon?.key]));
  return {
    key: first.key,
    entry: first.entry,
    actor: first.actor,
    character: first.character,
    cylon: first.cylon,
    words,
    source: null,
    told: lines.flatMap((line) => line.told),
    art: mergedArt(lines.map((line) => line.art)).filter((ref) => !shown.has(ref.key)),
    automatic: false,
    folded: lines,
  };
}

// What a raider's hit does at once. What only follows it (Pegasus destroyed, the end of the game) is a line of its own.
const RESULTS = new Set(['AttackViperResultEvent', 'DamageGalacticaEvent', 'DamagePegasusEvent']);

// The attack that a line begins, with its roll and what it did; null where the line is another, or no die shows yet.
function attackAt(lines: LogLine[], at: number, scopes: Scopes, context: LabelContext): Attack | null {
  const cause = lines[at];
  if (!cause.attack || cause.check || cause.entry.kind !== 'ScopeLog') {
    return null;
  }
  const own = linesWhile(lines, at + 1, (line) => comesOf(line, (scope) => scope === scopes.get((cause.entry as ScopeLog).scopeId), scopes));
  const series = rollSeries(own, cause.actor, context);
  // a card on a die thrown again is told by its lines
  if (!series || series.steps[0].face === null) {
    return null;
  }
  const results = linesWhile(own, series.count, (line) => RESULTS.has(eventOf(line)));
  const count = 1 + series.count + results.length;
  const { steps } = series;
  const last = steps[steps.length - 1];
  const attack = [...cause.words, ...rollStepsParts(steps, context)];
  const { does, outcome, clauses } = effectOf(last, [...series.rest, ...results], cause, context);
  if (!does) {
    const said = clausesParts([...(outcome ? [outcome] : []), ...clauses]);
    const separator = last.cards.length > 0 ? ': ' : outcome ? ', ' : ', and ';
    return { count, words: said.length > 0 ? [...attack, { text: separator }, ...said] : attack, alone: null };
  }
  const did = clausesParts([does, ...clauses]);
  const missed = outcomeWord(last.outcome).word === 'miss' && clauses.length === 0;
  const hit = missed ? null : [...rollStepsParts(steps, context).slice(1), { text: ' ' }, ...did];
  const alone = cause.actor === null && steps.length === 1 && last.before.length === 0;
  return { count, words: [...attack, { text: ' ' }, ...did], alone: alone ? { words: cause.attack, face: last.result, outcome: last.outcome, hit } : null };
}

// The lines from one on, as long as they fit.
function linesWhile(lines: LogLine[], from: number, fits: (line: LogLine) => boolean): LogLine[] {
  const rest = lines.slice(from);
  const end = rest.findIndex((line) => !fits(line));
  return end < 0 ? rest : rest.slice(0, end);
}

const PLAYED_ON_ROLL = new Set(['CloseInterruptWindowEvent', 'TiebreakInterruptCardsEvent']);

interface Series {
  steps: RollStep[];
  // what was played after the last die
  rest: LogLine[];
  count: number;
}

// The dice of an attack and the cards played on them, by the lines after it; null where none shows.
function rollSeries(own: LogLine[], subject: number | null, context: LabelContext): Series | null {
  const lines = linesWhile(own, 0, (line) => line.roll !== undefined || (PLAYED_ON_ROLL.has(eventOf(line)) && line.actor !== null));
  const steps: RollStep[] = [];
  let pending: LogLine[] = [];
  for (const line of lines) {
    if (!line.roll) {
      pending.push(line);
      continue;
    }
    const cards = pending.flatMap((one) => {
      const card = resultCard(one);
      return card ? [{ card, by: nameOf(one, context) }] : [];
    });
    const others = pending.filter((one) => !resultCard(one));
    const before = clausesOf(others, steps.length === 0 ? subject : null, '', context);
    if (before.length > 0 && line.roll.modified && steps.length > 0) {
      // a card on the die before the one rolled again: the lines tell it
      return null;
    }
    steps.push({ before, face: line.roll.modified ? null : line.roll.face, result: line.roll.result, cards, outcome: line.roll.outcome });
    pending = [];
  }
  return steps.length > 0 ? { steps, rest: pending, count: lines.length } : null;
}

// The card of a line that changes the roll's result; one that has it rolled again changes nothing by itself.
function resultCard(line: LogLine): Part | null {
  const changes = line.told.some((fact) => {
    const played = fact.kind === 'Shown' && factKind(fact) === 'GameFact.DieRollCardPlayed' ? (fact.fact as unknown as { card: string; modifier: number }) : null;
    return played !== null && played.modifier !== 0 && played.card !== 'EVASIVE_MANOEUVRES';
  });
  return changes ? (line.words.find((part) => part.skillCard) ?? null) : null;
}

/** The player a line is about, by the character he played then. */
function nameOf(line: LogLine, context: LabelContext): Part {
  const player = line.actor!;
  return playerPart(player, { ...context, playerName: () => playerLabel(player, line.character), characterOf: () => line.character, revealedCylon: () => line.cylon === true });
}

// Lines as the clauses of a sentence that begins with a player, who isn't named again right after it. `said` is what the
// sentence says before them: a clause's tag that it names is left out.
function clausesOf(lines: LogLine[], subject: number | null, said: string, context: LabelContext): Part[][] {
  let before = subject;
  return lines.map((line) => {
    const named = line.actor !== null && line.actor !== before;
    // "has Pegasus take the damage: the Engine Room is hit": what comes next would be the room's
    before = partsText(line.words).includes(': ') ? null : line.actor;
    const tag = line.source && line.source.text !== LOSS_CAUSES.damage && !said.includes(line.source.text) ? line.source : null;
    return taggedParts(line.actor === null ? clauseParts(line.words) : named ? [nameOf(line, context), { text: ' ' }, ...line.words] : line.words, tag);
  });
}

interface Effect {
  // what the die does, in the words that go right after it: "misses", "destroys it"
  does?: Part[];
  outcome?: Part[] | null;
  clauses: Part[][];
}

// What a roll came to, without the lines that say again what its outcome says. A die that no card changed does it itself.
function effectOf(last: RollStep, lines: LogLine[], cause: LogLine, context: LabelContext): Effect {
  const { word, tone } = outcomeWord(last.outcome);
  const results = lines.map((line) => withoutSaidPlace(line, cause));
  const clauses = (without?: LogLine) => clausesOf(results.filter((line) => line !== without), null, partsText(cause.words), context);
  const [atOnce] = results;
  const destroyed = atOnce && shipsBecome(atOnce, isDestroyed) ? atOnce : undefined;
  // the ship it attacked, and nothing with it
  const target = destroyed?.ships?.names.length === 1 ? destroyed : undefined;
  const damaged = word === 'damaged' ? results.find((line) => shipsBecome(line, (_, to) => to === 'DAMAGED')) : undefined;
  if (last.face === null || last.cards.length > 0 || last.result !== last.face) {
    // "Assault Raptor is destroyed" says more than the hit
    return { outcome: word === 'hit' && target ? null : last.outcome, clauses: clauses(word === 'destroyed' ? target : damaged) };
  }
  if (target) {
    return { does: verdictParts('destroyed', tone, null, context), clauses: clauses(target) };
  }
  if (destroyed?.ships) {
    return { does: destroysParts(destroyed.ships.names, tone), clauses: clauses(destroyed) };
  }
  const hit = word === 'hit' ? results.find((line) => line.actor === null && line.told.length === 1 && factKind(line.told[0]) === 'BoardFact.LocationDamaged') : undefined;
  const place = hit?.told[0].kind === 'Shown' ? (hit.told[0].fact as unknown as Record<string, unknown>) : null;
  return { does: verdictParts(word, tone, place, context), clauses: clauses(hit ?? damaged) };
}

// Whether a line only says what became of ships, which no card or ability it is tagged with did.
function shipsBecome(line: LogLine, fits: (from: string | null, to: string | null) => boolean): boolean {
  const moves = line.told.flatMap((fact) => (fact.kind === 'Shown' && factKind(fact) === 'ShipFact.ShipMoved' ? [fact.fact as unknown as { from: string | null; to: string | null }] : []));
  return !line.source && moves.length > 0 && moves.every(({ from, to }) => fits(from, to));
}

// "Viper is destroyed", where the attack says already in which space.
function withoutSaidPlace(line: LogLine, cause: LogLine): LogLine {
  const place = line.ships ? partsText(line.ships.move.tail).replace(/^ in /, '') : '';
  return line.ships && place && partsText(cause.words).includes(place) ? { ...line, words: shipMovesParts(line.ships.names, { ...line.ships.move, tail: [] }) } : line;
}
