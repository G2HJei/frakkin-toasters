// The chat in the log (the settings' "Chat": "In the log"): each message goes after the last line of the entries the
// server says came before it. One without that place (from the lobby, from before the places were kept, or whose place an
// undo took back) goes by the server's times of both, which a journal entry keeps to the second: after the last line
// recorded at or before it. A line without a time, from a game stored before the times were kept, counts as before every
// message.
import type { ChatLine, LogEntry } from '../../wire/types';
import { characterChange, cylonRevealed, type LogLine } from './story';

export interface ChatPlaces {
  // said before the first line: in the lobby, or before anything the log tells
  leading: ChatLine[];
  // said after a line, by its key, and before the next one
  after: Map<string, ChatLine[]>;
}

/** @param log the entries the lines tell of */
export function placeChat(lines: LogLine[], messages: ChatLine[], log: LogEntry[]): ChatPlaces {
  const index = new Map(log.map((entry, at) => [entry, at]));
  const byEntry = placer(lines.map((line) => index.get(line.entry) ?? -1));
  const byTime = placer(lines.map((line) => timeOf(line.entry.at, -Infinity)));
  const leading: ChatLine[] = [];
  const after = new Map<string, ChatLine[]>();
  for (const message of messages) {
    const before = message.after === null ? byTime(timeOf(message.at, Infinity)) : byEntry(message.after - 1);
    if (before === 0) {
      leading.push(message);
    } else {
      const key = lines[before - 1].key;
      after.set(key, [...(after.get(key) ?? []), message]);
    }
  }
  return { leading, after };
}

/** Who said a message, as he was then. */
export interface Speaker {
  character: string | null;
  // he had revealed as a Cylon
  cylon: boolean;
}

export const NOBODY: Speaker = { character: null, cylon: false };

/**
 * The character the seat of a message's writer played when he said it, and whether he was a revealed Cylon: by the
 * facts in the entries before the message, as the log places it. The table's characters would name the messages of an
 * executed player by the one he chose next, and the lobby's by the one chosen at the setup.
 */
export function speakersOf(entries: LogEntry[]): (message: ChatLine) => Speaker {
  const byTime = placer(entries.map((entry) => timeOf(entry.at, -Infinity)));
  // each seat's characters, by how many entries come before the one that gave or took each
  const played = new Map<number, { from: number; character: string | null }[]>();
  // how many entries the log had once each seat revealed as a Cylon
  const revealed = new Map<number, number>();
  entries.forEach((entry, at) => {
    for (const fact of entry.kind === 'ScopeLog' ? (entry.facts ?? []) : []) {
      const change = characterChange(fact);
      if (change) {
        played.set(change.playerNumber, [...(played.get(change.playerNumber) ?? []), { from: at + 1, character: change.character }]);
      }
      const cylon = cylonRevealed(fact);
      if (cylon !== null && !revealed.has(cylon)) {
        revealed.set(cylon, at + 1);
      }
    }
  });
  return (message) => {
    if (message.playerNumber === null) {
      return NOBODY;
    }
    const before = message.after ?? byTime(timeOf(message.at, Infinity));
    return {
      character: played.get(message.playerNumber)?.findLast((change) => change.from <= before)?.character ?? null,
      cylon: (revealed.get(message.playerNumber) ?? Infinity) <= before,
    };
  };
}

// How many of the lines or entries at these places (their times, or their entries' indexes) a message comes after: the
// last one at or before it.
function placer(places: number[]): (said: number) => number {
  // the earliest place from each one on, which never decreases: those from the first one later than the message on all
  // come after it, even where the places go back
  const earliestFrom = new Array<number>(places.length);
  let earliest = Infinity;
  for (let at = places.length - 1; at >= 0; at--) {
    earliest = Math.min(earliest, places[at]);
    earliestFrom[at] = earliest;
  }
  return (said) => {
    let low = 0;
    let high = places.length;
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
