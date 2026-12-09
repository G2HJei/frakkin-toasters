import { useEffect, useState } from 'react';
import { clockHeading, gameTime, isoDuration } from '../../labels/clock';

const TICK = 1000;

export interface GameClockProps {
  startedAt: string | null;
  endedAt: string | null;
  // only while it shows: the settings are in the page all along
  ticking: boolean;
}

/**
 * How long the game has run: from its start to its ending, or to now while it runs. The time since the start is read
 * from the browser's clock, so a clock set wrong shifts it by as much (never below 0). Nothing before the start.
 */
export function GameClock({ startedAt, endedAt, ticking }: GameClockProps) {
  const [now, setNow] = useState(Date.now);
  const running = ticking && startedAt !== null && endedAt === null;
  useEffect(() => {
    if (!running) {
      return;
    }
    // the time it shows when it opens is now's, not the last time it was open
    setNow(Date.now());
    const timer = window.setInterval(() => setNow(Date.now()), TICK);
    return () => window.clearInterval(timer);
  }, [running]);

  if (startedAt === null) {
    return null;
  }
  const elapsed = (endedAt === null ? now : Date.parse(endedAt)) - Date.parse(startedAt);
  const heading = clockHeading(endedAt !== null);
  return (
    <div className="settings-row game-clock" role="timer" aria-label={heading}>
      <span>{heading}</span>
      <time dateTime={isoDuration(elapsed)}>{gameTime(elapsed)}</time>
    </div>
  );
}
