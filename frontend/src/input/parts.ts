// The parts of an answer: what the moves of a group differ in, each with the values it takes. A group whose moves are a
// product of their parts (every card with every target, every pair of cards) is picked part by part instead of one
// chip per combination, and the answers are the check: a value stays open while some answer still has it, and the
// answer the picks name in full is the one sent, as the engine listed it.
import { SETTLED_COMPONENTS } from '../labels/overrides';
import { recordNamed, type TypeRef } from '../wire/schema';
import { canonical, elementTarget, groupMoves, narrow, targetKey, varyingComponents, within, type Move, type MoveGroup, type Target } from './answers';

export interface Part {
  // the component's name, or the stem of the numbered siblings it holds ("discardCard")
  key: string;
  components: string[];
  // the type of one value: the component's, or a list's element
  type: TypeRef;
  // several elements: a list, or numbered siblings ("discardCard1", "discardCard2"), in any order
  many: boolean;
  // a single part's values in the order they come; a part of several the elements to pick from, each as often as one
  // move holds it at most
  values: unknown[];
}

// what is picked of each part, by its key: the value of a single part, the elements of a part of several
export type PartPicks = Record<string, unknown[] | undefined>;

const SIBLING = /^(.*\D)\d+$/;

export function partsOf(group: MoveGroup): Part[] {
  const record = group.kind ? recordNamed(group.kind) : undefined;
  if (!record) {
    return [];
  }
  const picked = pickComponents(group.moves);
  const components = varyingComponents(group)
    .filter((name) => !picked.has(name) && !SETTLED_COMPONENTS.has(`${group.kind}.${name}`))
    .map((name) => record.components.find((component) => component.name === name))
    .filter((component) => component !== undefined);
  const parts: Part[] = [];
  for (const component of components) {
    if (parts.some((part) => part.components.includes(component.name))) {
      continue;
    }
    const list = isList(component.type);
    const stem = list ? undefined : SIBLING.exec(component.name)?.[1];
    const siblings = stem
      ? components.filter((other) => SIBLING.exec(other.name)?.[1] === stem && canonical(other.type) === canonical(component.type))
      : [component];
    const element = list && component.type.of && typeof component.type.of === 'object' ? component.type.of : component.type;
    const part: Part = {
      key: siblings.length > 1 ? stem! : component.name,
      components: siblings.map((sibling) => sibling.name),
      type: element,
      many: list || siblings.length > 1,
      values: [],
    };
    part.values = part.many ? pool(group.moves, part) : uniqueValues(group.moves.map((move) => partValue(move, part)));
    parts.push(part);
  }
  return parts;
}

/** The options of a choice that are one event, by its kind: `groupMoves` keeps each option apart. */
export function optionGroups(moves: Move[]): MoveGroup[] {
  const groups = new Map<string, MoveGroup>();
  for (const move of moves) {
    const kind = move.event?.kind;
    if (move.option === null || move.submits || !kind) {
      continue;
    }
    const group = groups.get(kind) ?? { key: `options:${kind}`, kind, moves: [] };
    group.moves.push(move);
    groups.set(kind, group);
  }
  return [...groups.values()];
}

export function partValue(move: Move, part: Part): unknown {
  const event: Record<string, unknown> = move.event ?? {};
  if (!part.many) {
    return event[part.components[0]] ?? null;
  }
  if (part.components.length > 1) {
    return part.components.map((name) => event[name]).filter((value) => value !== null && value !== undefined);
  }
  const value = event[part.components[0]];
  return Array.isArray(value) ? value : [];
}

export function distinct(moves: Move[], parts: Part[]): Move[] {
  if (parts.length === 0) {
    return moves;
  }
  const picked = [...pickComponents(moves)];
  const seen = new Set<string>();
  return moves.filter((move) => {
    // a shape is apart from a concrete answer of the same values
    const shape = picked.map((name) => (move.pick?.component === name ? '?' : (move.event?.[name] ?? null)));
    const key = tupleKey([move.option, ...shape, ...parts.map((part) => partValue(move, part))]);
    if (seen.has(key)) {
      return false;
    }
    seen.add(key);
    return true;
  });
}

/** Whether the moves are a product of their parts: more ways than the largest part has values. */
export function isProduct(moves: Move[], parts: Part[]): boolean {
  if (parts.length === 0) {
    return false;
  }
  const ways = new Set(moves.map((move) => tupleKey(parts.map((part) => partValue(move, part)))));
  return ways.size > Math.max(...parts.map((part) => part.values.length));
}

/**
 * A part of several ships, locations or damage tokens, which the board picks too: the panel's picks of it are the
 * selection's, so the two show the same.
 */
export function isBoardPart(part: Part): boolean {
  return part.many && part.values.length > 0 && part.values.every((value) => elementTarget(part.type, value) !== null);
}

/** The positions of a board part's elements that are picked. */
export function pickedElements(part: Part, picked: Target[]): number[] {
  const keys = new Set(picked.map(targetKey));
  return part.values.flatMap((value, at) => (keys.has(targetKey(elementTarget(part.type, value)!)) ? [at] : []));
}

/**
 * Whether the moves are picked part by part: a product of their parts, or several elements of the board at once, which
 * it picks one at a time too (the 2 civilian ships "Communications" looks at, out of 3 as out of 10).
 */
export function picksByPart(moves: Move[], parts: Part[]): boolean {
  return isProduct(moves, parts) || parts.some((part) => isBoardPart(part) && moves.some((move) => (partValue(move, part) as unknown[]).length > 1));
}

/**
 * The group whose board part the picks on the board are elements of, e.g. "Communications"'s civilian ships: its moves
 * before those picks, which the panel's picker shows with the elements pressed instead of narrowing to what they leave.
 * Null without such a pick, or when the picks fill no one group.
 */
export function boardPartGroup(all: Move[], picked: Target[]): MoveGroup | null {
  const left = narrow(all, picked);
  if (left.length === 0) {
    return null;
  }
  const onBoard = picked.filter((target) => target.type === 'ship' || target.type === 'location' || target.type === 'piece');
  const filledBy = (elements: Target[]) =>
    elements.length === 0
      ? []
      : partedGroups(narrow(all, picked.filter((target) => !elements.includes(target)))).filter((group) => {
          const parts = partsOf(group);
          const fills = parts.some((part) => isBoardPart(part) && pickedElements(part, elements).length === elements.length);
          return fills && picksByPart(distinct(group.moves, parts), parts) && left.every((move) => group.moves.includes(move));
        });
  // all of them fill it (damage tokens hit locations and resources), or the ones of a type beside what else was picked
  const together = filledBy(onBoard);
  const kinds = [...new Set(onBoard.map((target) => target.type))];
  const found = together.length === 1 ? together : kinds.flatMap((type) => filledBy(onBoard.filter((target) => target.type === type)));
  return found.length === 1 ? found[0] : null;
}

// the options that are one event are picked part by part too, e.g. the damage tokens to resolve
function partedGroups(moves: Move[]): MoveGroup[] {
  const options = optionGroups(moves);
  return [...options, ...groupMoves(moves.filter((move) => !options.some((group) => group.moves.includes(move))))];
}

/** Whether what is picked of a group's board part is an answer already, though more could be picked. */
export function fillsAnswer(group: MoveGroup, picked: Target[]): boolean {
  const parts = partsOf(group);
  const picks = Object.fromEntries(parts.filter(isBoardPart).map((part) => [part.key, pickedElements(part, picked).map((at) => part.values[at])]));
  return settled(distinct(group.moves, parts), parts, picks).length > 0;
}

export function fitting(moves: Move[], parts: Part[], picks: PartPicks): Move[] {
  return moves.filter((move) =>
    parts.every((part) => {
      const picked = picks[part.key];
      if (!picked || picked.length === 0) {
        return true;
      }
      const value = partValue(move, part);
      return part.many ? within(picked, value as unknown[]) : canonical(value) === canonical(picked[0]);
    }),
  );
}

export function allows(moves: Move[], parts: Part[], picks: PartPicks, part: Part, value: unknown): boolean {
  const next = part.many ? [...(picks[part.key] ?? []), value] : [value];
  return fitting(moves, parts, { ...picks, [part.key]: next }).length > 0;
}

export function shared(moves: Move[], part: Part): { value: unknown } | null {
  if (moves.length === 0) {
    return null;
  }
  const first = canonical(partValue(moves[0], part));
  return moves.every((move) => canonical(partValue(move, part)) === first) ? { value: partValue(moves[0], part) } : null;
}

/**
 * The moves the picks name in full: each part picked as the move has it, or not picked and the same in every move that
 * fits, or none of it (no elements of a part of several, no value of a single one: "Evasive Maneuvers" without the +1
 * or -1 of "Calculations"). One is sent; several differ only in a shape.
 */
export function settled(moves: Move[], parts: Part[], picks: PartPicks): Move[] {
  const left = fitting(moves, parts, picks);
  return left.filter((move) =>
    parts.every((part) => {
      const picked = picks[part.key] ?? [];
      const value = partValue(move, part);
      if (picked.length > 0) {
        return canonical(value) === canonical(part.many ? picked : picked[0]);
      }
      return shared(left, part) !== null || (part.many ? (value as unknown[]).length === 0 : value === null);
    }),
  );
}

/** How many elements the moves take of the parts of several, all together: none of a move without any. */
export function totals(moves: Move[], parts: Part[]): Set<number> {
  const several = parts.filter((part) => part.many);
  return new Set(moves.map((move) => several.reduce((sum, part) => sum + (partValue(move, part) as unknown[]).length, 0)));
}

export function sizes(moves: Move[], part: Part): { min: number; max: number } {
  const counts = moves.map((move) => (partValue(move, part) as unknown[]).length);
  return { min: Math.min(...counts), max: Math.max(...counts) };
}

// each value as the engine compares it, in its place: canonical() would take the tuple for a multiset
function tupleKey(values: unknown[]): string {
  return JSON.stringify(values.map((value) => canonical(value)));
}

function pickComponents(moves: Move[]): Set<string> {
  return new Set(moves.map((move) => move.pick?.component).filter((name): name is string => !!name));
}

export function isList(type: TypeRef): boolean {
  return type.t === 'list' || type.t === 'set';
}

function uniqueValues(values: unknown[]): unknown[] {
  const seen = new Set<string>();
  return values.filter((value) => {
    const key = canonical(value);
    if (seen.has(key)) {
      return false;
    }
    seen.add(key);
    return true;
  });
}

// each element as often as one move holds it at most, in the order they come
function pool(moves: Move[], part: Part): unknown[] {
  const most = new Map<string, { element: unknown; count: number }>();
  for (const move of moves) {
    const counts = new Map<string, number>();
    for (const element of partValue(move, part) as unknown[]) {
      const key = canonical(element);
      const count = (counts.get(key) ?? 0) + 1;
      counts.set(key, count);
      const known = most.get(key);
      if (!known) {
        most.set(key, { element, count });
      } else if (count > known.count) {
        known.count = count;
      }
    }
  }
  return [...most.values()].flatMap(({ element, count }) => Array.from({ length: count }, () => element));
}
