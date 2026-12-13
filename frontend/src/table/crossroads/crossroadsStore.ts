import { create } from 'zustand';
import type { CrossroadsStep } from '../../wire/types';
import { useTable } from '../tableContext';

interface CrossroadsState {
  // the Crossroads board in the main board's place
  shown: boolean;
  // switched to the main board by itself for an answer there, so it comes back once that is given
  aside: boolean;
  // the switches it made by itself, once each: as the cards are dealt, and as the Trial begins
  dealt: boolean;
  tried: boolean;
  // the phase's step at the last game: undefined before the first, null before the phase
  seen: CrossroadsStep | null | undefined;
  show(): void;
  hide(): void;
  toggle(): void;
  reset(): void;
}

const INITIAL = { shown: false, aside: false, dealt: false, tried: false, seen: undefined };

export const useCrossroads = create<CrossroadsState>((set) => ({
  ...INITIAL,
  show: () => set({ shown: true, aside: false }),
  hide: () => set({ shown: false, aside: false }),
  toggle: () => set((state) => ({ shown: !state.shown, aside: false })),
  reset: () => set(INITIAL),
}));

// Whether the board's column shows the Crossroads board: while the game has the phase, which an undo can take back.
export function useCrossroadsShown(): boolean {
  const shown = useCrossroads((state) => state.shown);
  const { game } = useTable();
  return shown && !!game?.ionianNebula?.crossroads?.step;
}
