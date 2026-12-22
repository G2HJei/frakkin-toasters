import { useId, useSyncExternalStore } from 'react';
import { create } from 'zustand';
import { LayoutPicture } from './settings/LayoutPicture';
import { Setting } from './settings/Setting';

/**
 * Where the panels go around the board, which never gives way to them. Beside them the board is as high as the screen
 * and as wide as its picture then: "wide" gives the log a column of its own (styles.css: .table-main.wide), "sides" a
 * column on each side (.table-main), and "zoom board" keeps those two at their least widths and the board as wide as
 * they leave it, scrolling down its own column, though never more than twice as high as the screen, the sides taking the
 * rest (.table-main.zoom-board). Their columns grow only up to the widths their panels fill, the rest going into margins
 * outside them. "mobile" shows one panel at a time across the whole screen, the board as in the zoom
 * board's column, and a button picks which (.table-main.mobile, MobilePanels.tsx, as on a phone). "stacked" lays the
 * board across the screen and the panels under it, the page scrolling (.table-main.stacked): only when picked, Auto
 * never does.
 */
export type Layout = 'wide' | 'sides' | 'zoom-board' | 'mobile' | 'stacked';

/** The settings' "Layout": one of the layouts, or "Auto", which picks by the room the screen has. */
export type LayoutChoice = 'AUTO' | 'WIDE' | 'SIDES' | 'MOBILE' | 'STACKED' | 'ZOOM_BOARD';

const CHOICES: LayoutChoice[] = ['AUTO', 'WIDE', 'SIDES', 'MOBILE', 'STACKED', 'ZOOM_BOARD'];
const CHOICE_LABELS: Record<LayoutChoice, string> = { AUTO: 'Auto', WIDE: 'Wide', SIDES: 'Sides', MOBILE: 'Mobile', STACKED: 'Stacked', ZOOM_BOARD: 'Zoom board' };
const CHOICE_TITLES: Record<LayoutChoice, string> = {
  AUTO: 'Picks the layout that fits your screen',
  WIDE: 'The log in a column of its own',
  SIDES: 'A column on each side of the board',
  MOBILE: 'One panel at a time, picked with a button',
  STACKED: 'The board across the screen, the panels under it',
  ZOOM_BOARD: 'A larger board, scrolling between its columns',
};
const LAYOUTS: Record<Exclude<LayoutChoice, 'AUTO'>, Layout> = { WIDE: 'wide', SIDES: 'sides', MOBILE: 'mobile', STACKED: 'stacked', ZOOM_BOARD: 'zoom-board' };
const NO_ROOM = 'No room for it on this screen: the table lays out as Auto would until there is';
const KEY = 'frakkin:layout';

/**
 * How much of the screen's width a board as high as the screen leaves, which no media query can say: 3 where Auto gives
 * the log a column of its own, 2 for that layout at its columns' least widths, 1 for a column on each side, 0 for none.
 */
export type Space = 0 | 1 | 2 | 3;

const BOARD_RATIO = 2003 / 2317;
// the columns' least widths, gaps and padding (styles.css: 1040px for .table-main.wide, 688px for .table-main), and a
// little to spare
const WIDE = 1052;
const SIDES = 700;
// past its least widths, so its columns have room to grow
const AUTO_WIDE = 1180;

// the least space each layout takes, so none makes the board narrower than as high as the screen
const NEEDS: Record<Layout, Space> = { wide: 2, sides: 1, 'zoom-board': 1, mobile: 0, stacked: 0 };

export function spaceOf(width: number, height: number): Space {
  const beside = width - height * BOARD_RATIO;
  return beside >= AUTO_WIDE ? 3 : beside >= WIDE ? 2 : beside >= SIDES ? 1 : 0;
}

export function fits(choice: LayoutChoice, space: Space): boolean {
  return choice === 'AUTO' || space >= NEEDS[LAYOUTS[choice]];
}

/**
 * The layout chosen where the screen has room for it, else Auto's: the log's column where it has room to grow, then the
 * sides, then mobile, never stacked.
 */
export function layoutOf(choice: LayoutChoice, space: Space): Layout {
  if (choice !== 'AUTO' && fits(choice, space)) {
    return LAYOUTS[choice];
  }
  return space === 3 ? 'wide' : space > 0 ? 'sides' : 'mobile';
}

// kept in this browser for every game; storage can be off or full (a private window), and the table then forgets
function readChoice(): LayoutChoice {
  try {
    const value = window.localStorage.getItem(KEY);
    return CHOICES.find((choice) => choice === value) ?? 'AUTO';
  } catch {
    return 'AUTO';
  }
}

interface LayoutState {
  choice: LayoutChoice;
  set(choice: LayoutChoice): void;
}

export const useLayoutChoice = create<LayoutState>((set) => ({
  choice: readChoice(),
  set: (choice) => {
    try {
      window.localStorage.setItem(KEY, choice);
    } catch {
      // forgotten, see above
    }
    set({ choice });
  },
}));

function onResize(changed: () => void) {
  window.addEventListener('resize', changed);
  return () => window.removeEventListener('resize', changed);
}

function screenSpace(): Space {
  return spaceOf(window.innerWidth, window.innerHeight);
}

export function useLayout(): Layout {
  const choice = useLayoutChoice((state) => state.choice);
  return layoutOf(choice, useSyncExternalStore(onResize, screenSpace));
}

/**
 * The layouts as tiles, each a picture of where it puts the board and the panels. A layout the screen has no room for
 * can't be picked; one picked before keeps its place and comes back with the room.
 */
export function LayoutSwitch() {
  const choice = useLayoutChoice((state) => state.choice);
  const space = useSyncExternalStore(onResize, screenSpace);
  const name = useId();
  const titleOf = (option: LayoutChoice) => (fits(option, space) ? CHOICE_TITLES[option] : NO_ROOM);
  return (
    <Setting name="Layout" note={titleOf(choice)}>
      {(noteId) => (
        <div className="layout-tiles" role="radiogroup" aria-label="Layout" aria-describedby={noteId}>
          {CHOICES.map((option) => (
            <label key={option} className={option === choice ? 'layout-tile cf on' : 'layout-tile cf'} title={titleOf(option)}>
              <input
                type="radio"
                name={name}
                value={option}
                checked={option === choice}
                disabled={!fits(option, space)}
                onChange={() => useLayoutChoice.getState().set(option)}
              />
              <LayoutPicture layout={option === 'AUTO' ? layoutOf('AUTO', space) : LAYOUTS[option]} auto={option === 'AUTO'} />
              {CHOICE_LABELS[option]}
            </label>
          ))}
        </div>
      )}
    </Setting>
  );
}
