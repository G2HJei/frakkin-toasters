import { act, fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine, LogEntry } from '../../wire/types';
import { usePlayback } from '../playback';
import { LogPanel, type LogPanelProps } from './LogPanel';
import type { LogLine, TurnStory } from './story';

function entry(at: string): LogEntry {
  return { kind: 'ScopeLog', scopeId: 1, parentId: 0, actor: 1, event: 'NoOpEvent', details: null, facts: [], automatic: false, at } as LogEntry;
}

const DRAWS = entry('2026-12-07T13:45:00Z');
const MOVES = entry('2026-12-07T13:50:00Z');

function line(key: string, of: LogEntry, words: string): LogLine {
  return { key, entry: of, actor: null, character: null, words: [{ text: words }], source: null, facts: [], told: [], art: [], automatic: false };
}

const STORY: TurnStory[] = [
  { turn: 1, player: 1, character: null, steps: [{ step: null, at: null, lines: [line('draws', DRAWS, 'Draws 2 cards'), line('moves', MOVES, 'Moves to the Armory')] }] },
];

function message(id: number, at: string, text: string, userId = 'u2'): ChatLine {
  return { id, userId, name: 'Dee', playerNumber: null, text, at };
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
  usePlayback.setState({ story: STORY, hidden: new Set<string>(), entering: null });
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

  it("puts the red line above what someone else said since the viewer's last move, not above his own words", () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:46:00Z', 'Mine', 'u1'), message(2, '2026-12-07T13:47:00Z', 'Theirs')] });
    renderLog({ seenBefore: 1 });

    expect(items()).toEqual([
      expect.stringContaining('Draws 2 cards'),
      expect.stringContaining('Mine'),
      'new since your last move',
      expect.stringContaining('Theirs'),
      expect.stringContaining('Moves to the Armory'),
    ]);
  });

  it('keeps the red line above the first new line when nobody else said anything since', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:46:00Z', 'Mine', 'u1')] });
    renderLog({ seenBefore: 1 });

    expect(items().indexOf('new since your last move')).toBe(items().findIndex((item) => item.includes('Moves to the Armory')) - 1);
  });

  it('shows neither the messages nor the box with the chat apart', () => {
    useChatStore.setState({ messages: [message(1, '2026-12-07T13:47:00Z', 'Frak')] });
    render(<LogPanel />);

    expect(items()).toEqual([expect.stringContaining('Draws 2 cards'), expect.stringContaining('Moves to the Armory')]);
    expect(screen.queryByLabelText('message')).toBeNull();
  });
});
