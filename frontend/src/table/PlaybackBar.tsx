// How far the table is behind the live game, the way there, a pause and the speeds, while the table plays on: under the
// turn's row, where nothing above them changes as it does, and in the mobile layout over its panels.
import { useGameStore } from '../live/gameStore';
import { lineText } from './log/story';
import { storyLines, useIsLive, usePlayback } from './playback';
import { LINE_SPEEDS, SPEED_LABELS, SPEED_TITLES, usePlaybackSpeed } from './playbackSpeed';

function useToCome(): string | null {
  const isLive = useIsLive();
  const lines = usePlayback((state) => state.hidden.size);
  const paused = usePlayback((state) => state.paused);
  const asks = useGameStore((state) => state.game?.viewer?.kind !== 'Sandbox' && (state.game?.input?.kind === 'Choose' || state.game?.input?.kind === 'Decide'));
  if (isLive) {
    return null;
  }
  const toCome = `${paused ? 'Paused, ' : ''}${lines === 0 ? 'the last moves' : `${lines} ${lines === 1 ? 'line' : 'lines'} to come`}`.replace(/^t/, 'T');
  return asks ? `${toCome}, then it is your move` : toCome;
}

// the speed's other choice, "Instant", is the settings'
function PlaybackControls() {
  const paused = usePlayback((state) => state.paused);
  const speed = usePlaybackSpeed((state) => state.speed);
  return (
    <span className="playback-controls">
      <button
        type="button"
        className="chip"
        aria-label={paused ? 'Play on' : 'Pause'}
        title={paused ? 'Play on (P)' : 'Pause (P)'}
        onClick={() => usePlayback.getState().togglePause()}
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d={paused ? 'M7 4l13 8-13 8z' : 'M6 5h4v14H6zM14 5h4v14h-4z'} />
        </svg>
      </button>
      <span className="playback-speeds" role="group" aria-label="Speed">
        {LINE_SPEEDS.map((option) => (
          <button
            key={option}
            type="button"
            className={`chip ${option === speed ? 'on' : ''}`.trim()}
            aria-pressed={option === speed}
            title={SPEED_TITLES[option]}
            onClick={() => usePlaybackSpeed.getState().set(option)}
          >
            {SPEED_LABELS[option]}
          </button>
        ))}
      </span>
    </span>
  );
}

function JumpToLive({ className }: { className: string }) {
  return (
    <button type="button" className={`${className} jump-to-live`} title="Show the game as it is now (L)" onClick={() => usePlayback.getState().toLive()}>
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M5 5l8 7-8 7zM15 5h3v14h-3z" />
      </svg>
      <span>Jump to live</span>
    </button>
  );
}

/** Under the turn's row, so that it stays where it is as the turn's cards come and go. */
export function PlaybackRow() {
  const toCome = useToCome();
  if (!toCome) {
    return null;
  }
  return (
    <div className="playback-row">
      <PlaybackControls />
      <JumpToLive className="chip" />
      <p role="status" className="to-come">
        {toCome}
      </p>
    </div>
  );
}

/**
 * The mobile layout's, with the line the table plays: over the top of the log and the chat, whose
 * newest lines are at their end, and over the bottom of the other panels, beside the switch.
 */
export function PlaybackBar({ top }: { top: boolean }) {
  const toCome = useToCome();
  const story = usePlayback((state) => state.story);
  const entering = usePlayback((state) => state.entering);
  if (!toCome) {
    return null;
  }
  const line = entering && storyLines(story).find((one) => one.key === entering);
  return (
    <div className={`playback-bar panel cf ${top ? 'at-top' : 'at-bottom'}`}>
      <p>
        {line && <span className="playback-line">{lineText(line)}</span>}
        <span className="muted">{toCome}</span>
      </p>
      <PlaybackControls />
      <JumpToLive className="option answer-row" />
    </div>
  );
}
