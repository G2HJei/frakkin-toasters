import { useCallback, useEffect, useMemo, useRef } from 'react';
import { Link, useParams, useSearchParams } from 'react-router';
import { useMe, useNotificationSettings, type Room } from '../api/queries';
import { AnytimePanel } from '../input/AnytimePanel';
import { InputPanel } from '../input/InputPanel';
import { openPick } from '../input/AnswerPanel';
import { intentDue, plan, tableMoves, targetKey, type Answer, type Move } from '../input/answers';
import { CARDS_INTO_CHECK, modeOf, useAutoPass } from '../input/autoPass';
import { useShipView } from '../table/board/shipView';
import { useSelection } from '../input/selection';
import type { EventValue } from '../input/eventModel';
import { DOWN_NOTICE, abandonedNotice, deletedNotice } from '../labels/connection';
import { GameSocket, isDown, type ConnectionState } from '../live/GameSocket';
import { isChatMessage, useChatStore } from '../live/chatStore';
import { cardsAheadMessage, chooseMessage, injectMessage, revealWaitedForMessage, submitMessage, undoMessage, useGameStore } from '../live/gameStore';
import { paying, useClock } from '../live/clockStore';
import { useReloadOnNewBuild } from '../live/newBuild';
import { isRoomMessage, useRoomStore } from '../live/roomStore';
import { BoardButtons } from '../table/board/BoardButtons';
import { BoardSvg } from '../table/board/BoardSvg';
import { useIsLive, useShown, useShownGame } from '../table/playback';
import { PlaybackBar } from '../table/PlaybackBar';
import { askedIn, TablePlayback } from '../table/TablePlayback';
import { ArtPreview } from '../art/Art';
import { AnswerPopover } from '../input/AnswerPopover';
import { AnsweringContext, offerOf, pickOffer, useHoverRelease, withAsked, withHovered, type Answering } from '../input/boardAnswers';
import { clickTarget } from '../input/boardClicks';
import { ConfirmMove, PreviewMove } from '../input/ConfirmMove';
import { AutoPassDialog } from '../input/AutoPassDialog';

import { ChatPanel } from '../table/chat/ChatPanel';
import { QuickLinesDialog } from '../table/chat/QuickLines';
import { TableTalkProvider } from '../table/chat/tableTalk';
import { useChatPlace } from '../table/chat/chatPlace';
import { useYourMoveIcon, useYourMoveNotice } from '../table/notify';
import { useYourMoveSound } from '../table/sound';
import { useLayout } from '../table/layout';
import { LogPanel } from '../table/log/LogPanel';
import { PanelSwitch, useMobilePanel, type MobilePanel } from '../table/MobilePanels';
import { isNotesMessage, NotesDrawer, useNotes } from '../table/notes/NotesDrawer';
import { PlayersPanel } from '../table/players/PlayersPanel';
import { RevealLayer } from '../table/reveal';
import { DecksDialog } from '../table/board/DecksDialog';
import { CrossroadsPhase } from '../table/crossroads/CrossroadsPhase';
import { ReferenceDrawer } from '../table/reference/ReferenceDrawer';
import { isProblemMessage, ProblemDrawer, useProblem } from '../table/problem/ProblemDrawer';
import { isBotAnswerMessage, useBotAnswer } from '../sandbox/botAnswer';
import { ResultsDialog } from '../table/results/ResultsDialog';
import { SettingsDialog } from '../table/settings/SettingsDialog';
import { Table, tableContext, type SeatState } from '../table/tableContext';
import { TurnPanel, TurnTab } from '../table/turn/TurnPanel';
import { useTalk } from '../table/useTalk';
import type { ClientMessage } from '../wire/types';
import { ConnectionLost } from './ConnectionLost';
import { pageTitle, usePageTitle } from './pageTitle';
import { RoomPage } from './RoomPage';
import { SiteFrame } from './Site';

export function TablePage() {
  const { id = '' } = useParams();
  const socket = useGameSocket(id);
  const room = useRoomStore((state) => state.room);
  usePageTitle(gameName(room));
  const connection = useGameStore((state) => state.connection);
  // a redeploy may take longer than the socket tries; one that is replaced or idle stays down until the user connects
  useReloadOnNewBuild(connection === 'disconnected');
  const rejected = useGameStore((state) => state.rejected);
  const me = useMe();
  const myId = me.data?.id;
  useJoinOnOpen(room, myId);
  const seats = room?.players;
  const userNames = useMemo(
    () => Object.fromEntries((seats ?? []).filter((seat) => seat.playerNumber !== null).map((seat) => [seat.playerNumber as number, seat.name])),
    [seats],
  );
  const online = room?.online;
  const playerCount = room?.mode === 'STANDARD' ? (room.playerCount ?? 0) : 0;
  const seatStates = useMemo(() => {
    const states: Partial<Record<number, SeatState>> = {};
    for (let seat = 1; seat <= playerCount; seat++) {
      const holder = (seats ?? []).find((candidate) => candidate.playerNumber === seat);
      states[seat] = !holder ? 'vacant' : holder.bot ? 'bot' : (online ?? []).includes(holder.userId) ? 'online' : 'away';
    }
    return states;
  }, [seats, online, playerCount]);
  const out = connection === 'abandoned' ? abandonedNotice(room, myId) : connection === 'deleted' ? deletedNotice(room) : OUT_OF_THE_GAME[connection];
  if (out) {
    return <Unavailable reason={out} />;
  }
  if (!room) {
    // the room comes first in a lobby, after the game at the table; before it, only a refusal is rejected: the server
    // says why it can't open the game
    return rejected ? (
      <Unavailable reason={rejected.message ?? 'The game can\'t be opened.'} />
    ) : (
      <main className="table-page">
        <Connecting connection={connection} onReconnect={socket.reconnect} />
      </main>
    );
  }
  if (room.status === 'LOBBY') {
    return (
      <SiteFrame>
        <RoomPage room={room} connection={connection} onReconnect={socket.reconnect} onSay={(text) => socket.send({ type: 'say', text })} />
      </SiteFrame>
    );
  }
  if (room.unavailableReason) {
    return <Unavailable reason={room.unavailableReason} />;
  }
  // a running game the user isn't in shows only its room, until he joins it as an observer (a finished one anyone watches)
  const inGame = [...room.players, ...room.observers].some((participant) => participant.userId === myId);
  if (room.status === 'RUNNING' && room.mode === 'STANDARD' && myId && !inGame) {
    return <NotInTheGame />;
  }
  return <LiveTable gameId={id} room={room} myId={myId} userNames={userNames} seatStates={seatStates} send={socket.send} reconnect={socket.reconnect} />;
}

// before the room comes, and where it never does, the game has no name
function gameName(room: Room | null): string {
  return room?.name || 'Game';
}

interface Socket {
  send(message: ClientMessage): boolean;
  reconnect(): void;
}

/**
 * The tab's one socket to the game, from its lobby on: the room, then the game once it started, and the chat. The room's
 * commands go out over it too (useRoomStore's act).
 */
function useGameSocket(gameId: string): Socket {
  const socket = useRef<GameSocket | null>(null);
  useEffect(() => {
    useGameStore.getState().reset();
    useChatStore.getState().reset();
    useRoomStore.getState().reset();
    useAutoPass.getState().reset();
    useBotAnswer.getState().reset();
    useNotes.getState().reset();
    useClock.getState().reset();
    const live = new GameSocket(
      gameId,
      (message) => {
        if (message.type === 'autoPass') {
          // the viewer's auto-pass toggles in this game, as the server keeps them
          useAutoPass.getState().received(message.modes ?? {});
        } else if (message.type === 'clock') {
          useClock.getState().receive(message);
        } else if (isRoomMessage(message)) {
          useRoomStore.getState().receive(message);
          // the chat's lines name their writers by id
          useChatStore.getState().receive(message);
        } else if (isProblemMessage(message)) {
          useProblem.getState().receive(message);
        } else if (isNotesMessage(message)) {
          useNotes.getState().receive(message);
        } else if (isBotAnswerMessage(message)) {
          useBotAnswer.getState().receive(message);
        } else if (isChatMessage(message)) {
          useChatStore.getState().receive(message);
        } else {
          useGameStore.getState().receive(message);
        }
      },
      (state) => useGameStore.getState().setConnection(state),
    );
    socket.current = live;
    useRoomStore.getState().setSender((message) => live.send(message));
    useAutoPass.getState().setSender((message) => live.send(message));
    live.connect();
    return () => {
      useRoomStore.getState().setSender(null);
      useAutoPass.getState().setSender(null);
      live.close();
    };
  }, [gameId]);
  return useMemo(
    () => ({
      send: (message) => socket.current?.send(message) ?? false,
      reconnect: () => socket.current?.connect(),
    }),
    [],
  );
}

/**
 * A visitor who opens a game that isn't over observes it, a lobby until he takes a seat: the tab joins once the room
 * comes, unless the user is in the game already. A link may say how to join (?join=player), a word the tab drops from
 * its address, so a reload doesn't join again.
 */
function useJoinOnOpen(room: Room | null, myId: string | undefined) {
  const [params, setParams] = useSearchParams();
  const join = params.get('join');
  // once per game: a room may come again before the address drops the word, and a user who leaves the lobby stays in
  // it as a visitor
  const sent = useRef<string | null>(null);
  useEffect(() => {
    const open = (room?.status === 'LOBBY' || room?.status === 'RUNNING') && room.mode === 'STANDARD';
    if ((!join && !open) || !room || !myId || sent.current === room.id) {
      return;
    }
    sent.current = room.id;
    const inGame = [...room.players, ...room.observers].some((participant) => participant.userId === myId);
    if (!inGame && room.status !== 'FINISHED') {
      useRoomStore.getState().act({ type: 'join', as: join === 'player' ? 'PLAYER' : 'OBSERVER' });
    }
    if (join) {
      setParams(
        (current) => {
          current.delete('join');
          return current;
        },
        { replace: true },
      );
    }
  }, [join, room, myId, setParams]);
}

function Connecting({ connection, onReconnect }: { connection: ConnectionState; onReconnect: () => void }) {
  return isDown(connection) ? (
    <div className="connecting" role="alert">
      <p className="error">{connection === 'disconnected' ? "Couldn't connect to the game." : DOWN_NOTICE[connection].sentence}</p>
      <button type="button" onClick={onReconnect}>
        {connection === 'disconnected' ? 'Try again' : 'Connect here'}
      </button>
    </div>
  ) : (
    <p className="muted connecting">Connecting…</p>
  );
}

function Unavailable({ reason }: { reason: string }) {
  return (
    <SiteFrame>
      <main className="page">
        <p className="error">{reason}</p>
        <Link to="/play">Back to the games</Link>
      </main>
    </SiteFrame>
  );
}

// The tab joins a running game as an observer on its own (useJoinOnOpen), then connects again, and gets the game.
function NotInTheGame() {
  const refused = useRoomStore((state) => state.refused);
  return (
    <SiteFrame>
      <main className="page">
        <p className={refused ? undefined : 'muted'}>{refused ? 'You are not in this game.' : 'Joining as an observer…'}</p>
        <div className="page-actions">
          <Link to="/play">Back to the games</Link>
        </div>
        {refused && <p className="error">{refused}</p>}
      </main>
    </SiteFrame>
  );
}

// the socket stays closed once the user is out of the game
const OUT_OF_THE_GAME: Partial<Record<ConnectionState, string>> = {
  left: 'You left this game.',
  removed: 'The host removed you from this game.',
  banned: 'The host banned you from this game.',
  canceled: 'The host canceled this game.',
};

interface LiveTableProps {
  gameId: string;
  room: Room;
  myId: string | undefined;
  userNames: Partial<Record<number, string>>;
  seatStates: Partial<Record<number, SeatState>>;
  send(message: ClientMessage): boolean;
  reconnect(): void;
}

function LiveTable({ gameId, room, myId, userNames, seatStates, send, reconnect }: LiveTableProps) {
  const name = room.name;
  const seed = room.seed;
  // what goes out is about the live game, and so is what calls the viewer to the table; the table shows the game as far
  // as it has played (table/playback.ts), whose answers come once that is the live one
  const game = useGameStore((state) => state.game);
  const shownGame = useShownGame();
  const isLive = useIsLive();
  const shownAsked = askedIn(useShown().game);
  const token = useGameStore((state) => state.token);
  const connection = useGameStore((state) => state.connection);
  const rejected = useGameStore((state) => state.rejected);
  const version = useGameStore((state) => state.version);

  // the sandbox's user, who answers for every seat, and anyone else who watches it see every card
  const viewer = game?.viewer?.kind;
  const sandbox = viewer === 'Sandbox' || viewer === 'SandboxObserver';
  // a sandbox has no chat, nor the log's red line, for its watchers neither
  const noTalk = room.mode === 'SANDBOX';
  // a finished game takes no command, not even an undo: the game's ending may come before the room's
  const hosting = room.mode === 'STANDARD' && room.hostUserId === myId && room.status !== 'FINISHED' && !game?.outcome;
  const asked = askedIn(game);
  const layout = useLayout();
  const wide = layout === 'wide';
  const mobile = layout === 'mobile';
  const chatInLog = useChatPlace((state) => state.place) === 'IN_LOG' && !noTalk;
  const chatApart = !chatInLog && !noTalk;
  const { panel, previous, panels, pick: pickPanel } = useMobilePanel(chatApart, mobile);
  const chatIn: MobilePanel | null = noTalk ? null : chatInLog ? 'log' : 'chat';
  const switches = chatApart && !wide && !mobile;
  const { chat, logSeen, unread, decided, markLogSeen } = useTalk({
    gameId,
    myId,
    sandbox: noTalk,
    open: mobile ? panel === chatIn : wide || chatInLog,
    switches,
    chatInLog,
  });
  const hostSeat = room.mode === 'STANDARD' ? (room.players.find((seat) => seat.userId === room.hostUserId)?.playerNumber ?? null) : null;
  const context = useMemo(
    () => tableContext(shownGame, sandbox, shownAsked, userNames, seatStates, hostSeat),
    [shownGame, sandbox, shownAsked, userNames, seatStates, hostSeat],
  );
  const liveContext = useMemo(() => tableContext(game, sandbox, asked), [game, sandbox, asked]);
  useEffect(() => useShipView.getState().load(gameId), [gameId]);
  // by the live game, not the one the table still plays: the time runs meanwhile
  useEffect(() => useClock.getState().tick(paying(game, seatStates)), [game, seatStates]);
  const all = useMemo(() => tableMoves(shownGame), [shownGame]);
  const picked = useSelection((state) => state.picked);
  const picking = useSelection((state) => state.picking);
  const filled = useSelection((state) => state.filled);
  const hovered = useSelection((state) => state.hovered);
  const chosen = useSelection((state) => state.chosen);
  const asking = useSelection((state) => state.asking);
  useHoverRelease();

  // a move picks an option, submits an answer, or picks the option and answers the decision it asks next
  const sendMove = (move: Move, event: Answer | null) => {
    decided();
    if (move.anytime && event) {
      send(submitMessage(token, event));
      return;
    }
    const { choose, submit, intent } = plan(move, event);
    if (choose !== null && intent && asked !== null) {
      useGameStore.getState().setIntent({ player: asked, event: intent, afterVersion: version });
    }
    const sent = choose !== null ? send(chooseMessage(token, choose)) : submit ? send(submitMessage(token, submit)) : false;
    if (sent) {
      useGameStore.getState().moveSent();
    }
  };

  // the board and the mats: what the moves left name lights up, and a click picks it. An open picker answers there
  // instead: a click on one of its ships, or of its cards in the hand, picks it into the picker.
  const answering = useMemo<Answering>(() => {
    const picker = pickOffer(openPick(context, picked, picking).shape, filled, picked, context, picking ? [] : all.filter((move) => move.anytime));
    return {
      offer: withAsked(withHovered(picker ?? offerOf(all, picked), hovered), asking?.move ?? chosen),
      onTarget: (target, anchor) => {
        const at = picker?.elements?.get(targetKey(target));
        if (at !== undefined) {
          useSelection.getState().fill(at, anchor);
          return;
        }
        clickTarget(all, target, anchor, context, (move) => sendMove(move, move.event));
      },
      onStack: (ids, anchor) => useSelection.getState().chooseInStack(ids, anchor),
      onUnpick: (target) => {
        const at = picker?.elements?.get(targetKey(target));
        if (at !== undefined) {
          useSelection.getState().unfill(at);
        } else {
          useSelection.getState().unpick(target);
        }
      },
    };
    // sendMove reads the latest token and version
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [all, context, picked, picking, filled, hovered, chosen, asking, token, version]);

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
  }, [version, game, send]);

  // what the toggles pass the server passes itself: the viewer is never asked it
  const yourMove = game?.input?.kind === 'Decide' || game?.input?.kind === 'Choose';
  useYourMoveNotice(yourMove, pageTitle(gameName(room)), sandbox);
  useYourMoveIcon(yourMove);
  const passesCheck = useAutoPass((state) => modeOf(state.modes, CARDS_INTO_CHECK) === 'PASS_ONCE');
  const sound = useNotificationSettings().data?.sound ?? false;
  const waits = yourMove ? 'MOVE' : game?.cardsAhead && !passesCheck ? 'CARDS_AHEAD' : 'NONE';
  useYourMoveSound(game && !sandbox ? waits : null, sound, isLive);
  const asks = yourMove && isLive;

  const say = useCallback((text: string) => send({ type: 'say', text }), [send]);
  const toggle = switches ? <ChatToggle chat={chat} unread={unread} /> : null;
  const log = (
    <LogPanel
      toggle={toggle}
      seenBefore={logSeen}
      onSeen={markLogSeen}
      chat={chatInLog ? { writes: writes(room, myId), send: say, myId } : undefined}
    />
  );

  return (
    <Table.Provider value={context}>
      <AnsweringContext.Provider value={answering}>
        <TableTalkProvider writes={writes(room, myId)} send={say}>
          <main className="table-page" onContextMenu={noMenuWithoutMouse}>
            {!game ? (
              // before a game, only a refusal is rejected: the server says why it can't open the game
              rejected ? (
                <div className="connecting">
                  <p className="error">{rejected.message}</p>
                  <Link to="/">Back</Link>
                </div>
              ) : (
                <Connecting connection={connection} onReconnect={reconnect} />
              )
            ) : (
              // the board and the sides keep their places in every layout, so that a new one keeps what they show
              <div className={`table-main ${layout}`}>
                {(wide || mobile) && (
                  <div className="table-side log-column" hidden={mobile && panel !== 'log'}>
                    {log}
                  </div>
                )}
                {mobile && chatApart && (
                  <div className="table-side log-column" hidden={panel !== 'chat'}>
                    <ChatPanel head={null} writes={writes(room, myId)} myId={myId} send={say} />
                  </div>
                )}
                <div className="table-side left" hidden={mobile && panel !== 'turn'}>
                  <div className={`panel turn-input ${asks ? 'your-move' : ''}`.trim()}>
                    <TurnTab name={name} connection={connection} room={room} />
                    <div className="turn-scroll">
                      <TurnPanel playback={!mobile} />
                      <InputPanel
                        onMove={sendMove}
                        onCardsAhead={(event) => {
                          decided();
                          send(cardsAheadMessage(event));
                        }}
                      />
                    </div>
                  </div>
                  <AnytimePanel
                    onSubmit={(event) => {
                      decided();
                      send(submitMessage(token, event));
                    }}
                  />
                  {!mobile &&
                    (chat.shown && !chatInLog ? (
                      <ChatPanel head={toggle} writes={writes(room, myId)} myId={myId} send={say} autoFocus={!wide} />
                    ) : (
                      !wide && log
                    ))}
                </div>
                <div className={`board ${asks ? 'your-move' : ''}`.trim()} hidden={mobile && panel !== 'board'}>
                  <div className="board-view">
                    <BoardButtons />
                    <BoardSvg />
                    <CrossroadsPhase />
                  </div>
                </div>
                <div className="table-side right" hidden={mobile && panel !== 'players'}>
                  <PlayersPanel />
                </div>
                {viewer === 'PlayerViewer' && (
                  <NotesDrawer hidden={mobile && panel !== 'players'} save={(text) => send({ type: 'saveNotes', text })} />
                )}
              </div>
            )}
            {mobile && <PlaybackBar top={panel === 'log' || panel === 'chat'} />}
            {game && mobile && (
              <PanelSwitch
                panel={panel}
                previous={previous}
                panels={panels}
                onPick={pickPanel}
                yourMove={asks}
                unread={unread}
                chatIn={chatIn}
                room={room}
              />
            )}
            {game && <TablePlayback names={liveContext} />}
            {game && isDown(connection) && <ConnectionLost connection={connection} onReconnect={reconnect} />}
            <ArtPreview />
            <DecksDialog />
            {/* outside the table's columns, whose size containment would hold a fixed backdrop in them */}
            {game && <AutoPassDialog />}
            <QuickLinesDialog />
            {game && (
              <SettingsDialog
                gameId={gameId}
                room={room}
                myId={myId}
                seed={seed}
                hosting={hosting}
                onUndo={() => send(undoMessage(token))}
                onRevealWaitedFor={() => send(revealWaitedForMessage(token))}
                onInject={(event: EventValue) => send(injectMessage(token, event))}
                onBotAnswer={() => send({ type: 'botAnswer', token })}
              />
            )}
            <RevealLayer />
            {/* beside a click on the board or a mat: on a phone it would lie over the turn's panel, which holds the same */}
            {(!mobile || panel === 'board' || panel === 'players') && <AnswerPopover onMove={sendMove} />}
            <ConfirmMove onMove={sendMove} />
            <PreviewMove />
            <ReferenceDrawer />
            <ResultsDialog gameId={gameId} room={room} myId={myId} />
            <ProblemDrawer send={(text) => send({ type: 'reportProblem', text })} />
          </main>
        </TableTalkProvider>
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
function writes(room: Room, myId: string | undefined): boolean {
  return room.mode === 'STANDARD' && [...room.players, ...room.observers].some((participant) => participant.userId === myId);
}

interface ChatSwitch {
  shown: boolean;
  show(shown: boolean): void;
}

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
