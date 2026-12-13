import { create } from 'zustand';
import type { CrossroadsStep } from '../../wire/types';

interface CrossroadsState {
  open: boolean;
  // closed by itself for an answer on the main board, so it opens again once that is given
  aside: boolean;
  // the openings it made by itself, once each: as the cards are dealt, and as the Trial begins
  dealt: boolean;
  tried: boolean;
  // the phase's step at the last game: undefined before the first, null before the phase
  seen: CrossroadsStep | null | undefined;
  show(): void;
  hide(): void;
  toggle(): void;
  reset(): void;
}

const INITIAL = { open: false, aside: false, dealt: false, tried: false, seen: undefined };

export const useCrossroads = create<CrossroadsState>((set) => ({
  ...INITIAL,
  show: () => set({ open: true, aside: false }),
  hide: () => set({ open: false, aside: false }),
  toggle: () => set((state) => ({ open: !state.open, aside: false })),
  reset: () => set(INITIAL),
}));

// the same function from render to render, as the dialog's onClose must be
export function hideCrossroads() {
  useCrossroads.getState().hide();
}
