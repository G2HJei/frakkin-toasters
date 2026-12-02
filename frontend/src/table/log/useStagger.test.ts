import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { LogEntry } from '../../wire/types';
import type { LogLine, TurnStory } from './story';
import { useStagger } from './useStagger';

function entries(from: number, count: number): LogEntry[] {
  return Array.from({ length: count }, (_, at) => ({ kind: 'ScopeLog', scopeId: from + at }) as unknown as LogEntry);
}

// a line per entry, in one step
function story(log: LogEntry[]): TurnStory[] {
  const lines = log.map((entry, at) => ({ key: `line-${at}`, entry }) as unknown as LogLine);
  return [{ turn: 1, player: 1, character: null, steps: [{ step: null, lines }] }];
}

function staggered(first: LogEntry[]) {
  return renderHook(({ log }) => useStagger(log, story(log)), { initialProps: { log: first } });
}

describe('useStagger', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  it('brings the lines of an update in one after another', () => {
    const log = entries(1, 2);
    const hook = staggered(log);
    hook.rerender({ log: [...log, ...entries(3, 3)] });
    expect([...hook.result.current.hidden]).toEqual(['line-2', 'line-3', 'line-4']);

    act(() => void vi.advanceTimersByTime(0));
    expect([...hook.result.current.hidden]).toEqual(['line-3', 'line-4']);
    act(() => void vi.advanceTimersByTime(999));
    expect([...hook.result.current.hidden]).toEqual(['line-3', 'line-4']);
    act(() => void vi.advanceTimersByTime(1));
    expect([...hook.result.current.hidden]).toEqual(['line-4']);
    act(() => void vi.advanceTimersByTime(1000));
    expect(hook.result.current.hidden.size).toBe(0);
    expect([...hook.result.current.entering]).toEqual(['line-2', 'line-3', 'line-4']);
  });

  it('brings a long run in closer together', () => {
    const log = entries(1, 1);
    const hook = staggered(log);
    hook.rerender({ log: [...log, ...entries(2, 21)] });
    act(() => void vi.advanceTimersByTime(0));
    expect(hook.result.current.hidden.size).toBe(20);
    // 20 lines still to come: 5 s for them all
    act(() => void vi.advanceTimersByTime(250));
    expect(hook.result.current.hidden.size).toBe(19);
  });

  it('shows at once the log a panel opens with, a log that came into an empty panel and one that came whole', () => {
    const hook = staggered(entries(1, 3));
    expect(hook.result.current.hidden.size).toBe(0);

    const empty = staggered([]);
    empty.rerender({ log: entries(1, 3) });
    expect(empty.result.current.hidden.size).toBe(0);

    // a reconnect or an undo sends the log anew: the same entries are new objects
    hook.rerender({ log: entries(1, 4) });
    expect(hook.result.current.hidden.size).toBe(0);
    expect(hook.result.current.entering.size).toBe(0);
  });
});
