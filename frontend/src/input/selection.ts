// What the asked viewer picked so far, before anything is sent: the targets clicked on the board, the mats or the
// panel, and a shape being filled. It belongs to one game message: a new one clears it. "Back" and "Clear" take picks
// away; nothing reaches the engine until a move is sent.
import { useEffect } from 'react';
import { create } from 'zustand';
import { useGameStore } from '../live/gameStore';
import { targetKey, type Move, type Target } from './answers';

export interface Anchor {
  x: number;
  y: number;
}

/** The move a click on the board or a mat would send, which waits for its confirmation. */
export interface Asking {
  // a number of its own per click: one on the same target asks anew
  id: number;
  move: Move;
  target: Target;
  anchor: Anchor | null;
}

interface SelectionState {
  version: number;
  picked: Target[];
  // where the last click was, for the popover of the moves it left
  anchor: Anchor | null;
  picking: Move | null;
  // the positions of the elements an open picker holds ("Authorization of Brutal Force"'s raiders, the cards of a
  // discard), picked on the board, in the hand or in the panel: they fill its part instead of narrowing the moves
  filled: number[];
  // a stack of ships that differ (civilian ships, a pile's pilots) clicked on the board, whose lit ships the popover offers
  // to pick from
  stack: { ids: number[]; anchor: Anchor } | null;
  // the answer under the pointer or the focus in the panel or a popover, whose ships, areas and players the board shows
  // as picked: what a click on it would pick
  hovered: Move | null;
  // the whole answer an open picker holds, which its button would send
  chosen: Move | null;
  // the picks stay under it: a cancel is back where the click was made
  asking: Asking | null;
  hover(move: Move | null): void;
  pick(target: Target, anchor?: Anchor | null): void;
  // takes one pick away wherever it is, e.g. a ship the panel's picker lets go of
  unpick(target: Target): void;
  chooseInStack(ids: number[], anchor: Anchor): void;
  fill(at: number, anchor?: Anchor | null): void;
  unfill(at: number): void;
  setFilled(positions: number[]): void;
  back(): void;
  clear(): void;
  startPick(move: Move | null): void;
  ask(move: Move, target: Target, anchor: Anchor | null): void;
  cancel(): void;
  sync(version: number): void;
}

let asked = 0;

export const useSelection = create<SelectionState>((set, get) => ({
  version: 0,
  picked: [],
  anchor: null,
  picking: null,
  filled: [],
  stack: null,
  hovered: null,
  chosen: null,
  asking: null,
  hover: (move) => {
    if (get().hovered !== move) {
      set({ hovered: move });
    }
  },
  pick: (target, anchor = null) => {
    const picked = get().picked;
    if (picked.some((candidate) => targetKey(candidate) === targetKey(target))) {
      set({ stack: null });
      return;
    }
    set({ picked: [...picked, target], anchor, picking: null, filled: [], stack: null, hovered: null });
  },
  unpick: (target) => {
    const picked = get().picked.filter((candidate) => targetKey(candidate) !== targetKey(target));
    set({ picked, anchor: picked.length > 0 ? get().anchor : null, picking: null, filled: [], stack: null });
  },
  // an open picker of ships stays: the stack's ships go into it
  chooseInStack: (ids, anchor) => set({ stack: { ids, anchor } }),
  fill: (at, anchor = null) => {
    const filled = get().filled;
    set({ filled: filled.includes(at) ? filled : [...filled, at], anchor: anchor ?? get().anchor, stack: null });
  },
  unfill: (at) => set({ filled: get().filled.filter((candidate) => candidate !== at), stack: null }),
  setFilled: (positions) => set({ filled: positions }),
  back: () => {
    if (get().stack) {
      set({ stack: null });
      return;
    }
    if (get().picking) {
      set({ picking: null, filled: [] });
      return;
    }
    const picked = get().picked.slice(0, -1);
    set({ picked, anchor: picked.length > 0 ? get().anchor : null, hovered: null });
  },
  clear: () => set({ picked: [], anchor: null, picking: null, filled: [], stack: null, hovered: null, asking: null }),
  // the ships picked before it opened are in it already
  startPick: (move) => {
    const pick = move?.pick?.kind === 'ShipPick' ? move.pick : null;
    const ships = get().picked.flatMap((target) => (target.type === 'ship' ? [(pick?.shipIds ?? []).indexOf(target.id)] : []));
    set({ picking: move, filled: ships.filter((at) => at >= 0).slice(0, pick?.max ?? 0), stack: null, hovered: null });
  },
  ask: (move, target, anchor) => set({ asking: { id: ++asked, move, target, anchor }, stack: null, hovered: null }),
  cancel: () => set({ asking: null }),
  sync: (version) => {
    if (get().version !== version) {
      set({ version, picked: [], anchor: null, picking: null, filled: [], stack: null, hovered: null, asking: null });
    }
  },
}));

/** Tells the table the whole answer a picker holds, which it shows as long as the picker does. */
export function useChosen(move: Move | null) {
  const key = move && JSON.stringify([move.option, move.event]);
  useEffect(() => {
    if (!move) {
      return;
    }
    useSelection.setState({ chosen: move });
    // another picker's may have come since
    return () => useSelection.setState((state) => (state.chosen === move ? { chosen: null } : {}));
    // the picker makes the move anew each time it renders
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);
}

// a new game message clears the picks before anything renders it, unless it asks the viewer the same
useGameStore.subscribe((state, previous) => {
  if (state.asked !== previous.asked) {
    useSelection.getState().sync(state.asked);
  }
});
