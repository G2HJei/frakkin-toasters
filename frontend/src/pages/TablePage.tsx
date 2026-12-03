import { useEffect, useMemo, useRef, useState, useSyncExternalStore } from 'react';
import { Link, useParams } from 'react-router';
import { useMe, useRoom, type Room } from '../api/queries';
import { AnytimePanel } from '../input/AnytimePanel';
import { InputPanel } from '../input/InputPanel';
import { intentDue, moves, plan, type Answer, type Move } from '../input/answers';
import { useAutoPass, useSkippedPass } from '../input/autoPass';
import { useSelection } from '../input/selection';
import type { EventValue } from '../input/eventModel';
import { GameSocket } from '../live/GameSocket';
import { isChatMessage, useChatStore } from '../live/chatStore';
import { chooseMessage, injectMessage, submitMessage, undoMessage, useGameStore } from '../live/gameStore';
import { BoardSvg } from '../table/board/BoardSvg';
import { TablePlayback } from '../table/TablePlayback';
import { ArtPreview } from '../art/Art';
import { AnswerPopover } from '../input/AnswerPopover';
import { afterPick, AnsweringContext, goesOnOnBoard, offerOf, type Answering } from '../input/boardAnswers';
import { pauseLineText, pauseOf } from '../labels/pause';
import { ChatPanel } from '../table/chat/ChatPanel';
import { useYourMoveNotice } from '../table/notify';
import { useYourMoveSound } from '../table/sound';
import { readLastSeen, writeLastSeen } from '../table/lastSeen';
import { LogPanel } from '../table/log/LogPanel';
import { PlayersPanel } from '../table/players/PlayersPanel';
import { RevealLayer } from '../table/reveal';
import { ReferenceDrawer } from '../table/reference/ReferenceDrawer';
import { ProblemDrawer } from '../table/problem/ProblemDrawer';
import { ResultsDialog } from '../table/results/ResultsDialog';
import { SettingsButton } from '../table/settings/SettingsButton';
import { Table, tableContext, type SeatState } from '../table/tableContext';
import { TurnPanel } from '../table/turn/TurnPanel';
import type { ClientMessage } from '../wire/types';
import { RoomPage } from './RoomPage';
import { SiteFrame } from './Site';

export function TablePage() {
  const { id = '' } = useParams();
  const room = useRoom(id);
  const me = useMe();
  const seats = room.data?.players;
  const userNames = useMemo(
    () => Object.fromEntries((seats ?? []).filter((seat) => seat.playerNumber !== null).map((seat) => [seat.playerNumber as number, seat.name])),
    [seats],
  );
  const online = room.data?.online;
  const playerCount = room.data?.mode === 'STANDARD' ? (room.data.playerCount ?? 0) : 0;
  const seatStates = useMemo(() => {
    const states: Partial<Record<number, SeatState>> = {};
    for (let seat = 1; seat <= playerCount; seat++) {
      const holder = (seats ?? []).find((candidate) => candidate.playerNumber === seat);
      states[seat] = !holder ? 'vacant' : (online ?? []).includes(holder.userId) ? 'online' : 'away';
    }
    return states;
  }, [seats, online, playerCount]);
  if (room.data && room.data.status === 'LOBBY') {
    return (
      <SiteFrame>
        <RoomPage room={room.data} />
      </SiteFrame>
    );
  }
  // a game saved by another version can't be opened, so no socket is tried; nor one the host cancelled, nor a running
  // game the user was removed from (a finished one anyone may watch)
  const myId = me.data?.id;
  const inGame = !!room.data && [...room.data.players, ...room.data.observers].some((participant) => participant.userId === myId);
  const unavailable =
    room.error?.message ??
    room.data?.unavailableReason ??
    (room.data?.endReason === 'CANCELLED' ? 'The host cancelled this game.' : null) ??
    (room.data?.status === 'RUNNING' && room.data.mode === 'STANDARD' && myId && !inGame ? 'You are not in this game: join it from the games to watch.' : null);
  if (unavailable) {
    return (
      <SiteFrame>
        <main className="page">
          <p className="error">{unavailable}</p>
          <Link to="/play">Back to the games</Link>
        </main>
      </SiteFrame>
    );
  }
  return <LiveTable gameId={id} room={room.data ?? null} myId={myId} userNames={userNames} seatStates={seatStates} />;
}

interface LiveTableProps {
  gameId: string;
  room: Room | null;
  myId: string | undefined;
  userNames: Partial<Record<number, string>>;
  seatStates: Partial<Record<number, SeatState>>;
}

function LiveTable({ gameId, room, myId, userNames, seatStates }: LiveTableProps) {
  const name = room?.name ?? '';
  const seed = room?.seed ?? null;
  const game = useGameStore((state) => state.game);
  const token = useGameStore((state) => state.token);
  const connection = useGameStore((state) => state.connection);
  const rejected = useGameStore((state) => state.rejected);
  const version = useGameStore((state) => state.version);
  const socket = useRef<GameSocket | null>(null);

  useEffect(() => {
    const store = useGameStore.getState();
    store.reset();
    useChatStore.getState().reset();
    const live = new GameSocket(
      gameId,
      (message) => (isChatMessage(message) ? useChatStore.getState().receive(message) : useGameStore.getState().receive(message)),
      (state, attempt) => useGameStore.getState().setConnection(state, attempt),
    );
    socket.current = live;
    live.connect();
    return () => live.close();
  }, [gameId]);

  const sandbox = game?.viewer?.kind === 'Sandbox';
  // an abandoned game takes no command
  const hosting = !!room && room.mode === 'STANDARD' && room.hostUserId === myId && room.endReason !== 'ABANDONED';
  const asked = game?.input?.kind === 'Decide' || game?.input?.kind === 'Choose' ? game.input.player : null;
  const wide = useWide();
  const { chat, logSeen, chatSeenBefore, unread, decided, markLogSeen } = useTalk(gameId, myId, sandbox, wide);
  const context = useMemo(() => tableContext(game, sandbox, asked, userNames, seatStates), [game, sandbox, asked, userNames, seatStates]);
  const send = (message: ClientMessage) => socket.current?.send(message);
  // the sandbox's and the host's: the game comes back as it was, nothing to animate
  const undo = () => {
    useGameStore.getState().expectSnapshot();
    send(undoMessage(token));
  };
  // the viewer's auto-pass toggles, kept per game and user in this browser
  useEffect(() => useAutoPass.getState().load(gameId, myId), [gameId, myId]);
  const skipped = useSkippedPass(game?.input, game?.players?.find((player) => player.number === asked), game?.turn?.dieRoll, version);
  // a pass the toggles send offers nothing on the board
  const all = useMemo(() => (skipped ? [] : moves(game?.input)), [game, skipped]);
  const picked = useSelection((state) => state.picked);

  // a move picks an option, submits an answer, or picks the option and answers the decision it asks next
  const sendMove = (move: Move, event: Answer | null) => {
    decided();
    const { choose, submit, intent } = plan(move, event);
    if (choose !== null) {
      if (intent && asked !== null) {
        useGameStore.getState().setIntent({ player: asked, event: intent, afterVersion: version });
      }
      send(chooseMessage(token, choose));
    } else if (submit) {
      send(submitMessage(token, submit));
    }
  };

  // the board and the mats: what the moves left name lights up; a click picks it, and sends the only move left
  const answering = useMemo<Answering>(
    () => ({
      offer: offerOf(all, picked),
      onTarget: (target, anchor) => {
        const selection = useSelection.getState();
        const { send: only } = afterPick(all, selection.picked, target);
        if (only && !only.pick) {
          selection.clear();
          sendMove(only, only.event);
          return;
        }
        selection.pick(target, goesOnOnBoard(all, selection.picked, target) ? null : anchor);
        if (only) {
          selection.startPick(only);
        }
      },
      onStack: (ids, anchor) => useSelection.getState().chooseInStack(ids, anchor),
      onUnpick: (target) => useSelection.getState().unpick(target),
    }),
    // sendMove reads the latest token and version
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [all, picked, token, version],
  );

  // a new game answers the decision a move chose its option for, while it still takes it; the panel stays busy until
  // the game after that answer comes (a rejection clears it too)
  useEffect(() => {
    const store = useGameStore.getState();
    const intent = store.intent;
    if (!intent || version <= intent.afterVersion) {
      return;
    }
    const due = intent.sent ? null : intentDue(intent, version, game?.input);
    if (due) {
      store.setIntent({ ...intent, sent: true, afterVersion: version });
      send(submitMessage(store.token, due));
    } else {
      store.setIntent(null);
    }
  }, [version, game]);

  // the pass the toggles skip goes at once, without the viewer's click: once per game (a reconnect's game sends it
  // again when the first was lost), not while an intent waits, and not as his decision for the log's red line. A "Pass
  // once" asks again after it
  useEffect(() => {
    const store = useGameStore.getState();
    if (!skipped || useAutoPass.getState().sent?.version === version || store.intent) {
      return;
    }
    const { choose, submit } = plan(skipped.move, skipped.event);
    const sent = choose !== null ? send(chooseMessage(store.token, choose)) : submit ? send(submitMessage(store.token, submit)) : false;
    if (sent) {
      useAutoPass.getState().passed(version, skipped);
    }
    // send reads the socket of this table
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [skipped, version]);

  // a pass the toggles send isn't the viewer's move: no red edge, no notice
  const yourMove = (game?.input?.kind === 'Decide' || game?.input?.kind === 'Choose') && !skipped;
  // what the game asks, for the notification while the tab is in the background
  const asks = yourMove ? [pauseOf(game?.input, context).heading, pauseLineText(pauseOf(game?.input, context))].filter(Boolean).join(': ') : null;
  useYourMoveNotice(yourMove, name || 'Frakkin Toasters', asks, gameId, sandbox);
  // an observer holds no seat: no turn of his; a sandbox's user is asked for every seat
  const seat = game?.viewer?.kind === 'PlayerViewer' ? game.viewer.playerNumber : null;
  const sounds = !!game && !sandbox;
  useYourMoveSound(sounds ? yourMove : null, sounds ? seat !== null && game.turn?.currentPlayer === seat : null);
  useEffect(() => {
    document.title = `${yourMove ? '● ' : ''}${name || 'Frakkin Toasters'}`;
    // the tab's icon marks an input for you too
    const icon = document.querySelector<HTMLLinkElement>('link[rel="icon"]');
    if (icon) {
      icon.href = yourMove ? '/favicon-move.svg' : '/logo.svg';
    }
  }, [game, name]);

  // a wide screen has no switch: the log has a column of its own, and the chat shows under the turn
  const toggle = wide ? null : <ChatToggle chat={chat} unread={unread} />;
  const log = <LogPanel toggle={toggle} seenBefore={sandbox ? null : logSeen} onSeen={markLogSeen} />;

  return (
    <Table.Provider value={context}>
      <AnsweringContext.Provider value={answering}>
        <main className="table-page" onContextMenu={noMenuWithoutMouse}>
          {!game ? (
            // before a game, only a refusal is rejected: the server says why it can't open the game
            rejected ? (
              <div className="connecting">
                <p className="error">{rejected.message}</p>
                <Link to="/">Back</Link>
              </div>
            ) : (
              <p className="muted connecting">Connecting…</p>
            )
          ) : (
            <div className={`table-main ${wide ? 'wide' : ''}`.trim()}>
              {wide && <div className="table-side log-column">{log}</div>}
              <div className="table-side left">
                {/* the turn and the decision in one panel, red while the game waits for the viewer */}
                <div className={`turn-input ${yourMove ? 'your-move' : ''}`.trim()}>
                  <TurnPanel name={name} connection={connection} />
                  <InputPanel onMove={sendMove} />
                </div>
                <AnytimePanel
                  onSubmit={(event) => {
                    decided();
                    send(submitMessage(token, event));
                  }}
                />
                {/* the log, or the chat in its place, takes what the panels above leave */}
                {chat.shown ? (
                  <ChatPanel
                    toggle={toggle}
                    writes={writes(room, myId)}
                    seenBefore={chatSeenBefore}
                    send={(text: string) => !!send({ type: 'say', text })}
                    autoFocus={!wide}
                  />
                ) : (
                  !wide && log
                )}
              </div>
              <div className={`board ${yourMove ? 'your-move' : ''}`.trim()}>
                <BoardSvg />
                <SettingsButton
                  gameId={gameId}
                  room={room}
                  myId={myId}
                  seed={seed}
                  hosting={hosting}
                  onUndo={undo}
                  onInject={(event: EventValue) => send(injectMessage(token, event))}
                />
              </div>
              <div className="table-side right">
                <PlayersPanel />
              </div>
            </div>
          )}
          {game && <TablePlayback />}
          <ArtPreview />
          <RevealLayer />
          <AnswerPopover onMove={sendMove} />
          <ReferenceDrawer />
          <ResultsDialog gameId={gameId} room={room} myId={myId} />
          <ProblemDrawer gameId={gameId} />
        </main>
      </AnsweringContext.Provider>
    </Table.Provider>
  );
}

// Without a mouse the context menu only comes from a long press, which means to look at or pick what is under the finger;
// a field keeps it for pasting. styles.css stops iOS' callout, which fires no contextmenu event.
function noMenuWithoutMouse(event: React.MouseEvent) {
  const mouse = window.matchMedia?.('(any-pointer: fine)').matches ?? true;
  if (!mouse && !(event.target instanceof Element && event.target.closest('input, textarea, [contenteditable]'))) {
    event.preventDefault();
  }
}

// The players and observers of a game write in its chat; whoever only watches a finished game reads it.
function writes(room: Room | null, myId: string | undefined): boolean {
  return !!room && room.mode === 'STANDARD' && [...room.players, ...room.observers].some((participant) => participant.userId === myId);
}

interface ChatSwitch {
  shown: boolean;
  show(shown: boolean): void;
}

// The chat in the log's place and back: one button over the panel's top right, named for where it goes ("Logs" while
// the chat shows), with what came since the chat was last open. A sandbox has its "Facts" switch there instead.
function ChatToggle({ chat, unread }: { chat: ChatSwitch; unread: number }) {
  return (
    <button type="button" className="log-toggle cf" title={chat.shown ? 'Back to the log' : 'Show the chat'} onClick={() => chat.show(!chat.shown)}>
      {chat.shown ? 'Logs' : 'Chat'}
      {unread > 0 && (
        <span className="unread" aria-label={`${unread} new`}>
          {unread}
        </span>
      )}
    </button>
  );
}

// The board is as high as the screen and as wide as its picture then. Where that leaves this much of the screen's width
// beside it, the log gets a column of its own (styles.css: .table-main.wide, whose columns' least widths, gaps and
// padding take 1040px of it).
const WIDE_SIDES = 1180;
const BOARD_RATIO = 2003 / 2317;

function onResize(changed: () => void) {
  window.addEventListener('resize', changed);
  return () => window.removeEventListener('resize', changed);
}

function useWide(): boolean {
  return useSyncExternalStore(onResize, () => window.innerWidth - window.innerHeight * BOARD_RATIO >= WIDE_SIDES);
}

/**
 * Where the viewer left off, kept per game and user in this browser. The log's red line goes above the first entry
 * after his last decision: it moves on with the game that follows his next one. The chat's goes under the last message
 * he had seen when he opened it, and everything in it is seen while it is open. A sandbox has neither.
 */
function useTalk(gameId: string, myId: string | undefined, sandbox: boolean, wide: boolean) {
  const logLength = useGameStore((state) => state.log.length);
  const version = useGameStore((state) => state.version);
  const messages = useChatStore((state) => state.messages);
  const key = (kind: string) => `${kind}:${gameId}:${myId ?? ''}`;
  const [logSeen, setLogSeen] = useState<number | null>(() => readLastSeen(key('log')));
  const [chatSeen, setChatSeen] = useState<number | null>(() => readLastSeen(key('chat')));
  const [chatSeenBefore, setChatSeenBefore] = useState<number | null>(null);
  const [switched, setSwitched] = useState(false);
  // a wide screen shows the chat beside the log, a narrower one in its place while the switch says so
  const shown = (switched || wide) && !sandbox;
  // the red line goes under the last message seen when the chat opens, either way
  const [wasShown, setWasShown] = useState(false);
  if (shown !== wasShown) {
    setWasShown(shown);
    if (shown) {
      setChatSeenBefore(chatSeen);
    }
  }
  const seenOnNextGame = useRef(false);

  const markLogSeen = () => {
    const length = useGameStore.getState().log.length;
    setLogSeen(length);
    writeLastSeen(key('log'), length);
  };
  // the first visit has seen everything so far
  useEffect(() => {
    if (logSeen === null && logLength > 0) {
      markLogSeen();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [logLength]);
  // the game after his decision, with its entries, is his: the line moves under them
  useEffect(() => {
    if (seenOnNextGame.current) {
      seenOnNextGame.current = false;
      markLogSeen();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [version]);

  const newest = messages.at(-1)?.id ?? null;
  useEffect(() => {
    if (shown && newest !== null && newest !== chatSeen) {
      setChatSeen(newest);
      writeLastSeen(key('chat'), newest);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [shown, newest]);

  const unread = shown || sandbox ? 0 : messages.filter((line) => line.id > (chatSeen ?? 0) && line.userId !== myId).length;
  return {
    chat: { shown, show: setSwitched },
    logSeen,
    chatSeenBefore,
    unread,
    decided: () => {
      seenOnNextGame.current = true;
    },
    markLogSeen,
  };
}
