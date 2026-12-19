import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { FlyingCard } from './flights';
import type { LogLine } from './log/story';
import { lengthOf } from './lengths';
import type { Beat } from './playback';
import { KEPT, Player } from './player';
import type { GameProjection } from '../wire/types';

let background = false;
let shown: string[] = [];
let ahead = 0;
const stage = {
  show: (beat: Beat, rest: Beat[], joins: boolean) => {
    shown.push([joins ? '+' : (beat.line?.key ?? '-'), ...beat.facts].join(' '));
    ahead = rest.length;
  },
  rewind: (game: GameProjection, rest: Beat[]) => {
    shown.push(`< ${game.turn}`);
    ahead = rest.length;
  },
  inBackground: () => background,
};

function beat(key: string | null, fields: Partial<Beat> = {}): Beat {
  return { line: key === null ? null : ({ key, words: [{ text: 'a line' }] } as LogLine), besides: [], cards: [], facts: [`(${key ?? '-'})`], game: { turn: `after ${key}` }, ...fields } as unknown as Beat;
}

function beats(...keys: (string | null)[]): Beat[] {
  return keys.map((key) => beat(key));
}

// every line here has the same words
const LINE = lengthOf(beat('a'));

beforeEach(() => {
  vi.useFakeTimers();
  background = false;
  shown = [];
  ahead = 0;
});

afterEach(() => {
  vi.useRealTimers();
});

describe('Player', () => {
  it('shows a line at once when nothing plays, and each next one when the one before had its time', () => {
    const player = new Player(stage);
    player.add(beats('a', 'b'));
    expect(shown).toEqual(['a (a)']);
    expect(ahead).toBe(1);

    vi.advanceTimersByTime(LINE - 1);
    expect(shown).toHaveLength(1);
    vi.advanceTimersByTime(1);
    expect(shown).toEqual(['a (a)', 'b (b)']);
  });

  it('plays on in order whatever comes meanwhile, never faster', () => {
    const player = new Player(stage);
    player.add(beats('a'));
    vi.advanceTimersByTime(LINE / 2);
    player.add(beats('b', 'c'));
    player.add(beats('d'));
    expect(shown).toEqual(['a (a)']);

    for (const [at, key] of ['b', 'c', 'd'].entries()) {
      vi.advanceTimersByTime(at === 0 ? LINE / 2 : LINE);
      expect(shown.at(-1)).toBe(`${key} (${key})`);
    }
    expect(shown).toHaveLength(4);
  });

  it('waits for what takes longer than the words', () => {
    const player = new Player(stage);
    player.add(beats('a', 'b'));
    player.lasts(3 * LINE);
    vi.advanceTimersByTime(3 * LINE - 1);
    expect(shown).toHaveLength(1);
    vi.advanceTimersByTime(1);
    expect(shown).toHaveLength(2);
  });

  it('shows a beat without a line or a card with the next one, and gives it no time of its own', () => {
    const player = new Player(stage);
    player.add(beats(null, 'a'));
    expect(shown).toEqual(['a (-) (a)']);

    player.restart(null);
    player.add(beats(null));
    player.add(beats('b'));
    expect(shown.slice(1)).toEqual(['- (-)', 'b (b)']);

    player.restart(null);
    player.add([beat(null, { cards: [{ face: null, to: { at: 'check', open: false } } as unknown as FlyingCard] }), beat('c')]);
    expect(shown.at(-1)).toBe('- (-)');
    vi.advanceTimersByTime(LINE);
    expect(shown.at(-1)).toBe('c (c)');
  });

  it('lets one without a line or a card join the beat that runs, unless others wait before it', () => {
    const player = new Player(stage);
    player.add(beats('a'));
    player.add(beats(null));
    expect(shown).toEqual(['a (a)', '+ (-)']);
    expect(player.busy).toBe(true);

    player.add(beats('b', null));
    expect(shown).toHaveLength(2);
    vi.advanceTimersByTime(LINE);
    expect(shown.slice(2)).toEqual(['b (b)', '+ (-)']);
  });

  it('goes to the live game as one step, with all that happened', () => {
    const player = new Player(stage);
    player.add(beats('a', 'b', 'c'));
    player.toLive();
    expect(shown).toEqual(['a (a)', '- (b) (c)']);
    expect(ahead).toBe(0);

    vi.advanceTimersByTime(10 * LINE);
    expect(shown).toHaveLength(2);
    player.add(beats('d'));
    expect(shown.at(-1)).toBe('d (d)');
  });

  it('is where it would be when its tab comes back from the background, whose timers come late', () => {
    const player = new Player(stage);
    player.add(beats('a', 'b', 'c', 'd', 'e'));
    background = true;
    vi.setSystemTime(Date.now());
    const now = performance.now();
    vi.spyOn(performance, 'now').mockReturnValue(now + 2.5 * LINE);

    player.wake();
    expect(shown).toEqual(['a (a)', 'c (b) (c)']);
    expect(ahead).toBe(2);
    vi.restoreAllMocks();
  });

  it('never skips a line for a timer that comes late in front', () => {
    const player = new Player(stage);
    player.add(beats('a', 'b', 'c'));
    const now = performance.now();
    vi.spyOn(performance, 'now').mockReturnValue(now + 10 * LINE);
    vi.advanceTimersByTime(LINE);
    vi.restoreAllMocks();

    expect(shown).toEqual(['a (a)', 'b (b)']);
  });

  it('holds the line that runs while paused, and what comes, and then gives it the time it had left', () => {
    const player = new Player(stage);
    player.add(beats('a', 'b'));
    vi.advanceTimersByTime(LINE / 4);
    player.pause();
    player.add(beats('c'));
    player.wake();
    vi.advanceTimersByTime(10 * LINE);
    expect(shown).toEqual(['a (a)']);
    expect([player.paused, player.busy]).toEqual([true, true]);

    player.resume();
    vi.advanceTimersByTime((3 * LINE) / 4 - 1);
    expect(shown).toHaveLength(1);
    vi.advanceTimersByTime(1);
    expect(shown).toEqual(['a (a)', 'b (b)']);
  });

  it('plays twice as fast, from the middle of a line on', () => {
    const player = new Player(stage);
    player.add(beats('a', 'b', 'c'));
    vi.advanceTimersByTime(LINE / 2);
    player.setRate(2);
    vi.advanceTimersByTime(LINE / 4);
    expect(shown).toEqual(['a (a)', 'b (b)']);
    vi.advanceTimersByTime(LINE / 2);
    expect(shown.at(-1)).toBe('c (c)');

    player.lasts(4 * LINE);
    player.add(beats('d'));
    vi.advanceTimersByTime(2 * LINE - 1);
    expect(shown.at(-1)).toBe('c (c)');
    vi.advanceTimersByTime(1);
    expect(shown.at(-1)).toBe('d (d)');
  });

  it('goes back to a line it played and plays on from it until it is live, with what came meanwhile', () => {
    const player = new Player(stage);
    player.restart({ turn: 'the start' } as unknown as GameProjection);
    player.add(beats('a', 'b', 'c'));
    player.toLive();
    expect(player.played).toEqual(['a', 'b', 'c']);

    shown = [];
    player.replay('b');
    expect(shown).toEqual(['< after a']);
    expect(ahead).toBe(2);
    player.add(beats('d'));
    vi.advanceTimersByTime(10 * LINE);
    expect(shown).toEqual(['< after a', 'b (b)', 'c (c)', 'd (d)']);

    player.replay('a');
    expect(shown.at(-1)).toBe('< the start');
    // still to come
    const before = shown.length;
    player.replay('c');
    expect(shown).toHaveLength(before);

    vi.advanceTimersByTime(LINE);
    player.pause();
    player.replay('a');
    expect([player.paused, shown.at(-1)]).toEqual([false, '< the start']);
  });

  it('keeps the last lines for a replay, whose game before them it knows', () => {
    const player = new Player(stage);
    player.add(Array.from({ length: KEPT + 10 }, (_, at) => beat(`${at}`)));
    vi.advanceTimersByTime((KEPT + 10) * LINE);
    expect(player.ahead).toEqual([]);
    expect(player.played).toHaveLength(KEPT);
    player.replay('10');
    expect(shown.at(-1)).toBe('< after 9');
    player.replay('9');
    expect(shown.at(-1)).toBe('< after 9');
  });

  it('brings lines without a beat with the last one to come, or says that there is none', () => {
    const player = new Player(stage);
    expect(player.add([], ['missed'])).toBe(false);
    expect(player.add(beats('a', 'b'), ['missed'])).toBe(true);
    expect(player.ahead[0].besides).toEqual(['missed']);
  });
});
