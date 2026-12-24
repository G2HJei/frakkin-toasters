// What the asked viewer picked so far, before anything is sent: the targets clicked on the board, the mats or the
// panel, and a shape being filled. It belongs to one game message: a new one clears it. "Back" and "Clear" take picks
// away; nothing reaches the engine until a move is sent.
import { create } from 'zustand';
import { useGameStore } from '../live/gameStore';
import { targetKey, type Move, type Target } from './answers';

export interface Anchor {
  x: number;
  y: number;
}

interface SelectionState {
  version: number;
  picked: Target[];
  // where the last click was, for the popover of the moves it left
  anchor: Anchor | null;
  picking: Move | null;
  // the ships an open picker of ships holds ("Authorization of Brutal Force"'s raiders), picked on the board or in the
  // panel: they fill its part instead of narrowing the moves
  pickedShips: number[];
  // a stack of ships that differ (civilian ships, a pile's pilots) clicked on the board, whose lit ships the popover offers
  // to pick from
  stack: { ids: number[]; anchor: Anchor } | null;
  // the answer under the pointer or the focus in the panel or a popover, whose ships, areas and players the board shows
  // as picked: what a click on it would pick
  hovered: Move | null;
  hover(move: Move | null): void;
  pick(target: Target, anchor?: Anchor | null): void;
  // takes one pick away wherever it is, e.g. a ship the panel's picker lets go of
  unpick(target: Target): void;
  chooseInStack(ids: number[], anchor: Anchor): void;
  pickShip(id: number): void;
  unpickShip(id: number): void;
  setPickedShips(ids: number[]): void;
  back(): void;
  clear(): void;
  startPick(move: Move | null): void;
  sync(version: number): void;
}

export const useSelection = create<SelectionState>((set, get) => ({
  version: 0,
  picked: [],
  anchor: null,
  picking: null,
  pickedShips: [],
  stack: null,
  hovered: null,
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
    set({ picked: [...picked, target], anchor, picking: null, pickedShips: [], stack: null, hovered: null });
  },
  unpick: (target) => {
    const picked = get().picked.filter((candidate) => targetKey(candidate) !== targetKey(target));
    set({ picked, anchor: picked.length > 0 ? get().anchor : null, picking: null, pickedShips: [], stack: null });
  },
  // an open picker of ships stays: the stack's ships go into it
  chooseInStack: (ids, anchor) => set({ stack: { ids, anchor } }),
  pickShip: (id) => {
    const ships = get().pickedShips;
    set({ pickedShips: ships.includes(id) ? ships : [...ships, id], stack: null });
  },
  unpickShip: (id) => set({ pickedShips: get().pickedShips.filter((candidate) => candidate !== id), stack: null }),
  setPickedShips: (ids) => set({ pickedShips: ids }),
  back: () => {
    if (get().stack) {
      set({ stack: null });
      return;
    }
    if (get().picking) {
      set({ picking: null, pickedShips: [] });
      return;
    }
    const picked = get().picked.slice(0, -1);
    set({ picked, anchor: picked.length > 0 ? get().anchor : null, hovered: null });
  },
  clear: () => set({ picked: [], anchor: null, picking: null, pickedShips: [], stack: null, hovered: null }),
  startPick: (move) => set({ picking: move, pickedShips: [], stack: null, hovered: null }),
  sync: (version) => {
    if (get().version !== version) {
      set({ version, picked: [], anchor: null, picking: null, pickedShips: [], stack: null, hovered: null });
    }
  },
}));

// a new game message clears the picks before anything renders it, unless it asks the viewer the same
useGameStore.subscribe((state, previous) => {
  if (state.asked !== previous.asked) {
    useSelection.getState().sync(state.asked);
  }
});
