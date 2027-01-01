import { useRef, useState } from 'react';
import { momentLabel, RESOURCE_NAMES, titleChangeLabel } from '../../labels/results';
import type { Moment, TitleChange, TurnResources } from '../../wire/types';
import { useTable } from '../tableContext';
import { RESOURCES, type Axis, type ResourceKey } from './chapters';
import { useSize } from './useSize';

const AXIS_HEIGHT = 24;
const LABEL_GAP = 15;
const AXIS_LABEL = 45;
const MOST_LABELS = 18;

/**
 * @param distances whether the jumps say how far they took the fleet, which nothing above the chart does then
 */
export function ResourcesChart({ resources, axis, pad, jumps, titles, distances }: {
  resources: TurnResources[];
  axis: Axis;
  pad: { left: number; right: number };
  jumps: Moment[];
  titles: TitleChange[];
  distances: boolean;
}) {
  const table = useTable();
  const [hover, setHover] = useState<number | null>(null);
  const frame = useRef<HTMLDivElement>(null);
  const { height } = useSize(frame, { width: 1000, height: 250 });
  const { width, points } = axis;
  const top = distances ? 24 : 8;
  const bottom = height - AXIS_HEIGHT;
  const right = width - pad.right;
  const max = Math.max(15, ...resources.flatMap((point) => RESOURCES.map((resource) => point[resource])));
  const y = (value: number) => bottom - (value / max) * (bottom - top);
  // a turn's jumps and titles lie at its own place on the axis, though they come after its start
  const edgeOf = (jump: number) => axis.edges[jump + 1];
  const happenedIn = (point: TurnResources) =>
    point.end
      ? []
      : [...jumps.filter((jump) => jump.turn === point.turn).map((jump) => momentLabel(jump, table)), ...titles.filter((change) => change.turn === point.turn).map(titleChangeLabel)];
  const last = resources[resources.length - 1];
  const ends = endLabels(RESOURCES.map((resource) => ({ resource, y: y(last[resource]) })), bottom);
  const at = hover === null ? null : points[Math.min(hover, points.length - 1)];
  const pointAt = (event: React.PointerEvent<SVGSVGElement>) => {
    const box = event.currentTarget.getBoundingClientRect();
    const x = ((event.clientX - box.left) / box.width) * width;
    setHover(points.reduce((nearest, point, index) => (Math.abs(point.x - x) < Math.abs(points[nearest].x - x) ? index : nearest), 0));
  };

  return (
    <figure className="resources-chart">
      <div className="chart-frame" ref={frame}>
        <svg
          viewBox={`0 0 ${width} ${height}`}
          role="img"
          aria-label="The resources over the turns, and the jumps"
          onPointerDown={pointAt}
          onPointerMove={pointAt}
          onPointerLeave={(event) => event.pointerType === 'mouse' && setHover(null)}
        >
          {[0, 5, 10, 15].map((tick) => (
            <g key={tick} className="grid">
              <line x1={pad.left} x2={right} y1={y(tick)} y2={y(tick)} />
              <text x={pad.left - 9} y={y(tick) + 4} textAnchor="end">
                {tick}
              </text>
            </g>
          ))}
          {turnLabels(axis, resources.length, right - pad.left).map(({ index, x }) => (
            <text key={index} className="axis" x={x} y={bottom + 18} textAnchor="middle">
              {resources[index].end ? 'End' : resources[index].turn}
            </text>
          ))}
          {jumps.slice(0, axis.edges.length - 2).map((jump, index) => (
            <g key={index} className="jump">
              <line x1={edgeOf(index)} x2={edgeOf(index)} y1={distances ? top - 4 : 0} y2={bottom} />
              {distances && (
                <text x={edgeOf(index)} y={top - 9} textAnchor="middle">
                  {jump.distance}
                </text>
              )}
            </g>
          ))}
          {RESOURCES.map((resource) => (
            <polyline key={resource} className={`line ${resource}`} points={points.map(({ index, x }) => `${x},${y(resources[index][resource])}`).join(' ')} />
          ))}
          {ends.map(({ resource, labelY }) => (
            <g key={resource}>
              <circle className={`marker ${resource}`} cx={right} cy={y(last[resource])} r={4} />
              <text className="end-label" x={right + 11} y={labelY + 4}>
                {RESOURCE_NAMES[resource]} {last[resource]}
              </text>
            </g>
          ))}
          {at && (
            <g className="crosshair">
              <line x1={at.x} x2={at.x} y1={top} y2={bottom} />
              {RESOURCES.map((resource) => (
                <circle key={resource} className={`marker ${resource}`} cx={at.x} cy={y(resources[at.index][resource])} r={4} />
              ))}
            </g>
          )}
        </svg>
        {at && (
          <div className={`chart-tooltip ${at.x < width / 2 ? 'right' : 'left'}`} style={{ left: `${(at.x / width) * 100}%` }} role="status">
            <strong>{resources[at.index].end ? 'At the end' : `Turn ${resources[at.index].turn}`}</strong>
            {RESOURCES.map((resource) => (
              <span key={resource} className="tooltip-row">
                <span className={`swatch ${resource}`} aria-hidden="true" />
                {RESOURCE_NAMES[resource]} <b>{resources[at.index][resource]}</b>
              </span>
            ))}
            {happenedIn(resources[at.index]).map((words, index) => (
              <span key={index} className="tooltip-event">
                {words}
              </span>
            ))}
          </div>
        )}
      </div>
      <figcaption>
        <span>Resources at the start of each turn</span>
        <span className="legend">
          {RESOURCES.map((resource) => (
            <span key={resource} className="legend-item">
              <span className={`swatch ${resource}`} aria-hidden="true" />
              {RESOURCE_NAMES[resource]}
            </span>
          ))}
        </span>
      </figcaption>
    </figure>
  );
}

// Every few turns, as many as the width takes, and always the end.
function turnLabels({ points }: Axis, turns: number, width: number): Axis['points'] {
  const every = Math.max(1, Math.ceil(turns / Math.min(MOST_LABELS, Math.max(1, Math.floor(width / AXIS_LABEL)))));
  const end = points[points.length - 1];
  const labels: Axis['points'] = [];
  for (const point of points) {
    const previous = labels.at(-1);
    if (point.index % every === 0 && end.x - point.x >= AXIS_LABEL * 0.7 && (!previous || (previous.index !== point.index && point.x - previous.x >= AXIS_LABEL / 2))) {
      labels.push(point);
    }
  }
  return [...labels, end];
}

function endLabels(ends: { resource: ResourceKey; y: number }[], bottom: number): { resource: ResourceKey; labelY: number }[] {
  const placed: { resource: ResourceKey; labelY: number }[] = [];
  for (const end of [...ends].sort((a, b) => a.y - b.y)) {
    const previous = placed[placed.length - 1];
    placed.push({ resource: end.resource, labelY: previous && end.y - previous.labelY < LABEL_GAP ? previous.labelY + LABEL_GAP : end.y });
  }
  let lowest = bottom;
  for (const label of placed.reverse()) {
    label.labelY = Math.min(label.labelY, lowest);
    lowest = label.labelY - LABEL_GAP;
  }
  return placed;
}
