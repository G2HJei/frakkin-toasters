// Plays the beats (playback.ts) one after another, each once the one before has had its time: one list of beats and a
// cursor, without React or the DOM. It never skips ahead by itself, whatever comes meanwhile: only toLive does, which is
// the viewer's button. What it played stays in the list, so a replay only moves the cursor back.
import { lengthOf } from './lengths';
import type { Beat } from './playback';
import type { GameProjection } from '../wire/types';

export interface Stage {
  /**
   * Shows the table as the beat leaves it. `ahead` are the beats still to come. A beat that `joins` the one before
   * leaves what that one animates running.
   */
  show(beat: Beat, ahead: Beat[], joins: boolean): void;
  /** Takes the table back to an earlier game, in one step. */
  rewind(game: GameProjection, ahead: Beat[]): void;
  /** Whether the tab is in the background, whose timers the browser slows to one a minute. */
  inBackground(): boolean;
}

// how many lines back a replay may go
export const KEPT = 400;
// between going back and the line replayed, unless the pieces take longer to go back
const REWIND = 700;

export class Player {
  // played, then to come
  private beats: Beat[] = [];
  private next = 0;
  // the game before the first of them
  private start: GameProjection | null = null;
  // when the beat shown last has had its time, or how long it still has while paused
  private free = 0;
  private left: number | null = null;
  private timer: ReturnType<typeof setTimeout> | null = null;
  private rate = 1;

  constructor(private readonly stage: Stage) {}

  get ahead(): Beat[] {
    return this.beats.slice(this.next);
  }

  /** The lines a replay can start from. */
  get played(): string[] {
    return this.beats.slice(0, this.next).flatMap((beat) => beat.line?.key ?? []);
  }

  /** Whether a beat that comes now would have to wait. */
  get busy(): boolean {
    return this.next < this.beats.length || this.left !== null || this.free > performance.now();
  }

  get paused(): boolean {
    return this.left !== null;
  }

  /**
   * @param besides lines without a beat, which come with the last one
   * @return whether they wait for one
   */
  add(beats: Beat[], besides: string[] = []): boolean {
    if (!this.busy) {
      this.free = performance.now();
    }
    this.beats = [...this.beats, ...beats];
    const last = this.beats.length - 1;
    const waits = last >= this.next;
    if (besides.length > 0 && waits) {
      this.beats[last] = { ...this.beats[last], besides: [...this.beats[last].besides, ...besides] };
    }
    this.advance(false);
    return waits;
  }

  /** The beat shown takes so long: the table tells as it shows it, once it has laid out what moves. */
  lasts(duration: number) {
    const time = duration / this.rate;
    if (this.left !== null) {
      this.left = Math.max(this.left, time);
      return;
    }
    this.free = Math.max(this.free, performance.now() + time);
    this.advance(false);
  }

  /** Shows all that is to come as one step. */
  toLive() {
    const beats = this.ahead;
    this.stopTimer();
    this.left = null;
    this.free = 0;
    this.next = this.beats.length;
    if (beats.length > 0) {
      this.stage.show({ ...beats[beats.length - 1], line: null, besides: [], cards: [], facts: beats.flatMap((beat) => beat.facts) }, [], false);
    }
  }

  /** Goes back to before a line it played, and plays on from it. */
  replay(line: string) {
    const at = this.beats.findIndex((beat, index) => index < this.next && beat.line?.key === line);
    const before = this.beats[at - 1]?.game ?? this.start;
    if (at < 0 || !before) {
      return;
    }
    this.left = null;
    this.next = at;
    this.free = performance.now() + REWIND / this.rate;
    this.stage.rewind(before, this.ahead);
    this.advance(false);
  }

  pause() {
    if (this.left === null) {
      this.left = Math.max(0, this.free - performance.now());
      this.stopTimer();
    }
  }

  resume() {
    if (this.left !== null) {
      this.free = performance.now() + this.left;
      this.left = null;
      this.advance(false);
    }
  }

  /** How fast it plays from now on, the running beat too. */
  setRate(rate: number) {
    const slower = this.rate / rate;
    this.rate = rate;
    if (this.left !== null) {
      this.left *= slower;
      return;
    }
    const now = performance.now();
    this.free = now + Math.max(0, this.free - now) * slower;
    this.advance(false);
  }

  /** The tab came back from the background. */
  wake() {
    this.advance(true);
  }

  /** Drops all it holds: the table shows this game, as one step or as it opens. */
  restart(game: GameProjection | null) {
    this.stopTimer();
    this.beats = [];
    this.next = 0;
    this.start = game;
    this.left = null;
    this.free = 0;
  }

  // A beat without a length shows with the next one, or joins the one that runs if it is the last. Late: the timer may
  // have come long after its time, so the beats whose time is over by now show with the next one too.
  private advance(late: boolean) {
    this.stopTimer();
    if (this.left !== null || this.next >= this.beats.length) {
      return;
    }
    const now = performance.now();
    if (this.free > now) {
      const only = this.beats[this.next];
      if (this.next === this.beats.length - 1 && lengthOf(only) === 0) {
        this.next++;
        this.stage.show(only, [], true);
        return;
      }
      this.timer = setTimeout(() => this.advance(this.stage.inBackground()), this.free - now);
      return;
    }
    const due: Beat[] = [];
    this.free = late ? this.free : now;
    let length: number;
    do {
      const beat = this.beats[this.next++];
      due.push(beat);
      length = lengthOf(beat) / this.rate;
      this.free += length;
    } while (this.next < this.beats.length && (length === 0 || this.free <= now));
    this.forget();
    this.stage.show({ ...due[due.length - 1], facts: due.flatMap((beat) => beat.facts) }, this.ahead, false);
    this.advance(false);
  }

  // the beats too far back for a replay
  private forget() {
    let first = this.next;
    for (let lines = 0; first > 0 && lines < KEPT; first--) {
      lines += this.beats[first - 1].line ? 1 : 0;
    }
    if (first > 0) {
      this.start = this.beats[first - 1].game;
      this.beats = this.beats.slice(first);
      this.next -= first;
    }
  }

  private stopTimer() {
    if (this.timer !== null) {
      clearTimeout(this.timer);
      this.timer = null;
    }
  }
}
