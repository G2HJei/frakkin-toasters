import { useEffect, useId, useRef } from 'react';
import { create } from 'zustand';
import yourMoveSound from './your-move.mp3';

export type SoundMode = 'MOVE' | 'TURN' | 'OFF';

const SOUND_MODES: SoundMode[] = ['MOVE', 'TURN', 'OFF'];
const MODE_LABELS: Record<SoundMode, string> = { MOVE: 'Every decision', TURN: 'Your turn', OFF: 'Off' };
const KEY = 'frakkin:sound';
const VOLUME = 0.6;

// kept in this browser for every game; storage can be off or full (a private window), and the table then forgets
function readMode(): SoundMode {
  try {
    const value = window.localStorage.getItem(KEY);
    return SOUND_MODES.find((mode) => mode === value) ?? 'TURN';
  } catch {
    return 'TURN';
  }
}

interface SoundState {
  mode: SoundMode;
  set(mode: SoundMode): void;
}

export const useSound = create<SoundState>((set) => ({
  mode: readMode(),
  set: (mode) => {
    try {
      window.localStorage.setItem(KEY, mode);
    } catch {
      // forgotten, see above
    }
    set({ mode });
  },
}));

// a browser refuses the sound before the page's first click
function play() {
  const audio = new Audio(yourMoveSound);
  audio.volume = VOLUME;
  audio.play().catch(() => {});
}

/**
 * The sound when the game comes to the viewer (every decision) or the turn passes to his seat, by the mode he picked, in
 * front or in the background. Each is `null` until the table has a game, so a page opened while the viewer is asked
 * stays quiet, and in a sandbox.
 */
export function useYourMoveSound(yourMove: boolean | null, yourTurn: boolean | null) {
  const was = useRef<{ yourMove: boolean | null; yourTurn: boolean | null }>({ yourMove: null, yourTurn: null });

  useEffect(() => {
    const before = was.current;
    was.current = { yourMove, yourTurn };
    // read when it changes, not followed: picking a mode plays its own preview
    const mode = useSound.getState().mode;
    const became = mode === 'MOVE' ? yourMove === true && before.yourMove === false : mode === 'TURN' && yourTurn === true && before.yourTurn === false;
    if (became) {
      play();
    }
  }, [yourMove, yourTurn]);
}

/**
 * Every decision, Your turn, Off as one control, like the auto-pass toggles'. Picking one that sounds plays it, which
 * also unlocks the sound in a browser that waits for a click.
 */
export function SoundSwitch() {
  const mode = useSound((state) => state.mode);
  const name = useId();
  return (
    <div className="settings-sound">
      <span>Sound</span>
      <div className="pass-modes" role="radiogroup" aria-label="Sound">
        {SOUND_MODES.map((option) => (
          <label key={option} className={option === mode ? 'on' : undefined}>
            <input
              type="radio"
              name={name}
              value={option}
              checked={option === mode}
              onChange={() => {
                useSound.getState().set(option);
                if (option !== 'OFF') {
                  play();
                }
              }}
            />
            {MODE_LABELS[option]}
          </label>
        ))}
      </div>
    </div>
  );
}
