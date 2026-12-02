// Plays the game messages one log line at a time (playback.ts): a new line shows in the log with the flights of the
// cards it moves (cardFlights.ts), and the next one waits until they have landed. The table shows a message at once;
// the log and the flights follow it. The lines of an update hide as it comes and wait for its game, which the cards
// fly by. A snapshot (a reconnect, an undo) and a log that came whole show at once.
import { useEffect, useLayoutEffect, useRef } from 'react';
import { useGameStore } from '../live/gameStore';
import type { GameProjection, LogEntry } from '../wire/types';
import { reducedMotion } from './board/motion';
import { dropLandings, fly, keepLandings, measure, prepare, type Flight, type Landing, type Places } from './cardFlights';
import { flightGroups, flyingCards, type FlyingCard } from './flights';
import { useLogStory } from './log/useLogStory';
import { beatsOf, gapOf, paceOf, storyLines, usePlayback } from './playback';
import { useTable } from './tableContext';

interface Step {
  line: string | null;
  groups: Flight[][];
}

interface Queue {
  // the log and the game message it has taken in
  log: LogEntry[];
  version: number;
  // the new lines whose game hasn't come yet
  pending: Set<string>;
  steps: Step[];
  landings: Landing[];
  timer: ReturnType<typeof setTimeout> | null;
  // when the line shown last has had its time
  free: number;
  root: HTMLElement | null;
}

export function TablePlayback() {
  const layer = useRef<HTMLDivElement>(null);
  const before = useRef<Places | null>(null);
  const table = useTable();
  const log = useGameStore((state) => state.log);
  const version = useGameStore((state) => state.version);
  const story = useLogStory(log);
  // the log the table opens with shows at once
  const queue = useRef<Queue>({ log, version, pending: new Set(), steps: [], landings: [], timer: null, free: 0, root: null });
  // a game message is in the store before React shows it
  useEffect(
    () =>
      useGameStore.subscribe((state, previous) => {
        if (state.version !== previous.version) {
          before.current = measure();
        }
      }),
    [],
  );
  useEffect(() => {
    const current = queue.current;
    return () => {
      clear(current);
      usePlayback.setState({ story: [], hidden: new Set<string>(), entering: null });
    };
  }, []);
  useLayoutEffect(() => {
    const current = queue.current;
    current.root = layer.current;
    // who asked for less motion sees the log at once, and no card flies
    const staggered = !reducedMotion();
    const flying = staggered && typeof current.root?.animate === 'function';
    if (log !== current.log) {
      const added = appended(current.log, log);
      current.log = log;
      if (added && staggered) {
        storyLines(story).forEach((line) => added.has(line.entry) && current.pending.add(line.key));
      } else {
        clear(current);
      }
    }
    if (version !== current.version) {
      current.version = version;
      const was = before.current;
      before.current = null;
      const { previous, fresh } = useGameStore.getState();
      if (!previous) {
        clear(current);
      } else {
        current.landings = keepLandings(current.landings, performance.now());
        const lines = storyLines(story).filter((line) => current.pending.has(line.key));
        current.pending.clear();
        const game = table.game;
        const president = game?.players?.find((player) => !!player.character && player.character === game.titles?.president)?.number ?? null;
        const asked = [askedIn(previous), table.askedPlayer].filter((player): player is number => player !== null);
        const cards = flying && was ? flyingCards(fresh, { sandbox: table.sandbox, asked, president }) : [];
        const flights = was && cards.length > 0 ? prepare(cards, was, current.landings) : new Map<FlyingCard, Flight>();
        for (const beat of beatsOf(fresh, lines, cards)) {
          const groups = flightGroups(beat.cards)
            .map((group) => group.flatMap((card) => flights.get(card) ?? []))
            .filter((group) => group.length > 0);
          if (beat.line !== null || groups.length > 0) {
            current.steps.push({ line: beat.line, groups });
          }
        }
      }
    }
    usePlayback.setState({ story, hidden: hiddenOf(current) });
    schedule(current);
  }, [story, version]); // eslint-disable-line react-hooks/exhaustive-deps -- the log and the table as each message shows
  return <div ref={layer} className="card-flights" aria-hidden="true" />;
}

function schedule(queue: Queue) {
  if (queue.timer === null && queue.steps.length > 0) {
    queue.timer = setTimeout(() => play(queue), Math.max(0, queue.free - performance.now()));
  }
}

function play(queue: Queue) {
  queue.timer = null;
  const step = queue.steps.shift();
  if (!step) {
    return;
  }
  const waiting = queue.steps.length + 1;
  const flights = queue.root && step.groups.length > 0 ? fly(queue.root, step.groups, paceOf(waiting)) : 0;
  queue.free = performance.now() + Math.max(gapOf(waiting), flights);
  usePlayback.setState({ hidden: hiddenOf(queue), entering: step.line });
  schedule(queue);
}

function clear(queue: Queue) {
  if (queue.timer !== null) {
    clearTimeout(queue.timer);
  }
  queue.timer = null;
  queue.pending.clear();
  queue.steps = [];
  dropLandings(queue.landings);
  queue.landings = [];
  queue.root?.replaceChildren();
}

function hiddenOf(queue: Queue): Set<string> {
  return new Set([...queue.pending, ...queue.steps.flatMap((step) => (step.line !== null ? [step.line] : []))]);
}

// The entries added at the end of the log, or null when it isn't the same log grown (an update keeps the entries it had)
// or when it came whole into an empty table (a page opened).
function appended(before: LogEntry[], after: LogEntry[]): Set<LogEntry> | null {
  if (before.length === 0 || after.length < before.length || before.some((entry, index) => after[index] !== entry)) {
    return null;
  }
  return new Set(after.slice(before.length));
}

function askedIn(game: GameProjection): number | null {
  return game.input?.kind === 'Decide' || game.input?.kind === 'Choose' ? game.input.player : null;
}
