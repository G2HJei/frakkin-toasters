import {useState} from 'react';
import {Link} from 'react-router';
import {type Participant, type Room, useMe} from '../api/queries';
import {type GameOptions, sameOptions} from '../labels/gameOptions';
import {useChatOnScreen} from '../live/chatStore';
import {type ConnectionState, isDown} from '../live/GameSocket';
import {useRoomStore} from '../live/roomStore';
import {ChatPanel} from '../table/chat/ChatPanel';
import {BotMenu, BotVisor} from '../table/session/BotMenu';
import {ConnectionLost} from './ConnectionLost';
import {GameSettings} from './GameSettings';

const SEATS = [1, 2, 3, 4, 5, 6, 7];

// the server's Lobby.MIN_PLAYERS: the host closes no seat past it
const MIN_SEATS = 3;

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
    const options = useOptionsDraft(room.options, refused, connection === 'open', (options) => act({type: 'options', options}));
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
    // whoever has the game open is there; a bot always is, its visor sweeping as on the mats
    const presence = (participant: Participant) => {
        if (participant.bot) {
            return <BotVisor/>;
        }
        const online = room.online.includes(participant.userId);
        return <span className={`presence ${online ? 'online' : 'away'}`} role="img"
                     aria-label={online ? 'here' : 'away'} title={online ? 'Here' : 'Away'}/>;
    };

    const name = (participant: Participant) => (
        <Link className="participant-name" to={`/users/${participant.userId}`}>
            {participant.name}
        </Link>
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

    return (
        <main className="page room">
            <Link className="back-link" to="/play">
                ← Play
            </Link>
            <header className="page-head">
                <h1 className="label">{room.name}</h1>
            </header>
            <GameSettings
                room={room}
                isHost={isHost}
                options={options.shown}
                refusal={options.refusal}
                onObjective={(objective) => act({type: 'objective', objective})}
                onPace={(pace, minutesPerPlayer) => act({type: 'pace', pace, minutesPerPlayer})}
                onOptions={options.change}
            />
            <div className="room-panels">
                <section className="panel cf" aria-label="seats">
                    <div className="seats-head">
                        <h2>Seats</h2>
                        {!seated && (
                            <button type="button" className="primary" disabled={freeSeat === undefined}
                                    onClick={() => act({type: 'join', as: 'PLAYER'})}>
                                Take a seat
                            </button>
                        )}
                        {/* a bot takes the first free seat */}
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
                                    {player && presence(player)} {player ? name(player) :
                                    <span className="muted">{isClosed ? 'closed' : 'free'}</span>}
                                    {player?.userId === room.hostUserId ? <span className="badge">host</span> : null}
                                    {player && hostTools(player)}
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
                    <h2>Observers</h2>
                    {room.observers.length === 0 ? (
                        <p className="muted">none</p>
                    ) : (
                        <ul className="observers">
                            {room.observers.map((observer) => (
                                <li key={observer.userId}>
                                    {presence(observer)} {name(observer)}
                                    {hostTools(observer)}
                                </li>
                            ))}
                        </ul>
                    )}
                </section>
                <RoomChat myId={myId} writes={seated || observing} onSay={onSay}/>
            </div>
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
            {away.length > 0 && (
                <p className="muted" role="status">
                    A live game starts with everyone here. Away: {away.map((player) => player.name).join(', ')}
                </p>
            )}
            {room.optionsProblem && <p className="error" role="status">{room.optionsProblem}</p>}
            {refused && refused !== options.refusal && <p className="error">{refused}</p>}
            {connection === 'reconnecting' && (
                <p className="muted" role="status">
                    Reconnecting…
                </p>
            )}
            {isDown(connection) && <ConnectionLost connection={connection} onReconnect={onReconnect}/>}
        </main>
    );
}

// The host's options go out whole with every click, so what he clicked last shows until the room comes back with it: the
// next click builds on it, not on a room that is still on its way. A click the connection lost never comes back: what the
// server holds shows again.
function useOptionsDraft(saved: GameOptions, refused: string | null, connected: boolean, send: (options: GameOptions) => void) {
    const [draft, setDraft] = useState<GameOptions | null>(null);
    const [refusal, setRefusal] = useState<string | null>(null);
    if (draft && (refused !== null || !connected || sameOptions(draft, saved))) {
        setDraft(null);
        setRefusal(refused);
    }
    return {
        shown: draft ?? saved,
        refusal: refused === refusal ? refusal : null,
        change: (next: GameOptions) => {
            setRefusal(null);
            setDraft(next);
            send(next);
        },
    };
}

// The game's chat, which goes on at the table once it starts: what the viewer read here is read there. Anyone with the
// lobby open reads it, its players and observers write.
function RoomChat({myId, writes, onSay}: {
    myId: string | undefined;
    writes: boolean;
    onSay: (text: string) => boolean
}) {
    useChatOnScreen(true);
    return <ChatPanel head={<h2>Chat</h2>} writes={writes} myId={myId} send={onSay}/>;
}
