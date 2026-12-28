import { create } from 'zustand';
import type { Room } from '../api/queries';
import type { ClientMessage, ServerMessage } from '../wire/types';

// what the users of a game do around it: the seats, the votes, the host's tools
export type RoomCommand = Extract<ClientMessage, { type: 'join' | 'leave' | 'start' | 'kick' | 'cancel' | 'takeSeat' | 'addBot' | 'removeBot' | 'vote' | 'withdrawVote' | 'rematch' | 'objective' | 'options' | 'pace' | 'startingCylon' | 'closeSeats' }>;

export interface RoomState {
  // as the socket brought it last: none before the first
  room: Room | null;
  // why the server refused this tab's last command of the room, until the next one goes out
  refused: string | null;
  sender: ((message: ClientMessage) => boolean) | null;
  receive(message: ServerMessage): void;
  act(command: RoomCommand): void;
  setSender(sender: ((message: ClientMessage) => boolean) | null): void;
  reset(): void;
}

/**
 * The room of the game the tab has open, from its lobby on. A command goes over the game's socket, and its answer is
 * the room that everyone with the game open gets once it changed, or a refusal for this tab alone.
 */
export const useRoomStore = create<RoomState>((set, get) => ({
  room: null,
  refused: null,
  sender: null,
  receive: (message) => {
    if (message.type === 'room' && message.room) {
      // as the server's JsonMapper writes it, which the schema's type, nullable all through, can't say
      set({ room: message.room as unknown as Room });
    } else if (message.type === 'refused') {
      set({ refused: message.message ?? 'The server refused' });
    }
  },
  act: (command) => {
    const sent = get().sender?.(command) ?? false;
    set({ refused: sent ? null : 'Not connected to the game' });
  },
  setSender: (sender) => set({ sender }),
  reset: () => set({ room: null, refused: null }),
}));

export function isRoomMessage(message: ServerMessage): boolean {
  return message.type === 'room' || message.type === 'refused';
}
