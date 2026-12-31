import { describe, expect, it } from 'vitest';
import type { ChatLine, FactProjection, LogEntry } from '../../wire/types';
import type { LogLine } from './story';
import { placeChat, speakersOf } from './withChat';

function line(key: string, at: string | null): LogLine {
  const entry = { kind: 'ScopeLog', scopeId: 1, parentId: 0, actor: 1, event: 'NoOpEvent', details: null, facts: [], automatic: false, at } as LogEntry;
  return { key, entry, actor: 1, character: null, words: [], source: null, told: [], art: [], automatic: false };
}

function message(id: number, at: string | null): ChatLine {
  return { id, userId: 'u2', playerNumber: 2, text: `message ${id}`, at, admin: false, bot: false, understood: false, seatChange: null, after: null };
}

function places(lines: LogLine[], messages: ChatLine[], log: LogEntry[] = lines.map((one) => one.entry)) {
  const { leading, after } = placeChat(lines, messages, log);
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

  it('goes by the entries the server says came before a message, whatever the times say', () => {
    const lines = [line('a', '2026-12-07T13:45:00Z'), line('b', '2026-12-07T13:47:00Z'), line('c', '2026-12-07T13:47:00Z')];
    // the second entry has no line of its own, the third two
    const silent = line('silent', '2026-12-07T13:46:00Z').entry;
    lines.splice(1, 1, { ...line('b', null), entry: lines[1].entry }, { ...line('b2', null), entry: lines[1].entry });
    const log = [lines[0].entry, silent, lines[1].entry, lines[3].entry];
    const after = (id: number, entries: number) => ({ ...message(id, '2026-12-07T13:47:00Z'), after: entries });

    expect(places(lines, [after(1, 0), after(2, 1), after(3, 2), after(4, 3), after(5, 4)], log)).toEqual({ leading: [1], after: { a: [2, 3], b2: [4], c: [5] } });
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

describe('speakersOf', () => {
  const played = (at: string | null, kind: string, playerNumber: number, character: string) =>
    ({ ...line('x', at).entry, facts: [{ kind: 'Shown', fact: { kind, playerNumber, character } } as unknown as FactProjection] }) as LogEntry;
  const selected = (at: string | null, playerNumber: number, character: string) => played(at, 'PlayerFact.CharacterSelected', playerNumber, character);
  const removed = (at: string, playerNumber: number, character: string) => played(at, 'PlayerFact.CharacterRemoved', playerNumber, character);

  it("names each message by the character its seat played when it was said: none before he chose and after his execution, until he chose the next", () => {
    const speakerOf = speakersOf([
      selected('2026-12-07T13:45:00Z', 2, 'SHARON_VALERII'),
      selected('2026-12-07T13:46:00Z', 1, 'WILLIAM_ADAMA'),
      removed('2026-12-07T14:00:00Z', 2, 'SHARON_VALERII'),
      selected('2026-12-07T14:05:00Z', 2, 'SAUL_TIGH'),
    ]);
    const at = (said: string | null) => speakerOf(message(1, said)).character;

    expect(at('2026-12-07T13:40:00Z')).toBeNull();
    expect(at('2026-12-07T13:59:59Z')).toBe('SHARON_VALERII');
    // in the second of his execution, after it, as the log places it
    expect(at('2026-12-07T14:00:00.500Z')).toBeNull();
    expect(at('2026-12-07T14:06:00Z')).toBe('SAUL_TIGH');
    expect(at(null)).toBe('SAUL_TIGH');
    expect(speakerOf({ ...message(2, '2026-12-07T13:50:00Z'), playerNumber: 1 }).character).toBe('WILLIAM_ADAMA');
    expect(speakerOf({ ...message(3, '2026-12-07T13:50:00Z'), playerNumber: null }).character).toBeNull();
  });

  it('goes by the entries the server says came before a message', () => {
    const at = '2026-12-07T13:45:00Z';
    const speakerOf = speakersOf([selected(at, 2, 'SHARON_VALERII'), removed(at, 2, 'SHARON_VALERII'), selected(at, 2, 'SAUL_TIGH')]);

    expect([0, 1, 2, 3].map((after) => speakerOf({ ...message(1, at), after }).character)).toEqual([null, 'SHARON_VALERII', null, 'SAUL_TIGH']);
  });

  it('counts a choice without a time, from before the times were kept, as before every message', () => {
    expect(speakersOf([selected(null, 2, 'KARA_THRACE')])(message(1, '2026-12-01T10:00:00Z')).character).toBe('KARA_THRACE');
  });

  it('takes a writer for a revealed Cylon only in what he said after his reveal, and no one for another card revealed', () => {
    const at = '2026-12-07T13:45:00Z';
    const reveals = (playerNumber: number, card: string) =>
      ({ ...line('x', at).entry, facts: [{ kind: 'Shown', fact: { kind: 'PlayerFact.LoyaltyCardRevealed', playerNumber, card } } as unknown as FactProjection] }) as LogEntry;
    const speakerOf = speakersOf([selected(at, 1, 'WILLIAM_ADAMA'), selected(at, 2, 'SHARON_VALERII'), reveals(1, 'NOT_CYLON'), reveals(2, 'CYLON_REDUCE_MORALE')]);
    const cylon = (playerNumber: number, after: number) => speakerOf({ ...message(1, at), playerNumber, after }).cylon;

    expect([2, 3, 4, 5].map((after) => cylon(2, after))).toEqual([false, false, true, true]);
    expect([2, 3, 4, 5].map((after) => cylon(1, after))).toEqual([false, false, false, false]);
  });
});
