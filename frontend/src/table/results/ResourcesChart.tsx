import { useEffect, useRef, useState } from 'react';
import { SvgArt } from '../../art/Art';
import { characterArt, titleIconArt } from '../../art/images';
import { constantLabel } from '../../labels/describe';
import { momentLabel, RESOURCE_NAMES, titleChangeLabel } from '../../labels/results';
import type { Moment, Title, TitleChange, TurnResources } from '../../wire/types';
import { useTable } from '../tableContext';

type Resource = keyof typeof RESOURCE_NAMES;

// in the order of the categorical slots, validated on the table's surface (dataviz validator, dark mode)
const SERIES: Resource[] = ['fuel', 'food', 'morale', 'population'];

// the most: a wider frame scales the chart up, a narrower one draws it at its own width, so its text keeps its size
const WIDTH = 1000;
const TITLES: Title[] = ['PRESIDENT', 'ADMIRAL', 'CAG'];
// a title's lane under the plot, and the token of who takes it in it
const LANE = 24;
const TOKEN = 18;
const PLOT_BOTTOM = 204;
const HEIGHT = PLOT_BOTTOM + 28 + TITLES.length * LANE;
const PAD = { top: 22, right: 92, left: 40 };
// left of the plot, before turn 1: who had the title from the setup
const SETUP_X = 14;
const LABEL_GAP = 13;
// the least room a turn's label on the axis takes
const AXIS_LABEL = 30;

/**
 * The fleet's resources at the start of every turn and at the end, as lines on one axis (they share a scale), with the
 * jumps across them, and under them a lane per title with who took it when. A legend names the lines and their ends
 * carry their names too; the crosshair shows every value of the turn under the pointer, and what happened in it.
 */
export function ResourcesChart({ resources, titles, jumps, cylons }: {
  resources: TurnResources[];
  titles: TitleChange[];
  jumps: Moment[];
  cylons: ReadonlySet<string | null>;
}) {
  const table = useTable();
  const [hover, setHover] = useState<number | null>(null);
  const frame = useRef<HTMLDivElement>(null);
  const width = useWidthUpTo(frame, WIDTH);
  if (resources.length < 2) {
    return null;
  }
  const max = Math.max(15, ...resources.flatMap((point) => SERIES.map((series) => point[series])));
  const innerWidth = width - PAD.left - PAD.right;
  const innerHeight = PLOT_BOTTOM - PAD.top;
  const x = (index: number) => PAD.left + (index / (resources.length - 1)) * innerWidth;
  const y = (value: number) => PAD.top + innerHeight - (value / max) * innerHeight;
  const ticks = [0, 5, 10, 15].filter((tick) => tick <= max);
  const every = Math.max(1, Math.ceil(resources.length / Math.min(12, Math.floor(innerWidth / AXIS_LABEL))));
  // a turn's jumps and titles lie at its own place on the axis, though they come after its start
  const turnX = (turn: number) => (turn === 0 ? SETUP_X : x(Math.max(0, resources.findIndex((point) => point.turn === turn))));
  const laneY = (lane: number) => PLOT_BOTTOM + 26 + (lane + 0.5) * LANE;
  const turnName = (point: TurnResources) => (point.end ? 'End' : `${point.turn}`);
  const happenedIn = (point: TurnResources) =>
    point.end
      ? []
      : [...jumps.filter((jump) => jump.turn === point.turn).map((jump) => momentLabel(jump, table)), ...titles.filter((change) => change.turn === point.turn).map(titleChangeLabel)];
  const last = resources[resources.length - 1];
  const ends = endLabels(SERIES.map((series) => ({ series, y: y(last[series]) })));
  const pointAt = (event: React.PointerEvent<SVGSVGElement>) => {
    const box = event.currentTarget.getBoundingClientRect();
    const at = ((event.clientX - box.left) / box.width) * width;
    const index = Math.round(((at - PAD.left) / innerWidth) * (resources.length - 1));
    setHover(Math.max(0, Math.min(resources.length - 1, index)));
  };

  return (
    <figure className="resources-chart">
      <figcaption>
        <span className="chart-title">Resources at the start of each turn</span>
        <span className="legend">
          {SERIES.map((series) => (
            <span key={series} className="legend-item">
              <span className={`swatch ${series}`} aria-hidden="true" />
              {RESOURCE_NAMES[series]}
            </span>
          ))}
          <span className="legend-item">
            <span className="swatch jump" aria-hidden="true" />
            Jump, to its distance
          </span>
        </span>
      </figcaption>
      <div className="chart-frame" ref={frame}>
        <svg
          viewBox={`0 0 ${width} ${HEIGHT}`}
          role="img"
          aria-label="The resources over the turns, the jumps and who held the titles"
          onPointerDown={pointAt}
          onPointerMove={pointAt}
          // a finger leaves as it lifts: its turn stays shown until the next touch
          onPointerLeave={(event) => event.pointerType === 'mouse' && setHover(null)}
        >
          {ticks.map((tick) => (
            <g key={tick} className="grid">
              <line x1={PAD.left} x2={PAD.left + innerWidth} y1={y(tick)} y2={y(tick)} />
              <text x={PAD.left - 6} y={y(tick) + 4} textAnchor="end">
                {tick}
              </text>
            </g>
          ))}
          {resources.map((point, index) =>
            index === resources.length - 1 || (index % every === 0 && x(resources.length - 1) - x(index) >= AXIS_LABEL) ? (
              <text key={index} className="axis" x={x(index)} y={PLOT_BOTTOM + 18} textAnchor="middle">
                {turnName(point)}
              </text>
            ) : null,
          )}
          {jumps.map((jump, index) => (
            <g key={index} className="jump">
              <line x1={turnX(jump.turn)} x2={turnX(jump.turn)} y1={PAD.top - 4} y2={PLOT_BOTTOM} />
              <text x={turnX(jump.turn)} y={PAD.top - 9} textAnchor="middle">
                {jump.distance}
              </text>
            </g>
          ))}
          {SERIES.map((series) => (
            <polyline key={series} className={`line ${series}`} points={resources.map((point, index) => `${x(index)},${y(point[series])}`).join(' ')} />
          ))}
          {ends.map(({ series, labelY }) => (
            <text key={series} className="end-label" x={PAD.left + innerWidth + 8} y={labelY + 4}>
              {RESOURCE_NAMES[series]} {last[series]}
            </text>
          ))}
          {TITLES.map((title, lane) => (
            <TitleLane key={title} title={title} terms={termsOf(title, titles)} cylons={cylons} turnX={turnX} y={laneY(lane)} end={PAD.left + innerWidth} />
          ))}
          {hover !== null && (
            <g className="crosshair">
              <line x1={x(hover)} x2={x(hover)} y1={PAD.top} y2={HEIGHT} />
              {SERIES.map((series) => (
                <circle key={series} className={`marker ${series}`} cx={x(hover)} cy={y(resources[hover][series])} r={4} />
              ))}
            </g>
          )}
        </svg>
        {hover !== null && (
          // beside the crosshair, on the side with more room, so it stays in the frame at either end
          <div className={`chart-tooltip ${x(hover) < width / 2 ? 'right' : 'left'}`} style={{ left: `${(x(hover) / width) * 100}%` }} role="status">
            <strong>{resources[hover].end ? 'At the end' : `Turn ${resources[hover].turn}`}</strong>
            {SERIES.map((series) => (
              <span key={series} className="tooltip-row">
                <span className={`swatch ${series}`} aria-hidden="true" />
                {RESOURCE_NAMES[series]} <b>{resources[hover][series]}</b>
              </span>
            ))}
            {happenedIn(resources[hover]).map((words, index) => (
              <span key={index} className="tooltip-event">
                {words}
              </span>
            ))}
          </div>
        )}
      </div>
    </figure>
  );
}

interface Term {
  turn: number;
  character: string | null;
}

// Who held the title from which turn on: the last to take it in a turn, where he isn't the one who had it before, e.g.
// after "Manipulative", which gives it back at the end of the turn.
function termsOf(title: Title, titles: TitleChange[]): Term[] {
  const lastOfTurn = new Map<number, string | null>();
  for (const change of titles.filter((candidate) => candidate.title === title)) {
    lastOfTurn.set(change.turn, change.character);
  }
  const terms: Term[] = [];
  for (const [turn, character] of lastOfTurn) {
    if (terms.length === 0 || terms[terms.length - 1].character !== character) {
      terms.push({ turn, character });
    }
  }
  return terms;
}

function TitleLane({ title, terms, cylons, turnX, y, end }: {
  title: Title;
  terms: Term[];
  cylons: ReadonlySet<string | null>;
  turnX: (turn: number) => number;
  y: number;
  end: number;
}) {
  const icon = titleIconArt(title);
  return (
    <g className="title-lane">
      {terms.map(
        (term, index) => term.character && <line key={index} x1={turnX(term.turn)} x2={index + 1 < terms.length ? turnX(terms[index + 1].turn) : end} y1={y} y2={y} />,
      )}
      {terms.map((term, index) => {
        const art = characterArt(term.character);
        return (
          art && (
            <g key={index}>
              <SvgArt art={art} x={turnX(term.turn) - TOKEN / 2} y={y - TOKEN / 2} width={TOKEN} height={TOKEN} className="holder" title={art.label} preview={false} cover />
              {cylons.has(term.character) && <circle className="cylon-ring" cx={turnX(term.turn)} cy={y} r={TOKEN / 2} />}
            </g>
          )
        );
      })}
      {icon && <SvgArt art={icon} x={end + 8} y={y - 7} width={14} height={14} title={icon.label} preview={false} />}
      <text className="end-label" x={end + 26} y={y + 4}>
        {constantLabel('Title', title)}
      </text>
    </g>
  );
}

// The element's width, up to the most; the most until it is measured.
function useWidthUpTo(element: React.RefObject<HTMLElement | null>, most: number): number {
  const [width, setWidth] = useState(most);
  useEffect(() => {
    const target = element.current;
    if (!target || typeof ResizeObserver === 'undefined') return;
    const observer = new ResizeObserver(() => {
      const measured = target.clientWidth;
      setWidth(measured > 0 ? Math.min(most, measured) : most);
    });
    observer.observe(target);
    return () => observer.disconnect();
  }, [element, most]);
  return width;
}

// The names at the lines' ends, moved apart where the lines end close together, but not under the plot, into the axis.
function endLabels(ends: { series: Resource; y: number }[]): { series: Resource; labelY: number }[] {
  const sorted = [...ends].sort((a, b) => a.y - b.y);
  const placed: { series: Resource; labelY: number }[] = [];
  for (const end of sorted) {
    const previous = placed[placed.length - 1];
    placed.push({ series: end.series, labelY: previous && end.y - previous.labelY < LABEL_GAP ? previous.labelY + LABEL_GAP : end.y });
  }
  let lowest = PLOT_BOTTOM;
  for (const label of placed.reverse()) {
    label.labelY = Math.min(label.labelY, lowest);
    lowest = label.labelY - LABEL_GAP;
  }
  return placed;
}
