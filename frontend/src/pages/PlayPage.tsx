import { Fragment, useEffect, useId, useState, type ReactNode } from 'react';
import { Link, useNavigate } from 'react-router';
import { useGames, useHostGame, usePractice, type AskedSeat, type GameSummary } from '../api/queries';
import { CharacterToken } from '../art/Art';
import { Glyph } from '../art/Glyph';
import { timeAgo } from '../labels/clock';
import { constantLabel } from '../labels/describe';
import { LastGameAnnouncement } from './FinishedGames';
import { GameNameDialog } from './GameNameDialog';
import { useInfoTip } from './InfoTip';
import { LobbyChat } from './LobbyChat';
import { NameTip } from './NameTip';
import { usePageTitle } from './pageTitle';
import { DISCORD_URL } from './Site';

// the lists poll, but an unchanged list doesn't render again: "5 minutes ago" moves on by itself
const TICK = 30_000;

export function PlayPage() {
  usePageTitle('Play');
  const games = useGames();
  const now = useNow();
  const lobbiesId = useId();
  const runningId = useId();
  const sandboxesId = useId();
  const mine = games.data?.mine ?? [];
  const open = games.data?.open ?? [];
  const running = games.data?.running ?? [];
  // until the user sets it, the practice games show only while no other game is open or running
  const [practiceChosen, setPracticeChosen] = useState<boolean | null>(null);
  const showPractice = practiceChosen ?? [...open, ...running].every((game) => game.practice);
  const shown = (list: GameSummary[]) => (showPractice ? list : list.filter((game) => !game.practice));

  return (
    <main className="page wide play">
      <header className="page-head">
        <h1 className="label">Play</h1>
        <p className="flavor">The Cylons were created by man. They rebelled. They evolved. … And they have a plan.</p>
      </header>
      <div className="notice-boxes">
        <section className="notices" aria-label="Announcements">
          <div className="notice beta">
            <span className="notice-kicker">Beta</span>
            <p>Frakkin Toasters is in beta: occasionally a game may need to be deleted, even if it is unfinished.</p>
          </div>
          <div className="notice discord">
            <span className="notice-kicker">Discord</span>
            <p>Join us on Discord to look for players and games, or to take part in testing Frakkin Toasters.</p>
            <a className="button" href={DISCORD_URL} target="_blank" rel="noreferrer">
              Join the Discord
            </a>
          </div>
        </section>
        {games.data?.lastGame && (
          <section className="notices" aria-label="Last game">
            <div className="notice announcement">
              <LastGameAnnouncement game={games.data.lastGame} />
            </div>
          </section>
        )}
      </div>
      <div className="play-grid">
        <div className="play-column">
          <LobbyChat online={games.data?.online ?? []} />
          <GamePanel
            title="My games"
            tools={
              <>
                <PracticeButton />
                <NewSandboxLink />
              </>
            }
          >
            <GameRows games={mine} now={now} empty="You are in no game. Host one, or join an open lobby." mine />
          </GamePanel>
        </div>
        <div className="play-column">
          <GamePanel
            title="All games"
            filter={
              <button type="button" className="link practice-filter" onClick={() => setPracticeChosen(!showPractice)}>
                {showPractice ? 'Hide practice games' : 'Show practice games'}
              </button>
            }
            tools={<HostButton />}
          >
            <section aria-labelledby={lobbiesId}>
              <h3 className="games-divider" id={lobbiesId}>
                Open lobbies
              </h3>
              <GameRows games={shown(open)} now={now} empty="No lobby is open right now." />
            </section>
            <section aria-labelledby={runningId}>
              <h3 className="games-divider" id={runningId}>
                Running games
              </h3>
              <GameRows games={shown(running)} now={now} empty="No game is running right now." />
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
      <NameTip />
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

// a lobby of the user and two bots, of the name he gives it: the host adds bots and picks the objective there
function PracticeButton() {
  const navigate = useNavigate();
  const practice = usePractice();
  const [open, setOpen] = useState(false);
  const { anchor, tip } = useInfoTip<HTMLButtonElement>(
    <>
      A lobby of yours with two bots: add more bots or pick the objective there, and start it. It is a game like any
      other, so leaving your seat abandons it.
    </>,
  );
  return (
    <>
      <button
        type="button"
        className="primary"
        {...anchor}
        onClick={() => {
          practice.reset();
          setOpen(true);
        }}
      >
        Practice vs bots
      </button>
      {tip}
      {open && (
        <GameNameDialog
          title="Practice vs bots"
          action="Practice"
          pending={practice.isPending}
          error={practice.error}
          onSubmit={(name) => practice.mutate({ name }, { onSuccess: (room) => navigate(`/games/${room.id}`) })}
          onClose={() => setOpen(false)}
        />
      )}
    </>
  );
}

function NewSandboxLink() {
  const { anchor, tip } = useInfoTip<HTMLAnchorElement>(
    <>
      A game of your own to try things out: you play every seat and see every card, and you can undo moves, set up
      scenarios and export the journal. Anyone logged in can watch it, seeing every card as you do. A sandbox is deleted
      when you abandon it, once it is finished and nobody has it open, or after 24 hours without a move.
    </>,
  );
  return (
    <>
      <Link className="button primary" to="/sandbox/new" {...anchor}>
        New sandbox
      </Link>
      {tip}
    </>
  );
}

function HostButton() {
  const navigate = useNavigate();
  const host = useHostGame();
  const [open, setOpen] = useState(false);
  return (
    <>
      <button
        type="button"
        className="primary"
        onClick={() => {
          host.reset();
          setOpen(true);
        }}
      >
        Host a game
      </button>
      {open && (
        <GameNameDialog
          title="Host a game"
          action="Host"
          pending={host.isPending}
          error={host.error}
          onSubmit={(name) => host.mutate({ name }, { onSuccess: (room) => navigate(`/games/${room.id}`) })}
          onClose={() => setOpen(false)}
        />
      )}
    </>
  );
}

interface GamePanelProps {
  title: string;
  filter?: ReactNode;
  tools?: ReactNode;
  children: ReactNode;
}

function GamePanel({ title, filter, tools, children }: GamePanelProps) {
  return (
    <section className="panel cf" aria-label={title}>
      <div className="panel-head">
        <h2>{title}</h2>
        {filter}
        {tools && <div className="panel-tools">{tools}</div>}
      </div>
      {children}
    </section>
  );
}

// A game's name opens it, which makes a visitor its observer over its socket (TablePage's useJoinOnOpen). Someone
// else's sandbox he watches without joining it. Among his own games the token of the character he plays leads the row, a
// chip marks the sandboxes, which lie among them, and an envelope those whose chat has something new; a chip tells the
// type of every standard game wherever it is, a practice game's that it is one, as it is always played by email.
function GameRows({ games, now, empty, mine = false }: { games: GameSummary[]; now: number; empty: string; mine?: boolean }) {
  if (games.length === 0) {
    return <p className="muted empty">{empty}</p>;
  }
  return (
    <ul className="games">
      {games.map((game) => (
        <li key={game.id} className={`game-row${mine ? ' my-game' : ''}`}>
          {mine && <CharacterToken character={game.character} cylon={null} />}
          <div className="game-name">
            <Link className="game-link" to={`/games/${game.id}`}>
              {game.name}
            </Link>
            {mine && game.mode === 'SANDBOX' && <span className="status-chip sandbox">sandbox</span>}
            {game.mode === 'STANDARD' && <TypeChip game={game} />}
          </div>
          <div className="game-facts muted">
            <GameFacts game={game} now={now} />
          </div>
          <div className="game-actions">
            {mine && game.newChat && (
              <span className="badge alert new-chat" role="img" aria-label="new chat message" title="new chat message">
                <Glyph name="MAIL" />
              </span>
            )}
            {game.waitingForMe && game.mode === 'STANDARD' && <span className="badge alert">your move</span>}
            {game.vacantSeats > 0 && <span className="badge alert">{game.vacantSeats === 1 ? 'vacant seat' : `${game.vacantSeats} vacant seats`}</span>}
            <span className={`status-chip ${game.status.toLowerCase()}`}>{game.status.toLowerCase()}</span>
          </div>
        </li>
      ))}
    </ul>
  );
}

function TypeChip({ game }: { game: GameSummary }) {
  if (game.practice) {
    return <span className="status-chip practice">practice</span>;
  }
  if (game.pace === 'PBEM') {
    return (
      <span className="status-chip pbem" title="Play by email: at any pace">
        pbem
      </span>
    );
  }
  return (
    <span className="status-chip live" title="Everyone plays at once, against a clock">
      <span className="presence online" aria-hidden />
      live
    </span>
  );
}

// A running game tells whom it waits for, not who hosts it. A sandbox keeps its host: he is the user who plays it.
function GameFacts({ game, now }: { game: GameSummary; now: number }) {
  const lobby = game.status === 'LOBBY';
  const standard = game.mode === 'STANDARD';
  const facts: ReactNode[] = [
    constantLabel('ObjectiveCard', game.objective),
    // a lobby's seats, the closed ones left out, which its vacant seats' badge counts too
    `${lobby && standard ? `${game.players}/${game.seats}` : game.players} players`,
    (lobby || !standard) && (
      <>
        host <Link to={`/users/${game.hostUserId}`}>{game.hostName}</Link>
      </>
    ),
    !lobby && `turn ${game.turn}`,
    <Since game={game} now={now} />,
    !lobby && standard && <WaitingFor seat={game.waitingFor} count={game.waitingForCount} />,
    !game.openable && 'saved by another version',
  ];
  return facts.filter(Boolean).map((fact, index) => (
    <Fragment key={index}>
      {index > 0 && ' · '}
      {fact}
    </Fragment>
  ));
}

// a lobby since it was hosted, a game since its last move
function Since({ game, now }: { game: GameSummary; now: number }) {
  const lobby = game.status === 'LOBBY';
  const at = lobby ? game.createdAt : game.updatedAt;
  return (
    <time dateTime={at} title={new Date(at).toLocaleString()}>
      {`${lobby ? 'created' : 'last active'} ${timeAgo(now - Date.parse(at))}`}
    </time>
  );
}

// the player by his character, or how many of them pick at once; "someone" while the game asks in secret, as its table
// names nobody then either
function WaitingFor({ seat, count }: { seat: AskedSeat | null; count: number }) {
  if (count > 1) {
    return <span className="game-waiting">waiting for {count} players</span>;
  }
  if (!seat) {
    return 'waiting for someone';
  }
  const token = seat.character && <CharacterToken character={seat.character} cylon={null} />;
  return (
    <>
      waiting for{' '}
      {seat.userId ? (
        <Link className="game-waiting" to={`/users/${seat.userId}`} title={seat.character ? constantLabel('Character', seat.character) : undefined}>
          {token}
          {seat.name}
        </Link>
      ) : (
        <span className="game-waiting">
          {token}
          Seat {seat.playerNumber}
        </span>
      )}
    </>
  );
}
