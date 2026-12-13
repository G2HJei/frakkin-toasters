import { create } from 'zustand';
import type { ShipBoard } from './layout';

interface ShipViewState {
  // the game the choice is kept for
  gameId: string | null;
  shown: ShipBoard;
  // the viewer swapped them since the table opened, so a board that comes fades in, but not the first
  swapped: boolean;
  load(gameId: string): void;
  swap(): void;
}

const PREFIX = 'frakkin:shipView:';
const DEFAULT: ShipBoard = 'DEMETRIUS';

/**
 * Which of Earth's two ship boards the ship box shows: the viewer's own choice, kept per game in this browser and never
 * sent. The table never swaps by itself, since a board that changed under the pointer would misdirect a click.
 */
export const useShipView = create<ShipViewState>((set, get) => ({
  gameId: null,
  shown: DEFAULT,
  swapped: false,
  load: (gameId) => set({ gameId, shown: read(gameId), swapped: false }),
  swap: () => {
    const shown: ShipBoard = get().shown === 'DEMETRIUS' ? 'REBEL_BASESTAR' : 'DEMETRIUS';
    set({ shown, swapped: true });
    write(get().gameId, shown);
  },
}));

// Storage can be off or full (a private window, blocked site data): the choice then lasts as long as the tab.
function read(gameId: string): ShipBoard {
  try {
    return window.localStorage.getItem(PREFIX + gameId) === 'REBEL_BASESTAR' ? 'REBEL_BASESTAR' : DEFAULT;
  } catch {
    return DEFAULT;
  }
}

function write(gameId: string | null, shown: ShipBoard): void {
  if (!gameId) {
    return;
  }
  try {
    if (shown === DEFAULT) {
      window.localStorage.removeItem(PREFIX + gameId);
    } else {
      window.localStorage.setItem(PREFIX + gameId, shown);
    }
  } catch {
    // forgotten with the tab, see above
  }
}
