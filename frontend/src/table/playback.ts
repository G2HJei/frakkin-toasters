// The table plays what the game messages did one log line at a time: a new line shows with the cards it moves
// (flights.ts), and the next one waits until they have landed and the line has had its moment. TablePlayback runs the
// queue, and the log (LogPanel) shows the lines it has reached.
import { create } from 'zustand';
import type { FactProjection, LogEntry } from '../wire/types';
import type { FlyingCard } from './flights';
import type { LogLine, TurnStory } from './log/story';

// how long a line shows before the next, shorter in a long run so that the run takes about BATCH
const GAP = 1000;
const MIN_GAP = 100;
const BATCH = 5000;
// the cards of a long run fly faster, down to this share of their time
const MIN_PACE = 0.4;

export interface Beat {
  // the line it shows, or none: the cards an entry moves that no line tells (a secret answer's)
  line: string | null;
  cards: FlyingCard[];
}

interface PlaybackState {
  story: TurnStory[];
  // the new lines still to come
  hidden: ReadonlySet<string>;
  // the line that just came, which slides in
  entering: string | null;
}

export const usePlayback = create<PlaybackState>(() => ({ story: [], hidden: new Set<string>(), entering: null }));

/** How long a line shows before the next, the flights of its cards aside, while `waiting` lines are still to come. */
export function gapOf(waiting: number): number {
  return Math.max(MIN_GAP, Math.min(GAP, BATCH / Math.max(waiting, 1)));
}

/** The share of their time the cards of a line fly in, while `waiting` lines are still to come. */
export function paceOf(waiting: number): number {
  return Math.max(MIN_PACE, gapOf(waiting) / GAP);
}

/**
 * The beats of the entries a game message brought: their new lines in order, each with the cards whose move it tells,
 * by the fact that put a card or else the one that took it, or else the first line of the entry that put it. The cards
 * of an entry without a line fly in a beat of their own, where its line would be.
 */
export function beatsOf(entries: LogEntry[], lines: LogLine[], cards: FlyingCard[]): Beat[] {
  const beats: Beat[] = [];
  const byFact = new Map<FactProjection, Beat>();
  const byEntry = new Map<LogEntry, Beat>();
  const ofEntry = new Map<LogEntry, LogLine[]>();
  lines.forEach((line) => ofEntry.set(line.entry, [...(ofEntry.get(line.entry) ?? []), line]));
  const add = (entry: LogEntry, line: LogLine | null) => {
    const beat: Beat = { line: line?.key ?? null, cards: [] };
    beats.push(beat);
    line?.told.forEach((fact) => byFact.set(fact, beat));
    if (!byEntry.has(entry)) {
      byEntry.set(entry, beat);
    }
  };
  for (const entry of entries) {
    const own = ofEntry.get(entry) ?? [];
    ofEntry.delete(entry);
    if (own.length === 0) {
      add(entry, null);
    }
    own.forEach((line) => add(entry, line));
  }
  // the lines of entries the message didn't bring, which there are none of, still come
  ofEntry.forEach((own, entry) => own.forEach((line) => add(entry, line)));
  for (const card of cards) {
    (byFact.get(card.put) ?? byFact.get(card.took) ?? byEntry.get(card.entry))?.cards.push(card);
  }
  return beats.filter((beat) => beat.line !== null || beat.cards.length > 0);
}

/** The lines of the story, in order. */
export function storyLines(story: TurnStory[]): LogLine[] {
  return story.flatMap((turn) => turn.steps.flatMap((step) => step.lines));
}
