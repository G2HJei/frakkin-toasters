// What the board and the mats offer of the pending input: the locations, ships and players the moves left name, the
// "Act" chip of each location action among them, and the asked player's cards that start a move. A click picks the
// target (selection.ts): one move left is sent once it is confirmed (boardClicks.tsx), several stay in the panel and a
// popover next to the click.
import { createContext, useContext, useEffect } from 'react';
import { recordNamed } from '../wire/schema';
import type { TableContext } from '../table/tableContext';
import { withoutAlike } from './shipsApart';
import { narrow, targetKey, targetsOf, type Move, type Target } from './answers';
import { moveSentence } from './moveLabels';
import { useSelection, type Anchor } from './selection';

export interface Offer {
  // what lights up, by targetKey, with the moves a click on it keeps
  targets: Map<string, Move[]>;
  // the location actions, by location: the "Act" chip, which picks the action's kind
  acts: Map<string, { kind: string; moves: Move[] }>;
  // what shows as picked: the picks, and what every move left is about (the ship Communications moves)
  picked: Set<string>;
  // the picks themselves, which a click takes back (a picked ship, or its stack)
  unpicks?: Set<string>;
  // what a click on any lit target does, where its moves don't say it: an open picker's ships are selected
  hint?: string;
}

export const NO_OFFER: Offer = { targets: new Map(), acts: new Map(), picked: new Set(), unpicks: new Set() };

// what a click on a ship of an open picker does
export const SELECT_HINT = 'Select';

/**
 * The offer of an open picker of ships ("Authorization of Brutal Force"'s raiders, "Sacrifice"'s): its ships light while
 * it takes more, and its picks show picked, a click taking one back. Null for any other picker, whose picks are the
 * panel's alone.
 */
export function pickOffer(picking: Move | null, ships: number[], picked: Target[]): Offer | null {
  const pick = picking?.pick;
  if (!picking || pick?.kind !== 'ShipPick') {
    return null;
  }
  const elements = pick.shipIds ?? [];
  const taken = ships.filter((id) => elements.includes(id)).map((id) => `ship:${id}`);
  const targets = new Map<string, Move[]>();
  if (taken.length < pick.max) {
    elements.filter((id) => !ships.includes(id)).forEach((id) => targets.set(`ship:${id}`, [picking]));
  }
  return { targets, acts: new Map(), picked: new Set([...picked.map(targetKey), ...taken]), unpicks: new Set(taken), hint: SELECT_HINT };
}

/**
 * The offer of the moves left after the picks. The board lights the locations, ships and players of one kind of move at
 * a time: the only kind left, or the only one that names any (the Movement step's destinations beside a "Movement:"
 * card). With several, e.g. the Action step, it lights what starts a kind: a location action's "Act" chip and the held
 * cards, which always light.
 */
export function offerOf(all: Move[], picked: Target[]): Offer {
  const left = narrow(all, picked);
  const pickedKeys = new Set(picked.map(targetKey));
  const targets = new Map<string, Move[]>();
  const acts = new Map<string, { kind: string; moves: Move[] }>();
  const add = (target: Target, move: Move) => {
    const key = targetKey(target);
    if (!pickedKeys.has(key)) {
      targets.set(key, [...(targets.get(key) ?? []), move]);
    }
  };

  const byKind = new Map<string, Move[]>();
  for (const move of left) {
    const kind = move.event?.kind;
    if (kind) {
      byKind.set(kind, [...(byKind.get(kind) ?? []), move]);
    }
  }
  const onBoard = [...byKind.entries()].filter(([kind, moves]) => moves.some((move) => boardTargets(move, kind).length > 0)).map(([kind]) => kind);
  const lit = byKind.size === 1 ? [...byKind.keys()] : onBoard.length === 1 ? onBoard : [];

  for (const move of left) {
    const kind = move.event?.kind;
    const ownLocation = kind ? recordNamed(kind)?.location : null;
    if (kind && ownLocation && !pickedKeys.has(`kind:${kind}`)) {
      const act = acts.get(ownLocation);
      acts.set(ownLocation, { kind, moves: [...(act?.moves ?? []), move] });
    }
    for (const target of targetsOf(move)) {
      if (target.type === 'card') {
        add(target, move);
      }
    }
    if (kind && lit.includes(kind)) {
      for (const target of boardTargets(move, kind)) {
        add(target, move);
      }
    }
  }
  // What every lit move names tells them apart no better than the panel (the ship Communications moves, whose areas
  // light): while each move names something else there, which its click then picks, it shows as picked instead of lit,
  // to say what the moves are about.
  const litMoves = left.filter((move) => !!move.event?.kind && lit.includes(move.event.kind));
  const keysOf = (move: Move) => boardTargets(move, move.event!.kind).map(targetKey).filter((key) => !pickedKeys.has(key));
  const common = [...targets.keys()].filter((key) => !key.startsWith('card:') && litMoves.every((move) => keysOf(move).includes(key)));
  const shown = new Set(pickedKeys);
  if (litMoves.length > 1 && common.length > 0 && litMoves.every((move) => keysOf(move).some((key) => !common.includes(key)))) {
    common.forEach((key) => {
      targets.delete(key);
      shown.add(key);
    });
  }
  return { targets, acts, picked: shown, unpicks: pickedKeys };
}

/**
 * The offer while an answer of the panel or a popover is under the pointer: the ships, space areas, locations and
 * players it names show as picked, as a click on it would pick them (the viper and where it moves, the viper and what it
 * attacks), not lit.
 */
export function withHovered(offer: Offer, hovered: Move | null): Offer {
  const keys = hovered ? boardTargets(hovered, hovered.event?.kind ?? null).map(targetKey) : [];
  if (keys.length === 0) {
    return offer;
  }
  const targets = new Map([...offer.targets].filter(([key]) => !keys.includes(key)));
  return { ...offer, targets, picked: new Set([...offer.picked, ...keys]) };
}

/**
 * The offer while a click waits for its confirmation: what its move names shows as picked. Everything stays lit, as a
 * click on another target asks about that one instead.
 */
export function withAsked(offer: Offer, asked: Move | null): Offer {
  const keys = asked ? boardTargets(asked, asked.event?.kind ?? null).map(targetKey) : [];
  return keys.length === 0 ? offer : { ...offer, picked: new Set([...offer.picked, ...keys]) };
}

// an answer's row tells the board what it names while the pointer or the focus is on it
export function hoverProps(move: Move) {
  const enter = () => useSelection.getState().hover(move);
  // whichever move is hovered: a hover renders the rows again with new moves, so it is never this one
  const leave = () => useSelection.getState().hover(null);
  return { 'data-hovers': '', onPointerEnter: enter, onPointerLeave: leave, onFocus: enter, onBlur: leave };
}

// A row that goes away under the pointer sends no leave: whatever the pointer comes over next on the page that is no
// answer's row lets go of it.
export function useHoverRelease() {
  useEffect(() => {
    const release = (event: PointerEvent) => {
      if (!(event.target instanceof Element) || !event.target.closest('[data-hovers]')) {
        useSelection.getState().hover(null);
      }
    };
    document.addEventListener('pointerover', release);
    return () => document.removeEventListener('pointerover', release);
  }, []);
}

// The board targets of a move: its locations (not the one whose action it is), ships and players.
function boardTargets(move: Move, kind: string | null): Target[] {
  const ownLocation = kind ? recordNamed(kind)?.location : null;
  return targetsOf(move).filter(
    (target) => target.type === 'ship' || target.type === 'player' || (target.type === 'location' && target.location !== ownLocation),
  );
}

/**
 * Whether picking a kind, a location's "Act" chip, leaves moves that light the board (Communications' civilian ships):
 * then it opens no popover beside the chip, as the panel shows the action and the board takes what it asks next.
 */
export function goesOnOnBoard(all: Move[], picked: Target[], target: Target): boolean {
  return target.type === 'kind' && [...offerOf(all, [...picked, target]).targets.keys()].some((key) => !key.startsWith('card:'));
}

export function afterPick(all: Move[], picked: Target[], target: Target): { left: Move[]; send: Move | null } {
  const left = narrow(all, [...picked, target]);
  return { left, send: left.length === 1 ? left[0] : null };
}

// counted as the lists show them: answers that read alike once
export function hintOf(moves: Move[], context: TableContext): string {
  const shown = withoutAlike(moves, context);
  return shown.length === 1 ? moveSentence(shown[0], context) : `${shown.length} answers`;
}

export interface Answering {
  offer: Offer;
  onTarget(target: Target, anchor: Anchor | null): void;
  // a click on a stack with several lit ships that differ (civilian ships, a pile's pilots), which asks which of them;
  // without it, the first is picked
  onStack?(ids: number[], anchor: Anchor): void;
  // a click on a picked ship, or a stack that holds one, takes the pick back
  onUnpick?(target: Target): void;
}

export const AnsweringContext = createContext<Answering>({ offer: NO_OFFER, onTarget: () => {} });

export function useAnswering(): Answering {
  return useContext(AnsweringContext);
}

export function anchorOf(event: { clientX: number; clientY: number }): Anchor {
  return { x: event.clientX, y: event.clientY };
}
