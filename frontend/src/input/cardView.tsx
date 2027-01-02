import { create } from 'zustand';
import { useLayout } from '../table/layout';

/**
 * How the pickers show their cards: large in a row that scrolls sideways, small and all at once, or on one another, each
 * showing its top until it opens.
 */
export type CardView = 'CAROUSEL' | 'TILES' | 'STACK';

const NEXT: Record<CardView, CardView> = { CAROUSEL: 'TILES', TILES: 'STACK', STACK: 'CAROUSEL' };
const KEY = 'frakkin:pickerCards';

// kept in this browser for every game; storage can be off or full (a private window), and the table then forgets
function read(): CardView | null {
  try {
    const value = window.localStorage.getItem(KEY);
    return value !== null && value in NEXT ? (value as CardView) : null;
  } catch {
    return null;
  }
}

interface CardViewState {
  // null until the player picks one
  choice: CardView | null;
  set(choice: CardView): void;
}

export const useCardViewChoice = create<CardViewState>((set) => ({
  choice: read(),
  set: (choice) => {
    try {
      window.localStorage.setItem(KEY, choice);
    } catch {
      // forgotten, see above
    }
    set({ choice });
  },
}));

/** The view the player picked, else the layout's: a finger swipes a row, and a mouse opens the cards it goes over. */
export function useCardView(): CardView {
  const choice = useCardViewChoice((state) => state.choice);
  const phone = useLayout() === 'mobile';
  return choice ?? (phone ? 'CAROUSEL' : 'STACK');
}

export function useSmallCards(): boolean {
  return useCardView() === 'TILES';
}

/** Switches every picker to the next view. `rows`: where the answers are small, they are a row each instead of tiles. */
export function CardViewSwitch({ rows = false }: { rows?: boolean }) {
  const next = NEXT[useCardView()];
  const { label, title, icon } = next === 'TILES' && rows ? ROWS : LOOKS[next];
  return (
    <button type="button" className="link card-view" aria-label={label} title={title} onClick={() => useCardViewChoice.getState().set(next)}>
      <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true" focusable="false">
        <path d={icon} fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    </button>
  );
}

interface Look {
  label: string;
  title: string;
  icon: string;
}

const LOOKS: Record<CardView, Look> = {
  CAROUSEL: { label: 'Carousel', title: 'Show these cards large, in a row to scroll sideways', icon: 'M7 4h10v16H7zM2.5 7v10M21.5 7v10' },
  TILES: { label: 'Tiles', title: 'Show all these cards at once, small', icon: 'M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z' },
  STACK: { label: 'Stacked', title: 'Show these cards on one another, each opening as you point at it or tap it', icon: 'M8 3h8M6 7h12M4 11h16v10H4z' },
};
const ROWS: Look = { label: 'List', title: 'Show these answers as a list', icon: 'M4 6h16M4 12h16M4 18h16' };
