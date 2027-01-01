import { constantLabel } from '../../labels/describe';
import { gameFigures, STATISTIC_GROUPS, type StatisticRow } from '../../labels/results';
import type { GameReport, GameStatistics, PlayerReport } from '../../wire/types';
import { Portrait } from './Portrait';
import { characterOf, playersOf } from './seats';

export function Statistics({ report }: { report: GameReport }) {
  return (
    <>
      {report.statistics && <GameFigures statistics={report.statistics} />}
      <PlayerStatisticsTables players={playersOf(report)} />
    </>
  );
}

function GameFigures({ statistics }: { statistics: GameStatistics }) {
  return (
    <section aria-label="game statistics">
      <dl className="results-game">
        {gameFigures(statistics).map((line) => (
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

const countOf = (row: StatisticRow, player: PlayerReport) => (player.statistics ? row.value(player.statistics) : 0);

// each table with its own row of portraits, so no column loses whose it is
function PlayerStatisticsTables({ players }: { players: PlayerReport[] }) {
  const counted = STATISTIC_GROUPS.map((group) => ({ ...group, rows: group.rows.filter((row) => players.some((player) => countOf(row, player) > 0)) })).filter(
    (group) => group.rows.length > 0,
  );
  return (
    <section aria-label="player statistics" className={players.length > 5 ? 'results-tables crowded' : 'results-tables'}>
      {counted.map((group) => (
        <table key={group.label}>
          <thead>
            <tr>
              <th scope="col">{group.label}</th>
              {players.map((player) => (
                <th key={player.number} scope="col" aria-label={constantLabel('Character', characterOf(player))}>
                  <Portrait character={characterOf(player)} cylon={player.cylon} eliminated={player.eliminated} />
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {group.rows.map((row) => {
              const most = Math.max(...players.map((player) => countOf(row, player)));
              return (
                <tr key={row.label}>
                  <th scope="row" title={row.title}>
                    {row.label}
                  </th>
                  {players.map((player) => {
                    const value = countOf(row, player);
                    return (
                      <td
                        key={player.number}
                        className={value === 0 ? 'none' : value === most ? 'most' : undefined}
                        title={(value > 0 && player.statistics && row.parts?.(player.statistics)) || undefined}
                      >
                        {value}
                      </td>
                    );
                  })}
                </tr>
              );
            })}
          </tbody>
        </table>
      ))}
    </section>
  );
}
