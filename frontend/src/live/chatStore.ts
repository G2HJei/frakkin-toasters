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
  receive(message: ServerMessage): void;
  clearRejected(): void;
  reset(): void;
}

/**
 * The chat of the open game, from its lobby on, fed by the socket: the last messages on a new connection, then each new
 * one. A message that came both ways (it was written while the connection opened) is kept once, as the last messages
 * have it: the start gives the lobby's lines the seats their writers play.
 */
export const useChatStore = create<ChatState>((set) => ({
  messages: [],
  names: {},
  rejected: null,
  receive: (message) =>
    set((state) => {
      switch (message.type) {
        case 'chatLog':
          return { messages: merge(state.messages, message.messages ?? []), names: { ...state.names, ...message.names } };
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
  reset: () => set({ messages: [], names: {}, rejected: null }),
}));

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
