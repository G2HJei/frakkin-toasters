import { Link } from 'react-router';
import { withTabUser } from '../api/devTab';
import type { FinishedGame, LastGame, LastGameSeat, OngoingGame } from '../api/queries';
import { ArtImg } from '../art/Art';
import { WinnerMark } from '../art/Glyph';
import { characterArt } from '../art/images';
import { constantLabel } from '../labels/describe';
import { endingLine, SEAT_OUTCOME_LABELS, seatOutcome } from '../labels/results';

/** A character's round token, ringed in red for a Cylon; an empty ring where the character isn't known. */
function CharacterToken({ character, cylon }: { character: string | null; cylon: boolean | null }) {
  const art = characterArt(character);
  return (
    <span className={`history-portrait${cylon ? ' cylon' : ''}`} aria-hidden="true">
      {art && <ArtImg art={art} preview={false} />}
    </span>
  );
}

function gameFacts(game: { objective: string; playerCount: number | null; turn: number }, date: string | null): string {
  return [
    constantLabel('ObjectiveCard', game.objective),
    game.playerCount ? `${game.playerCount} players` : null,
    `turn ${game.turn}`,
    date ? new Date(date).toLocaleDateString() : null,
  ]
    .filter(Boolean)
    .join(' · ');
}

/**
 * A running game a player holds a seat of, with the character his seat plays and nothing its table hides: who is a
 * Cylon shows once the game is over. Its name opens the table.
 */
export function OngoingGameItem({ game }: { game: OngoingGame }) {
  return (
    <li className="finished-game">
      <CharacterToken character={game.character} cylon={null} />
      <div className="game-name">
        <Link to={withTabUser(`/games/${game.id}`)} target="_blank">
          {game.name}
        </Link>
        <span className="status-chip running">running</span>
      </div>
      <div className="game-facts muted">
        {game.character ? constantLabel('Character', game.character) : `Seat ${game.playerNumber}`}
        {` · ${gameFacts(game, game.startedAt)}`}
      </div>
    </li>
  );
}

/**
 * A finished game a player played: how it ended, the character his seat played and whether it won. Its name opens the
 * table, which anyone may watch once the game is over.
 */
export function FinishedGameItem({ game }: { game: FinishedGame }) {
  const abandoned = game.endReason === 'ABANDONED';
  const outcome = seatOutcome(game.heldToTheEnd, game.won);
  return (
    <li className="finished-game">
      <CharacterToken character={game.character} cylon={game.cylon} />
      <div className="game-name">
        <Link to={withTabUser(`/games/${game.id}`)} target="_blank">
          {game.name}
        </Link>
        <span className={`status-chip ${abandoned ? 'abandoned' : 'finished'}`}>{endingLine(game.winnerTeam, abandoned)}</span>
      </div>
      <div className="game-facts muted">
        {game.character ? constantLabel('Character', game.character) : `Seat ${game.playerNumber}`}
        {game.cylon && <span className="team cylon"> · Cylon</span>}
        {game.cylon === false && <span className="team human"> · Human</span>}
        {` · ${gameFacts(game, game.endedAt)}`}
      </div>
      <div className="game-actions">
        {outcome && (
          <span className={`outcome ${outcome}`}>
            {outcome === 'won' && <WinnerMark decorative />}
            {SEAT_OUTCOME_LABELS[outcome]}
          </span>
        )}
      </div>
    </li>
  );
}

/**
 * The site's last game played to its end, announced to everyone above the play page's panels: its players by their
 * characters, the winners' names in amber with a trophy.
 */
export function LastGameAnnouncement({ game }: { game: LastGame }) {
  return (
    <section className="panel cf announcement" aria-label="Last game">
      <div className="announcement-head">
        <span className="announcement-kicker">Last game</span>
        <Link className="announcement-name" to={withTabUser(`/games/${game.id}`)} target="_blank">
          {game.name}
        </Link>
        <span className="status-chip finished">{endingLine(game.winnerTeam, false)}</span>
        <span className="muted">{gameFacts(game, game.endedAt)}</span>
      </div>
      <ul className="announcement-seats">
        {game.seats.map((seat) => (
          <SeatOfLastGame key={seat.playerNumber} seat={seat} />
        ))}
      </ul>
    </section>
  );
}

function SeatOfLastGame({ seat }: { seat: LastGameSeat }) {
  const character = seat.character ? constantLabel('Character', seat.character) : null;
  const side = seat.cylon === true ? 'Cylon' : seat.cylon === false ? 'Human' : null;
  return (
    <li className={seat.won ? 'won' : undefined} title={[character, side, seat.won ? 'won' : null].filter(Boolean).join(', ')}>
      <CharacterToken character={seat.character} cylon={seat.cylon} />
      <span className="announcement-seat">
        <span className="announcement-player">
          {seat.userId ? <Link to={`/users/${seat.userId}`}>{seat.name}</Link> : <span className="muted">Seat {seat.playerNumber}</span>}
          {seat.won && <WinnerMark />}
        </span>
        {character && <span className="muted small">{character}</span>}
      </span>
    </li>
  );
}
