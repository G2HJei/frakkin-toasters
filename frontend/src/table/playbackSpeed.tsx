import { useId } from 'react';
import { create } from 'zustand';
import { reducedMotion } from './motion';

/** How fast the table plays the lines of a move (playback.ts): 0.5×, 1× or 2×, or at once, as for who asked for less motion. */
export type PlaybackSpeed = '0.5' | '1' | '2' | 'INSTANT';

const SPEEDS: PlaybackSpeed[] = ['0.5', '1', '2', 'INSTANT'];
/** The speeds that play line by line, a button each beside the pause (PlaybackBar.tsx); "Instant" is only the settings'. */
export const LINE_SPEEDS: PlaybackSpeed[] = ['0.5', '1', '2'];
export const SPEED_LABELS: Record<PlaybackSpeed, string> = { '0.5': '0.5×', '1': '1×', '2': '2×', INSTANT: 'Instant' };
export const SPEED_TITLES: Record<PlaybackSpeed, string> = {
  '0.5': 'Each move plays line by line, half as fast',
  '1': 'Each move plays line by line with the log',
  '2': 'Each move plays line by line, twice as fast',
  INSTANT: 'Each move shows at once, without animations',
};
const KEY = 'frakkin:playback';

// kept in this browser for every game; storage can be off or full (a private window), and the table then forgets
function readSpeed(): PlaybackSpeed {
  try {
    const value = window.localStorage.getItem(KEY);
    return SPEEDS.find((speed) => speed === value) ?? '1';
  } catch {
    return '1';
  }
}

interface PlaybackSpeedState {
  speed: PlaybackSpeed;
  set(speed: PlaybackSpeed): void;
}

export const usePlaybackSpeed = create<PlaybackSpeedState>((set) => ({
  speed: readSpeed(),
  set: (speed) => {
    try {
      window.localStorage.setItem(KEY, speed);
    } catch {
      // forgotten, see above
    }
    set({ speed });
  },
}));

export function rateOf(speed: PlaybackSpeed): number {
  return speed === 'INSTANT' ? 1 : Number(speed);
}

/** Whether the table shows each message at once. */
export function showsAtOnce(): boolean {
  return reducedMotion() || usePlaybackSpeed.getState().speed === 'INSTANT';
}

/** 0.5×, 1×, 2×, Instant as one control, like the layout's. */
export function PlaybackSpeedSwitch() {
  const speed = usePlaybackSpeed((state) => state.speed);
  const name = useId();
  return (
    <div className="settings-row">
      <span>Playback</span>
      <div className="pass-modes" role="radiogroup" aria-label="Playback">
        {SPEEDS.map((option) => (
          <label key={option} className={option === speed ? 'on' : undefined} title={SPEED_TITLES[option]}>
            <input type="radio" name={name} value={option} checked={option === speed} onChange={() => usePlaybackSpeed.getState().set(option)} />
            {SPEED_LABELS[option]}
          </label>
        ))}
      </div>
    </div>
  );
}
