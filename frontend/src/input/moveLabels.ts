// The words of a move: a group's title (the action, the card, the location), what tells its moves apart, and what a
// shape asks to pick. Names only, never a card's printed text.
import { leftBehindText } from '../labels/newCaprica';
import { componentValueLabel, constantLabel, fillTemplate, OPTION_TEMPLATES, optionEventParts, optionLabel, optionParts, partsText, typeLabel, type LabelContext, type Part as WordPart } from '../labels/describe';
import { humanizeType } from '../labels/humanize';
import { ACT_LABELS, CONFIRM_LABELS, PART_LABELS, SEND_LABELS, TYPE_LABELS } from '../labels/overrides';
import { TITLE_TEMPLATES } from '../labels/templates';
import { recordNamed, type TypeRef } from '../wire/schema';
import type { Pick } from '../wire/types';
import { isServerFilled } from './eventModel';
import type { Answer, Move, MoveGroup } from './answers';
import type { Act } from './outcome';
import type { Part } from './parts';
import type { Place } from './placements';

/** What the button of a picker says: what it does, where "Confirm" says too little. */
export function sendLabel(kind: string | null | undefined): string {
  return SEND_LABELS[kind ?? ''] ?? (recordNamed(kind ?? '')?.location ? 'Activate' : 'Confirm');
}

export function isCardPlay(event: Answer): boolean {
  const record = recordNamed(event.kind);
  return !!record && (!!record.quorumCard || !!record.mutinyCard || record.interfaces.includes('SkillCardEvent'));
}

/** What the button that confirms a click on the board says. */
export function confirmLabel(move: Move, act: Act | null): string {
  const event = move.event;
  const own = CONFIRM_LABELS[event?.kind ?? ''];
  if (own) {
    return own;
  }
  if (event?.kind === 'PlayInterruptCardEvent' && ((event.ability ?? null) !== null || ((event.cards ?? []) as unknown[]).length > 0)) {
    return (event.ability ?? null) !== null ? 'Use' : 'Play';
  }
  if (event && isCardPlay(event)) {
    return 'Play';
  }
  const record = recordNamed(event?.kind ?? '');
  // what a location's action moves moves by its activation
  if (act && act !== 'change' && act !== 'give' && !(act === 'move' && record?.location)) {
    return ACT_LABELS[act];
  }
  return record?.source?.enum === 'CharacterAbility' && !(event!.kind in SEND_LABELS) ? 'Use' : sendLabel(event?.kind);
}

/**
 * The answers to an interrupt window, a card or the player's ability, as a group of each, so each is picked as where he
 * has it alone.
 */
export function cardsOrAbility(group: MoveGroup): MoveGroup[] {
  if (group.kind !== 'PlayInterruptCardEvent') {
    return [group];
  }
  const abilities = group.moves.filter((move) => (move.event?.ability ?? null) !== null);
  const cards = group.moves.filter((move) => !abilities.includes(move));
  if (abilities.length === 0 || cards.length === 0) {
    return [group];
  }
  return [{ ...group, moves: cards }, { ...group, key: `${group.key}:ability`, title: typeLabel('UseRollAbilityEvent'), moves: abilities }];
}

export function groupTitle(group: MoveGroup, context: LabelContext): string {
  if (group.title) {
    return group.title;
  }
  const first = group.moves[0];
  if (!group.kind) {
    return optionLabel(first?.followup, context);
  }
  if (group.kind === 'NoOpEvent') {
    return 'Pass';
  }
  const record = recordNamed(group.kind);
  if (record?.quorumCard) {
    return constantLabel('QuorumCard', record.quorumCard);
  }
  if (record?.mutinyCard) {
    return constantLabel('MutinyCard', record.mutinyCard);
  }
  if (record?.location) {
    // a location of several actions names each by what it does: "Infiltrate Galactica" of the Human Fleet
    return TYPE_LABELS[group.kind] ?? constantLabel('Location', record.location);
  }
  // a Skill Card played for its ability is named after the card
  const card = first?.event?.card as { type?: string } | null | undefined;
  if (record?.interfaces.includes('SkillCardEvent') && card?.type) {
    return constantLabel('SkillCardType', card.type);
  }
  const title = TITLE_TEMPLATES[group.kind];
  return title && first?.event ? partsText(fillTemplate(title, first.event, group.kind, context)) : typeLabel(group.kind);
}

export function moveDetail(move: Move, components: string[], context: LabelContext): string {
  const event = move.event;
  if (!event) {
    return optionLabel(move.followup, context);
  }
  // the order to leave New Caprica says what it leaves behind, which no component of it names
  const left = event.kind === 'OrderGalacticaToLeaveEvent' ? context.leftOnNewCaprica?.() : null;
  if (left) {
    return leftBehindText(left);
  }
  const record = recordNamed(event.kind);
  const parts = components
    .filter((name) => name !== move.pick?.component)
    .map((name) => {
      const value = event[name];
      const component = record?.components.find((candidate) => candidate.name === name);
      if (value === null || value === undefined || (Array.isArray(value) && value.length === 0)) {
        return null;
      }
      return componentValueLabel(name, value, component?.type, context);
    })
    .filter((part): part is string => part !== null);
  const pick = move.pick ? pickHint(move.pick) : null;
  if (parts.length === 0) {
    // an action is never a pass, it uses the action even when it names nothing, e.g. "Repair" of the location
    return pick ?? (components.length > 0 && !takesAction(record?.interfaces) ? 'Pass' : '');
  }
  return pick ? `${parts.join(' · ')} · ${pick}` : parts.join(' · ');
}

/** What tells an answer apart from the rest of its group, in its own words as an answer where it has them. */
export function answerDetail(move: Move, components: string[], context: LabelContext): string {
  // "Keep Gaius Baltar's Guts and Initiative 2", not the card alone
  return move.event && OPTION_TEMPLATES[String(move.event.kind)]
    ? partsText(optionEventParts(move.event, context))
    : moveDetail(move, components, context);
}

/**
 * Whether a group's answers have words of their own, which lists them whole rather than picked part by part: "Primacy"'s
 * parts alone would read "none" and "yes".
 */
export function answeredWhole(kind: string | null | undefined): boolean {
  return !!kind && OPTION_TEMPLATES[kind] !== undefined;
}

function takesAction(interfaces: string[] | undefined): boolean {
  return !!interfaces?.some((name) => name === 'ActionEvent' || name === 'MovementAbilityEvent');
}

export function shownComponents(move: Move): string[] {
  const kind = move.event?.kind;
  return (recordNamed(kind ?? '')?.components ?? [])
    .filter((component) => !isServerFilled(component))
    .filter((component) => !(component.type.t === 'ref' && component.type.name === 'SkillCard' && component.name === 'card'))
    .map((component) => component.name);
}

// what a shape of cards to a strength asks, as their count is open ("Selfish"); null for any other
export function strengthAsk(pick: Pick): string | null {
  return pick.kind === 'SkillCardPick' && pick.minStrength > 0 ? `Discard skill cards with combined strength of ${pick.minStrength}` : null;
}

export function pickHint(pick: Pick): string {
  const things = pick.kind === 'ShipPick' ? 'ship' : 'card';
  const count = pick.min === pick.max ? `${pick.min}` : `${pick.min} to ${pick.max}`;
  const verb = /^discard/i.test(pick.component ?? '') ? 'discard' : 'choose';
  return `${verb} ${count} ${things}${pick.max === 1 ? '' : 's'}`;
}

// the deck as the placed cards leave it, the rest of it an ellipsis
export function placeResult(top: string[], bottom: string[]): string {
  return `Result: ${[...top, '…', ...bottom].join(', ')}`;
}

// where a card goes, its number counted from the top of the deck down within its place, when there are several
export function placeState(place: Place | null, number: number, all: boolean, numbered = true): string {
  if (place === null) {
    return all ? 'Undecided' : 'Not placed';
  }
  const name = place === 'top' ? 'Top' : 'Bottom';
  return numbered ? `${name} ${number}` : name;
}

/** What puts a card in its next place. */
export function placeAct(next: Place | null): string {
  return next === null ? 'Take back' : next === 'top' ? 'To the top' : 'To the bottom';
}

/** The words of a part of `kind`'s answers: its event's own where it has them, otherwise its component's. */
export function partLabels(kind: string | null | undefined, key: string): (typeof PART_LABELS)[string] | undefined {
  return PART_LABELS[`${kind}.${key}`] ?? PART_LABELS[key];
}

export function partName(part: Part, kind?: string | null): string {
  const named = partLabels(kind, part.key);
  if (named) {
    return named.name;
  }
  const name = humanizeType(part.key.replace(/(Number|Ids?)$/, ''));
  return name.charAt(0).toUpperCase() + name.substring(1);
}

export interface PartHeading {
  words: string;
  detail?: string;
}

/**
 * What stands above a part's values: what to pick of several ("Choose 2 ships"), in its own words where it has them,
 * the name of a single one. Null where the line above the picker says it.
 */
export function partHeading(part: Part, size: { min: number; max: number } | null, kind?: string | null): PartHeading | null {
  const own = partLabels(kind, part.key);
  if (own?.heading === null) {
    return null;
  }
  if (own?.heading !== undefined) {
    return { words: own.heading.replace('{count}', size ? countWords(size) : '') };
  }
  if (!size) {
    return { words: partName(part, kind) };
  }
  const hint = partHint(part, size);
  return own || !partThing(part.type) ? { words: partName(part, kind), detail: hint } : { words: hint.charAt(0).toUpperCase() + hint.substring(1) };
}

function countWords(size: { min: number; max: number }): string {
  return size.min === size.max ? `${size.min}` : `${size.min} to ${size.max}`;
}

function partHint(part: Part, size: { min: number; max: number }): string {
  const count = countWords(size);
  const verb = /^discard/i.test(part.key) ? 'discard' : 'choose';
  const thing = partThing(part.type);
  return thing ? `${verb} ${count} ${thing}${size.max === 1 ? '' : 's'}` : `${verb} ${count}`;
}

function partThing(type: TypeRef): string | null {
  if ((type.t === 'ref' && type.name === 'SkillCard') || (type.t === 'enum' && /Card$/.test(type.name ?? ''))) {
    return 'card';
  }
  if (type.t === 'enum' && /Damage$/.test(type.name ?? '')) {
    return 'token';
  }
  if (type.role === 'ship' || (type.t === 'enum' && type.name === 'ShipType')) {
    return 'ship';
  }
  if (type.t === 'enum' && type.name === 'Location') {
    return 'location';
  }
  return null;
}

export function moveParts(move: Move, context: LabelContext): WordPart[] {
  return move.event ? optionEventParts(move.event, context) : optionParts(move.followup, context);
}

export function moveSentence(move: Move, context: LabelContext): string {
  return partsText(moveParts(move, context));
}
