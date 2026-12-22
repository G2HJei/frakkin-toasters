import type { Room, Vote, VoteKind } from '../../api/queries';
import { ArtImg } from '../../art/Art';
import { characterArt } from '../../art/images';
import { useRoomStore } from '../../live/roomStore';
import { SeatPresence } from '../players/PlayersPanel';
import { BotMenu, isBot, LAST_PERSON_WARNING, lastPerson } from './BotMenu';
import { useResults } from '../results/ResultsDialog';
import { useTable } from '../tableContext';

export interface SessionPanelProps {
  room: Room;
  myId: string | undefined;
}

/**
 * The game waits at a vacant seat like at anyone's; the server decides who may do what and says why it refuses. A
 * change comes back as the room, and a user whose seat changed connects again, as the viewer of his new seat.
 */
export function SessionPanel({ room, myId }: SessionPanelProps) {
  const table = useTable();
  const act = useRoomStore((state) => state.act);
  const refused = useRoomStore((state) => state.refused);
  const isHost = room.hostUserId === myId;
  const mySeat = room.players.find((player) => player.userId === myId)?.playerNumber ?? null;
  const observing = room.observers.some((observer) => observer.userId === myId);
  const seats = Array.from({ length: room.playerCount ?? 0 }, (_, index) => index + 1);
  const abandon = voteOf(room.votes, 'ABANDON', 0);
  const extraTime = voteOf(room.votes, 'EXTRA_TIME', 0);
  const votes = room.votes.length;
  const running = room.status === 'RUNNING';

  const voteButton = (kind: VoteKind, seat: number, label: string, hostLabel: string, confirmText: string, danger = false) => {
    const vote = voteOf(room.votes, kind, seat);
    const mine = !!vote?.voters.includes(myId ?? '');
    if (isHost) {
      return (
        <>
          {vote && <span className="muted">{tally(vote)} votes</span>}
          <button type="button" className={danger ? 'danger' : undefined} onClick={() => window.confirm(confirmText) && act({ type: 'vote', kind, playerNumber: seat })}>
            {hostLabel}
          </button>
        </>
      );
    }
    if (mySeat === null) {
      return vote ? <span className="muted">{tally(vote)} votes</span> : null;
    }
    return (
      <button
        type="button"
        className={mine ? 'on' : undefined}
        aria-pressed={mine}
        onClick={() => act({ type: mine ? 'withdrawVote' : 'vote', kind, playerNumber: seat })}
      >
        {mine ? 'Withdraw my vote' : label}
        {vote ? ` (${tally(vote)})` : ''}
      </button>
    );
  };

  return (
    <section className="session" aria-label="seats">
      <h3 className="settings-head">
        Seats
        {room.vacantSeats.length > 0 && <span className="badge alert">{room.vacantSeats.length} vacant</span>}
        {votes > 0 && <span className="badge">{votes === 1 ? '1 vote' : `${votes} votes`}</span>}
      </h3>
      {!running && room.endReason === 'ABANDONED' && (
        <p className="note">
          The game was abandoned.{' '}
          <button type="button" className="link" onClick={() => useResults.getState().show()}>
            Results
          </button>
        </p>
      )}
      <ol className="session-seats">
        {seats.map((seat) => {
          const holder = room.players.find((player) => player.playerNumber === seat);
          const vacant = !holder;
          const bot = isBot(holder);
          // the host's kick, ban or hand-over of the last person's seat abandons the game too
          const last = !vacant && lastPerson(room, holder.userId) ? ` ${LAST_PERSON_WARNING}` : '';
          return (
            <li key={seat} className={vacant ? 'vacant' : holder.userId === myId ? 'mine' : undefined} data-seat={seat}>
              <SeatPortrait seat={seat} />
              <span className="seat-name">
                <strong>{table.playerName(seat)}</strong>
                <span className="seat-holder">
                  {holder && <SeatPresence state={table.seatState(seat)} />}
                  <span className="muted">{vacant ? 'vacant' : holder.name}</span>
                  {holder?.userId === room.hostUserId && <span className="presence-chip host">host</span>}
                  {holder?.userId === myId && <em className="you">you</em>}
                </span>
              </span>
              <span className="seat-actions toolbar">
                {running &&
                  vacant &&
                  (room.outOfTime.includes(seat) ? (
                    <span className="presence-chip" title="Only a bot can take it, until everyone gets more time">
                      out of time
                    </span>
                  ) : (
                    mySeat === null && (
                      <button type="button" className="primary" onClick={() => act({ type: 'takeSeat', playerNumber: seat })}>
                        Take this seat
                      </button>
                    )
                  ))}
                {running && vacant && isHost && (
                  <BotMenu
                    label={`Give seat ${seat} to a bot`}
                    prompt="Give to a bot…"
                    onPick={(preset) => act({ type: 'addBot', preset, playerNumber: seat })}
                  />
                )}
                {running && bot && isHost && (
                  <button
                    type="button"
                    onClick={() =>
                      window.confirm(`Remove ${holder?.name}? The seat becomes vacant, and the game waits there.`) &&
                      act({ type: 'removeBot', playerNumber: seat })
                    }
                  >
                    Remove bot
                  </button>
                )}
                {running && !vacant && holder.userId === myId && (
                  <>
                    <button
                      type="button"
                      onClick={() =>
                        window.confirm(
                          lastPerson(room, myId)
                            ? `Leave your seat? ${LAST_PERSON_WARNING}`
                            : 'Leave your seat? You watch on, and anyone may take it.',
                        ) && act({ type: 'leave', toBot: false, preset: null })
                      }
                    >
                      Leave my seat
                    </button>
                    <BotMenu
                      label="Leave and let a bot play"
                      prompt="Leave to a bot…"
                      onPick={(preset) =>
                        window.confirm(
                          lastPerson(room, myId)
                            ? `Leave your seat to a bot? ${LAST_PERSON_WARNING}`
                            : 'Leave your seat to a bot? You watch on, and only the host can take the bot out again.',
                        ) && act({ type: 'leave', toBot: true, preset })
                      }
                    />
                  </>
                )}
                {running &&
                  !vacant &&
                  !bot &&
                  holder.userId !== myId &&
                  voteButton(
                    'VACATE',
                    seat,
                    'Vote to hand over',
                    'Hand over',
                    `Hand ${holder.name}'s seat over? It becomes vacant, and anyone may take it.${last}`,
                  )}
                {running && isHost && !vacant && !bot && holder.userId !== myId && (
                  <button
                    type="button"
                    onClick={() =>
                      window.confirm(`Ban ${holder.name}? The seat becomes vacant, and they can't come back.${last}`) &&
                      act({ type: 'kick', userId: holder.userId, ban: true })
                    }
                  >
                    Ban
                  </button>
                )}
              </span>
            </li>
          );
        })}
      </ol>
      {room.observers.length > 0 && (
        <p className="session-observers">
          <span className="muted">Observers </span>
          {room.observers.map((observer, index) => (
            <span key={observer.userId}>
              {index > 0 && ', '}
              <span className={`presence ${room.online.includes(observer.userId) ? 'online' : 'away'}`} /> {observer.name}
            </span>
          ))}
        </p>
      )}
      {running && (
        <div className="toolbar settings-foot">
          {room.pace === 'LIVE' &&
            (mySeat !== null || isHost) &&
            voteButton('EXTRA_TIME', 0, 'Vote for 30 more minutes', 'Add 30 minutes', "Add 30 minutes to everyone's time? The log tells everyone.")}
          {mySeat === null && !isHost && extraTime && <span className="muted">30 more minutes: {tally(extraTime)} votes</span>}
          {(mySeat !== null || isHost) &&
            voteButton('ABANDON', 0, 'Vote to abandon', 'Abandon the game', 'Abandon the game? It ends without a winner.', true)}
          {mySeat === null && !isHost && abandon && <span className="muted">Abandon: {tally(abandon)} votes</span>}
          {/* the server closes his connections, and the page says he left */}
          {observing && !isHost && (
            <button type="button" onClick={() => act({ type: 'leave', toBot: false, preset: null })}>
              Leave the table
            </button>
          )}
        </div>
      )}
      {refused && <p className="error">{refused}</p>}
    </section>
  );
}

// his character's token, his initial before he has one
function SeatPortrait({ seat }: { seat: number }) {
  const table = useTable();
  const character = table.game?.players?.find((player) => player.number === seat)?.character;
  const portrait = character ? characterArt(character) : null;
  return (
    <span className="seat-portrait" aria-hidden="true">
      {portrait ? <ArtImg art={portrait} preview={false} /> : table.playerName(seat).slice(0, 1)}
    </span>
  );
}

function voteOf(votes: Vote[], kind: VoteKind, seat: number): Vote | undefined {
  return votes.find((vote) => vote.kind === kind && vote.playerNumber === seat);
}

function tally(vote: Vote): string {
  return `${vote.voters.length} of ${vote.needed}`;
}
