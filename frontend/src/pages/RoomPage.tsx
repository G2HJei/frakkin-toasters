import {useState} from 'react';
import {Link} from 'react-router';
import {type FileSummary, type Participant, type Room, useMe} from '../api/queries';
import {ArtPreview} from '../art/Art';
import {sameOptions} from '../labels/gameOptions';
import {useChatOnScreen} from '../live/chatStore';
import {type ConnectionState, isDown} from '../live/GameSocket';
import {useRoomStore} from '../live/roomStore';
import {ChatPanel} from '../table/chat/ChatPanel';
import {Medals} from '../profile/Medals';
import {Photo} from '../profile/Photo';
import {RankLine} from '../profile/RankLine';
import {useFilePopover} from '../profile/useFilePopover';
import {Tips} from '../statistics/Tips';
import {BotMenu, BotVisor} from '../table/session/BotMenu';
import type {Character} from '../wire/types';
import {ConnectionLost} from './ConnectionLost';
import {GameSettings, type GameType} from './GameSettings';

const SEATS = [1, 2, 3, 4, 5, 6, 7];

// the server's Lobby.MIN_PLAYERS: the host closes no seat past it
const MIN_SEATS = 3;

const NO_FILE: FileSummary = {rank: 0, portrait: null, bio: null, achievements: []};

const STARTS_CYLON = 'The host is always dealt a "You Are a Cylon" card and goes first, but can\'t pick a Cylon Leader';

export interface RoomPageProps {
    room: Room;
    connection: ConnectionState;
    onReconnect: () => void;
    // a message in the game's chat, over its socket: whether it went out
    onSay: (text: string) => boolean;
}

/**
 * The lobby, on the game's socket: the room comes whenever it changes, and the commands go out over it.
 */
export function RoomPage({room, connection, onReconnect, onSay}: RoomPageProps) {
    const me = useMe();
    const act = useRoomStore((state) => state.act);
    const refused = useRoomStore((state) => state.refused);
    const connected = connection === 'open';
    const type = useDraft<GameType>(room, sameType, refused, connected, ({pace, minutesPerPlayer}) => act({type: 'pace', pace, minutesPerPlayer}));
    const options = useDraft(room.options, (one, other) => sameOptions(one, other) && one.startAsCylon === other.startAsCylon,
        refused, connected, (options) => act({type: 'options', options}));
    const {startAsCylon} = options.shown;
    const file = useFilePopover();
    const settingsRefusal = type.refusal ?? options.refusal;
    const myId = me.data?.id;
    const seated = room.players.some((player) => player.userId === myId);
    const observing = room.observers.some((observer) => observer.userId === myId);
    const isHost = room.hostUserId === myId;
    const bots = room.players.filter((player) => player.bot).length;
    // The closed seats are the highest free ones, so the host closes the last open seat and opens the first closed one;
    // a player or a bot takes the first open one.
    const free = SEATS.filter((seat) => !room.players.some((player) => player.playerNumber === seat));
    const open = free.slice(0, free.length - room.closedSeats);
    const closed = free.slice(open.length);
    const freeSeat = open.at(0);
    const closable = SEATS.length - room.closedSeats > MIN_SEATS ? open.at(-1) : undefined;
    // a live game starts with everyone who plays it here
    const away = room.pace === 'LIVE'
        ? room.players.filter((player) => !player.bot && !room.online.includes(player.userId))
        : [];
    // whoever has the game open is there; a bot always is
    const presence = (participant: Participant) => {
        if (participant.bot) {
            return <BotVisor/>;
        }
        const online = room.online.includes(participant.userId);
        return <span className={`presence ${online ? 'online' : 'away'}`} role="img"
                     aria-label={online ? 'here' : 'away'} title={online ? 'Here' : 'Away'}/>;
    };

    const name = ({userId, name, bot}: Participant) => (
        <span key={userId} className="participant" {...(bot ? {} : file.opens(userId))}>
            <Link className="participant-name" to={`/users/${userId}`}>
                {name}
            </Link>
        </span>
    );
    const photo = ({userId, name}: Participant) => (
        <span key={`photo of ${userId}`} {...file.opens(userId)}>
            <Photo name={name} portrait={room.files[userId]?.portrait ?? null}/>
        </span>
    );

    const hostTools = (participant: Participant) =>
        isHost &&
        participant.userId !== myId &&
        (participant.bot ? (
            <span className="host-tools">
        <button type="button" className="link"
                onClick={() => act({type: 'removeBot', playerNumber: participant.playerNumber ?? 0})}>
          Remove
        </button>
      </span>
        ) : (
            <span className="host-tools">
        <button type="button" className="link"
                onClick={() => act({type: 'kick', userId: participant.userId, ban: false})}>
          Remove
        </button>
        <button
            type="button"
            className="link danger"
            onClick={() => window.confirm(`Ban ${participant.name} from this game?`) && act({
                type: 'kick',
                userId: participant.userId,
                ban: true
            })}
        >
          Ban
        </button>
      </span>
        ));

    const seatOf = (player: Participant) => {
        const isHosts = player.userId === room.hostUserId;
        const top = (
            <>
                <span className="seat-name">{presence(player)} {name(player)}</span>
                {isHosts && <span className="badge">host</span>}
                {room.practice && isHosts && (isHost ? (
                    <button type="button" className="start-cylon" aria-pressed={startAsCylon}
                            title={STARTS_CYLON}
                            onClick={() => options.change({...options.shown, startAsCylon: !startAsCylon})}>
                        Start Cylon
                    </button>
                ) : startAsCylon && (
                    <span className="badge alert start-cylon" title={STARTS_CYLON}>Starts as a Cylon</span>
                ))}
                {hostTools(player)}
            </>
        );
        if (player.bot) {
            return top;
        }
        const {rank, bio, achievements} = room.files[player.userId] ?? NO_FILE;
        return (
            <>
                {photo(player)}
                <div className="seat-file">
                    <div>{top}</div>
                    {bio && <p className="seat-bio">{bio}</p>}
                    <div>
                        <RankLine rank={rank}/>
                        <Medals name={player.name} achievements={achievements}/>
                    </div>
                </div>
            </>
        );
    };

    return (
        <main className="page wide room">
            <Link className="back-link" to="/play">
                ← Play
            </Link>
            <header className="page-head">
                <h1 className="label">{room.name}</h1>
                <div className="page-actions">
                    {(seated || observing) && !isHost && <button type="button" onClick={() => act({
                        type: 'leave',
                        toBot: false,
                        preset: null
                    })}>Leave</button>}
                    {isHost && (
                        <button type="button" className="primary"
                                disabled={room.players.length < 3 || bots === room.players.length || away.length > 0
                                    || room.optionsProblem !== null}
                                onClick={() => act({type: 'start'})}>
                            Start
                            with {room.players.length} players{bots > 0 ? ` (${bots === 1 ? '1 bot' : `${bots} bots`})` : ''}
                        </button>
                    )}
                    {isHost && (
                        <button type="button" className="danger"
                                onClick={() => window.confirm('Cancel this game for everyone?') && act({type: 'cancel'})}>
                            Cancel the game
                        </button>
                    )}
                </div>
            </header>
            {away.length > 0 && (
                <p className="muted" role="status">
                    A live game starts with everyone here. Away: {away.map((player) => player.name).join(', ')}
                </p>
            )}
            {room.optionsProblem && <p className="error" role="status">{room.optionsProblem}</p>}
            {refused && refused !== settingsRefusal && <p className="error">{refused}</p>}
            <div className="room-panels">
                <Tips>
                    <section className="panel seats-panel" aria-label="seats">
                        <div className="seats-head">
                            <h2>Seats</h2>
                            {!seated && (
                                <button type="button" className="primary" disabled={freeSeat === undefined}
                                        onClick={() => act({type: 'join', as: 'PLAYER'})}>
                                    Take a seat
                                </button>
                            )}
                            {isHost && freeSeat !== undefined && (
                                <BotMenu label="Add a bot" prompt="Add a bot…"
                                         onPick={(preset) => act({type: 'addBot', preset, playerNumber: freeSeat})}/>
                            )}
                        </div>
                        <ol className="seats">
                            {SEATS.map((seat) => {
                                const player = room.players.find((candidate) => candidate.playerNumber === seat);
                                const isClosed = closed.includes(seat);
                                return (
                                    <li key={seat} className={player ? 'taken' : isClosed ? 'closed' : 'free'}>
                                        {player ? seatOf(player) :
                                            <span className="muted">{isClosed ? 'closed' : 'free'}</span>}
                                        {isHost && seat === closable && (
                                            <span className="host-tools">
                          <button type="button" className="link" aria-label={`Close seat ${seat}`}
                                  onClick={() => act({type: 'closeSeats', count: room.closedSeats + 1})}>
                            Close
                          </button>
                        </span>
                                        )}
                                        {isHost && seat === closed.at(0) && (
                                            <span className="host-tools">
                          <button type="button" className="link" aria-label={`Open seat ${seat}`}
                                  onClick={() => act({type: 'closeSeats', count: room.closedSeats - 1})}>
                            Open
                          </button>
                        </span>
                                        )}
                                    </li>
                                );
                            })}
                        </ol>
                        <h3>Observers</h3>
                        {room.observers.length === 0 ? (
                            <p className="muted">none</p>
                        ) : (
                            <ul className="observers">
                                {room.observers.map((observer) => (
                                    <li key={observer.userId}>
                                        {presence(observer)} {photo(observer)} {name(observer)}
                                        <RankLine rank={room.files[observer.userId]?.rank ?? 0}/>
                                        {hostTools(observer)}
                                    </li>
                                ))}
                            </ul>
                        )}
                    </section>
                </Tips>
                <GameSettings
                    objective={room.objective}
                    type={type.shown}
                    practice={room.practice}
                    options={options.shown}
                    isHost={isHost}
                    refusal={settingsRefusal}
                    onObjective={(objective) => act({type: 'objective', objective})}
                    onType={type.change}
                    onOptions={(picked) => options.change({...picked, startAsCylon})}
                />
                <RoomChat myId={myId} writes={seated || observing} onSay={onSay}
                          portraitOf={(userId) => room.files[userId]?.portrait ?? null}/>
            </div>
            {connection === 'reconnecting' && (
                <p className="muted" role="status">
                    Reconnecting…
                </p>
            )}
            <ArtPreview/>
            {file.popover}
            {isDown(connection) && <ConnectionLost connection={connection} onReconnect={onReconnect}/>}
        </main>
    );
}

function sameType(one: GameType, other: GameType): boolean {
    return one.pace === other.pace && one.minutesPerPlayer === other.minutesPerPlayer;
}

// What the host sets goes out whole with every click, so what he clicked last shows until the room comes back with it: the
// next click builds on it, not on a room that is still on its way. A click the connection lost never comes back: what the
// server holds shows again.
function useDraft<T>(saved: T, same: (one: T, other: T) => boolean, refused: string | null, connected: boolean, send: (value: T) => void) {
    const [draft, setDraft] = useState<T | null>(null);
    const [refusal, setRefusal] = useState<string | null>(null);
    if (draft && (refused !== null || !connected || same(draft, saved))) {
        setDraft(null);
        setRefusal(refused);
    }
    return {
        shown: draft ?? saved,
        refusal: refused === refusal ? refusal : null,
        change: (next: T) => {
            setRefusal(null);
            setDraft(next);
            send(next);
        },
    };
}

// The game's chat, which goes on at the table once it starts: what the viewer read here is read there. Anyone with the
// lobby open reads it, its players and observers write.
function RoomChat({myId, writes, onSay, portraitOf}: {
    myId: string | undefined;
    writes: boolean;
    onSay: (text: string) => boolean;
    portraitOf: (userId: string) => Character | null;
}) {
    useChatOnScreen(true);
    return <ChatPanel head={<h2>Chat</h2>} writes={writes} myId={myId} send={onSay} portraitOf={portraitOf}/>;
}
