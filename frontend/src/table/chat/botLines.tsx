import { useEffect, useMemo } from 'react';
import { create } from 'zustand';
import { useChatStore } from '../../live/chatStore';
import type { ChatLine } from '../../wire/types';
import { usePlayedEntries } from '../playback';
import { SegmentedSetting } from '../settings/Setting';

export type BotLines = 'SHOWN' | 'HIDDEN';

const CHOICES: BotLines[] = ['SHOWN', 'HIDDEN'];
const LABELS: Record<BotLines, string> = { SHOWN: 'Shown', HIDDEN: 'Hidden' };
const TITLES: Record<BotLines, string> = {
  SHOWN: 'The chat shows what the bots say about their plans',
  HIDDEN: 'The chat leaves out what the bots say',
};
const KEY = 'frakkin:bot-lines';

// kept in this browser for every game; storage can be off or full (a private window), and the table then forgets
function readChoice(): BotLines {
  try {
    return window.localStorage.getItem(KEY) === 'HIDDEN' ? 'HIDDEN' : 'SHOWN';
  } catch {
    return 'SHOWN';
  }
}

interface BotLinesState {
  lines: BotLines;
  set(lines: BotLines): void;
}

export const useBotLines = create<BotLinesState>((set) => ({
  lines: readChoice(),
  set: (lines) => {
    try {
      window.localStorage.setItem(KEY, lines);
    } catch {
      // forgotten, see above
    }
    set({ lines });
  },
}));

export function BotLinesSwitch() {
  const lines = useBotLines((state) => state.lines);
  return <SegmentedSetting name="Bots' lines" options={CHOICES} labels={LABELS} titles={TITLES} value={lines} onChange={useBotLines.getState().set} />;
}

/**
 * The messages the table shows. A bot says its lines at once while the table still plays up to them, so each waits
 * until it has come there, or it would tell what comes, and then a moment more (`bring`). A person's shows at once:
 * whoever wrote it saw the table.
 */
export function useShownMessages(): ChatLine[] {
  const messages = useChatStore((state) => state.messages);
  const hides = useBotLines((state) => state.lines === 'HIDDEN');
  const waiting = useChatStore((state) => state.waiting);
  const played = usePlayedEntries();
  const reached = useMemo(() => messages.filter((line) => !line.bot || line.after === null || line.after <= played), [messages, played]);
  useEffect(() => useChatStore.getState().bring(reached.map((line) => line.id)), [reached]);
  return useMemo(() => reached.filter((line) => !line.bot || (!hides && !waiting.has(line.id))), [reached, hides, waiting]);
}
