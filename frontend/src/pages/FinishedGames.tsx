import { Link } from 'react-router';
import type { FinishedGame, LastGame, LastGameSeat, OngoingGame } from '../api/queries';
import { CharacterToken } from '../art/Art';
import { WinnerMark } from '../art/Glyph';
import { constantLabel } from '../labels/describe';
import { endingLine, SEAT_OUTCOME_LABELS, seatOutcome } from '../labels/results';
import type { Team } from '../wire/types';
import { ObjectiveTile } from './ObjectiveTile';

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

// An eliminated player's last character is on his portrait, crossed out: the words in the name's place say why.
function SeatCharacter({ game }: { game: Pick<OngoingGame, 'character' | 'eliminated' | 'playerNumber'> }) {
  if (game.eliminated) {
    return <Eliminated />;
  }
  return game.character ? constantLabel('Character', game.character) : `Seat ${game.playerNumber}`;
}

function Eliminated() {
  return <span className="eliminated">Eliminated</span>;
}

/**
 * A running game a player holds a seat of, with the character his seat plays and nothing its table hides: who is a
 * Cylon shows once the game is over. Its name opens the table.
 */
export function OngoingGameItem({ game }: { game: OngoingGame }) {
  return (
    <li className="finished-game">
      <ObjectiveTile objective={game.objective} />
      <CharacterToken character={game.character} cylon={null} eliminated={game.eliminated} />
      <div className="game-name">
        <Link to={`/games/${game.id}`}>
          {game.name}
        </Link>
      </div>
      <div className="game-facts muted">
        <SeatCharacter game={game} />
        {` · ${gameFacts(game, game.startedAt)}`}
      </div>
    </li>
  );
}

function EndingChip({ winner }: { winner: Team | null }) {
  return <span className={`status-chip finished ${winner?.toLowerCase() ?? ''}`}>{endingLine(winner)}</span>;
}

/** A finished game a player played. Its name opens the table, which anyone may watch once the game is over. */
export function FinishedGameItem({ game }: { game: FinishedGame }) {
  const outcome = seatOutcome(game.heldToTheEnd, game.won);
  return (
    <li className="finished-game">
      <ObjectiveTile objective={game.objective} />
      <CharacterToken character={game.character} cylon={game.cylon} eliminated={game.eliminated} />
      <div className="game-name">
        <Link to={`/games/${game.id}`}>
          {game.name}
        </Link>
        <EndingChip winner={game.winnerTeam} />
      </div>
      <div className="game-facts muted">
        <SeatCharacter game={game} />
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

/** The site's last game played to its end, the same for everyone: its row and who played it. */
export function LastGameItem({ game }: { game: LastGame }) {
  return (
    <>
      <ul className="games">
        <li className="game-row">
          <ObjectiveTile objective={game.objective} />
          <div className="game-name">
            <Link className="game-link" to={`/games/${game.id}`}>
              {game.name}
            </Link>
          </div>
          <div className="game-facts muted">{gameFacts(game, game.endedAt)}</div>
          <div className="game-actions">
            <EndingChip winner={game.winnerTeam} />
          </div>
        </li>
      </ul>
      <ul className="outcome-seats" aria-label="Players">
        {game.seats.map((seat) => (
          <SeatOfLastGame key={seat.playerNumber} seat={seat} />
        ))}
      </ul>
    </>
  );
}

function SeatOfLastGame({ seat }: { seat: LastGameSeat }) {
  const character = seat.character ? constantLabel('Character', seat.character) : null;
  const side = seat.cylon === true ? 'Cylon' : seat.cylon === false ? 'Human' : null;
  return (
    <li className={seat.won ? 'won' : undefined} title={[character, side, seat.eliminated ? 'eliminated' : null, seat.won ? 'won' : null].filter(Boolean).join(', ')}>
      <CharacterToken character={seat.character} cylon={seat.cylon} eliminated={seat.eliminated} />
      <span className="outcome-seat">
        <span className="outcome-player">
          {seat.userId ? <Link to={`/users/${seat.userId}`}>{seat.name}</Link> : <span className="muted">Seat {seat.playerNumber}</span>}
          {seat.won && <WinnerMark />}
        </span>
        {character && <span className="muted small">{seat.eliminated ? <Eliminated /> : character}</span>}
      </span>
    </li>
  );
}
