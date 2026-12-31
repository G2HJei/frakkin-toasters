// The wording of the raiders' attacks that the log tells in one line once they have played out
// (`table/log/raiderAttacks.ts`): the attack with its dice, the cards played on them and what the last one does.
import { countedShipParts, fillTemplate, joinParts, partsText, type LabelContext, type Part, type Tone } from './describe';

const RAIDERS_ATTACK: Record<string, string> = {
  AttackGalacticaEvent: '{!ShipType:RAIDER}Raiders attack Galactica[ from {cylonShipId|area}]',
  AttackViperEvent: '{!ShipType:RAIDER}Raiders attack {humanFighterId}[ in {humanFighterId|area}]',
};

/** The words for several attacks like this one, null for anything but a raider's: a basestar attacks Galactica too. */
export function raidersAttackParts(kind: string, event: Record<string, unknown>, context: LabelContext): Part[] | null {
  const attacker = event.cylonShipId ?? event.raiderId;
  const template = typeof attacker === 'number' && context.shipType?.(attacker) === 'RAIDER' ? RAIDERS_ATTACK[kind] : undefined;
  return template ? fillTemplate(template, event, kind, context) : null;
}

/** Clauses of one sentence: "Viper is destroyed, and the fleet loses 1 fuel". */
export function clausesParts(clauses: Part[][]): Part[] {
  return clauses.flatMap((clause, at) => (at === 0 ? clause : [{ text: at === clauses.length - 1 ? ', and ' : ', ' }, ...clause]));
}

/** A sentence's words inside another: only an article gives up its capital, the names keep theirs. */
export function clauseParts(words: Part[]): Part[] {
  return words.map((part, at) => (at === 0 ? { ...part, text: part.text.replace(/^(The|A|An) /, (article) => article.toLowerCase()) } : part));
}

/** The card or ability a clause comes from, beside its words: "Viper is destroyed (Forced to Eject)". */
export function taggedParts(words: Part[], source: Part | null): Part[] {
  return source ? [...words, { text: ' (' }, source, { text: ')' }] : words;
}

/** What a roll came to at one time: a die that shows, or the cards played on it once it did (without a `face`). */
export interface RollStep {
  // what was played or used right before, other than the cards that change the result
  before: Part[][];
  face: number | null;
  result: number;
  cards: { card: Part; by: Part }[];
  outcome: Part[] | null;
}

function dieParts(face: number, context: LabelContext): Part[] {
  return fillTemplate('{value|die}', { value: face }, 'GameFact.DieRolled', context);
}

/** ": 7, damaged; Helo plays Evasive Maneuvers 2: 3", after the words of the attack. */
export function rollStepsParts(steps: RollStep[], context: LabelContext): Part[] {
  let previous: number | null = null;
  return steps.flatMap((step, at) => {
    const earlier = at > 0 && step.face !== null ? steps[at - 1] : null;
    const start = [
      ...(earlier?.outcome ? [{ text: earlier.cards.length > 0 ? ': ' : ', ' }, ...earlier.outcome] : []),
      ...step.before.flatMap((deed) => [{ text: '; ' }, ...deed]),
      { text: at === 0 || step.before.length > 0 ? ': ' : ', ' },
    ];
    const shown = step.face !== null ? dieParts(step.face, context) : [];
    const from = step.face ?? previous;
    previous = step.result;
    const changed = step.cards.length > 0 || step.result !== from;
    const result = step.cards.length === 0 ? `modified to ${step.result}` : `${step.result === from ? 'still ' : ''}${step.result} with `;
    const cards = joinParts(step.cards.map(({ card, by }) => [card, { text: ' (' }, by, { text: ')' }]));
    return [...start, ...shown, ...(changed ? [{ text: `${shown.length > 0 ? ', ' : ''}${result}` }, ...cards] : [])];
  });
}

// What the die does, by the word of its outcome (`rollOutcomeParts`).
const VERDICTS: Record<string, string> = { miss: 'misses', hit: 'hits', damaged: 'damages it', destroyed: 'destroys it' };

/** What a roll comes to, as a word and its tone. */
export function outcomeWord(outcome: Part[] | null): { word: string; tone: Tone | undefined } {
  return { word: partsText(outcome ?? []), tone: outcome?.[0]?.tone };
}

/** What the die does, after it: "misses", "hits Weapons Control" where the hit lands on a `place`, "destroys it". */
export function verdictParts(outcome: string, tone: Tone | undefined, place: Record<string, unknown> | null, context: LabelContext): Part[] {
  return place ? fillTemplate('<-hits> {location}', place, 'BoardFact.LocationDamaged', context) : [{ text: VERDICTS[outcome], tone }];
}

/** "destroys Assault Raptor and Civilian ship", after the die that does it. */
export function destroysParts(ships: Part[], tone: Tone | undefined): Part[] {
  return [{ text: 'destroys', tone }, { text: ' ' }, ...countedShipParts(ships)];
}

/**
 * The dice of attacks alike, in a row: "4, 6 and 3, all miss", "3 and 7 miss, 8 hits Weapons Control".
 *
 * @param last the die that does more than miss and what it does, which ends the row
 */
export function attacksInRowParts(misses: number[], last: Part[] | null, tone: Tone | undefined, context: LabelContext): Part[] {
  const faces = joinParts(misses.map((face) => dieParts(face, context)));
  const verdict = { text: misses.length === 1 ? VERDICTS.miss : 'miss', tone };
  return last ? [...faces, { text: ' ' }, verdict, { text: ', ' }, ...last] : [...faces, { text: misses.length === 2 ? ', both ' : ', all ' }, verdict];
}
