import { useEffect, useId, useState, type ReactNode } from 'react';
import { Link, useNavigate } from 'react-router';
import { useGames, useHostGame, usePractice, type GameSummary } from '../api/queries';
import { timeAgo } from '../labels/clock';
import { LastGameAnnouncement } from './FinishedGames';
import { GameNameDialog } from './GameNameDialog';
import { useInfoTip } from './InfoTip';
import { LobbyChat } from './LobbyChat';
import { NameTip } from './NameTip';
import { DISCORD_URL } from './Site';

// the lists poll, but an unchanged list doesn't render again: "5 minutes ago" moves on by itself
const TICK = 30_000;

const NOTICE_ROTATION = 7_000;

export function PlayPage() {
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
        <p className="flavour">The Cylons were created by man. They rebelled. They evolved. … And they have a plan.</p>
      </header>
      <NoticeCarousel
        notices={[
          {
            name: 'Beta',
            kind: 'beta',
            content: (
              <>
                <span className="notice-kicker">Beta</span>
                <p>Frakkin Toasters is in beta: occasionally a game may need to be deleted, even if it is unfinished.</p>
              </>
            ),
          },
          {
            name: 'Discord',
            kind: 'discord',
            content: (
              <>
                <span className="notice-kicker">Discord</span>
                <p>Join us on Discord to look for players and games, or to take part in testing Frakkin Toasters.</p>
                <a className="button" href={DISCORD_URL} target="_blank" rel="noreferrer">
                  Join the Discord
                </a>
              </>
            ),
          },
          ...(games.data?.lastGame ? [{ name: 'Last game', kind: 'announcement', content: <LastGameAnnouncement game={games.data.lastGame} /> }] : []),
        ]}
      />
      <div className="play-grid">
        <div className="play-column">
          <LobbyChat />
          <GamePanel
            title="My games"
            tools={
              <>
                <PracticeButton />
                <NewSandboxLink />
              </>
            }
          >
            <GameRows games={mine} now={now} empty="You are in no game. Host one, or join an open lobby." markSandboxes />
          </GamePanel>
        </div>
        <div className="play-column">
          <GamePanel
            title="All games"
            tools={
              <>
                <button type="button" className="link practice-filter" onClick={() => setPracticeChosen(!showPractice)}>
                  {showPractice ? 'Hide practice games' : 'Show practice games'}
                </button>
                <HostButton />
              </>
            }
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

interface Notice {
  // the notice's region and its dot
  name: string;
  kind: string;
  content: ReactNode;
}

// One notice at a time, the next every 7 seconds. The pointer on the carousel holds it, and so does the focus in a
// notice, which an inert notice would lose. The others lie hidden under the one shown, so that the carousel keeps the
// tallest one's height.
function NoticeCarousel({ notices }: { notices: Notice[] }) {
  const [index, setIndex] = useState(0);
  const [hovered, setHovered] = useState(false);
  const [focused, setFocused] = useState(false);
  const labelId = useId();
  const count = notices.length;
  // the last game can go, and with it the notice shown
  const shown = index % count;
  useEffect(() => {
    if (hovered || focused || count < 2) {
      return;
    }
    const timer = window.setTimeout(() => setIndex((shown + 1) % count), NOTICE_ROTATION);
    return () => window.clearTimeout(timer);
  }, [shown, count, hovered, focused]);

  return (
    <section
      className="notice-carousel"
      aria-roledescription="carousel"
      aria-labelledby={labelId}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
    >
      <div
        className="notices"
        onFocus={() => setFocused(true)}
        onBlur={(event) => setFocused(event.currentTarget.contains(event.relatedTarget))}
      >
        {notices.map((notice, i) => (
          <section
            key={notice.name}
            className={`notice ${notice.kind}`}
            aria-label={notice.name}
            aria-hidden={i === shown ? undefined : true}
            inert={i !== shown}
          >
            {notice.content}
          </section>
        ))}
      </div>
      <div className="notice-nav">
        <span className="notice-nav-label" id={labelId}>
          Announcements
        </span>
        <div className="notice-dots">
          {notices.map((notice, i) => (
            <button
              key={notice.name}
              type="button"
              className="link notice-dot"
              aria-label={notice.name}
              aria-current={i === shown}
              onClick={() => setIndex(i)}
            />
          ))}
        </div>
      </div>
    </section>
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
  tools?: ReactNode;
  children: ReactNode;
}

function GamePanel({ title, tools, children }: GamePanelProps) {
  return (
    <section className="panel cf" aria-label={title}>
      <div className="panel-head">
        <h2>{title}</h2>
        {tools && <div className="panel-tools">{tools}</div>}
      </div>
      {children}
    </section>
  );
}

// A game's name opens it, which makes a visitor its observer over its socket (TablePage's useJoinOnOpen). Someone
// else's sandbox he watches without joining it. Where the sandboxes lie among the games, a chip marks them; a chip
// marks a practice game wherever it is.
function GameRows({ games, now, empty, markSandboxes = false }: { games: GameSummary[]; now: number; empty: string; markSandboxes?: boolean }) {
  if (games.length === 0) {
    return <p className="muted empty">{empty}</p>;
  }
  return (
    <ul className="games">
      {games.map((game) => (
        <li key={game.id} className="game-row">
          <div className="game-name">
            <Link className="game-link" to={`/games/${game.id}`}>
              {game.name}
            </Link>
            {markSandboxes && game.mode === 'SANDBOX' && <span className="status-chip sandbox">sandbox</span>}
            {game.practice && <span className="status-chip practice">practice</span>}
          </div>
          <div className="game-facts muted">
            {/* a lobby's seats, the closed ones left out, which its vacant seats' badge counts too */}
            {game.status === 'LOBBY' && game.mode === 'STANDARD' ? `${game.players}/${game.seats}` : game.players} players · host{' '}
            <Link to={`/users/${game.hostUserId}`}>{game.hostName}</Link>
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
