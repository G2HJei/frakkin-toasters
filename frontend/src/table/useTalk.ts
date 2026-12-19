import { useEffect, useRef, useState } from 'react';
import { isNewTo, useChatOnScreen, useChatStore } from '../live/chatStore';
import { useGameStore } from '../live/gameStore';
import { entriesBy, readLogSeen, writeLogSeen } from './lastSeen';

export interface Talk {
  gameId: string;
  myId: string | undefined;
  // neither the chat nor the marks
  sandbox: boolean;
  // the chat shows without its switch: always on a wide screen and in the log, while its panel shows in the mobile layout
  open: boolean;
  // there is a switch that shows the chat in the log's place
  switches: boolean;
  // the chat is in the log, which has one mark for both, at the later of their places
  chatInLog: boolean;
}

/**
 * What is new to the viewer in the log and in the chat, each from its own place on (the chat's is the store's). Both
 * stay where they are while he is there, until he clicks their mark or makes a move (or chooses his cards ahead for a
 * skill check), with the game that follows it: then they go to the end. A message he didn't have on his screen yet stays
 * new, and counts as unread.
 */
export function useTalk({ gameId, myId, sandbox, open, switches, chatInLog }: Talk) {
  const logLength = useGameStore((state) => state.log.length);
  const version = useGameStore((state) => state.version);
  const messages = useChatStore((state) => state.messages);
  const read = useChatStore((state) => state.read);
  const [logSeen, setLogSeen] = useState<number | null>(() => readLogSeen(gameId, myId));
  // the switch keeps its word for when the table has it again
  const [switched, setSwitched] = useState(false);
  const shown = ((switches && switched) || open) && !sandbox;
  useChatOnScreen(shown);
  const seenOnNextGame = useRef(false);

  const seeLog = (entries: number) => {
    setLogSeen(entries);
    writeLogSeen(gameId, myId, entries);
  };
  const seeWholeLog = () => seeLog(useGameStore.getState().log.length);
  const seeChat = () => useChatStore.getState().markSeen();

  // a browser that keeps no place for this game starts where the server last saw him, which it says with the chat,
  // before the room the table waits for; who came from the lobby saw the game start
  useEffect(() => {
    if (logSeen === null && logLength > 0) {
      seeLog(entriesBy(useGameStore.getState().log, useChatStore.getState().lastSeen));
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [logLength]);
  // the game after his move, with its entries, is his: the marks go under them
  useEffect(() => {
    if (seenOnNextGame.current) {
      seenOnNextGame.current = false;
      seeWholeLog();
      seeChat();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [version]);

  return {
    chat: { shown, show: setSwitched },
    logSeen: sandbox ? null : logSeen,
    unread: shown || sandbox ? 0 : messages.filter((line) => isNewTo(line, read, myId)).length,
    decided: () => {
      seenOnNextGame.current = true;
    },
    // a click on the log's mark
    markLogSeen: () => {
      seeWholeLog();
      if (chatInLog) {
        seeChat();
      }
    },
  };
}
