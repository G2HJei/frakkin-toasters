import { useEffect, useState } from 'react';
import { Glyph } from '../../art/Glyph';
import { gameTime, isoDuration } from '../../labels/clock';
import { leftAt, useClock } from '../../live/clockStore';
import { useRoomStore } from '../../live/roomStore';
import { useInfoTip } from '../../pages/InfoTip';
import { useTable } from '../tableContext';

const SECOND = 1000;
const LOW = 5 * 60 * SECOND;

/**
 * What a seat has left of its time in a live game. Nothing in another game, nor at a bot's seat, which needs none.
 *
 * @param approximate whether to explain that another player's time is only about right
 */
export function SeatTimer({ seat, approximate }: { seat: number; approximate: boolean }) {
  const { left, running } = useTimeLeft(seat);
  const state = useTable().seatState(seat);
  const out = useRoomStore((store) => store.room?.outOfTime.includes(seat) ?? false);
  if (left === null || state === 'bot') {
    return null;
  }
  // rounded up, so that it reads 0 only once nothing is left
  const shown = Math.ceil(left / SECOND) * SECOND;
  const classes = ['seat-timer', running && 'running', left < LOW && 'low', out && 'out'].filter(Boolean).join(' ');
  return (
    <span className={classes}>
      <Glyph name="TIMER" />
      {out ? (
        'out of time'
      ) : (
        <time role="timer" aria-label="time left" dateTime={isoDuration(shown)}>
          {gameTime(shown)}
        </time>
      )}
      {approximate && !out && <Approximate />}
    </span>
  );
}

function Approximate() {
  const { anchor, tip } = useInfoTip<HTMLButtonElement>(
    <>
      About this much. While the game waits for someone in secret, everyone's time runs here, so that nobody can tell who
      is asked. It is set right at the start of each turn.
    </>,
  );
  return (
    // the mat under it may be a target
    <span onClick={(event) => event.stopPropagation()}>
      <button type="button" aria-label="Why this time is approximate" {...anchor}>
        i
      </button>
      {tip}
    </span>
  );
}

function useTimeLeft(seat: number): { left: number | null; running: boolean } {
  const clock = useClock();
  const [now, setNow] = useState(Date.now);
  const running = clock.left !== null && clock.ticking.includes(seat);
  useEffect(() => {
    if (!running) {
      return;
    }
    const timer = window.setInterval(() => setNow(Date.now()), SECOND);
    return () => window.clearInterval(timer);
  }, [running]);
  // the clock may have come after the last tick
  return { left: leftAt(clock, seat, Math.max(now, clock.at)), running };
}
