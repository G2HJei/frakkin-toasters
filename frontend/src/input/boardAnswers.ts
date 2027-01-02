// What the board and the mats offer of the answers: the locations, ships, players, cards and pieces the moves left name,
// and the "Act" chip of each location action among them. A click picks the target (selection.ts): one move left is sent
// once it is confirmed (boardClicks.ts), of several the board lights what they name next, or a popover beside the click
// lists them.
import { createContext, useContext, useEffect } from 'react';
import { recordNamed } from '../wire/schema';
import type { SkillCard } from '../wire/types';
import { useTable, type TableContext } from '../table/tableContext';
import { withoutAlike } from './shipsApart';
import { groupMoves, narrow, pickableOf, pickElements, targetKey, targetsOf, type Move, type Target } from './answers';
import { answeringPlayer, handCopies } from './handCards';
import { confirmLabel, moveSentence } from './moveLabels';
import { outcomeOf } from './outcome';
import { distinct, partsOf } from './parts';
import type { Piece } from './pieces';
import { placingShape } from './placements';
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
  // the elements an open picker takes, by targetKey, with their positions in it: the cards of a hand that are alike are
  // each an element of their own
  elements?: Map<string, number>;
}

export const NO_OFFER: Offer = { targets: new Map(), acts: new Map(), picked: new Set(), unpicks: new Set() };

// what a click on an element of an open picker does
export const SELECT_HINT = 'Select';

// the Quorum Cards these discard are of the President's hand, every other pick is of cards drawn
const OF_PRESIDENTS_HAND: ReadonlySet<string> = new Set(['DiscardQuorumCardsEvent', 'ResignationEvent']);

/**
 * What the board and the mats show of an open picker's elements: ships ("Sacrifice"'s), or cards of the hand of who
 * picks them. Null for anything else, e.g. cards drawn or laid aside, which only the picker shows.
 */
export function elementTargets(picking: Move | null, table: TableContext): Target[] | null {
  const pick = picking?.pick;
  if (pick?.kind === 'ShipPick') {
    return (pick.shipIds ?? []).map((id) => ({ type: 'ship', id }));
  }
  if (!picking || placingShape(picking)) {
    return null;
  }
  if (pick?.kind === 'QuorumCardPick' && OF_PRESIDENTS_HAND.has(picking.event?.kind ?? '') && table.game?.presidentHand?.cards) {
    return numbered((pick.cards ?? []).map((card) => ({ type: 'card', deck: 'QuorumCard', card })));
  }
  if (pick?.kind !== 'SkillCardPick') {
    return null;
  }
  const cards = (pickElements(pick) as SkillCard[]).map((card): Target & { type: 'card' } => ({ type: 'card', deck: 'SkillCard', card }));
  if (!handCopies(cards.map(({ card }) => card as SkillCard), answeringPlayer(picking, table.askedPlayer), table.game)) {
    return null;
  }
  return numbered(cards);
}

// cards that are alike apart, as the hand shows them
function numbered(cards: (Target & { type: 'card' })[]): Target[] {
  return cards.map((target, at) => ({ ...target, copy: 1 + cards.slice(0, at).filter((other) => targetKey(other) === targetKey(target)).length }));
}

/**
 * The offer of an open picker whose elements the table shows: they light while it takes more, and its picks show picked,
 * a click taking one back. `beside` are the moves that stay open beside it.
 */
export function pickOffer(picking: Move | null, filled: number[], picked: Target[], table: TableContext, beside: Move[] = []): Offer | null {
  const targets = elementTargets(picking, table);
  const pick = picking?.pick;
  if (!picking || !pick || !targets) {
    return null;
  }
  const keys = targets.map(targetKey);
  const taken = filled.map((at) => keys[at]);
  // the ship whose click opened it is one of its elements now
  const around = picked.filter((target) => target.type !== 'ship' || !keys.includes(targetKey(target)));
  const open = filled.length < pick.max ? keys.filter((key) => !taken.includes(key)) : [];
  return {
    targets: new Map([...offerOf(beside, []).targets, ...open.map((key): [string, Move[]] => [key, [picking]])]),
    acts: new Map(),
    picked: new Set([...around.map(targetKey), ...taken]),
    unpicks: new Set(taken),
    elements: new Map(keys.map((key, at) => [key, at])),
  };
}

/**
 * The offer of the moves left after the picks: everything they name lights, whatever they do. A target several answers
 * name keeps them all, and the popover beside the click asks which is meant.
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
    for (const target of boardTargets(move, pickableOf(move))) {
      add(target, move);
    }
  }
  // What every lit move names tells them apart no better than the panel (the ship Communications moves, whose areas
  // light): while each move names something else there, which its click then picks, it shows as picked instead of lit,
  // to say what the moves are about.
  const keysOf = (move: Move) => boardTargets(move, pickableOf(move)).map(targetKey).filter((key) => !pickedKeys.has(key));
  const litMoves = left.filter((move) => keysOf(move).length > 0);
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
  const keys = hovered ? boardTargets(hovered).map(targetKey) : [];
  if (keys.length === 0) {
    return offer;
  }
  const targets = new Map([...offer.targets].filter(([key]) => !keys.includes(key)));
  return { ...offer, targets, picked: new Set([...offer.picked, ...keys]) };
}

/**
 * The offer while a click waits for its confirmation, or a picker holds a whole answer: what its move names shows as
 * picked. Everything stays lit, as a click on another target asks about that one instead.
 */
export function withAsked(offer: Offer, asked: Move | null): Offer {
  const keys = asked ? boardTargets(asked).map(targetKey) : [];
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

const ON_BOARD: ReadonlySet<Target['type']> = new Set(['ship', 'player', 'location', 'piece']);

// The board targets of a move: its locations (not the one whose action it is), ships, players and pieces.
function boardTargets(move: Move, targets = targetsOf(move)): Target[] {
  const acts = new Set(targets.flatMap((target) => (target.type === 'kind' ? [recordNamed(target.kind)?.location] : [])));
  return targets.filter((target) => ON_BOARD.has(target.type) && !(target.type === 'location' && acts.has(target.location)));
}

/**
 * Whether the board asks the next part of the answers left: they do the same, and each has something lit to pick it by.
 * Of answers that do different things (a viper that moves or attacks), and of any the board can't tell apart, the
 * popover beside the click asks.
 */
export function boardAsks(left: Move[], offer: Offer, table: TableContext): boolean {
  const does = new Set(left.map((move) => `${move.event?.kind} ${outcomeOf(move, table)?.effects[0].act}`));
  return does.size === 1 && left.every((move) => pickableOf(move).some((target) => offer.targets.has(targetKey(target))));
}

/** The moves a click on a target leaves, and the one it would send: the only one, or the first of those that are the same. */
export function afterPick(all: Move[], picked: Target[], target: Target, table: TableContext): { left: Move[]; send: Move | null } {
  const left = narrow(all, [...picked, target]);
  return { left, send: left.length > 0 && isOne(withoutAlike(left, table)) ? left[0] : null };
}

// a pair is answered in either order, e.g. the 2 cards the "Engine Room" takes
function isOne(left: Move[]): boolean {
  const [group, ...others] = groupMoves(left);
  return left.length === 1 || (others.length === 0 && distinct(left, partsOf(group)).length === 1);
}

// counted as the lists show them: answers that read alike once
export function hintOf(moves: Move[], context: TableContext): string {
  const shown = withoutAlike(moves, context);
  return shown.length === 1 ? moveSentence(shown[0], context) : `${shown.length} answers`;
}

/** What a click on a lit target does, in words. */
export function litHint(offer: Offer, key: string, context: TableContext): string {
  return offer.elements?.has(key) ? SELECT_HINT : hintOf((offer.targets.get(key) ?? []).map((move) => withShip(move, key)), context);
}

/** What a button that answers with a lit target says: what confirms it, where all its moves do the same. */
export function litAct(offer: Offer, key: string, context: TableContext): string {
  if (offer.elements?.has(key)) {
    return SELECT_HINT;
  }
  const acts = new Set((offer.targets.get(key) ?? []).map((move) => confirmLabel(move, outcomeOf(move, context)?.effects[0].act ?? null)));
  return acts.size === 1 ? [...acts][0] : 'Choose';
}

// a picker's example names another of its ships; one that takes no fewer than several is told by them
function withShip(move: Move, key: string): Move {
  const pick = move.pick;
  const id = pick?.kind === 'ShipPick' && pick.min <= 1 ? pick.shipIds?.find((ship) => key === `ship:${ship}`) : undefined;
  return id !== undefined && move.event && pick?.component ? { ...move, event: { ...move.event, [pick.component]: [id] } } : move;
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

/** How a piece of the board or a mat takes part in the answers, the props of a target where it is lit. */
export function usePiece(piece: Piece | null) {
  const table = useTable();
  const { offer, onTarget } = useAnswering();
  const target: Target | null = piece && { type: 'piece', piece };
  const key = target ? targetKey(target) : '';
  const lit = offer.targets.has(key);
  return {
    lit,
    picked: offer.picked.has(key),
    hint: lit ? litHint(offer, key, table) : null,
    handlers:
      target && lit
        ? {
            role: 'button',
            onClick: (event: { clientX: number; clientY: number; stopPropagation(): void }) => {
              event.stopPropagation();
              onTarget(target, anchorOf(event));
            },
          }
        : {},
  };
}

export const AnsweringContext = createContext<Answering>({ offer: NO_OFFER, onTarget: () => {} });

export function useAnswering(): Answering {
  return useContext(AnsweringContext);
}

export function anchorOf(event: { clientX: number; clientY: number }): Anchor {
  return { x: event.clientX, y: event.clientY };
}
