import { Fragment, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { create } from 'zustand';
import type { Room } from '../../api/queries';
import { Glyph } from '../../art/Glyph';
import { endingHeading, gameSummary } from '../../labels/results';
import { useGameStore } from '../../live/gameStore';
import { useRoomStore } from '../../live/roomStore';
import type { GameReport } from '../../wire/types';
import { useIsLive } from '../playback';
import { Players } from './Players';
import { Statistics } from './Statistics';
import { Story } from './Story';

interface ResultsState {
  open: boolean;
  show(): void;
  hide(): void;
}

/** Whether the results lie over the table; they open by themselves once, when the game ends. */
export const useResults = create<ResultsState>((set) => ({
  open: false,
  show: () => set({ open: true }),
  hide: () => set({ open: false }),
}));

export interface ResultsDialogProps {
  gameId: string;
  room: Room | null;
  myId: string | undefined;
}

const TABS = [
  { name: 'Story', Pane: Story },
  { name: 'Stats', Pane: Statistics },
];

/**
 * The table's URL is the read-only link to share.
 */
export function ResultsDialog({ gameId, room, myId }: ResultsDialogProps) {
  const open = useResults((state) => state.open);
  const report = useGameStore((state) => state.report);
  // a game that ended shows it with its last line
  const isLive = useIsLive();
  const ended = !!report && isLive;

  // once per game, when it is over
  useEffect(() => {
    if (ended) {
      useResults.getState().show();
    }
  }, [ended, gameId]);
  useEffect(() => () => useResults.getState().hide(), [gameId]);

  return open && ended ? <Results report={report} room={room} myId={myId} /> : null;
}

function Results({ report, room, myId }: { report: GameReport; room: Room | null; myId: string | undefined }) {
  const [{ name: shown, Pane }, show] = useState(TABS[0]);
  return (
    <div className="results-backdrop" onClick={() => useResults.getState().hide()}>
      <section className="results panel cf" role="dialog" aria-modal="true" aria-label="results" onClick={(event) => event.stopPropagation()}>
        <header className="results-ending">
          <h2>{endingHeading(report.winner)}</h2>
          <p className="muted">
            {gameSummary(report, lengthOf(room)).map((part, index) => (
              <Fragment key={index}>
                {index > 0 && ' · '}
                <span>{part}</span>
              </Fragment>
            ))}
          </p>
        </header>
        <button type="button" className="modal-close" aria-label="Close" title="Back to the table" onClick={() => useResults.getState().hide()}>
          ✕
        </button>
        <div className="results-body">
          <Players report={report} room={room} />
          <div className="results-tabs" role="tablist">
            {TABS.map((tab) => (
              <button key={tab.name} type="button" role="tab" aria-selected={tab.name === shown} onClick={() => show(tab)}>
                {tab.name}
              </button>
            ))}
          </div>
          <div className="results-pane" role="tabpanel" aria-label={shown}>
            <Pane report={report} />
          </div>
        </div>
        <Actions room={room} myId={myId} />
      </section>
    </div>
  );
}

// The report comes just before the room that says when the game ended.
function lengthOf(room: Room | null): number | null {
  return room?.startedAt && room.endedAt ? Date.parse(room.endedAt) - Date.parse(room.startedAt) : null;
}

const COPIED_MS = 2000;

function Actions({ room, myId }: { room: Room | null; myId: string | undefined }) {
  const act = useRoomStore((state) => state.act);
  const refused = useRoomStore((state) => state.refused);
  const navigate = useNavigate();
  const [copied, setCopied] = useState(false);
  useEffect(() => {
    if (copied) {
      const timer = setTimeout(() => setCopied(false), COPIED_MS);
      return () => clearTimeout(timer);
    }
  }, [copied]);
  // the host goes to the rematch he opened once the room names it
  const [rematching, setRematching] = useState(false);
  const rematchId = room?.rematchId;
  useEffect(() => {
    if (rematching && rematchId) {
      void navigate(`/games/${rematchId}`);
    }
  }, [rematching, rematchId, navigate]);
  const isHost = room?.hostUserId === myId;
  const standard = room?.mode === 'STANDARD';
  return (
    <footer className="results-actions toolbar">
      {refused && <p className="error">{refused}</p>}
      <button
        type="button"
        className="icon"
        aria-label={copied ? 'Link copied' : 'Copy the link to this game'}
        onClick={() => {
          void navigator.clipboard?.writeText(window.location.href).then(() => setCopied(true));
        }}
        title={copied ? 'Link copied' : 'Copy the link to this game: anyone logged in can watch it'}
      >
        <Glyph name={copied ? 'CHECK' : 'LINK'} />
      </button>
      <Link className="button icon" to="/play" aria-label="Return to games" title="Return to games">
        <Glyph name="BACK" />
      </Link>
      {standard && rematchId && (
        <Link className="button primary" to={`/games/${rematchId}`}>
          Go to the rematch
        </Link>
      )}
      {standard && !rematchId && isHost && (
        <button
          type="button"
          className="primary"
          disabled={rematching && !refused}
          onClick={() => {
            setRematching(true);
            act({ type: 'rematch' });
          }}
        >
          Rematch with the same seats
        </button>
      )}
      {standard && !rematchId && !isHost && <span className="muted">The host can open a rematch.</span>}
    </footer>
  );
}
