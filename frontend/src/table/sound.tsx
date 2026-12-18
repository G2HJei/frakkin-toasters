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
 * choose his cards ahead, and again as it asks him. `waits` is `null` in a sandbox and until the table has a game, so a
 * page opened while the game waits for him stays quiet.
 */
export function useYourMoveSound(waits: Waits | null, on: boolean) {
  const was = useRef<Waits | null>(null);
  useEffect(() => {
    const began = waits !== null && waits !== 'NONE' && was.current !== null && waits !== was.current;
    was.current = waits;
    if (began && on && (document.hidden || !document.hasFocus())) {
      playYourMove();
    }
    // the setting is read as the wait begins: turning it on meanwhile plays its own preview
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [waits]);
}
