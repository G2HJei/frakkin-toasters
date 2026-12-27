import { useState, type CSSProperties, type ReactNode } from 'react';
import { traumaArt } from '../art/images';
import type { Bar, CheckStrength, ColorBar, Column, Figure, Halves, Shot, TokenRow } from '../labels/statistics';
import { Side_VALUES, SkillCardColor_VALUES } from '../wire/types';
import { Cutting, TOKEN_PICTURES, type Picture } from './pictures';

const partOf = (n: number, whole: number): CSSProperties => ({ width: `${(100 * n) / whole}%` });
const grow = (n: number): CSSProperties => ({ flexGrow: n });
const most = (list: { n: number; usual?: number }[]) => Math.max(1, ...list.map(({ n, usual = 0 }) => Math.max(n, usual)));

/** Where the average is along a bar as long as `whole`. */
export function Usual({ n, whole }: { n: number | undefined; whole: number }) {
  return n !== undefined && <span className="stats-usual" style={{ left: `${(100 * n) / whole}%` }} aria-hidden />;
}

/** What the dotted marks are. */
export function AverageKey({ name }: { name: string }) {
  return (
    <p className="stats-key">
      <i />
      {name}
    </p>
  );
}

export function useFirst<T>(all: T[], limit: number): { first: T[]; more: ReactNode } {
  const [open, setOpen] = useState(false);
  return {
    first: open ? all : all.slice(0, limit),
    more: all.length > limit && (
      <button type="button" className="link stats-more" aria-expanded={open} onClick={() => setOpen(!open)}>
        {open ? 'Show fewer' : `Show all ${all.length}`}
      </button>
    ),
  };
}

export function Bars({ bars, look = '' }: { bars: Bar[]; look?: string }) {
  const longest = most(bars);
  return (
    <ul className={`stats-bars ${look}`} style={{ '--end': `${Math.max(0, ...bars.map(({ end }) => end.length)) + 2}ch` } as CSSProperties}>
      {bars.map(({ key, name, side, n, part = n, usual, end, tip }) => (
        <li key={key} className={side} data-tip={tip}>
          <span>{name}</span>
          <span className="stats-line">
            {part > 0 && <i style={partOf(part, longest)} />}
            {part < n && <i className="rest" style={partOf(n - part, longest)} />}
            <b style={{ marginLeft: `calc(7px + ${(100 * Math.max(0, (usual ?? 0) - n)) / longest}%)` }}>{end}</b>
            <span className="stats-track">
              <Usual n={usual} whole={longest} />
            </span>
          </span>
        </li>
      ))}
    </ul>
  );
}

function PartBar({ part, usual }: { part: number; usual?: number }) {
  return (
    <i className="stats-part">
      <i style={partOf(part, 1)} />
      <Usual n={usual} whole={1} />
    </i>
  );
}

interface FiguresProps<K extends string> {
  figures: Figure<K>[];
  picture: (key: K) => Picture;
  look: 'cards' | 'lines' | 'row';
}

export function Figures<K extends string>({ figures, picture, look }: FiguresProps<K>) {
  return (
    figures.length > 0 && (
      <ul className={`stats-figures ${look}`} style={{ '--figures': figures.length } as CSSProperties}>
        {figures.map(({ key, name, value, detail, part, usual, tip }) => (
          <li key={key} data-tip={tip}>
            <Cutting picture={picture(key)} />
            <div>
              <b>{value}</b>
              <span>{name}</span>
              {detail && <small>{detail}</small>}
              {part !== undefined && <PartBar part={part} usual={usual} />}
            </div>
          </li>
        ))}
      </ul>
    )
  );
}

export function Facts({ facts }: { facts: Figure[] }) {
  return (
    facts.length > 0 && (
      <dl className="stats-facts">
        {facts.map(({ key, name, value, tip }) => (
          <div key={key} data-tip={tip}>
            <dt>{name}</dt>
            <dd>{value}</dd>
          </div>
        ))}
      </dl>
    )
  );
}

export function Cells({ figures }: { figures: Figure[] }) {
  return (
    <ul className="stats-cells">
      {figures.map(({ key, name, value, tip }) => (
        <li key={key} data-tip={tip}>
          <b>{value}</b>
          <span>{name}</span>
        </li>
      ))}
    </ul>
  );
}

interface ShotsProps<K extends string> {
  shots: Shot<K>[];
  picture: (key: K) => Picture;
  limit?: number;
  look: 'list' | 'four' | 'five' | 'ten';
}

export function Shots<K extends string>({ shots, picture, limit = shots.length, look }: ShotsProps<K>) {
  const { first, more } = useFirst(shots, limit);
  const longest = most(shots);
  return (
    <>
      <ul className={`stats-shots ${look}`}>
        {first.map(({ key, name, n, usual, value, color, tip }) => (
          <li key={key} data-tip={tip}>
            <Cutting picture={picture(key)} />
            <b>{value}</b>
            <div>
              <i style={{ ...partOf(n, longest), background: color && colorOf(color) }} />
              <Usual n={usual} whole={longest} />
            </div>
            <span>{name}</span>
          </li>
        ))}
      </ul>
      {more}
    </>
  );
}

const NAMED_COLUMNS = 8;

export function Columns({ columns, unit }: { columns: Column[]; unit?: string }) {
  const highest = most(columns);
  const longest = Math.max(...columns.map(({ n }) => n));
  const top = columns.findIndex(({ n }) => n === longest);
  const every = Math.ceil(columns.length / NAMED_COLUMNS);
  return (
    <div className="stats-lengths">
      <div className="stats-columns">
        {columns.map(({ key, n, usual, value, tip }, index) => (
          <span key={key} data-tip={tip}>
            {index === top && <b>{value}</b>}
            {n > 0 && <i style={{ height: `${(100 * n) / highest}%` }} />}
            {usual !== undefined && <span className="stats-usual" style={{ bottom: `${(100 * usual) / highest}%` }} aria-hidden />}
          </span>
        ))}
      </div>
      <div className="stats-turns">
        {columns.map(({ key, at }, index) => (
          <span key={key}>{index % every === 0 && at}</span>
        ))}
      </div>
      {unit && <p>{unit}</p>}
    </div>
  );
}

export function HalfBars({ bars }: { bars: Halves[] }) {
  return bars.map(({ key, halves, tip }) => (
    <div key={key} className="stats-halves" data-tip={tip}>
      {halves.map(({ name, value }) => (
        <span key={name}>
          <b>{value}</b> {name}
        </span>
      ))}
      <div>
        {halves.map(({ name, n }) => (
          <i key={name} style={grow(n)} />
        ))}
      </div>
    </div>
  ));
}

const COLORS = [...SkillCardColor_VALUES, ...Side_VALUES];
const colorOf = (color: (typeof COLORS)[number]) => `var(--stats-${color.toLowerCase().replace('_', '-')})`;
const NAMED_SHARE = 0.09;

export function ColorBars({ bars }: { bars: ColorBar[] }) {
  const parts = bars.flatMap(({ colors }) => colors);
  const used = COLORS.flatMap((color) => parts.find((part) => part.color === color) ?? []);
  return (
    <>
      <ul className="stats-legend">
        {used.map(({ color, name }) => (
          <li key={color}>
            <i style={{ background: colorOf(color) }} />
            {name}
          </li>
        ))}
      </ul>
      <ul className="stats-uses">
        {bars.map(({ key, name, value, colors }) => {
          const all = colors.reduce((sum, { n }) => sum + n, 0);
          return (
            <li key={key}>
              <span>{name}</span>
              <div>
                {colors.map(({ color, n, share, tip }) => (
                  <i key={color} style={{ ...grow(n), background: colorOf(color) }} data-tip={tip}>
                    {n / all > NAMED_SHARE && <b>{share}</b>}
                  </i>
                ))}
              </div>
              <b>{value}</b>
            </li>
          );
        })}
      </ul>
    </>
  );
}

export function Strength({ strength: { whose, hurt, helped, usual, hurtBy, helpedBy, tip } }: { strength: CheckStrength }) {
  return (
    <div className="stats-strength" data-tip={tip}>
      {whose && <p>{whose}</p>}
      {hurt > 0 && (
        <span>
          Hurt checks by <b>{hurtBy}</b>
        </span>
      )}
      <div>
        {hurt > 0 && <i className="hurt" style={grow(hurt)} />}
        {helped > 0 && <i className="helped" style={grow(helped)} />}
        <Usual n={usual} whole={1} />
      </div>
      {helped > 0 && (
        <span>
          <b>{helpedBy}</b> {hurt > 0 ? 'helped them by' : 'helped checks by'}
        </span>
      )}
    </div>
  );
}

export function Tokens({ rows }: { rows: TokenRow[] }) {
  return rows.map(({ key, name, value, tokens }) => (
    <div key={key} className="stats-tokens">
      <Cutting picture={TOKEN_PICTURES[key]} />
      <div>
        <b>{value}</b>
        <span>{name}</span>
      </div>
      <ul>
        {tokens.map(({ token, label, value: n, tip }) => (
          <li key={token} data-tip={tip}>
            <img src={traumaArt(token)?.url} alt={label} />
            {n}
          </li>
        ))}
      </ul>
    </div>
  ));
}
