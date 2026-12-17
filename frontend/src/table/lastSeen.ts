// How many of the log's entries the viewer had seen at his last move, or his last click on its "new" mark, per game and
// user, kept in this browser. Storage can be off or full (a private window, blocked site data): the table then simply
// forgets.
import type { LogEntry } from '../wire/types';

const PREFIX = 'frakkin:lastSeen:log:';

export function readLogSeen(gameId: string, userId: string | undefined): number | null {
  try {
    const value = window.localStorage.getItem(key(gameId, userId));
    return value === null || Number.isNaN(Number(value)) ? null : Number(value);
  } catch {
    return null;
  }
}

export function writeLogSeen(gameId: string, userId: string | undefined, value: number): void {
  try {
    window.localStorage.setItem(key(gameId, userId), String(value));
  } catch {
    // forgotten, see above
  }
}

function key(gameId: string, userId: string | undefined): string {
  return `${PREFIX}${gameId}:${userId ?? ''}`;
}

/** How many entries were recorded by a time, the server's: all of them without one, as on a first visit. */
export function entriesBy(log: LogEntry[], lastSeen: string | null): number {
  if (lastSeen === null) {
    return log.length;
  }
  const until = Date.parse(lastSeen);
  // an entry without a time is from before the times were kept
  const firstAfter = log.findIndex((entry) => !!entry.at && Date.parse(entry.at) > until);
  return firstAfter === -1 ? log.length : firstAfter;
}
