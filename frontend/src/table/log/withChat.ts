// The chat in the log (the settings' "Chat": "In the log"): each message goes after the last line recorded at or before
// it, by the server's times of both, which a journal entry keeps to the second. A line without a time, from a game
// stored before the times were kept, counts as before every message.
import type { ChatLine } from '../../wire/types';
import type { LogLine } from './story';

export interface ChatPlaces {
  // said before the first line: in the lobby, or before anything the log tells
  leading: ChatLine[];
  // said after a line, by its key, and before the next one
  after: Map<string, ChatLine[]>;
}

export function placeChat(lines: LogLine[], messages: ChatLine[]): ChatPlaces {
  // the earliest time from each line on, which never decreases: the lines from the first one later than the message
  // on all come after it, even where the times go back
  const earliestFrom = new Array<number>(lines.length);
  let earliest = Infinity;
  for (let at = lines.length - 1; at >= 0; at--) {
    earliest = Math.min(earliest, timeOf(lines[at].entry.at, -Infinity));
    earliestFrom[at] = earliest;
  }
  const leading: ChatLine[] = [];
  const after = new Map<string, ChatLine[]>();
  for (const message of messages) {
    // a message without a time comes after every line
    const said = timeOf(message.at, Infinity);
    let low = 0;
    let high = lines.length;
    while (low < high) {
      const middle = (low + high) >> 1;
      if (earliestFrom[middle] > said) {
        high = middle;
      } else {
        low = middle + 1;
      }
    }
    if (low === 0) {
      leading.push(message);
    } else {
      const key = lines[low - 1].key;
      after.set(key, [...(after.get(key) ?? []), message]);
    }
  }
  return { leading, after };
}

function timeOf(at: string | null | undefined, without: number): number {
  const time = at ? Date.parse(at) : NaN;
  return Number.isNaN(time) ? without : time;
}
