// The ships of a list of answers by their names, told apart where two would read the same. A ship is its type, as its
// id means nothing on the table; two of one type in a list are told apart by where they are, then by their pilot and
// damage, and ships still alike are alike. A civilian ship in space always has its number in its area's pile and the
// area, as the pile's popover numbers it, and what it holds when the deciding player looked at it. Words that say a
// civilian ship's area name it without it: "Civilian ship #1 moves from Space 2 to Space 1".
import { cargoText } from '../table/board/resources';
import { knowingPlayer, numberedCivilian, shipMarks, type TableContext } from '../table/tableContext';
import { enumValues, recordNamed, type TypeRef } from '../wire/schema';
import { walkRecord } from '../wire/walk';
import type { Followup, PlayerProjection } from '../wire/types';
import { canonical, pickElements, type Move } from './answers';

/** Every ship the moves name, in their events, their options' events and the ships a shape picks from. */
export function shipsOf(moves: Move[]): number[] {
  const ids = new Set<number>();
  const visit = (field: unknown, type: { t: string; role?: string | null }) => {
    if ((type.t === 'int' || type.t === 'long') && type.role === 'ship' && typeof field === 'number') {
      ids.add(field);
    }
  };
  for (const move of moves) {
    for (const event of move.event ? [move.event as unknown as Record<string, unknown>] : followupEvents(move.followup)) {
      walkRecord(event, null, visit);
    }
    if (move.pick?.kind === 'ShipPick') {
      pickElements(move.pick).forEach((id) => ids.add(id as number));
    }
  }
  return [...ids];
}

function followupEvents(followup: Followup | null | undefined): Record<string, unknown>[] {
  switch (followup?.kind) {
    case 'Single':
      return followup.event ? [followup.event as unknown as Record<string, unknown>] : [];
    case 'AllOf':
      return (followup.followups ?? []).flatMap(followupEvents);
    case 'OneOf':
      return (followup.options ?? []).flatMap(followupEvents);
    default:
      return [];
  }
}

/**
 * The table with the ships `ids` named apart from each other: "Raider · Space 4". `decider` is who answers,
 * whose looks count: the viewer, the asked player in a sandbox (whose projection holds every cargo).
 */
export function shipsApart(table: TableContext, ids: number[], decider: PlayerProjection | null = knowingPlayer(table)): TableContext {
  if (ids.length === 0) {
    return table;
  }
  const name = (id: number) => table.shipName?.(id) ?? 'a ship';
  const looked = new Set(decider?.knownCivilianShips ?? []);
  // each name in its pieces: the ship, the place that tells it apart, then what else does
  const pieces = new Map(
    ids.map((id) => {
      const number = table.civilianNumber(id);
      const cargo = looked.has(id) ? table.ship(id)?.cargo : null;
      const own = number === null ? name(id) : numberedCivilian(number);
      return [id, { own, number, place: number === null ? null : table.shipPlace(id), rest: cargo ? [cargoText(cargo)] : [] }];
    }),
  );
  const nameOf = (id: number, withPlace = true) => {
    const one = pieces.get(id)!;
    const place = withPlace ? one.place : null;
    return [...(one.number !== null && place ? [`${one.own} in ${place}`] : [one.own, ...(place ? [place] : [])]), ...one.rest].join(' · ');
  };
  const apart = (tell: (id: number) => void) => {
    const byName = new Map<string, number[]>();
    for (const id of ids) {
      byName.set(nameOf(id), [...(byName.get(nameOf(id)) ?? []), id]);
    }
    for (const alike of byName.values()) {
      if (alike.length > 1) {
        alike.forEach(tell);
      }
    }
  };
  apart((id) => {
    const one = pieces.get(id)!;
    one.place ??= table.shipPlace(id);
  });
  apart((id) => {
    const ship = table.ship(id);
    const marks = ship ? shipMarks(ship) : [];
    if (marks.length > 0) {
      pieces.get(id)!.rest.push(marks.join(' · '));
    }
  });
  return {
    ...table,
    shipName: (id) => (pieces.has(id) ? nameOf(id) : name(id)),
    shipNameWithoutPlace: (id) => (pieces.has(id) ? nameOf(id, false) : name(id)),
    // a civilian ship's area, which its name says otherwise: the words of its move say where it leaves
    shipArea: (id) => (table.civilianNumber(id) !== null ? (table.ship(id)?.location ?? null) : (table.shipArea?.(id) ?? null)),
  };
}

/**
 * The moves in the order the board lays out the civilian ships they name: of each kind, those naming one civilian ship
 * in space go by area, clockwise from 1 o'clock, then by number, in the places they held; every other move keeps its
 * place. So "Civilian ship #1", "Civilian ship #2" of an area follow each other as its pile's popover lists them.
 */
export function inBoardOrder(moves: Move[], table: TableContext): Move[] {
  const areas = enumValues('Location');
  const civilian = (move: Move) => {
    const ids = shipsOf([move]).filter((id) => table.civilianNumber(id) !== null);
    return ids.length === 1 ? ids[0] : null;
  };
  const rank = (id: number) => [areas.indexOf(table.ship(id)?.location ?? ''), table.civilianNumber(id)!];
  const sorted = [...moves];
  for (const kind of new Set(moves.map((move) => move.event?.kind))) {
    const at = moves.flatMap((move, index) => (move.event?.kind === kind && civilian(move) !== null ? [index] : []));
    const ordered = at
      .map((index) => moves[index])
      .sort((one, other) => {
        const [a, b] = [rank(civilian(one)!), rank(civilian(other)!)];
        return a[0] - b[0] || a[1] - b[1];
      });
    at.forEach((index, position) => (sorted[index] = ordered[position]));
  }
  return sorted;
}

/**
 * The moves without those that read as an earlier one: the same answer about ships of the same name, which nothing tells
 * apart (two raiders of an area, two unmanned vipers), the first kept. A civilian ship has a name of its own, its number,
 * so none is ever alike; a shape keeps its picks.
 */
export function withoutAlike(moves: Move[], table: TableContext): Move[] {
  const named = shipsApart(table, shipsOf(moves));
  const nameOf = (id: number) => named.shipName?.(id) ?? `#${id}`;
  const seen = new Set<string>();
  return moves.filter((move) => {
    if (move.pick || !move.event) {
      return true;
    }
    const key = canonical([move.submits, foldRecord(move.event, null, nameOf, 0)]);
    return !seen.has(key) && !!seen.add(key);
  });
}

// a record with each ship by its name: ships of the same name make it the same
function foldRecord(value: Record<string, unknown>, recordName: string | null, nameOf: (id: number) => string, depth: number): Record<string, unknown> {
  const record = recordNamed(typeof value.kind === 'string' ? value.kind : (recordName ?? ''));
  if (!record || depth > 4) {
    return value;
  }
  return { ...value, ...Object.fromEntries(record.components.map((component) => [component.name, foldValue(value[component.name], component.type, nameOf, depth)])) };
}

function foldValue(field: unknown, type: TypeRef, nameOf: (id: number) => string, depth: number): unknown {
  if (field === null || field === undefined) {
    return field;
  }
  if ((type.t === 'list' || type.t === 'set') && Array.isArray(field)) {
    return field.map((element) => foldValue(element, type.of as TypeRef, nameOf, depth));
  }
  if (type.t === 'ref' && typeof field === 'object' && type.name !== 'SkillCard') {
    return foldRecord(field as Record<string, unknown>, type.name ?? null, nameOf, depth + 1);
  }
  return (type.t === 'int' || type.t === 'long') && type.role === 'ship' && typeof field === 'number' ? `ship:${nameOf(field)}` : field;
}
