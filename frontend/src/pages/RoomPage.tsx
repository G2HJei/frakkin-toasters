import { useId } from 'react';
import { Link } from 'react-router';
import { useMe, type Participant, type Room } from '../api/queries';
import { constantLabel } from '../labels/describe';
import { isDown, type ConnectionState } from '../live/GameSocket';
import { useRoomStore } from '../live/roomStore';
import { ObjectiveCard_VALUES, type ObjectiveCard } from '../wire/types';
import { ConnectionLost } from './ConnectionLost';

// The four Objective Cards. Only the ones core plays (its ObjectiveCard) can be picked, so each objective lights up
// once the engine has it, and once the table draws it (COMING_SOON).
const OBJECTIVES = ['KOBOL', 'EARTH', 'IONIAN_NEBULA', 'NEW_CAPRICA'];
const COMING_SOON = new Set(['EARTH']);

export interface RoomPageProps {
  room: Room;
  connection: ConnectionState;
  onReconnect: () => void;
}

/**
 * The lobby, on the game's socket: the room comes whenever it changes, and the commands go out over it.
 */
export function RoomPage({ room, connection, onReconnect }: RoomPageProps) {
  const me = useMe();
  const act = useRoomStore((state) => state.act);
  const refused = useRoomStore((state) => state.refused);
  const myId = me.data?.id;
  const seated = room.players.some((player) => player.userId === myId);
  const observing = room.observers.some((observer) => observer.userId === myId);
  const isHost = room.hostUserId === myId;
  // whoever has the game open is there
  const presence = (participant: Participant) => {
    const online = room.online.includes(participant.userId);
    return <span className={`presence ${online ? 'online' : 'away'}`} role="img" aria-label={online ? 'here' : 'away'} title={online ? 'Here' : 'Away'} />;
  };

  const hostTools = (participant: Participant) =>
    isHost &&
    participant.userId !== myId && (
      <span className="host-tools">
        <button type="button" className="link" onClick={() => act({ type: 'kick', userId: participant.userId, ban: false })}>
          Remove
        </button>
        <button
          type="button"
          className="link danger"
          onClick={() => window.confirm(`Ban ${participant.name} from this game?`) && act({ type: 'kick', userId: participant.userId, ban: true })}
        >
          Ban
        </button>
      </span>
    );

  return (
    <main className="page room">
      <Link className="back-link" to="/play">
        ← Play
      </Link>
      <header className="page-head">
        <h1 className="label">{room.name}</h1>
        <p className="muted">The lobby: take a seat or observe. The host starts the game with 3 to 7 players.</p>
      </header>
      <ObjectivePicker
        isHost={isHost}
        objective={room.objective}
        onPick={(objective) => act({ type: 'objective', objective })}
      />
      <section className="panel cf" aria-label="seats">
        <h2>Seats</h2>
        <ol className="seats">
          {[1, 2, 3, 4, 5, 6, 7].map((seat) => {
            const player = room.players.find((candidate) => candidate.playerNumber === seat);
            return (
              <li key={seat} className={player ? 'taken' : 'free'}>
                {player && presence(player)} {player ? player.name : <span className="muted">free</span>}
                {player?.userId === room.hostUserId ? <span className="badge">host</span> : null}
                {player && hostTools(player)}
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
                {presence(observer)} {observer.name}
                {hostTools(observer)}
              </li>
            ))}
          </ul>
        )}
      </section>
      <div className="page-actions">
        {!seated && <button type="button" onClick={() => act({ type: 'join', as: 'PLAYER' })}>Take a seat</button>}
        {!observing && <button type="button" onClick={() => act({ type: 'join', as: 'OBSERVER' })}>Observe</button>}
        {(seated || observing) && !isHost && <button type="button" onClick={() => act({ type: 'leave' })}>Leave</button>}
        {isHost && (
          <button type="button" className="primary" disabled={room.players.length < 3} onClick={() => act({ type: 'start' })}>
            Start with {room.players.length} players
          </button>
        )}
        {isHost && (
          <button type="button" className="danger" onClick={() => window.confirm('Cancel this game for everyone?') && act({ type: 'cancel' })}>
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
      {isDown(connection) && <ConnectionLost connection={connection} onReconnect={onReconnect} />}
    </main>
  );
}

// The host's to choose: the pick goes to the room, which everyone gets, and the game starts with the room's objective.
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
      <fieldset className="objectives" role="radiogroup" aria-label="Objective" disabled={!isHost}>
        {OBJECTIVES.map((objective) => (
          <label key={objective}>
            <input
              type="radio"
              name={name}
              value={objective}
              checked={objective === picked}
              onChange={() => onPick(objective as ObjectiveCard)}
              disabled={!pickable(objective)}
            />
            <span className="objective-name">{constantLabel('ObjectiveCard', objective)}</span>
            {COMING_SOON.has(objective) && <span className="badge soon">coming soon</span>}
          </label>
        ))}
      </fieldset>
    </section>
  );
}

function pickable(objective: string): boolean {
  return (ObjectiveCard_VALUES as readonly string[]).includes(objective) && !COMING_SOON.has(objective);
}
