// How far the table is behind the live game, the way there, a pause and the speed: in the decision panel, where the
// answers come once it has caught up, and over the mobile layout's other panels, which don't show the log beside them.
import { useGameStore } from '../live/gameStore';
import { lineText } from './log/story';
import { storyLines, useIsLive, usePlayback } from './playback';
import { SPEED_LABELS, usePlaybackSpeed } from './playbackSpeed';

function useToCome(): string | null {
  const isLive = useIsLive();
  const lines = usePlayback((state) => state.hidden.size);
  const paused = usePlayback((state) => state.paused);
  if (isLive) {
    return null;
  }
  return `${paused ? 'Paused, ' : ''}${lines === 0 ? 'the last moves' : `${lines} ${lines === 1 ? 'line' : 'lines'} to come`}`.replace(/^t/, 'T');
}

// the speed's other choice, "Instant", is the settings'
function PlaybackControls() {
  const paused = usePlayback((state) => state.paused);
  const speed = usePlaybackSpeed((state) => state.speed);
  const other = speed === '2' ? '1' : '2';
  return (
    <span className="playback-controls">
      <button type="button" className="chip" aria-label={paused ? 'Play on' : 'Pause'} title={paused ? 'Play on (P)' : 'Pause (P)'} onClick={() => usePlayback.getState().togglePause()}>
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d={paused ? 'M7 4l13 8-13 8z' : 'M6 5h4v14H6zM14 5h4v14h-4z'} />
        </svg>
      </button>
      <button
        type="button"
        className="chip"
        aria-label={`Play at ${SPEED_LABELS[other]}`}
        title={`Plays at ${SPEED_LABELS[speed]}: switch to ${SPEED_LABELS[other]}`}
        onClick={() => usePlaybackSpeed.getState().set(other)}
      >
        {SPEED_LABELS[speed]}
      </button>
    </span>
  );
}

function JumpToLive() {
  return (
    <button type="button" className="option answer-row jump-to-live" title="Show the game as it is now (L)" onClick={() => usePlayback.getState().toLive()}>
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M5 5l8 7-8 7zM15 5h3v14h-3z" />
      </svg>
      <span>Jump to live</span>
    </button>
  );
}

/** In the decision panel, in place of the answers. */
export function ToCome() {
  const toCome = useToCome();
  const asks = useGameStore((state) => state.game?.viewer?.kind !== 'Sandbox' && (state.game?.input?.kind === 'Choose' || state.game?.input?.kind === 'Decide'));
  return (
    toCome && (
      <div className="to-come">
        <div className="to-come-head">
          <p role="status">
            {toCome}
            {asks && ', then it is your move'}
          </p>
          <PlaybackControls />
        </div>
        <JumpToLive />
      </div>
    )
  );
}

/** Over the bottom of a panel, with the line the table plays. */
export function PlaybackBar() {
  const toCome = useToCome();
  const story = usePlayback((state) => state.story);
  const entering = usePlayback((state) => state.entering);
  if (!toCome) {
    return null;
  }
  const line = entering && storyLines(story).find((one) => one.key === entering);
  return (
    <div className="playback-bar panel cf">
      <p>
        {line && <span className="playback-line">{lineText(line)}</span>}
        <span className="muted">{toCome}</span>
      </p>
      <PlaybackControls />
      <JumpToLive />
    </div>
  );
}
