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
  // a stack of ships that differ (civilian ships, a pile's pilots) clicked on the board, whose lit ships the popover offers
  // to pick from
  stack: { ids: number[]; anchor: Anchor } | null;
  pick(target: Target, anchor?: Anchor | null): void;
  // takes one pick away wherever it is, e.g. a ship the panel's picker lets go of
  unpick(target: Target): void;
  chooseInStack(ids: number[], anchor: Anchor): void;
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
  stack: null,
  pick: (target, anchor = null) => {
    const picked = get().picked;
    if (picked.some((candidate) => targetKey(candidate) === targetKey(target))) {
      set({ stack: null });
      return;
    }
    set({ picked: [...picked, target], anchor, picking: null, stack: null });
  },
  unpick: (target) => {
    const picked = get().picked.filter((candidate) => targetKey(candidate) !== targetKey(target));
    set({ picked, anchor: picked.length > 0 ? get().anchor : null, picking: null, stack: null });
  },
  chooseInStack: (ids, anchor) => set({ stack: { ids, anchor }, picking: null }),
  back: () => {
    if (get().stack) {
      set({ stack: null });
      return;
    }
    if (get().picking) {
      set({ picking: null });
      return;
    }
    const picked = get().picked.slice(0, -1);
    set({ picked, anchor: picked.length > 0 ? get().anchor : null });
  },
  clear: () => set({ picked: [], anchor: null, picking: null, stack: null }),
  startPick: (move) => set({ picking: move, stack: null }),
  sync: (version) => {
    if (get().version !== version) {
      set({ version, picked: [], anchor: null, picking: null, stack: null });
    }
  },
}));

// a new game message clears the picks before anything renders it
useGameStore.subscribe((state, previous) => {
  if (state.version !== previous.version) {
    useSelection.getState().sync(state.version);
  }
});
