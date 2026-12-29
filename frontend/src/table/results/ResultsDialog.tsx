import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { create } from 'zustand';
import { AchievementTile } from '../../achievements/AchievementTile';
import type { Room, Unlocked } from '../../api/queries';
import { ArtImg } from '../../art/Art';
import { WinnerMark } from '../../art/Glyph';
import { cardArt, characterArt } from '../../art/images';
import { partArt, Words } from '../../art/Words';
import { achievementHow, achievementName, dateLabel, tierLabel } from '../../labels/achievements';
import { constantLabel, joinParts } from '../../labels/describe';
import { endingHeading, gameFigures, gameSummary, momentParts, namedPart, STATISTIC_GROUPS, teamLabel } from '../../labels/results';
import { useGameStore } from '../../live/gameStore';
import { useIsLive } from '../playback';
import { useRoomStore } from '../../live/roomStore';
import type { GameReport, GameStatistics, Moment, PlayerReport } from '../../wire/types';
import { achievementTiers } from '../../wire/schema';
import { Revealing, RevealingTiles } from '../reveal';
import { useTable, type TableContext } from '../tableContext';
import { ResourcesChart } from './ResourcesChart';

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

  if (!open || !ended) {
    return null;
  }
  return (
    <div className="results-backdrop" onClick={() => useResults.getState().hide()}>
      <section className="results panel cf" role="dialog" aria-modal="true" aria-label="results" onClick={(event) => event.stopPropagation()}>
        <header className="results-head">
          <button type="button" className="modal-close" aria-label="Close" title="Back to the table" onClick={() => useResults.getState().hide()}>
            ✕
          </button>
          <div className="results-ending">
            <h2>{endingHeading(report.winner)}</h2>
            <p className="muted">{gameSummary(report)}</p>
          </div>
        </header>
        <div className="results-body columns">
          <Statistics report={report} room={room} />
          <Story story={report.story ?? []} cylons={cylonsOf(report)} />
        </div>
        <Actions room={room} myId={myId} />
      </section>
    </div>
  );
}

function holdersOf(room: Room | null, seat: number): string {
  const names: string[] = [];
  for (const holder of room?.seatHistory ?? []) {
    if (holder.playerNumber === seat && !names.includes(holder.name)) {
      names.push(holder.name);
    }
  }
  return names.join(', then ');
}

function playersOf(report: GameReport): PlayerReport[] {
  return report.players ?? [];
}

// who has no character at the end, e.g. eliminated by the Trial, is the last one he had
function characterOf(player: PlayerReport) {
  return player.character ?? (player.formerCharacters ?? []).at(-1) ?? null;
}

// The characters of the players who ended as Cylons. Not the ones they had before: an executed character was proven
// human (rule 7.1).
function cylonsOf(report: GameReport): ReadonlySet<string | null> {
  return new Set(playersOf(report).filter((player) => player.cylon).map(characterOf));
}

function hasWon(report: GameReport, player: PlayerReport): boolean {
  return (report.winners ?? []).includes(player.number);
}

function useWords(): TableContext {
  const table = useTable();
  return useMemo(() => ({ ...table, artOf: partArt }), [table]);
}

function Story({ story, cylons }: { story: Moment[]; cylons: ReadonlySet<string | null> }) {
  const words = useWords();
  return (
    <section aria-label="story" className="results-story">
      <h3>The story</h3>
      <ol>
        {story.map((moment, index) => (
          <li key={index} className={`moment ${moment.kind?.toLowerCase() ?? ''}`}>
            <span className="moment-turn" title={`Turn ${moment.turn}`}>
              {moment.turn}
            </span>
            {moment.character && <Portrait character={moment.character} cylon={cylons.has(moment.character)} />}
            <span className="moment-words">
              <Words parts={momentParts(moment, words)} />
            </span>
          </li>
        ))}
      </ol>
    </section>
  );
}

function Statistics({ report, room }: { report: GameReport; room: Room | null }) {
  return (
    <div className="results-statistics">
      <section aria-label="players">
        <h3>Players</h3>
        <ul className="results-players">
          {playersOf(report).map((player) => (
            <Player key={player.number} player={player} users={holdersOf(room, player.number)} won={hasWon(report, player)} />
          ))}
        </ul>
      </section>
      <div className="results-figures">
        <PlayerStatisticsTable report={report} achievements={room?.achievements ?? []} endedAt={room?.endedAt ?? null} />
        <div className="results-fleet">
          {report.statistics && <GameFigures statistics={report.statistics} length={lengthOf(room)} />}
          <ResourcesChart
            resources={report.resources ?? []}
            titles={report.titles ?? []}
            jumps={(report.story ?? []).filter((moment) => moment.kind === 'JUMPED')}
            cylons={cylonsOf(report)}
          />
        </div>
      </div>
    </div>
  );
}

function Player({ player, users, won }: { player: PlayerReport; users: string; won: boolean }) {
  const words = useWords();
  const character = characterOf(player);
  const name = constantLabel('Character', character);
  const before = (player.formerCharacters ?? []).filter((former) => former !== character);
  const motives = player.motiveCards ?? [];
  return (
    <li className={won ? 'won' : undefined}>
      <Portrait character={character} cylon={player.cylon} eliminated={player.eliminated} />
      <span className="results-player">
        <strong>
          <Words parts={[namedPart('Character', character, words)]} />
        </strong>
        {won && <WinnerMark />}
        {before.length > 0 && (
          <span className="muted">
            {' before: '}
            <Words parts={joinParts(before.map((former) => [namedPart('Character', former, words)]))} />
          </span>
        )}
        <span className="results-side">
          {users && <span className="muted">{users}</span>}
          <span className={player.cylon ? 'team cylon' : 'team human'}>{teamLabel(player)}</span>
          {/* the Trial put him out of the game, which loses whatever his side (rule 16.4) */}
          {player.eliminated && <span className="eliminated">eliminated</span>}
        </span>
      </span>
      <RevealingTiles
        id={`results-loyalty-${player.number}`}
        title={`${name}: Loyalty Cards`}
        cards={(player.loyaltyCards ?? []).map((card) => ({ art: cardArt('LoyaltyCard', card), label: constantLabel('LoyaltyCard', card) }))}
        className="cards"
      />
      {motives.length > 0 && (
        <RevealingTiles
          id={`results-motives-${player.number}`}
          title={`${name}: Motive Cards`}
          cards={motives.map((card) => ({ art: cardArt('MotiveCard', card), label: constantLabel('MotiveCard', card) }))}
          className="cards"
        />
      )}
    </li>
  );
}

function PlayerStatisticsTable({ report, achievements, endedAt }: { report: GameReport; achievements: Unlocked[]; endedAt: string | null }) {
  const players = playersOf(report);
  const counted = STATISTIC_GROUPS.map((group) => ({
    ...group,
    rows: group.rows.filter((row) => players.some((player) => player.statistics && row.value(player.statistics) > 0)),
  })).filter((group) => group.rows.length > 0);
  return (
    <section aria-label="player statistics">
      <table className="results-matrix">
        <thead>
          <tr>
            <td>
              <h3>Statistics</h3>
            </td>
            {players.map((player) => (
              <th key={player.number} scope="col" aria-label={constantLabel('Character', characterOf(player))}>
                <Portrait character={characterOf(player)} cylon={player.cylon} eliminated={player.eliminated} />
              </th>
            ))}
          </tr>
        </thead>
        {counted.map((group) => (
          <tbody key={group.label}>
            <tr className="group">
              <th scope="rowgroup" colSpan={players.length + 1}>
                {group.label}
              </th>
            </tr>
            {group.rows.map((row) => (
              <tr key={row.label}>
                <th scope="row" title={row.title}>
                  {row.label}
                </th>
                {players.map((player) => {
                  const value = player.statistics ? row.value(player.statistics) : 0;
                  return (
                    <td
                      key={player.number}
                      className={value === 0 ? 'none' : undefined}
                      title={(value > 0 && player.statistics && row.parts?.(player.statistics)) || undefined}
                    >
                      {value}
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        ))}
        {achievements.length > 0 && (
          <tbody>
            <tr className="group">
              <th scope="rowgroup" colSpan={players.length + 1}>
                Achievements
              </th>
            </tr>
            <tr>
              <th scope="row">Unlocked</th>
              {players.map((player) => (
                <td key={player.number}>
                  <Achievements
                    name={constantLabel('Character', characterOf(player))}
                    unlocked={highest(achievements.filter(({ playerNumber }) => playerNumber === player.number))}
                    endedAt={endedAt}
                  />
                </td>
              ))}
            </tr>
          </tbody>
        )}
      </table>
    </section>
  );
}

const SHOWN = 3;

function Achievements({ name, unlocked, endedAt }: { name: string; unlocked: Unlocked[]; endedAt: string | null }) {
  if (unlocked.length === 0) {
    return null;
  }
  // the game's end earned them all
  const date = endedAt && dateLabel(endedAt);
  const cards = unlocked.map(({ achievement, tier }) => ({
    art: null,
    icon: <AchievementTile achievement={achievement} tier={tier} lazy={false} />,
    label: achievementName(achievement),
    lines: [achievementHow(achievement), [tierLabel(achievement, tier), date].filter(Boolean).join(' · ')].filter(Boolean),
  }));
  return (
    <Revealing
      id={`results-achievements-${unlocked[0].playerNumber}`}
      title={`${name}: achievements`}
      sections={[{ title: '', cards }]}
      className="results-achievements"
      label={unlocked.map(({ achievement }) => achievementName(achievement)).join(', ')}
    >
      {unlocked.slice(0, SHOWN).map(({ achievement, tier }) => (
        <AchievementTile key={achievement} achievement={achievement} tier={tier} />
      ))}
      {unlocked.length > SHOWN && <span className="muted">+{unlocked.length - SHOWN} more</span>}
    </Revealing>
  );
}

/** Each achievement at the last tier the game earned, the ones earned only once before the ladders, whose first tiers come easily. */
function highest(unlocked: Unlocked[]): Unlocked[] {
  const last = new Map(unlocked.map((one) => [one.achievement, one]));
  const once = ({ achievement }: Unlocked) => achievementTiers(achievement).length === 1;
  return [...last.values()].sort((a, b) => Number(once(b)) - Number(once(a)) || b.tier - a.tier);
}

// The report comes just before the room that says when the game ended.
function lengthOf(room: Room | null): number | null {
  return room?.startedAt && room.endedAt ? Date.parse(room.endedAt) - Date.parse(room.startedAt) : null;
}

function GameFigures({ statistics, length }: { statistics: GameStatistics; length: number | null }) {
  return (
    <section aria-label="game statistics">
      <h3>The game</h3>
      <dl className="results-game">
        {gameFigures(statistics, length).map((line) => (
          <div key={line.label}>
            <dt>{line.label}</dt>
            <dd>
              {line.figures.map((figure, index) => (
                <span key={index}>
                  <b>{figure.value}</b> {figure.label}
                </span>
              ))}
            </dd>
          </div>
        ))}
      </dl>
    </section>
  );
}

function Portrait({ character, cylon, eliminated = false }: { character: string | null; cylon: boolean; eliminated?: boolean }) {
  const art = characterArt(character);
  return <span className={['results-portrait', cylon ? 'cylon' : '', eliminated ? 'crossed-out' : ''].filter(Boolean).join(' ')}>{art ? <ArtImg art={art} /> : null}</span>;
}

function Actions({ room, myId }: { room: Room | null; myId: string | undefined }) {
  const act = useRoomStore((state) => state.act);
  const refused = useRoomStore((state) => state.refused);
  const navigate = useNavigate();
  const [copied, setCopied] = useState(false);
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
      <button
        type="button"
        onClick={() => {
          void navigator.clipboard?.writeText(window.location.href).then(() => setCopied(true));
        }}
        title="Anyone logged in can watch the finished game at this link"
      >
        {copied ? 'Link copied' : 'Copy the link to this game'}
      </button>
      {standard && room?.rematchId && (
        <Link className="button primary" to={`/games/${room.rematchId}`}>
          Go to the rematch
        </Link>
      )}
      {standard && !room?.rematchId && isHost && (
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
      {standard && !room?.rematchId && !isHost && <span className="muted">The host can open a rematch.</span>}
      {refused && <span className="error">{refused}</span>}
      <Link className="button" to="/play">
        Return to games
      </Link>
    </footer>
  );
}
