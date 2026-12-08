import { describe, expect, it } from 'vitest';
import type { ChatLine, LogEntry } from '../../wire/types';
import type { LogLine } from './story';
import { placeChat, saidSince } from './withChat';

function line(key: string, at: string | null): LogLine {
  const entry = { kind: 'ScopeLog', scopeId: 1, parentId: 0, actor: 1, event: 'NoOpEvent', details: null, facts: [], automatic: false, at } as LogEntry;
  return { key, entry, actor: 1, character: null, words: [], source: null, facts: [], told: [], art: [], automatic: false };
}

function message(id: number, at: string | null, userId = 'u2'): ChatLine {
  return { id, userId, name: 'Dee', playerNumber: 2, text: `message ${id}`, at, admin: false };
}

function places(lines: LogLine[], messages: ChatLine[]) {
  const { leading, after } = placeChat(lines, messages);
  return { leading: leading.map((said) => said.id), after: Object.fromEntries([...after].map(([key, said]) => [key, said.map((one) => one.id)])) };
}

describe('placeChat', () => {
  it('puts each message after the last line recorded at or before it, and the lobby before every line', () => {
    const lines = [line('a', '2026-12-07T13:45:00Z'), line('b', '2026-12-07T13:47:00Z'), line('c', '2026-12-07T13:47:00Z'), line('d', '2026-12-07T13:50:00Z')];
    const messages = [
      message(1, '2026-12-07T13:40:00Z'),
      message(2, '2026-12-07T13:46:00.250Z'),
      message(3, '2026-12-07T13:47:00Z'),
      message(4, '2026-12-07T13:48:00Z'),
      message(5, '2026-12-07T13:55:00Z'),
    ];

    expect(places(lines, messages)).toEqual({ leading: [1], after: { a: [2], c: [3, 4], d: [5] } });
  });

  it('counts a line without a time, from before the times were kept, as before every message', () => {
    const lines = [line('old', null), line('older', null), line('new', '2026-12-07T13:45:00Z')];

    expect(places(lines, [message(1, '2026-12-01T10:00:00Z'), message(2, '2026-12-07T13:46:00Z')])).toEqual({
      leading: [],
      after: { older: [1], new: [2] },
    });
  });

  it('puts a message without a time after every line, and every message first in a log without lines', () => {
    expect(places([line('a', '2026-12-07T13:45:00Z')], [message(1, null)])).toEqual({ leading: [], after: { a: [1] } });
    expect(places([], [message(1, '2026-12-07T13:45:00Z'), message(2, null)])).toEqual({ leading: [1, 2], after: {} });
  });

  it('keeps a message before every line later than it, even where the times go back', () => {
    const lines = [line('a', '2026-12-07T13:45:00Z'), line('b', '2026-12-07T13:50:00Z'), line('c', '2026-12-07T13:47:00Z')];

    expect(places(lines, [message(1, '2026-12-07T13:46:00Z'), message(2, '2026-12-07T13:48:00Z')])).toEqual({
      leading: [],
      after: { a: [1], c: [2] },
    });
  });
});

describe('saidSince', () => {
  const seenAt = '2026-12-07T13:45:00Z';

  it('is what someone else said once the last entry the viewer had seen was recorded', () => {
    expect(saidSince(message(1, '2026-12-07T13:45:00Z'), seenAt, 'u1')).toBe(true);
    expect(saidSince(message(2, '2026-12-07T13:44:59Z'), seenAt, 'u1')).toBe(false);
  });

  it("is never the viewer's own, nor anything without the time of that entry", () => {
    expect(saidSince(message(1, '2026-12-07T13:46:00Z', 'u1'), seenAt, 'u1')).toBe(false);
    expect(saidSince(message(2, '2026-12-07T13:46:00Z'), null, 'u1')).toBe(false);
  });
});
