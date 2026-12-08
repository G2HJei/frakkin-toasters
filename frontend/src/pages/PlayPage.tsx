import { useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { Link, useNavigate } from 'react-router';
import { withTabUser } from '../api/devTab';
import { useGames, useHostGame, type GameSummary } from '../api/queries';
import { timeAgo } from '../labels/clock';
import { LastGameAnnouncement } from './FinishedGames';
import { openGameTab } from './gameTab';
import { InfoTip } from './InfoTip';
import { LobbyChat } from './LobbyChat';
import { DISCORD_URL } from './Site';

// to tell the open lobbies apart: only the form asks for it, the server takes any name
const MIN_GAME_NAME = 8;

// the lists poll, but an unchanged list doesn't render again: "5 minutes ago" moves on by itself
const TICK = 30_000;

export function PlayPage() {
  const games = useGames();
  const host = useHostGame();
  const now = useNow();
  const runningId = useId();
  const sandboxesId = useId();
  const mine = games.data?.mine ?? [];

  return (
    <main className="page wide play">
      <header className="page-head">
        <h1 className="label">Play</h1>
        <p className="flavour">The Cylons were created by man. They rebelled. They evolved. … And they have a plan.</p>
      </header>
      <section className="notice beta cf" aria-label="Beta">
        <span className="notice-kicker">Beta</span>
        <p>Frakkin Toasters is in beta: occasionally a game may need to be deleted, even if it is unfinished.</p>
      </section>
      <section className="notice discord cf" aria-label="Discord">
        <span className="notice-kicker">Discord</span>
        <p>Join us on Discord to look for players and games, or to take part in testing Frakkin Toasters.</p>
        <a className="button" href={DISCORD_URL} target="_blank" rel="noreferrer">
          Join the Discord
        </a>
      </section>
      {games.data?.lastGame && <LastGameAnnouncement game={games.data.lastGame} />}
      {host.error && <p className="error">{host.error.message}</p>}
      <div className="play-grid">
        <div className="play-column">
          <LobbyChat />
          <GamePanel title="My games">
            <GameRows games={mine.filter((game) => game.mode === 'STANDARD')} now={now} empty="You are in no game. Host one, or join an open lobby." />
          </GamePanel>
          <GamePanel
            title="My sandboxes"
            info={
              <InfoTip label="What is a sandbox?">
                A game of your own to try things out: you play every seat and see every card, and you can undo moves, set up
                scenarios and export the journal. A sandbox is deleted once it is finished and you close it, or after 24
                hours without a move.
              </InfoTip>
            }
            tools={
              <Link className="button primary" to="/sandbox/new">
                New sandbox
              </Link>
            }
          >
            <GameRows games={mine.filter((game) => game.mode === 'SANDBOX')} now={now} empty="No sandbox yet." />
          </GamePanel>
        </div>
        <div className="play-column">
          <GamePanel title="All games" tools={<HostForm host={host} />}>
            <GameRows games={games.data?.open ?? []} now={now} empty="No lobby is open right now." />
            <section aria-labelledby={runningId}>
              <h3 className="games-divider" id={runningId}>
                Running games
              </h3>
              <GameRows games={games.data?.running ?? []} now={now} empty="No game is running right now." />
            </section>
            <section aria-labelledby={sandboxesId}>
              <h3 className="games-divider" id={sandboxesId}>
                Active sandboxes
              </h3>
              <GameRows games={games.data?.sandboxes ?? []} now={now} empty="No sandbox is active right now." />
            </section>
          </GamePanel>
        </div>
      </div>
    </main>
  );
}

function useNow(): number {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), TICK);
    return () => window.clearInterval(timer);
  }, []);
  return now;
}

function HostForm({ host }: { host: ReturnType<typeof useHostGame> }) {
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const nameField = useRef<HTMLInputElement>(null);
  // the spaces around it don't count, as the server strips them; the browser says why it doesn't send the form
  useEffect(() => {
    nameField.current?.setCustomValidity(name.trim().length < MIN_GAME_NAME ? `A game name has at least ${MIN_GAME_NAME} characters` : '');
  }, [name]);
  return (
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
  );
}

interface GamePanelProps {
  title: string;
  info?: ReactNode;
  tools?: ReactNode;
  children: ReactNode;
}

function GamePanel({ title, info, tools, children }: GamePanelProps) {
  return (
    <section className="panel cf" aria-label={title}>
      <div className="panel-head">
        <h2>{title}</h2>
        {info}
        {tools && <div className="panel-tools">{tools}</div>}
      </div>
      {children}
    </section>
  );
}

// A game's name opens it in a tab of its own, which makes a visitor its observer over its socket (TablePage's
// useJoinOnOpen). Someone else's sandbox only its user opens, so its name is no link.
function GameRows({ games, now, empty }: { games: GameSummary[]; now: number; empty: string }) {
  if (games.length === 0) {
    return <p className="muted empty">{empty}</p>;
  }
  return (
    <ul className="games">
      {games.map((game) => (
        <li key={game.id} className={game.mode === 'SANDBOX' && !game.participant ? 'game-row closed' : 'game-row'}>
          <div className="game-name">
            {game.mode === 'SANDBOX' && !game.participant ? (
              <span>{game.name}</span>
            ) : (
              <Link className="game-link" to={withTabUser(`/games/${game.id}`)} target="_blank">
                {game.name}
              </Link>
            )}
          </div>
          <div className="game-facts muted">
            {game.players} players · host <Link to={`/users/${game.hostUserId}`}>{game.hostName}</Link>
            {game.status !== 'LOBBY' ? ` · turn ${game.turn}` : ''}
            {' · '}
            <Since game={game} now={now} />
            {!game.openable ? ' · saved by another version' : ''}
          </div>
          <div className="game-actions">
            {game.waitingForMe && game.mode === 'STANDARD' && <span className="badge alert">your move</span>}
            {game.vacantSeats > 0 && <span className="badge alert">{game.vacantSeats === 1 ? 'vacant seat' : `${game.vacantSeats} vacant seats`}</span>}
            <span className={`status-chip ${game.status.toLowerCase()}`}>{game.status.toLowerCase()}</span>
          </div>
        </li>
      ))}
    </ul>
  );
}

// a lobby since it was hosted, a game since it left its lobby
function Since({ game, now }: { game: GameSummary; now: number }) {
  const lobby = game.status === 'LOBBY';
  const at = (lobby ? null : game.startedAt) ?? game.createdAt;
  return (
    <time dateTime={at} title={new Date(at).toLocaleString()}>
      {`${lobby ? 'created' : 'started'} ${timeAgo(now - Date.parse(at))}`}
    </time>
  );
}
