import { useEffect, useMemo, useRef, useState } from 'react';
import type { LogEntry } from '../../wire/types';
import { reducedMotion } from '../board/motion';
import type { TurnStory } from './story';

// the time between two new lines, shorter in a long run so that it takes about BATCH at most
const GAP = 1000;
const MIN_GAP = 100;
const BATCH = 5000;

/**
 * The lines of the entries an update added come in one after another rather than all at once: `hidden` holds the
 * ones still to come, `entering` the ones that came so, which slide in. A log that came whole (a reconnect, an undo)
 * and the log a panel opens with show at once.
 */
export function useStagger(log: LogEntry[], turns: TurnStory[]): { hidden: ReadonlySet<string>; entering: ReadonlySet<string> } {
  const [known, setKnown] = useState(log);
  const [queue, setQueue] = useState<string[]>([]);
  const entering = useRef(new Set<string>());
  const lastShown = useRef(0);
  let waiting = queue;
  if (log !== known) {
    const added = appended(known, log);
    waiting = added && !reducedMotion() ? [...queue, ...linesOf(turns, added)] : [];
    waiting.forEach((key) => entering.current.add(key));
    setKnown(log);
    setQueue(waiting);
  }
  useEffect(() => {
    if (queue.length === 0) {
      return;
    }
    const gap = Math.max(MIN_GAP, Math.min(GAP, BATCH / queue.length));
    const timer = setTimeout(
      () => {
        lastShown.current = Date.now();
        setQueue((current) => current.slice(1));
      },
      Math.max(0, lastShown.current + gap - Date.now()),
    );
    return () => clearTimeout(timer);
  }, [queue]);
  const hidden = useMemo(() => new Set(waiting), [waiting]);
  return { hidden, entering: entering.current };
}

// The entries added at the end of the log, or null when it isn't the same log grown (an update keeps the entries it had)
// or when it came whole into an empty panel (a page opened).
function appended(before: LogEntry[], after: LogEntry[]): Set<LogEntry> | null {
  if (before.length === 0 || after.length <= before.length || before.some((entry, index) => after[index] !== entry)) {
    return null;
  }
  return new Set(after.slice(before.length));
}

function linesOf(turns: TurnStory[], entries: Set<LogEntry>): string[] {
  return turns.flatMap((turn) => turn.steps.flatMap((step) => step.lines.filter((line) => entries.has(line.entry)).map((line) => line.key)));
}
