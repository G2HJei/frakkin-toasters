// Runs the playback (playback.ts): takes in what the game store got, shows the beats the player (player.ts) has come to,
// flies their cards (cardFlights.ts), animates whatever else changed (motion.ts) and lights what the line is about
// (spotlight.ts). Nothing animates where it can't be seen: who asked for less motion, or for "Instant", sees each message
// at once, and a tab in the background shows each line in its time without the animations. A log that isn't the one
// before it grown (an undo) shows at once too, in one step.
import { useLayoutEffect, useMemo, useRef } from 'react';
import { partArt, partIcon } from '../art/Words';
import { useGameStore } from '../live/gameStore';
import { useHotkey } from './hotkey';
import type { FactContext } from '../labels/facts';
import type { FactProjection, GameProjection, LogEntry } from '../wire/types';
import { isDestroyed } from '../labels/describe';
import { changesBetween, NO_CHANGES } from './changes';
import { fly, measure, prepare, type Places } from './cardFlights';
import { flightGroups, flyingCards } from './flights';
import { lengthOf } from './lengths';
import { logStory } from './log/story';
import { animateChanges, compare, marksNow, playingNow, settle, type Marks } from './motion';
import { beatsOf, idlePlayback, storyLines, usePlayback, type Beat, type Message } from './playback';
import { rateOf, showsAtOnce, usePlaybackSpeed } from './playbackSpeed';
import { Player } from './player';
import { attackOf, spotlight, trace } from './spotlight';
import type { TableContext } from './tableContext';

// A run of messages (the bots answer at once) is taken in together while the table plays: each time the story of the
// whole log is told anew.
const TAKE_EVERY = 200;

// what plays by the stylesheet once the pieces have arrived (--after-move)
const PLAY_AFTER = '.delta, .float-delta, .just-damaged, .just-critical, .die-tumble';

interface Run {
  player: Player;
  // the messages not taken in yet, the log taken in, and the game it ends with
  inbox: Message[];
  log: LogEntry[];
  game: GameProjection | null;
  takes: ReturnType<typeof setTimeout> | null;
  tookAt: number;
  // the beat the table is about to show, and how the table was before it: null while nothing animates
  next: { beat: Beat; joins: boolean; marks: Marks; places: Places } | null;
  // the last attack traced: the lines after its first tell its die and its hit
  traced: LogEntry | null;
}

/** @param names the table as the live game has it, which names and pictures the log */
export function TablePlayback({ names }: { names: TableContext }) {
  const layer = useRef<HTMLDivElement>(null);
  const log = useGameStore((state) => state.log);
  // each game message brings its own, a reveal's too, which is no new version of the game
  const fresh = useGameStore((state) => state.fresh);
  const shown = usePlayback((state) => state.shown);
  const words = useMemo<FactContext>(() => ({ ...names, artOf: partArt, iconOf: partIcon }), [names]);
  const telling = useRef({ words, sandbox: names.sandbox });
  telling.current = { words, sandbox: names.sandbox };
  const run = useRef<Run | null>(null);

  useLayoutEffect(() => {
    const started = start(() => take(started, telling.current));
    run.current = started;
    const unsubscribe = useGameStore.subscribe((state, previous) => {
      if (state.fresh !== previous.fresh && state.game) {
        started.inbox.push({ entries: state.fresh, interim: state.interim, game: state.game });
      }
    });
    const wake = () => {
      if (!document.hidden) {
        started.player.wake();
      }
    };
    document.addEventListener('visibilitychange', wake);
    const unsubscribeSpeed = usePlaybackSpeed.subscribe(({ speed }) => {
      if (speed === 'INSTANT') {
        toLive();
        started.player.restart(started.game);
        usePlayback.setState({ played: new Set<string>() });
      } else {
        started.player.setRate(rateOf(speed));
        keepPace();
      }
    });
    return () => {
      unsubscribe();
      unsubscribeSpeed();
      document.removeEventListener('visibilitychange', wake);
      stopTaking(started);
      started.player.restart(null);
      run.current = null;
      usePlayback.setState(idlePlayback);
    };
  }, []);

  useLayoutEffect(() => {
    const current = run.current;
    if (!current) {
      return;
    }
    const wait = current.player.busy ? current.tookAt + TAKE_EVERY - performance.now() : 0;
    if (wait <= 0) {
      take(current, telling.current);
    } else if (current.takes === null) {
      current.takes = setTimeout(() => take(current, telling.current), wait);
    }
  }, [log, fresh, words]);

  useLayoutEffect(() => {
    const current = run.current;
    const next = current?.next;
    if (!current || !next || !layer.current) {
      return;
    }
    current.next = null;
    const { beat, joins, marks, places } = next;
    const difference = compare(marks);
    const flights = prepare(beat.cards, places, difference.fresh);
    const groups = flightGroups(beat.cards).map((group) => group.flatMap((card) => flights.get(card) ?? []));
    const flying = [...flights.values()];
    const arrived = animateChanges(difference, {
      ...movesOf(beat.facts),
      flown: flying.flatMap(({ left }) => left ?? []),
      landing: flying.flatMap(({ tile }) => tile ?? []),
      landed: fly(
        layer.current,
        groups.filter((group) => group.length > 0),
      ),
    });
    // a beat that joins leaves what the running one plays as it is
    const length = lengthOf(beat, arrived, joins || !shown ? NO_CHANGES : changesBetween(shown.previous, shown.game, shown.facts));
    if (!joins) {
      document.querySelectorAll<HTMLElement | SVGElement>(PLAY_AFTER).forEach((one) => one.style.setProperty('--after-move', `${arrived}ms`));
      spotlight(beat.line, length);
      const attack = beat.line && attackOf(beat.line);
      if (attack && beat.line?.entry !== current.traced) {
        trace(attack);
      }
      current.traced = beat.line?.entry ?? null;
    }
    keepPace();
    current.player.lasts(length);
  }, [shown]);

  useHotkey('l', toLive);
  useHotkey('p', togglePause);
  return <div ref={layer} className="card-flights" aria-hidden="true" />;
}

function toLive() {
  usePlayback.getState().toLive();
}

function togglePause() {
  usePlayback.getState().togglePause();
}

// what plays keeps the speed of the lines
function keepPace() {
  const rate = rateOf(usePlaybackSpeed.getState().speed);
  playingNow()
    .filter((animation) => animation.playbackRate !== rate)
    .forEach((animation) => (animation.playbackRate = rate));
}

function start(takeAll: () => void): Run {
  const state = useGameStore.getState();
  const run: Run = {
    player: new Player({
      show: (beat, ahead, joins) => (joins ? join(run, beat) : show(run, beat, ahead)),
      rewind: (game, ahead) => rewind(run, game, ahead),
      inBackground: () => document.hidden,
    }),
    inbox: [],
    // the table opens with the game and the log as they are
    log: [],
    game: state.game,
    takes: null,
    tookAt: -TAKE_EVERY,
    next: null,
    traced: null,
  };
  run.player.restart(state.game);
  run.player.setRate(rateOf(usePlaybackSpeed.getState().speed));
  usePlayback.setState({
    shown: { game: state.game, previous: null, facts: [], version: state.version },
    toLive: () => {
      takeAll();
      if (run.player.ahead.length > 0) {
        settle();
        run.player.toLive();
        usePlayback.setState({ paused: false });
      }
    },
    togglePause: () => {
      const { player } = run;
      if (player.paused) {
        playingNow()
          .filter((animation) => animation.playState === 'paused')
          .forEach((animation) => animation.play());
        player.resume();
      } else if (player.ahead.length > 0) {
        player.pause();
        playingNow().forEach((animation) => animation.pause());
      }
      usePlayback.setState({ paused: player.paused });
    },
    replay: (line) => {
      takeAll();
      settle();
      run.player.replay(line);
      usePlayback.setState({ paused: run.player.paused });
    },
  });
  return run;
}

function show(run: Run, beat: Beat, ahead: Beat[]) {
  about(run, beat, false);
  usePlayback.setState(({ shown }) => ({
    shown: { game: beat.game, previous: shown?.game ?? null, facts: beat.facts, version: (shown?.version ?? 0) + 1 },
    hidden: linesOf(ahead),
    entering: beat.line?.key ?? null,
    played: new Set(run.player.played),
  }));
}

// back to an earlier game: nothing floats up for what that takes back
function rewind(run: Run, game: GameProjection, ahead: Beat[]) {
  about(run, { line: null, besides: [], cards: [], facts: [], game }, false);
  usePlayback.setState(({ shown }) => ({
    shown: { game, previous: null, facts: [], version: (shown?.version ?? 0) + 1 },
    hidden: linesOf(ahead),
    entering: null,
    played: new Set(run.player.played),
  }));
}

function join(run: Run, beat: Beat) {
  about(run, beat, true);
  const { game, facts } = beat;
  usePlayback.setState(({ shown }) => (shown ? { shown: { ...shown, game, facts: [...shown.facts, ...facts] }, hidden: new Set<string>() } : {}));
}

// A table that just opens shows as it is.
function about(run: Run, beat: Beat, joins: boolean) {
  const opens = !usePlayback.getState().shown?.game;
  const animates = !opens && !document.hidden && !showsAtOnce() && typeof document.body.animate === 'function';
  run.next = animates ? { beat, joins, marks: marksNow(true), places: measure() } : null;
}

// the marks of the pieces the facts move, in their order, and the ships they destroy
function movesOf(facts: FactProjection[]): { order: string[]; destroyed: Set<number> } {
  const order = new Set<string>();
  const destroyed = new Set<number>();
  for (const { fact } of facts.filter((one) => one.kind === 'Shown')) {
    if (fact?.kind === 'ShipFact.ShipMoved') {
      order.add(`ship:${fact.shipId}`);
      if (isDestroyed(fact.from, fact.to)) {
        destroyed.add(fact.shipId);
      }
    } else if (fact?.kind === 'PlayerFact.CharacterMoved') {
      order.add(`character:${fact.character}`);
    }
  }
  return { order: [...order], destroyed };
}

function take(run: Run, { words, sandbox }: { words: FactContext; sandbox: boolean }) {
  stopTaking(run);
  const state = useGameStore.getState();
  // an update's game comes right after it
  if (state.arriving.length > 0 || !state.game) {
    return;
  }
  run.tookAt = performance.now();
  const story = logStory(state.log, words);
  const lines = storyLines(story);
  const added = appended(run.log, state.log);
  const messages = run.inbox.splice(0);
  const before = run.game;
  run.log = state.log;
  run.game = state.game;
  if (!added || !before || showsAtOnce() || !sameViewer(before, state.game)) {
    settle();
    run.player.restart(state.game);
    if (usePlayback.getState().shown?.game !== state.game) {
      show(run, { line: null, besides: [], cards: [], facts: messages.flatMap(({ entries }) => entries.flatMap(factsOf)), game: state.game }, []);
    }
    usePlayback.setState({ story, hidden: new Set<string>(), entering: null, played: new Set<string>(), paused: false });
    return;
  }
  const beats: Beat[] = [];
  let game = before;
  for (const message of messages) {
    const own = new Set(message.entries);
    const cards = flyingCards(message.entries, {
      sandbox,
      asked: [askedIn(game), askedIn(message.game)].filter((player) => player !== null),
      president: presidentOf(message.game),
      mission: game.missions?.active ?? message.game.missions?.active ?? null,
    });
    beats.push(
      ...beatsOf(
        message,
        game,
        lines.filter((line) => own.has(line.entry)),
        cards,
      ),
    );
    own.forEach((entry) => added.delete(entry));
    game = message.game;
  }
  // what a reconnect missed came without games of its own
  const missed = lines.filter((line) => added.has(line.entry)).map((line) => line.key);
  usePlayback.setState({ story, hidden: new Set([...linesOf(run.player.ahead), ...linesOf(beats), ...missed]) });
  if (!run.player.add(beats, missed)) {
    usePlayback.setState({ hidden: new Set<string>() });
  }
}

function stopTaking(run: Run) {
  if (run.takes !== null) {
    clearTimeout(run.takes);
    run.takes = null;
  }
}

function linesOf(beats: Beat[]): Set<string> {
  return new Set(beats.flatMap((beat) => [...(beat.line ? [beat.line.key] : []), ...beat.besides]));
}

// The entries added at the end of the log, or null when it isn't the same log grown (an update and a reconnect keep the
// entries it had) or when it came whole into an empty table (a page opened).
function appended(before: LogEntry[], after: LogEntry[]): Set<LogEntry> | null {
  if (before.length === 0 || after.length < before.length || before.some((entry, index) => after[index] !== entry)) {
    return null;
  }
  return new Set(after.slice(before.length));
}

function factsOf(entry: LogEntry) {
  return entry.kind === 'ScopeLog' ? (entry.facts ?? []) : [];
}

// who takes a seat while he watches sees another log, and other cards
function sameViewer(one: GameProjection, other: GameProjection): boolean {
  return JSON.stringify(one.viewer) === JSON.stringify(other.viewer);
}

function presidentOf(game: GameProjection): number | null {
  return game.players?.find((player) => !!player.character && player.character === game.titles?.president)?.number ?? null;
}

/** Whom the game asks, as far as the viewer is shown: a sandbox's observer is shown the seat its user answers for, as the user is. */
export function askedIn(game: GameProjection | null): number | null {
  const input = game?.input;
  if (input?.kind === 'WaitingFor') {
    return game?.viewer?.kind === 'SandboxObserver' ? (input.players?.[0] ?? null) : null;
  }
  return input?.kind === 'Decide' || input?.kind === 'Choose' ? input.player : null;
}
