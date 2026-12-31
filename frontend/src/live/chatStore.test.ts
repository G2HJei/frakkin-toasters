import { renderHook } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';
import type { ChatLine } from '../wire/types';
import { isNewTo, lastOfPeople, useChatOnScreen, useChatStore } from './chatStore';

const line = (id: number, at: string, userId = 'u2'): ChatLine => ({ id, userId, playerNumber: 2, text: `message ${id}`, at, admin: false, bot: false, understood: false, seatChange: null, after: null });

const EARLY = line(1, '2026-12-17T12:00:00Z');
const LATER = line(2, '2026-12-17T12:10:00Z');

const chatLog = (messages: ChatLine[], lastSeen: string | null) => useChatStore.getState().receive({ type: 'chatLog', messages, names: {}, lastSeen });
const say = (message: ChatLine) => useChatStore.getState().receive({ type: 'chat', message });
const place = () => ({ seen: useChatStore.getState().seen, read: useChatStore.getState().read });

beforeEach(() => useChatStore.getState().reset());

describe("the viewer's place in the chat", () => {
  it('starts after what was said until the server last saw him', () => {
    chatLog([EARLY, LATER], '2026-12-17T12:05:00Z');
    expect(place()).toEqual({ seen: 1, read: 1 });

    useChatStore.getState().reset();
    chatLog([EARLY, LATER], '2026-12-17T11:00:00Z');
    expect(place()).toEqual({ seen: 0, read: 0 });
  });

  it('has nothing new for whoever is not in the game', () => {
    chatLog([EARLY, LATER], null);

    expect(place()).toEqual({ seen: 2, read: 2 });
  });

  it('stays where it is as the page connects again', () => {
    chatLog([EARLY], '2026-12-17T12:05:00Z');
    say(LATER);
    useChatStore.getState().markRead();
    chatLog([EARLY, LATER, line(3, '2026-12-17T12:20:00Z')], '2026-12-17T12:15:00Z');

    expect(place()).toEqual({ seen: 1, read: 2 });
  });

  it("gives the log no place of its own once the page connects again: he was there as the lobby's game started", () => {
    chatLog([EARLY], '2026-12-17T12:05:00Z');
    expect(useChatStore.getState().lastSeen).toBe('2026-12-17T12:05:00Z');

    chatLog([EARLY], '2026-12-17T12:15:00Z');
    expect(useChatStore.getState().lastSeen).toBeNull();
  });

  it('is known only once the last messages came, also after a message written while the connection opened', () => {
    say(LATER);
    expect(isNewTo(LATER, useChatStore.getState().seen, 'u1')).toBe(false);

    chatLog([EARLY, LATER], '2026-12-17T12:05:00Z');
    expect(isNewTo(LATER, useChatStore.getState().seen, 'u1')).toBe(true);
  });

  it('moves the mark only past what was on the screen', () => {
    chatLog([EARLY], '2026-12-17T12:05:00Z');
    say(LATER);
    useChatStore.getState().markSeen();
    expect(place()).toEqual({ seen: 1, read: 1 });

    const { rerender } = renderHook(({ shown }) => useChatOnScreen(shown), { initialProps: { shown: false } });
    expect(place()).toEqual({ seen: 1, read: 1 });
    rerender({ shown: true });
    expect(place()).toEqual({ seen: 1, read: 2 });

    useChatStore.getState().markSeen();
    expect(place()).toEqual({ seen: 2, read: 2 });
  });
});

describe('isNewTo', () => {
  it("is what someone else said after the place, never the viewer's own words", () => {
    expect(isNewTo(LATER, 1, 'u1')).toBe(true);
    expect(isNewTo(LATER, 2, 'u1')).toBe(false);
    expect(isNewTo(LATER, 1, 'u2')).toBe(false);
    expect(isNewTo({ ...LATER, bot: true }, 1, 'u1')).toBe(false);
    expect(lastOfPeople([line(1, '2026-12-07T10:00:00Z'), { ...LATER, bot: true }])).toBe(1);
  });
});
