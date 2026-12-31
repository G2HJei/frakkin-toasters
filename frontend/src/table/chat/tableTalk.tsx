import { createContext, useContext, useMemo, type ReactNode } from 'react';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { GameProjection, PlayerProjection } from '../../wire/types';
import { useTable } from '../tableContext';
import { useShownMessages } from './botLines';
import { momentOf, type Moment, type TalkLine } from './lines';
import { botsToAsk, repliesTo } from './replies';

export interface Speaker {
  game: GameProjection;
  me: PlayerProjection;
}

/** The player whose lines count at this table: nobody listens to a revealed Cylon or an eliminated player. */
function useSpeaker(): Speaker | null {
  const { game } = useTable();
  const viewer = game?.viewer;
  if (!game || game.outcome || viewer?.kind !== 'PlayerViewer') {
    return null;
  }
  const me = (game.players ?? []).find((player) => player.number === viewer.playerNumber);
  return me?.character && !me.revealedCylon && !me.eliminated ? { game, me } : null;
}

const NO_BOTS: PlayerProjection[] = [];

/** The bots who answer the viewer and hear what he says; none where nobody listens to him. */
function useBotsToAsk(): PlayerProjection[] {
  const { seatState } = useTable();
  const speaker = useSpeaker();
  const game = speaker?.game;
  const me = speaker?.me;
  return useMemo(() => (game && me ? botsToAsk(game, me, seatState) : NO_BOTS), [game, me, seatState]);
}

export interface TableTalk extends Speaker {
  // whether the message went out
  say(text: string): boolean;
  // his answers under a bot's line, by its id
  replies: Map<number, TalkLine[]>;
  // what fits now, of all he could say
  moment: Moment;
  bots: PlayerProjection[];
}

const TalkContext = createContext<TableTalk | null>(null);

/** Null in a lobby, for an observer, and for whoever nobody listens to. */
export function useTableTalk(): TableTalk | null {
  return useContext(TalkContext);
}

/** What a player can say at the table, for its chat, the quick lines and the picker of the cards for a skill check. */
export function TableTalkProvider({ writes, send, children }: { writes: boolean; send(text: string): boolean; children: ReactNode }) {
  const speaker = useSpeaker();
  const log = useGameStore((state) => state.log);
  const messages = useShownMessages();
  const bots = useBotsToAsk();
  const game = speaker?.game;
  const me = speaker?.me;
  const replies = useMemo(() => (game && me ? repliesTo(game, me, log, messages) : new Map<number, TalkLine[]>()), [game, me, log, messages]);
  const moment = useMemo(() => (game && me ? momentOf(game, me, log, messages) : null), [game, me, log, messages]);
  if (!writes || !speaker || !moment) {
    return <TalkContext.Provider value={null}>{children}</TalkContext.Provider>;
  }
  const talk: TableTalk = {
    ...speaker,
    say: (text) => sayWith(send, text),
    replies,
    moment,
    bots,
  };
  return <TalkContext.Provider value={talk}>{children}</TalkContext.Provider>;
}

/** A message on its way: the refusal of the one before it goes. */
export function sayWith(send: (text: string) => boolean, text: string): boolean {
  useChatStore.getState().clearRejected();
  return send(text);
}
