import { act, renderHook } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';
import { useChatStore } from '../live/chatStore';
import { useGameStore } from '../live/gameStore';
import type { ChatLine, LogEntry } from '../wire/types';
import { readLogSeen, writeLogSeen } from './lastSeen';
import { useTalk, type Talk } from './useTalk';

const entry = (at: string | null) => ({ kind: 'ScopeLog', at }) as unknown as LogEntry;
const said = (id: number, at: string, userId = 'u2'): ChatLine => ({ id, userId, playerNumber: 2, text: `message ${id}`, at, admin: false, bot: false, understood: false, seatChange: null, after: null });

const LOG = [entry('2026-12-17T12:00:00Z'), entry('2026-12-17T12:10:00Z'), entry('2026-12-17T12:20:00Z')];
const LAST_SEEN = '2026-12-17T12:15:00Z';

// the chat beside the log on a wide screen, which always shows it
const APART: Talk = { gameId: 'g1', myId: 'u1', sandbox: false, open: true, switches: false, chatInLog: false };
// the chat in the log's place, behind its switch
const SWITCHED: Talk = { ...APART, open: false, switches: true };

const render = (talk: Talk) => renderHook((props: Talk) => useTalk(props), { initialProps: talk }).result;
const chatSeen = () => useChatStore.getState().seen;

// the game that follows an input, with its entry
function nextGame() {
  act(() => useGameStore.setState((state) => ({ log: [...state.log, entry('2026-12-17T12:30:00Z')], version: state.version + 1 })));
}

beforeEach(() => {
  window.localStorage.clear();
  useGameStore.getState().reset();
  useGameStore.setState({ log: LOG, version: 1 });
  useChatStore.getState().reset();
  useChatStore.getState().receive({ type: 'chatLog', messages: [said(1, '2026-12-17T12:05:00Z'), said(2, '2026-12-17T12:25:00Z')], names: {}, lastSeen: LAST_SEEN });
});

describe("the log's place", () => {
  it('is the one this browser keeps, and without one where the server last saw the viewer', () => {
    expect(render(APART).current.logSeen).toBe(2);
    expect(readLogSeen('g1', 'u1')).toBe(2);

    writeLogSeen('g1', 'u1', 1);
    expect(render(APART).current.logSeen).toBe(1);
  });

  it('is the end of the log for whoever the server never saw in the game', () => {
    useChatStore.setState({ lastSeen: null });

    expect(render(APART).current.logSeen).toBe(3);
  });

  it('counts entries from before the times were kept as seen', () => {
    useGameStore.setState({ log: [entry(null), entry(null), ...LOG] });

    expect(render(APART).current.logSeen).toBe(4);
  });
});

describe('both marks', () => {
  it("stay through the others' moves, and go to the end with the game after the viewer's own", () => {
    const talk = render(APART);
    nextGame();
    expect(talk.current.logSeen).toBe(2);
    expect(chatSeen()).toBe(1);

    act(() => talk.current.decided());
    expect(talk.current.logSeen).toBe(2);
    nextGame();

    expect(talk.current.logSeen).toBe(5);
    expect(readLogSeen('g1', 'u1')).toBe(5);
    expect(chatSeen()).toBe(2);
  });

  it('move alone on a click with the chat apart, and together with the chat in the log', () => {
    const apart = render(APART);
    act(() => apart.current.markLogSeen());
    expect(apart.current.logSeen).toBe(3);
    expect(chatSeen()).toBe(1);

    const inLog = render({ ...APART, chatInLog: true });
    act(() => inLog.current.markLogSeen());
    expect(chatSeen()).toBe(2);
  });

  it('leave a message new and unread that the viewer has not had on his screen, whatever he decides', () => {
    const talk = render(SWITCHED);
    expect(talk.current.unread).toBe(1);

    act(() => talk.current.decided());
    nextGame();
    expect(chatSeen()).toBe(1);
    expect(talk.current.unread).toBe(1);

    act(() => talk.current.chat.show(true));
    expect(talk.current.unread).toBe(0);
    expect(chatSeen()).toBe(1);
    act(() => talk.current.chat.show(false));
    act(() => talk.current.decided());
    nextGame();
    expect(chatSeen()).toBe(2);
  });

  it('are none in a sandbox', () => {
    const talk = render({ ...SWITCHED, sandbox: true });

    expect(talk.current.logSeen).toBeNull();
    expect(talk.current.unread).toBe(0);
  });
});
