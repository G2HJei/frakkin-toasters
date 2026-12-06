import { useEffect, useRef, useState, type ReactNode } from 'react';
import { Link, useNavigate } from 'react-router';
import { withTabUser } from '../api/devTab';
import { useGames, useHostGame, type GameSummary } from '../api/queries';
import { LastGameAnnouncement } from './FinishedGames';
import { openGameTab } from './gameTab';
import { InfoTip } from './InfoTip';
import { LobbyChat } from './LobbyChat';

// to tell the open lobbies apart: only the form asks for it, the server takes any name
const MIN_GAME_NAME = 8;

export function PlayPage() {
  const games = useGames();
  const host = useHostGame();
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const nameField = useRef<HTMLInputElement>(null);
  // the spaces around it don't count, as the server strips them; the browser says why it doesn't send the form
  useEffect(() => {
    nameField.current?.setCustomValidity(name.trim().length < MIN_GAME_NAME ? `A game name has at least ${MIN_GAME_NAME} characters` : '');
  }, [name]);
  const mine = games.data?.mine ?? [];
  // the game's tab joins over its socket (TablePage's useJoinFromLink)
  const join = (game: GameSummary, as: 'player' | 'observer', label: string, primary = false) => (
    <Link className={`button ${primary ? 'primary' : ''}`.trim()} to={withTabUser(`/games/${game.id}?join=${as}`)} target="_blank">
      {label}
    </Link>
  );
  const open = (game: GameSummary) => (
    <Link className="button primary" to={withTabUser(`/games/${game.id}`)} target="_blank">
      Open
    </Link>
  );

  return (
    <main className="page wide play">
      <header className="page-head">
        <h1 className="label">Play</h1>
        <p className="flavour">The Cylons were created by man. They rebelled. They evolved. … And they have a plan.</p>
      </header>
      {games.data?.lastGame && <LastGameAnnouncement game={games.data.lastGame} />}
      {host.error && <p className="error">{host.error.message}</p>}
      <div className="play-grid">
        <div className="play-column">
          <LobbyChat />
          <GameList
            title="My games"
            empty="You are in no game. Host one, or join an open lobby."
            games={mine.filter((game) => game.mode === 'STANDARD')}
            action={open}
            tools={
              <form
                className="host-form"
                onSubmit={(event) => {
                  event.preventDefault();
                  if (!event.currentTarget.reportValidity()) {
                    return;
                  }
                  const tab = openGameTab(navigate);
                  host.mutate(
                    { name },
                    {
                      onSuccess: (room) => {
                        tab.go(room.id);
                        setName('');
                      },
                      onError: tab.close,
                    },
                  );
                }}
              >
                <input
                  value={name}
                  onChange={(event) => setName(event.target.value)}
                  placeholder="Game name"
                  aria-label="game name"
                  minLength={MIN_GAME_NAME}
                  ref={nameField}
                />
                <button type="submit" className="primary">
                  Host a game
                </button>
              </form>
            }
          />
          <GameList
            title="My sandboxes"
            info={
              <InfoTip label="What is a sandbox?">
                A game of your own to try things out: you play every seat and see every card, and you can undo moves, set up
                scenarios and export the journal. A sandbox is deleted once it is finished and you close it, or after 24
                hours without a move.
              </InfoTip>
            }
            empty="No sandbox yet."
            games={mine.filter((game) => game.mode === 'SANDBOX')}
            action={open}
            tools={
              <Link className="button primary" to="/sandbox/new">
                New sandbox
              </Link>
            }
          />
        </div>
        <div className="play-column">
          <GameList
            title="Open lobbies"
            empty="No lobby is open right now."
            games={games.data?.open ?? []}
            action={(game) => (
              <>
                {join(game, 'player', 'Join', true)}
                {join(game, 'observer', 'Observe')}
              </>
            )}
          />
          <GameList
            title="Watch"
            empty="No game is running right now."
            games={games.data?.running ?? []}
            action={(game) => join(game, 'observer', 'Watch')}
          />
        </div>
      </div>
    </main>
  );
}

interface GameListProps {
  title: string;
  info?: ReactNode;
  empty: string;
  games: GameSummary[];
  tools?: ReactNode;
  action?: (game: GameSummary) => ReactNode;
}

function GameList({ title, info, empty, games, tools, action }: GameListProps) {
  return (
    <section className="panel cf" aria-label={title}>
      <div className="panel-head">
        <h2>{title}</h2>
        {info}
        {tools && <div className="panel-tools">{tools}</div>}
      </div>
      {games.length === 0 ? (
        <p className="muted empty">{empty}</p>
      ) : (
        <ul className="games">
          {games.map((game) => (
            <li key={game.id}>
              <div className="game-name">
                {game.participant ? (
                  <Link to={withTabUser(`/games/${game.id}`)} target="_blank">
                    {game.name}
                  </Link>
                ) : (
                  <span>{game.name}</span>
                )}
                <span className={`status-chip ${game.status.toLowerCase()}`}>{game.status.toLowerCase()}</span>
                {game.waitingForMe && game.mode === 'STANDARD' && <span className="badge alert">your move</span>}
              </div>
              <div className="game-facts muted">
                {game.players} players · host <Link to={`/users/${game.hostUserId}`}>{game.hostName}</Link>
                {game.status !== 'LOBBY' ? ` · turn ${game.turn}` : ''}
                {!game.openable ? ' · saved by another version' : ''}
              </div>
              <div className="game-actions">
                {game.vacantSeats > 0 && (
                  <span className="badge alert">{game.vacantSeats === 1 ? 'a seat is vacant' : `${game.vacantSeats} seats are vacant`}</span>
                )}
                {action?.(game)}
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
