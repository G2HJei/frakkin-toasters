import { useEffect } from 'react';
import { create } from 'zustand';
import type { Room } from '../api/queries';
import type { ChatLine, ServerMessage } from '../wire/types';

export interface ChatState {
  messages: ChatLine[];
  // the writers' names by user id: a line carries only the id. The last messages name their writers, and every room
  // its users; a name stays once learned, so a line keeps it after its writer left the game
  names: Partial<Record<string, string>>;
  // why the server refused the viewer's last message, until the next one goes out
  rejected: string | null;
  // when the server last saw the viewer in the game before the page opened it: none when he isn't in it, and none once
  // the page connected again, as he was there in between
  lastSeen: string | null;
  // the last message before the "new" mark, none until the last messages came
  seen: number | null;
  // the last message that was on the viewer's screen: those after it are unread
  read: number | null;
  receive(message: ServerMessage): void;
  clearRejected(): void;
  // every message so far is on the screen
  markRead(): void;
  // the mark goes under what was on the screen
  markSeen(): void;
  reset(): void;
}

/**
 * The chat of the open game, from its lobby on, fed by the socket: the last messages on a new connection, then each new
 * one. A message that came both ways (it was written while the connection opened) is kept once, as the last messages
 * have it: the start gives the lobby's lines the seats their writers play.
 *
 * What is new to the viewer begins where the server last saw him as the page opened. Then the page knows better: its
 * next connections, the start's and a reconnect's, leave the mark where it is.
 */
export const useChatStore = create<ChatState>((set) => ({
  messages: [],
  names: {},
  rejected: null,
  lastSeen: null,
  seen: null,
  read: null,
  receive: (message) =>
    set((state) => {
      switch (message.type) {
        case 'chatLog': {
          const messages = merge(state.messages, message.messages ?? []);
          const seen = state.seen ?? saidBy(messages, message.lastSeen);
          return {
            messages,
            names: { ...state.names, ...message.names },
            lastSeen: state.seen === null ? message.lastSeen : null,
            seen,
            read: Math.max(state.read ?? 0, seen),
          };
        }
        case 'chat':
          return message.message ? { messages: merge(state.messages, [message.message]) } : {};
        case 'chatRejected':
          return { rejected: message.message ?? 'The message was refused' };
        case 'room':
          return message.room ? { names: { ...state.names, ...namesIn(message.room as unknown as Room) } } : {};
        default:
          return {};
      }
    }),
  clearRejected: () => set({ rejected: null }),
  markRead: () => set((state) => ({ read: state.messages.at(-1)?.id ?? state.read })),
  markSeen: () => set((state) => ({ seen: state.read })),
  reset: () => set({ messages: [], names: {}, rejected: null, lastSeen: null, seen: null, read: null }),
}));

/** Marks every message as read that comes while the chat is on the screen, the ones before it too. */
export function useChatOnScreen(shown: boolean): void {
  const newest = useChatStore((state) => state.messages.at(-1)?.id);
  useEffect(() => {
    if (shown) {
      useChatStore.getState().markRead();
    }
  }, [shown, newest]);
}

/** The last message that isn't a bot's: only those count as new. */
export function lastOfPeople(messages: ChatLine[]): number | undefined {
  return messages.findLast((line) => !line.bot)?.id;
}

/** Whether a message came after the given one, from another person: the viewer's own words are never new to him, nor a bot's. */
export function isNewTo(line: ChatLine, after: number | null, myId: string | undefined): boolean {
  return after !== null && line.id > after && line.userId !== myId && !line.bot;
}

// the last message said by a time, 0 for none; the last of all without one, as a first visit has nothing new
function saidBy(messages: ChatLine[], lastSeen: string | null): number {
  const until = lastSeen === null ? Infinity : Date.parse(lastSeen);
  return messages.findLast((line) => !line.at || Date.parse(line.at) <= until)?.id ?? 0;
}

export function isChatMessage(message: ServerMessage): boolean {
  return message.type === 'chat' || message.type === 'chatLog' || message.type === 'chatRejected';
}

function namesIn(room: Room): Record<string, string> {
  const names: Record<string, string> = {};
  for (const user of [...(room.seatHistory ?? []), ...(room.players ?? []), ...(room.observers ?? [])]) {
    names[user.userId] = user.name;
  }
  return names;
}

function merge(older: ChatLine[], newer: ChatLine[]): ChatLine[] {
  const byId = new Map<number, ChatLine>();
  for (const line of [...older, ...newer]) {
    byId.set(line.id, line);
  }
  return [...byId.values()].sort((a, b) => a.id - b.id);
}
