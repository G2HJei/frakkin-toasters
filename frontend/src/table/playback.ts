// The table plays what the game messages did one log line at a time, behind the live game (gameStore): each line shows
// with the game it tells, from the games the server sends between the lines of an update, and with the cards it moves
// (flights.ts). TablePlayback runs it, and whatever draws the table reads the game it shows here (useShown), never the
// live one. What the viewer may answer comes with the last line.
import { create } from 'zustand';
import { useMemo } from 'react';
import { asksTheSame, useGameStore } from '../live/gameStore';
import type { FactProjection, GameProjection, InputProjection, InterimProjection, LogEntry } from '../wire/types';
import type { FlyingCard } from './flights';
import type { LogLine, TurnStory } from './log/story';
import { useTable } from './tableContext';

/** What a game message brought. */
export interface Message {
  entries: LogEntry[];
  interim: InterimProjection[];
  game: GameProjection;
}

export interface Beat {
  // the line it shows, or none: the cards an entry moves that no line tells (a secret answer's), or a game without news
  line: LogLine | null;
  // lines that show with it and have no beat of their own: what a reconnect missed
  besides: string[];
  cards: FlyingCard[];
  // what happened in it, for the animations that tell what the two games alone don't
  facts: FactProjection[];
  // the game the table shows with it: its `input` is the last one asked before it, until the message's last beat
  game: GameProjection;
}

/** The game the table shows, and the one before it, from which it is animated: none for one that just shows. */
export interface Shown {
  game: GameProjection | null;
  previous: GameProjection | null;
  facts: FactProjection[];
  // counts the games shown, so each animation plays once
  version: number;
}

interface PlaybackState {
  story: TurnStory[];
  // how many entries of the log the story tells: it takes in a new one a moment later
  told: number;
  // the lines still to come
  hidden: ReadonlySet<string>;
  entering: string | null;
  // a replay went back, and has yet to show its first line: every line that shows has played out
  wentBack: boolean;
  // null until TablePlayback runs: the live game shows then
  shown: Shown | null;
  paused: boolean;
  // the lines a replay can start from
  played: ReadonlySet<string>;
  toLive(): void;
  togglePause(): void;
  replay(line: string): void;
}

export const idlePlayback = {
  story: [] as TurnStory[],
  told: Infinity,
  hidden: new Set<string>() as ReadonlySet<string>,
  entering: null as string | null,
  wentBack: false,
  shown: null as Shown | null,
  paused: false,
  played: new Set<string>() as ReadonlySet<string>,
  toLive: () => {},
  togglePause: () => {},
  replay: () => {},
};

export const usePlayback = create<PlaybackState>(() => idlePlayback);

const NO_FACTS: FactProjection[] = [];

/** What the table shows now, for its animations: the widgets read its game from the table's context. */
export function useShown(): Shown {
  const shown = usePlayback((state) => state.shown);
  const game = useGameStore((state) => state.game);
  const version = useGameStore((state) => state.version);
  const live = useMemo<Shown>(() => ({ game, previous: null, facts: NO_FACTS, version }), [game, version]);
  return shown ?? live;
}

/** Whether the table shows the live game, with nothing left to play. */
export function useIsLive(): boolean {
  const shown = usePlayback((state) => state.shown);
  const live = useGameStore((state) => state.game);
  return shown === null || shown.game === live;
}

/** How many entries of the log the table has played: those before the first one with a line still to come. */
export function usePlayedEntries(): number {
  const log = useGameStore((state) => state.log);
  const story = usePlayback((state) => state.story);
  const told = usePlayback((state) => state.told);
  const hidden = usePlayback((state) => state.hidden);
  return useMemo(() => {
    const waiting = new Set(hidden.size === 0 ? [] : storyLines(story).flatMap((line) => (hidden.has(line.key) ? [line.entry] : [])));
    const next = log.findIndex((entry) => waiting.has(entry));
    return next < 0 ? told : Math.min(next, told);
  }, [log, story, told, hidden]);
}

/**
 * The game for the table's context. The answers belong to the live game, so one the table has yet to play up to it asks
 * nothing, but for a pick he makes at once with others, which goes on as theirs come. What the viewer may do unasked stays while the table plays on, as whoever picks his cards ahead keeps his
 * picks while others answer, and goes as soon as the live game withdraws it.
 */
export function useShownGame(): GameProjection | null {
  const { game } = useShown();
  const live = useGameStore((state) => state.game);
  return useMemo(() => {
    if (!game || !live || game === live) {
      return game;
    }
    const mayAct = new Map((live.anytime ?? []).map((entry) => [entry?.player, entry]));
    return {
      ...game,
      input: asksTheSame(game, live) ? live.input : null,
      anytime: (game.anytime ?? []).flatMap((entry) => mayAct.get(entry?.player) ?? []),
      cardsAhead: game.cardsAhead ? live.cardsAhead : null,
    };
  }, [game, live]);
}

/**
 * What the game was last asked as far as the table shows it, also while it plays on and `useShownGame` asks nothing:
 * for what stays until the answer has played, as the hand a sandbox holds open.
 */
export function useLastInput(): InputProjection | null {
  const table = useTable();
  const shown = usePlayback((state) => state.shown);
  return (shown ? shown.game?.input : table.game?.input) ?? null;
}

/**
 * The beats of a game message: its new lines in order, each with the cards whose move it tells, by the fact that put a
 * card or else the one that took it, or else the first line of the entry that put it, and with the game as it stood once
 * what the line tells had happened. The cards of an entry without a line fly in a beat of their own, where its line
 * would be. The last beat shows the message's own game. A message without lines is one beat.
 *
 * @param before the game the message before it ended with
 */
export function beatsOf(message: Message, before: GameProjection, lines: LogLine[], cards: FlyingCard[]): Beat[] {
  const { entries, interim, game } = message;
  const tellings = tellingsOf(entries, lines, cards);
  if (tellings.length === 0) {
    return [{ line: null, besides: [], cards: [], facts: entries.flatMap(factsOf), game }];
  }
  const reached = placesOf(entries, tellings);
  let shown = before;
  let step = 0;
  let last: Place = [-1, 0];
  const facts = entries.flatMap((entry, at) => factsOf(entry).map((fact, index) => ({ fact, place: [at, index + 1] as Place })));
  return tellings.map(({ line, cards: own }, index) => {
    const place: Place = index === tellings.length - 1 ? END : reached[index];
    for (; step < interim.length && !isAfter([interim[step].entry, interim[step].facts], place); step++) {
      shown = patched(shown, interim[step]);
    }
    const told = facts.filter((one) => isAfter(one.place, last) && !isAfter(one.place, place)).map((one) => one.fact);
    last = place;
    return { line, besides: [], cards: own, facts: told, game: place === END ? game : shown };
  });
}

// a line, or none, with its cards, and the entry it stands for
interface Telling {
  line: LogLine | null;
  entry: LogEntry;
  cards: FlyingCard[];
}

function tellingsOf(entries: LogEntry[], lines: LogLine[], cards: FlyingCard[]): Telling[] {
  const tellings: Telling[] = [];
  const byFact = new Map<FactProjection, Telling>();
  const byEntry = new Map<LogEntry, Telling>();
  const ofEntry = new Map<LogEntry, LogLine[]>();
  lines.forEach((line) => ofEntry.set(line.entry, [...(ofEntry.get(line.entry) ?? []), line]));
  const add = (entry: LogEntry, line: LogLine | null) => {
    const telling: Telling = { line, entry, cards: [] };
    tellings.push(telling);
    line?.told.forEach((fact) => byFact.set(fact, telling));
    if (!byEntry.has(entry)) {
      byEntry.set(entry, telling);
    }
  };
  for (const entry of entries) {
    const own = ofEntry.get(entry) ?? [];
    if (own.length === 0) {
      add(entry, null);
    }
    own.forEach((line) => add(entry, line));
  }
  for (const card of cards) {
    (byFact.get(card.put) ?? byFact.get(card.took) ?? byEntry.get(card.entry))?.cards.push(card);
  }
  return tellings.filter((telling) => telling.line !== null || telling.cards.length > 0);
}

// How far into a message something stands: an entry, and how many of its facts.
type Place = readonly [entry: number, facts: number];
const END: Place = [Infinity, Infinity];

function isAfter(one: Place, other: Place): boolean {
  return one[0] > other[0] || (one[0] === other[0] && one[1] > other[1]);
}

// How far each line goes: to the last fact it tells, and the last line about an entry to the entry's end. A line never
// goes back behind the one before it.
function placesOf(entries: LogEntry[], tellings: Telling[]): Place[] {
  const ofFact = new Map(entries.flatMap((entry, at) => factsOf(entry).map((fact, index) => [fact, [at, index + 1] as Place])));
  const ofEntry = new Map(entries.map((entry, at) => [entry, at]));
  const told = tellings.map(({ line, entry }) => {
    const facts = (line?.told ?? []).flatMap((fact) => {
      const place = ofFact.get(fact);
      return place ? [place] : [];
    });
    return { facts, entries: new Set([ofEntry.get(entry) ?? 0, ...facts.map(([at]) => at)]) };
  });
  const lastAbout = new Map<number, number>();
  told.forEach((one, index) => one.entries.forEach((at) => lastAbout.set(at, index)));
  let reached: Place = [-1, 0];
  return told.map((one, index) => {
    const entry = Math.max(...one.entries);
    const place: Place = [entry, lastAbout.get(entry) === index ? Infinity : Math.max(0, ...one.facts.filter(([at]) => at === entry).map(([, count]) => count))];
    reached = isAfter(place, reached) ? place : reached;
    return reached;
  });
}

function patched(game: GameProjection, step: InterimProjection): GameProjection {
  const changed = (step.changed ?? []).map((name) => [name, step.game?.[name as keyof GameProjection]] as const);
  return { ...game, ...Object.fromEntries(changed) };
}

function factsOf(entry: LogEntry): FactProjection[] {
  return entry.kind === 'ScopeLog' ? (entry.facts ?? []) : [];
}

export function storyLines(story: TurnStory[]): LogLine[] {
  return story.flatMap((turn) => turn.steps.flatMap((step) => step.lines));
}
