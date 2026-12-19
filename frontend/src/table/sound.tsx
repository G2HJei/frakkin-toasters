import { useEffect, useRef } from 'react';
import yourMoveSound from './your-move.mp3';

const VOLUME = 0.6;

// a browser refuses the sound before the page's first click
export function playYourMove() {
  const audio = new Audio(yourMoveSound);
  audio.volume = VOLUME;
  audio.play().catch(() => {});
}

// the game asks the viewer, or he may choose his cards ahead for the skill check under way
export type Waits = 'MOVE' | 'CARDS_AHEAD' | 'NONE';

/**
 * The sound when the game comes to the viewer while he looks elsewhere, if he has it on (the settings page): as he may
 * choose his cards ahead, and again as it asks him. If he still looked at the table then, which may have lines to play
 * until it shows what he is asked (`shows`), it sounds as it does if he looks elsewhere by then. `waits` is `null` in a
 * sandbox and until the table has a game, so a page opened while the game waits for him stays quiet.
 */
export function useYourMoveSound(waits: Waits | null, on: boolean, shows = true) {
  const was = useRef<Waits | null>(null);
  const due = useRef(false);
  useEffect(() => {
    if (waits !== was.current) {
      due.current = waits !== null && waits !== 'NONE' && was.current !== null;
      was.current = waits;
    }
    if (due.current && on && (document.hidden || !document.hasFocus())) {
      due.current = false;
      playYourMove();
    }
    if (shows) {
      due.current = false;
    }
    // the setting is read as the wait begins or shows: turning it on meanwhile plays its own preview
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [waits, shows]);
}
