import { create } from 'zustand';
import type { ServerMessage } from '../wire/types';

interface BotAnswerState {
  // what the bot answered last for the sandbox's asked seat, and why: the policy that gave it and its reason
  said: { policy: string; reason: string } | null;
  receive(message: ServerMessage): void;
  reset(): void;
}

export const useBotAnswer = create<BotAnswerState>((set) => ({
  said: null,
  receive: (message) => {
    if (message.type === 'botAnswered') {
      set({ said: { policy: message.policy ?? '', reason: message.reason ?? '' } });
    }
  },
  reset: () => set({ said: null }),
}));

export function isBotAnswerMessage(message: ServerMessage): boolean {
  return message.type === 'botAnswered';
}
