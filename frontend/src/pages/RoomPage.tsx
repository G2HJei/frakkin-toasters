import {useId} from 'react';
import {Link} from 'react-router';
import {type Participant, type Room, useMe} from '../api/queries';
import {cardArt} from '../art/images';
import {constantLabel} from '../labels/describe';
import {useChatOnScreen} from '../live/chatStore';
import {type ConnectionState, isDown} from '../live/GameSocket';
import {useRoomStore} from '../live/roomStore';
import {ChatPanel} from '../table/chat/ChatPanel';
import {BotMenu, BotVisor} from '../table/session/BotMenu';
import {type ObjectiveCard, ObjectiveCard_VALUES} from '../wire/types';
import {ConnectionLost} from './ConnectionLost';

// The four Objective Cards. Only the ones core plays (its ObjectiveCard) and the lobby opens can be picked: New
// Caprica's rules are being built (new-caprica-plan.md, which opens it in phase 10), shown so the host knows the game
// has it.
const OBJECTIVES = ['KOBOL', 'EARTH', 'IONIAN_NEBULA', 'NEW_CAPRICA'];

// the server's Lobby.objective refuses it as well
const NOT_OPEN = ['NEW_CAPRICA'];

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
            <ObjectivePicker
                isHost={isHost}
                objective={room.objective}
                onPick={(objective) => act({type: 'objective', objective})}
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
                            disabled={room.players.length < 3 || bots === room.players.length}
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
            {refused && <p className="error">{refused}</p>}
            {connection === 'reconnecting' && (
                <p className="muted" role="status">
                    Reconnecting…
                </p>
            )}
            {isDown(connection) && <ConnectionLost connection={connection} onReconnect={onReconnect}/>}
        </main>
    );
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

// The host's to choose: the pick goes to the room, which everyone gets, and the game starts with the room's objective.
// The others see the pick alone.
function ObjectivePicker({
                             isHost,
                             objective: picked,
                             onPick,
                         }: {
    isHost: boolean;
    objective: ObjectiveCard;
    onPick: (objective: ObjectiveCard) => void;
}) {
    const name = useId();
    return (
        <section className="panel cf" aria-label="objective">
            <h2>Objective</h2>
            {isHost ? (
                <fieldset className="objectives" role="radiogroup" aria-label="Objective">
                    {OBJECTIVES.map((objective) => (
                        <label key={objective} className="objective">
                            <input
                                type="radio"
                                name={name}
                                value={objective}
                                checked={objective === picked}
                                onChange={() => onPick(objective as ObjectiveCard)}
                                disabled={!pickable(objective)}
                            />
                            <ObjectiveFace objective={objective}/>
                        </label>
                    ))}
                </fieldset>
            ) : (
                <div className="objectives">
                    <div className="objective picked">
                        <ObjectiveFace objective={picked}/>
                    </div>
                    <p className="muted">The host picks the objective.</p>
                </div>
            )}
        </section>
    );
}

// The card with its name under it. New Caprica's image comes with new-caprica-plan.md's phase 9: until then an empty
// card stands for it.
function ObjectiveFace({objective}: { objective: string }) {
    const art = cardArt('ObjectiveCard', objective);
    return (
        <>
            {art ? (
                <img className="objective-card" src={art.url} alt=""/>
            ) : (
                <span className="objective-card blank" aria-hidden="true">
          Not yet
        </span>
            )}
            <span className="objective-name">{constantLabel('ObjectiveCard', objective)}</span>
        </>
    );
}

function pickable(objective: string): boolean {
    return (ObjectiveCard_VALUES as readonly string[]).includes(objective) && !NOT_OPEN.includes(objective);
}
