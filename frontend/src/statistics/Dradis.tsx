import type { KeyboardEvent } from 'react';
import { constantLabel } from '../labels/describe';
import { againstAverage, OBJECTIVES_AVERAGE, SECTORS, sectorTip, SITE_AVERAGE, type Sector, type Shown, type Station } from '../labels/statistics';
import type { Games, Summary } from './summary';

const RADIUS = 200;
const REACH = 2;
const STEP = (2 * Math.PI) / SECTORS.length;
const GAP = 0.03;
const NAME_AT = 214;

const at = (radius: number, angle: number) => `${(radius * Math.sin(angle)).toFixed(1)},${(-radius * Math.cos(angle)).toFixed(1)}`;

function wedge(radius: number, angle: number): string {
  const half = STEP / 2 - GAP;
  return `M0,0 L${at(radius, angle - half)} A${radius},${radius} 0 0 1 ${at(radius, angle + half)} Z`;
}

interface Picks {
  station: Station;
  onPick: (station: Station) => void;
}

interface ScopeProps extends Picks {
  shown: Shown;
  own: Games;
  average: Games | null;
  averageName: string;
  title?: string;
}

function Scope({ shown, own, average, averageName, title, station, onPick }: ScopeProps) {
  return (
    <figure className={title ? 'stats-dradis small' : 'stats-dradis'}>
      <svg viewBox={title ? '-206 -206 412 412' : '-300 -252 600 522'} role="group" aria-label={title ? `${title}, per game` : 'Per game'}>
        <circle r={RADIUS} className="scope" />
        {[0.25, 0.75].map((part) => (
          <circle key={part} r={RADIUS * part} className="ring" />
        ))}
        {SECTORS.map(({ key }, index) => {
          const [x, y] = at(RADIUS, (index - 0.5) * STEP).split(',');
          return <line key={key} x2={x} y2={y} className="ring" />;
        })}
        <circle r={RADIUS} className="sweep" />
        {SECTORS.map((sector, index) => {
          const tip = sectorTip(sector, own, average, averageName, shown.site);
          const radius = RADIUS * Math.min(1, againstAverage(sector, own, average) / REACH);
          const angle = index * STEP;
          const opens = sector.of(own) > 0;
          const pick = () => onPick(sector.station);
          const onKeyDown = (event: KeyboardEvent) => {
            if (event.key === 'Enter' || event.key === ' ') {
              event.preventDefault();
              pick();
            }
          };
          const button = opens && { role: 'button', tabIndex: 0, 'aria-pressed': sector.station === station, onClick: pick, onKeyDown };
          return (
            <g
              key={sector.key}
              className={opens && sector.station === station ? 'sector on' : 'sector'}
              aria-label={[sector.name, ...tip.split('\n')].join(', ')}
              data-tip={title ? `${sector.name}\n${tip}` : tip}
              {...button}
            >
              <path d={wedge(RADIUS, angle)} className="field" />
              {radius > 0 && <path d={wedge(radius, angle)} className="wedge" style={{ d: `path("${wedge(radius, angle)}")` }} />}
              {!title && <SectorName sector={sector} angle={angle} figure={opens ? shown.numbers.count(sector.of(own)) : null} />}
            </g>
          );
        })}
        {average && <circle r={RADIUS / REACH} className="average" />}
      </svg>
      {title && <figcaption>{title}</figcaption>}
    </figure>
  );
}

function SectorName({ sector, angle, figure }: { sector: Sector; angle: number; figure: string | null }) {
  const x = NAME_AT * Math.sin(angle);
  const y = -NAME_AT * Math.cos(angle);
  const middle = Math.abs(x) < 10;
  const anchor = middle ? 'middle' : x > 0 ? 'start' : 'end';
  const line = middle ? (y < 0 ? y - 20 : y + 16) : y - 6;
  return (
    <>
      <text x={x} y={line} textAnchor={anchor}>
        {sector.name}
      </text>
      {figure && (
        <text x={x} y={line} dy="1.25em" textAnchor={anchor} className="figure">
          {figure}
        </text>
      )}
    </>
  );
}

interface DradisProps extends Picks {
  shown: Shown;
  average: Summary | null;
  each: Summary[];
}

/** What a game has of each part of the play, against the site's average, or an objective's against all of them. */
export function Dradis({ shown, average, each, station, onPick }: DradisProps) {
  const averageName = shown.site ? OBJECTIVES_AVERAGE : SITE_AVERAGE;
  const scope = { shown, average: average && average.games.playedIn > 0 ? average.games : null, averageName, station, onPick };
  return (
    <div className="stats-scope">
      {each.length > 1 ? (
        <div className="stats-scopes">
          {each.map(({ objective, games }) => (
            <Scope key={objective} {...scope} own={games} title={constantLabel('ObjectiveCard', objective ?? '')} />
          ))}
        </div>
      ) : (
        <Scope {...scope} own={shown.own.games} />
      )}
      {scope.average && (
        <p className="stats-key">
          <i />
          {averageName}
        </p>
      )}
    </div>
  );
}
