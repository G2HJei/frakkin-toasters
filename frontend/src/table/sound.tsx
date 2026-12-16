import { useEffect, useRef } from 'react';
import yourMoveSound from './your-move.mp3';

const VOLUME = 0.6;

// a browser refuses the sound before the page's first click
export function playYourMove() {
  const audio = new Audio(yourMoveSound);
  audio.volume = VOLUME;
  audio.play().catch(() => {});
}

/**
 * The sound when the game comes to the viewer while he looks elsewhere, if he has it on (the settings page). `waits`:
 * the game asks him, or he may choose his cards ahead for the skill check under way; `null` in a sandbox and until the
 * table has a game, so a page opened while the game waits for him stays quiet.
 */
export function useYourMoveSound(waits: boolean | null, on: boolean) {
  const was = useRef<boolean | null>(null);
  useEffect(() => {
    const began = waits === true && was.current === false;
    was.current = waits;
    if (began && on && (document.hidden || !document.hasFocus())) {
      playYourMove();
    }
    // the setting is read as the wait begins: turning it on meanwhile plays its own preview
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [waits]);
}
