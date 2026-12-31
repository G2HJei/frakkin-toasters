import { act, fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import { journal, rolls, scopeOf, shown } from '../../test/journal';
import type { ChatLine, LogEntry } from '../../wire/types';
import { idlePlayback, storyLines, usePlayback } from '../playback';
import { LogPanel, type LogPanelProps } from './LogPanel';
import { logStory, type LogLine, type TurnStory } from './story';

function entry(at: string): LogEntry {
  return { kind: 'ScopeLog', scopeId: 1, parentId: 0, actor: 1, event: 'NoOpEvent', details: null, facts: [], automatic: false, at };
}

const DRAWS = entry('2026-12-07T13:45:00Z');
const MOVES = entry('2026-12-07T13:50:00Z');

function line(key: string, of: LogEntry, words: string): LogLine {
  return { key, entry: of, actor: null, character: null, words: [{ text: words }], source: null, told: [], art: [], automatic: false };
}

const STORY: TurnStory[] = [
  { turn: 1, player: 1, character: null, steps: [{ step: null, at: null, lines: [line('draws', DRAWS, 'Draws 2 cards'), line('moves', MOVES, 'Moves to the Armory')] }] },
];

function message(id: number, at: string, text: string, userId = 'u2'): ChatLine {
  return { id, userId, playerNumber: null, text, at, admin: false, bot: false, understood: false, seatChange: null, after: null };
}

// what the log shows, top to bottom
function items(): string[] {
  return [...document.querySelectorAll('.lines > li')].map((item) => item.textContent?.trim() ?? '');
}

function renderLog(props: LogPanelProps = {}) {
  const send = vi.fn(() => true);
  render(<LogPanel chat={{ writes: true, send, myId: 'u1' }} {...props} />);
  return send;
}

beforeEach(() => {
  useGameStore.setState({ log: [DRAWS, MOVES] });
  usePlayback.setState({ ...idlePlayback, story: STORY });
  useChatStore.getState().reset();
});

describe('LogPanel with the chat in it', () => {
  it('shows each message after the lines recorded before it, and sends from the box under them', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:40:00Z', 'Good luck'), message(2, '2026-12-07T13:47:00Z', 'Frak')] });
    const send = renderLog();

    expect(items()).toEqual([
      expect.stringContaining('Good luck'),
      expect.stringContaining('Draws 2 cards'),
      expect.stringContaining('Frak'),
      expect.stringContaining('Moves to the Armory'),
    ]);
    const field = screen.getByLabelText('message');
    fireEvent.change(field, { target: { value: 'So say we all' } });
    fireEvent.keyDown(field, { key: 'Enter' });
    expect(send).toHaveBeenCalledWith('So say we all');
  });

  it('shows a message said after a line still to come at the end, until the line comes before it', () => {
    usePlayback.setState({ hidden: new Set(['moves']) });
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:51:00Z', 'Nice move')] });
    renderLog();

    expect(items()).toEqual([expect.stringContaining('Draws 2 cards'), expect.stringContaining('Nice move')]);

    act(() => usePlayback.setState({ hidden: new Set<string>() }));
    expect(items()).toEqual([expect.stringContaining('Draws 2 cards'), expect.stringContaining('Moves to the Armory'), expect.stringContaining('Nice move')]);
  });

  it("shows a bot's line after the entries it was said after, once they have played", () => {
    const bots = (id: number, after: number): ChatLine => ({ ...message(id, '2026-12-07T13:55:00Z', `plan ${id}`), bot: true, after });
    usePlayback.setState({ hidden: new Set(['moves']) });
    useChatStore.setState({ messages: [bots(1, 1), bots(2, 2)] });
    renderLog();
    expect(items()).toEqual([expect.stringContaining('Draws 2 cards'), expect.stringContaining('plan 1')]);

    act(() => usePlayback.setState({ hidden: new Set<string>() }));
    expect(items()).toEqual([
      expect.stringContaining('Draws 2 cards'),
      expect.stringContaining('plan 1'),
      expect.stringContaining('Moves to the Armory'),
      expect.stringContaining('plan 2'),
    ]);
  });

  it("puts no red line above a bot's line, which counts as nothing the viewer has seen either", () => {
    const plan: ChatLine = { ...message(1, '2026-12-07T13:55:00Z', 'plan'), bot: true, after: 2 };
    useChatStore.setState({ messages: [plan], seen: 1 });
    renderLog({ seenBefore: 1 });
    expect(items()).toEqual([expect.stringContaining('Draws 2 cards'), 'new', expect.stringContaining('Moves to the Armory'), expect.stringContaining('plan')]);

    act(() => useChatStore.setState({ seen: 0 }));
    expect(items().filter((item) => item === 'new')).toHaveLength(1);
  });

  it('puts the red line above what someone else said that is new to the viewer, not above his own words', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:46:00Z', 'Mine', 'u1'), message(2, '2026-12-07T13:47:00Z', 'Theirs')], seen: 0 });
    renderLog({ seenBefore: 1 });

    expect(items()).toEqual([
      expect.stringContaining('Draws 2 cards'),
      expect.stringContaining('Mine'),
      'new',
      expect.stringContaining('Theirs'),
      expect.stringContaining('Moves to the Armory'),
    ]);
  });

  it('puts the red line above the first new line of the log when that comes before what is new in the chat', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:46:00Z', 'Read already'), message(2, '2026-12-07T13:51:00Z', 'Nice move')], seen: 1 });
    const onSeen = vi.fn();
    renderLog({ seenBefore: 1, onSeen });

    expect(items()).toEqual([
      expect.stringContaining('Draws 2 cards'),
      expect.stringContaining('Read already'),
      'new',
      expect.stringContaining('Moves to the Armory'),
      expect.stringContaining('Nice move'),
    ]);

    fireEvent.click(screen.getByRole('button', { name: 'new' }));
    expect(onSeen).toHaveBeenCalledOnce();
  });

  it('keeps the red line under the last message the viewer has seen, whatever of the log before it is new', () => {
    const messages = [message(1, '2026-12-07T13:47:00Z', 'Frak')];
    useChatStore.setState({ messages, seen: 1 });
    renderLog({ seenBefore: 0 });
    const marked = [expect.stringContaining('Draws 2 cards'), expect.stringContaining('Frak'), 'new', expect.stringContaining('Moves to the Armory')];
    expect(items()).toEqual(marked);

    act(() => useChatStore.setState({ messages: [...messages, message(2, '2026-12-07T13:51:00Z', 'Nice move')] }));
    expect(items()).toEqual([...marked, expect.stringContaining('Nice move')]);

    act(() => useChatStore.setState({ seen: 2 }));
    expect(items()).not.toContain('new');
  });

  it('keeps the red line under the last line of the log the viewer has seen, whatever was said before it', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:40:00Z', 'Good luck'), message(2, '2026-12-07T13:47:00Z', 'Frak')], seen: 0 });
    renderLog({ seenBefore: 1 });
    expect(items()).toEqual([
      expect.stringContaining('Good luck'),
      expect.stringContaining('Draws 2 cards'),
      'new',
      expect.stringContaining('Frak'),
      expect.stringContaining('Moves to the Armory'),
    ]);
  });

  it('puts the red line above a new message when the viewer has seen the whole log', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:51:00Z', 'Nice move')], seen: 0 });
    renderLog({ seenBefore: 2 });

    expect(items().slice(-2)).toEqual(['new', expect.stringContaining('Nice move')]);
  });

  it('shows neither the messages nor the box with the chat apart', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:47:00Z', 'Frak')], seen: 0 });
    render(<LogPanel seenBefore={2} />);

    expect(items()).toEqual([expect.stringContaining('Draws 2 cards'), expect.stringContaining('Moves to the Armory')]);
    expect(screen.queryByLabelText('message')).toBeNull();
  });
});

describe('LogPanel with the attacks of raiders that played out', () => {
  const RAIDER = { kind: 'RAIDER_ATTACK', steps: [8], source: null };
  const attacks = (face: number) => scopeOf(1, { kind: 'AttackGalacticaEvent', cylonShipId: 1001 }, [], rolls(1, RAIDER, face));
  const losesFuel = scopeOf(1, { kind: 'LoseResourceEvent', resource: 'FUEL', amount: 1 }, [shown({ kind: 'BoardFact.ResourceDecreased', resource: 'FUEL', amount: 1 })]);
  const ROW = /^Raiders attack Galactica: 4 and 6, both miss$/;
  const ATTACK = /^Raider attacks Galactica$/;

  // two attacks, each with its roll, and a line after them
  function play(): { log: LogEntry[]; lines: LogLine[] } {
    const log = journal(attacks(4), attacks(6), losesFuel);
    const story = logStory(log, { playerName: (playerNumber) => `Player ${playerNumber}`, shipName: () => 'Raider', shipType: () => 'RAIDER' });
    useGameStore.setState({ log });
    usePlayback.setState({ ...idlePlayback, story });
    return { log, lines: storyLines(story) };
  }

  const row = () => screen.getByRole('button', { name: /attacks? Galactica/ });

  it('tells them in one line once a line after them shows', () => {
    const { lines } = play();
    usePlayback.setState({ hidden: new Set([lines[4].key]), entering: lines[3].key });
    renderLog({ chat: undefined });
    expect(items()).toEqual([expect.stringMatching(/^Raider attacks Galactica: 4 misses$/), expect.stringMatching(ATTACK), 'The die shows 6: miss']);

    act(() => usePlayback.setState({ hidden: new Set<string>(), entering: lines[4].key }));
    expect(items()).toEqual([expect.stringMatching(ROW), 'The fleet loses 1 fuel']);
  });

  it('opens and closes the lines it stands for on a click', () => {
    play();
    renderLog({ chat: undefined });
    expect(row()).toHaveAttribute('aria-expanded', 'false');

    fireEvent.click(row());
    expect(row()).toHaveAttribute('aria-expanded', 'true');
    expect(items().slice(1)).toEqual([expect.stringMatching(ATTACK), 'The die shows 4: miss', expect.stringMatching(ATTACK), 'The die shows 6: miss', 'The fleet loses 1 fuel']);

    fireEvent.click(row());
    expect(items()).toEqual([expect.stringMatching(ROW), 'The fleet loses 1 fuel']);
  });

  it('replays them from the first, or from any of the lines it opens', () => {
    const { lines } = play();
    const replay = vi.fn();
    usePlayback.setState({ played: new Set(lines.map((one) => one.key)), replay });
    renderLog({ chat: undefined });
    const replays = () => screen.getAllByRole('button', { name: 'Replay from here' });

    fireEvent.click(replays()[0]);
    expect(replay).toHaveBeenLastCalledWith(lines[0].key);

    fireEvent.click(row());
    fireEvent.click(replays()[3]);
    expect(replay).toHaveBeenLastCalledWith(lines[2].key);
  });

  it('keeps them as one while a replay goes back to the line after them, not to one of theirs', () => {
    const { lines } = play();
    usePlayback.setState({ hidden: new Set([lines[4].key]), wentBack: true });
    renderLog({ chat: undefined });
    expect(items()).toEqual([expect.stringMatching(ROW)]);

    act(() => usePlayback.setState({ hidden: new Set([lines[1], lines[2], lines[3], lines[4]].map((one) => one.key)) }));
    expect(items()).toEqual([expect.stringMatching(ATTACK)]);
  });

  it('shows what was said between them after them and the red line above them, and each in its place once open', () => {
    const { log, lines } = play();
    const between = log.indexOf(lines[1].entry) + 1;
    useChatStore.setState({ messages: [{ ...message(1, '2026-12-07T13:55:00Z', 'Frak'), after: between }], seen: 1 });
    renderLog({ seenBefore: between });
    expect(items()).toEqual(['new', expect.stringMatching(ROW), expect.stringContaining('Frak'), 'The fleet loses 1 fuel']);

    fireEvent.click(row());
    expect(items().slice(1)).toEqual([
      expect.stringMatching(ATTACK),
      'The die shows 4: miss',
      expect.stringContaining('Frak'),
      'new',
      expect.stringMatching(ATTACK),
      'The die shows 6: miss',
      'The fleet loses 1 fuel',
    ]);
  });
});
