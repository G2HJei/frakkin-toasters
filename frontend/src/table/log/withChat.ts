// The chat in the log (the settings' "Chat": "In the log"): each message goes after the last line recorded at or before
// it, by the server's times of both, which a journal entry keeps to the second. A line without a time, from a game
// stored before the times were kept, counts as before every message.
import type { ChatLine, LogEntry } from '../../wire/types';
import { characterChange, type LogLine } from './story';

export interface ChatPlaces {
  // said before the first line: in the lobby, or before anything the log tells
  leading: ChatLine[];
  // said after a line, by its key, and before the next one
  after: Map<string, ChatLine[]>;
}

export function placeChat(lines: LogLine[], messages: ChatLine[]): ChatPlaces {
  const place = placer(lines.map((line) => line.entry.at));
  const leading: ChatLine[] = [];
  const after = new Map<string, ChatLine[]>();
  for (const message of messages) {
    const before = place(message.at);
    if (before === 0) {
      leading.push(message);
    } else {
      const key = lines[before - 1].key;
      after.set(key, [...(after.get(key) ?? []), message]);
    }
  }
  return { leading, after };
}

/**
 * The character the seat of a message's writer played when he said it: by the facts that gave and took it in the
 * entries before the message, as the log places it. The table's characters would name the messages of an executed
 * player by the one he chose next, and the lobby's by the one chosen at the setup.
 */
export function charactersSaid(entries: LogEntry[]): (message: ChatLine) => string | null {
  const place = placer(entries.map((entry) => entry.at));
  // each seat's characters, by how many entries come before the one that gave or took each
  const played = new Map<number, { from: number; character: string | null }[]>();
  entries.forEach((entry, at) => {
    for (const fact of entry.kind === 'ScopeLog' ? (entry.facts ?? []) : []) {
      const change = characterChange(fact);
      if (change) {
        played.set(change.playerNumber, [...(played.get(change.playerNumber) ?? []), { from: at + 1, character: change.character }]);
      }
    }
  });
  return (message) => {
    if (message.playerNumber === null) {
      return null;
    }
    const before = place(message.at);
    return played.get(message.playerNumber)?.findLast((change) => change.from <= before)?.character ?? null;
  };
}

// How many of the entries recorded at these times a message comes after: the last one recorded at or before it, and a
// message without a time after every one.
function placer(times: (string | null)[]): (at: string | null) => number {
  // the earliest time from each entry on, which never decreases: the entries from the first one later than the message
  // on all come after it, even where the times go back
  const earliestFrom = new Array<number>(times.length);
  let earliest = Infinity;
  for (let at = times.length - 1; at >= 0; at--) {
    earliest = Math.min(earliest, timeOf(times[at], -Infinity));
    earliestFrom[at] = earliest;
  }
  return (at) => {
    const said = timeOf(at, Infinity);
    let low = 0;
    let high = times.length;
    while (low < high) {
      const middle = (low + high) >> 1;
      if (earliestFrom[middle] > said) {
        high = middle;
      } else {
        low = middle + 1;
      }
    }
    return low;
  };
}

function timeOf(at: string | null | undefined, without: number): number {
  const time = at ? Date.parse(at) : NaN;
  return Number.isNaN(time) ? without : time;
}
