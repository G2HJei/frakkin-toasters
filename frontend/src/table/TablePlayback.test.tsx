import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { InputPanel } from '../input/InputPanel';
import { useGameStore } from '../live/gameStore';
import type { GameProjection, LogEntry, ServerMessage } from '../wire/types';
import { lengthOf } from './lengths';
import { PlaybackRow } from './PlaybackBar';
import { storyLines, useIsLive, usePlayback, useShown, useShownGame, type Beat } from './playback';
import { usePlaybackSpeed } from './playbackSpeed';
import * as story from './log/story';
import { Table, tableContext } from './tableContext';
import { askedIn, TablePlayback } from './TablePlayback';

const VIEWER = { kind: 'PlayerViewer', playerNumber: 1 };
const ASKED = { kind: 'Decide', player: 1, action: 'DiscardSkillCardsEvent' };

function game(food: number, fields: Record<string, unknown> = {}): GameProjection {
  return { viewer: VIEWER, galactica: { fuel: 8, food, morale: 8, population: 8 }, players: [{ number: 1, character: null }], input: null, anytime: [], cardsAhead: null, ...fields } as unknown as GameProjection;
}

let scopes = 0;
function loses(): LogEntry {
  const fact = { kind: 'Shown', fact: { kind: 'GameFact.ResourceDecreased', resource: 'FOOD', amount: 1 }, revealed: null };
  return { kind: 'ScopeLog', scopeId: ++scopes, parentId: 0, actor: 1, event: 'DecreaseResourceEvent', details: null, facts: [fact], automatic: false } as unknown as LogEntry;
}

function receive(message: Record<string, unknown>) {
  act(() => useGameStore.getState().receive(message as unknown as ServerMessage));
}

// a message of one line per step down to `food`, with the games between them
function drops(from: number, food: number, last: Record<string, unknown> = {}) {
  const entries = Array.from({ length: from - food }, loses);
  const interim = entries.slice(0, -1).map((_, at) => ({ entry: at, facts: 1, changed: ['galactica'], game: game(from - at - 1) }));
  act(() => {
    useGameStore.getState().receive({ type: 'update', update: { entries }, interim } as unknown as ServerMessage);
    useGameStore.getState().receive({ type: 'game', token: 't', game: game(food, last) } as unknown as ServerMessage);
  });
}

function Page() {
  const live = useGameStore((state) => state.game);
  const shown = useShownGame();
  const isLive = useIsLive();
  return (
    <Table.Provider value={tableContext(shown, false, askedIn(useShown().game))}>
      <p>
        {shown?.galactica?.food} food, {isLive ? 'live' : 'behind'}, asks {shown?.input?.kind ?? 'nothing'}
      </p>
      <PlaybackRow />
      <InputPanel onMove={() => {}} />
      <TablePlayback names={tableContext(live, false, askedIn(live))} />
    </Table.Provider>
  );
}

const shows = (text: string) => screen.queryByText(text) !== null;
const lines = () => storyLines(usePlayback.getState().story).length;
// how long a line shows: all here have the same words
const line = () => lengthOf({ line: storyLines(usePlayback.getState().story)[0], besides: [], cards: [] } as unknown as Beat);

beforeEach(() => {
  vi.useFakeTimers();
  useGameStore.getState().reset();
  receive({ type: 'game', token: 't', game: game(8) });
  receive({ type: 'log', log: { entries: [loses()] } });
});

afterEach(() => {
  usePlaybackSpeed.getState().set('1');
  vi.useRealTimers();
  vi.restoreAllMocks();
});

describe('TablePlayback', () => {
  it('shows a page just opened as it is, without an animation', () => {
    render(<Page />);
    expect(shows('8 food, live, asks nothing')).toBe(true);
    expect(usePlayback.getState().shown?.previous).toBeNull();
    expect(lines()).toBe(1);
    expect(usePlayback.getState().hidden.size).toBe(0);
  });

  it('plays a move line by line, and asks the viewer with the last one', () => {
    render(<Page />);
    drops(8, 5, { input: ASKED });
    expect(shows('7 food, behind, asks nothing')).toBe(true);
    expect(screen.getByRole('status').textContent).toBe('2 lines to come, then it is your move');

    act(() => void vi.advanceTimersByTime(line()));
    expect(shows('6 food, behind, asks nothing')).toBe(true);
    act(() => void vi.advanceTimersByTime(line()));
    expect(shows('5 food, live, asks Decide')).toBe(true);
    expect(usePlayback.getState().hidden.size).toBe(0);
  });

  it('asks the viewer at once about what no line tells, while a line runs', () => {
    render(<Page />);
    drops(8, 7);
    const version = usePlayback.getState().shown?.version;
    act(() => void vi.advanceTimersByTime(line() / 2));
    receive({ type: 'game', token: 't', game: game(7, { input: ASKED }) });

    expect(shows('7 food, live, asks Decide')).toBe(true);
    expect(usePlayback.getState().shown?.version).toBe(version);
    expect(usePlayback.getState().shown?.previous?.galactica?.food).toBe(8);
  });

  it('goes to the live game on the button alone, with the answers', () => {
    render(<Page />);
    drops(8, 3, { input: ASKED });
    drops(3, 2, { input: ASKED });
    act(() => screen.getByRole('button', { name: 'Jump to live' }).click());

    expect(shows('2 food, live, asks Decide')).toBe(true);
    expect(usePlayback.getState().hidden.size).toBe(0);
    expect(screen.queryByRole('button', { name: 'Jump to live' })).toBeNull();
  });

  it('shows its buttons only while it plays on, not at the live game', () => {
    render(<Page />);
    expect(screen.queryByRole('group', { name: 'Speed' })).toBeNull();
    drops(8, 6);
    expect(screen.getByRole('button', { name: '1×' })).toHaveAttribute('aria-pressed', 'true');

    act(() => void vi.advanceTimersByTime(line()));
    expect(shows('6 food, live, asks nothing')).toBe(true);
    expect(screen.queryByRole('group', { name: 'Speed' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Pause' })).toBeNull();
  });

  it('plays at the speed of the button picked, the line that runs too, half as fast at 0.5×', () => {
    render(<Page />);
    drops(8, 5);
    act(() => screen.getByRole('button', { name: '0.5×' }).click());
    expect(usePlaybackSpeed.getState().speed).toBe('0.5');
    expect(screen.getByRole('button', { name: '0.5×' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('button', { name: '1×' })).toHaveAttribute('aria-pressed', 'false');

    act(() => void vi.advanceTimersByTime(line() * 1.5));
    expect(shows('7 food, behind, asks nothing')).toBe(true);
    act(() => void vi.advanceTimersByTime(line() / 2));
    expect(shows('6 food, behind, asks nothing')).toBe(true);
  });

  it('takes a run of messages in together, and tells the story of the log once for them', () => {
    render(<Page />);
    const told = vi.spyOn(story, 'logStory');
    drops(8, 6);
    const before = told.mock.calls.length;
    for (let at = 0; at < 50; at++) {
      drops(6, 5);
    }
    act(() => void vi.advanceTimersByTime(line() - 1));
    expect(told.mock.calls.length).toBe(before + 1);
    expect(lines()).toBe(1 + 2 + 50);
    expect(shows('7 food, behind, asks nothing')).toBe(true);
  });

  it("adds the line of a host's reveal, while the viewer stays asked", () => {
    render(<Page />);
    drops(8, 7, { input: ASKED });
    act(() => void vi.advanceTimersByTime(line()));
    const reveal = { kind: 'WaitRevealedLog', playerNumber: 1, waitedFor: [1], at: null };
    receive({ type: 'update', update: { entries: [reveal] }, interim: [] });
    receive({ type: 'game', token: 't2', game: game(7, { input: ASKED }) });

    expect(shows('7 food, live, asks Decide')).toBe(true);
    expect(lines()).toBe(3);
    expect(usePlayback.getState().hidden.size).toBe(0);
  });

  it('shows an undo as one step, and drops what it had to play', () => {
    render(<Page />);
    const had = useGameStore.getState().log;
    drops(8, 4);
    receive({ type: 'game', token: 't', game: game(8) });
    receive({ type: 'log', log: { entries: had.map((entry) => ({ ...entry, at: 'anew' })) } });
    act(() => void vi.advanceTimersByTime(line() / 2));

    expect(shows('8 food, live, asks nothing')).toBe(true);
    expect(lines()).toBe(1);
  });

  it('plays on after a reconnect, and shows what it missed with the last line', () => {
    render(<Page />);
    drops(8, 5);
    const whole = [...useGameStore.getState().log, loses(), loses()];
    receive({ type: 'game', token: 't', game: game(3) });
    receive({ type: 'log', log: { entries: JSON.parse(JSON.stringify(whole)) } });

    act(() => void vi.advanceTimersByTime(line()));
    expect(shows('6 food, behind, asks nothing')).toBe(true);
    expect(screen.getByRole('status').textContent).toBe('3 lines to come');
    act(() => void vi.advanceTimersByTime(line()));
    expect(shows('5 food, behind, asks nothing')).toBe(true);
    act(() => void vi.advanceTimersByTime(line()));
    expect(shows('3 food, live, asks nothing')).toBe(true);
    expect(usePlayback.getState().hidden.size).toBe(0);
  });

  it('shows each message at once to who asked for less motion', () => {
    vi.stubGlobal('matchMedia', () => ({ matches: true, addEventListener: () => {}, removeEventListener: () => {} }));
    render(<Page />);
    drops(8, 4, { input: ASKED });
    vi.unstubAllGlobals();

    expect(shows('4 food, live, asks Decide')).toBe(true);
  });

  it('pauses on the button and P, and plays on', () => {
    render(<Page />);
    drops(8, 5, { input: ASKED });
    act(() => screen.getByRole('button', { name: 'Pause' }).click());
    act(() => void vi.advanceTimersByTime(10 * line()));
    expect(shows('7 food, behind, asks nothing')).toBe(true);
    expect(screen.getByRole('status').textContent).toBe('Paused, 2 lines to come, then it is your move');

    fireEvent.keyDown(window, { key: 'p' });
    act(() => void vi.advanceTimersByTime(10 * line()));
    expect(shows('5 food, live, asks Decide')).toBe(true);
    // nothing plays: nothing to pause
    fireEvent.keyDown(window, { key: 'p' });
    expect(usePlayback.getState().paused).toBe(false);
  });

  it('replays from a line until the game is live again, and then asks again', () => {
    render(<Page />);
    drops(8, 5, { input: ASKED });
    act(() => void vi.advanceTimersByTime(10 * line()));
    const [, , second] = storyLines(usePlayback.getState().story);
    expect([...usePlayback.getState().played]).toContain(second.key);

    act(() => usePlayback.getState().replay(second.key));
    expect(shows('7 food, behind, asks nothing')).toBe(true);
    expect(usePlayback.getState().hidden.size).toBe(2);
    expect(usePlayback.getState().shown?.previous).toBeNull();
    drops(5, 4, { input: ASKED });
    act(() => void vi.advanceTimersByTime(700));
    expect(shows('6 food, behind, asks nothing')).toBe(true);
    act(() => void vi.advanceTimersByTime(10 * line()));
    expect(shows('4 food, live, asks Decide')).toBe(true);
  });

  it('shows each message at once with "Instant", and goes to the live game as it is picked', () => {
    render(<Page />);
    drops(8, 5);
    act(() => usePlaybackSpeed.getState().set('INSTANT'));
    expect(shows('5 food, live, asks nothing')).toBe(true);
    drops(5, 2);
    expect(shows('2 food, live, asks nothing')).toBe(true);
    expect(usePlayback.getState().played.size).toBe(0);

    act(() => usePlaybackSpeed.getState().set('2'));
    drops(2, 0);
    expect(shows('1 food, behind, asks nothing')).toBe(true);
    act(() => void vi.advanceTimersByTime(line() / 2));
    expect(shows('0 food, live, asks nothing')).toBe(true);
  });

  it('keeps what the viewer may do unasked while it plays on, and drops it as soon as the live game does', () => {
    const entry = (player: number) => ({ player, answers: null });
    receive({ type: 'game', token: 't', game: game(8, { anytime: [entry(1)], cardsAhead: { cards: [] } }) });
    const seen: (GameProjection | null)[] = [];
    function Offers() {
      seen.push(useShownGame());
      return null;
    }
    render(
      <>
        <Page />
        <Offers />
      </>,
    );
    drops(8, 6, { anytime: [entry(1)], cardsAhead: { cards: [] } });
    expect(seen.at(-1)).toMatchObject({ galactica: { food: 7 }, anytime: [{ player: 1 }], cardsAhead: {} });

    drops(6, 5);
    expect(seen.at(-1)).toMatchObject({ galactica: { food: 7 }, anytime: [], cardsAhead: null });
  });
});
