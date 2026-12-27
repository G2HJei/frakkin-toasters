import { dieArt } from '../art/images';
import type { Dice as Rolls } from '../labels/statistics';
import { HalfBars, most } from './marks';

const FACES = 8;
const along = (roll: number) => ({ left: `${(100 * (roll - 1)) / (FACES - 1)}%` });

/** How often each face of the die came up, and the average roll between the lowest and the highest. */
export function Dice({ dice: { columns, roll, halves } }: { dice: Rolls }) {
  const highest = most(columns);
  const top = Math.max(...columns.map(({ n }) => n));
  const up = (n: number) => `${(100 * n) / highest}%`;
  return (
    <div className="stats-dice">
      <ul>
        {columns.map(({ key, at, n, usual, value, tip }) => (
          <li key={key} className={n === top ? 'top' : undefined} data-tip={tip}>
            <div>
              <b style={{ bottom: up(Math.max(n, usual ?? 0)) }}>{value}</b>
              <i style={{ height: up(n) }} />
              {usual !== undefined && <span className="stats-usual" style={{ bottom: up(usual) }} aria-hidden />}
            </div>
            <img src={dieArt(at)?.url} alt={`${at}`} loading="lazy" />
          </li>
        ))}
      </ul>
      <div>
        <div className="stats-roll" data-tip={roll.tip}>
          <p>
            <b>{roll.value}</b> average roll
          </p>
          <div>
            {columns.map(({ key, at }) => (
              <small key={key} style={along(at)}>
                {at}
              </small>
            ))}
            <i style={along(roll.n)} />
            {roll.usual !== undefined && <span className="stats-usual" style={along(roll.usual)} aria-hidden />}
          </div>
        </div>
        <HalfBars bars={[halves]} />
      </div>
    </div>
  );
}
