// The location a click on the board sends a character to, shown as hovering it does, beside what asks about the move:
// its card, and the allies and trauma tokens there. The click closes the hover's own popover, and on a touch screen the
// tap is both, so this is where a player reads what he moves to.
import { useEffect, useLayoutEffect, useRef, type RefObject } from 'react';
import { PreviewBox, usePreview } from '../art/Art';
import { constantLabel } from '../labels/describe';
import { locationPreview } from '../table/board/LocationPreview';
import { useTable, type TableContext } from '../table/tableContext';
import type { Move, Target } from './answers';
import { boxOf, middleOf, overlap, useMeasured, type Box } from './boardDrawing';
import { outcomeOf } from './outcome';

/** The location clicked, where every move left sends a character there. */
export function destinationOf(target: Target | null, moves: Move[], table: TableContext): string | null {
  if (target?.type !== 'location' || moves.length === 0) {
    return null;
  }
  const { location } = target;
  const goesThere = (move: Move) =>
    outcomeOf(move, table)?.effects.some(({ act, from, to }) => act === 'move' && from?.type === 'character' && to.type === 'location' && to.location === location) ?? false;
  return moves.every(goesThere) ? location : null;
}

export function Destination({ target, moves, beside }: { target: Target | null; moves: Move[]; beside: RefObject<HTMLElement | null> }) {
  const table = useTable();
  const location = destinationOf(target, moves, table);
  const preview = location && table.game ? locationPreview(table.game, location) : null;
  return location && preview && <Shown key={location} location={location} art={preview.art} extra={preview.extra} beside={beside} />;
}

type ShownProps = NonNullable<ReturnType<typeof locationPreview>> & { location: string; beside: RefObject<HTMLElement | null> };

function Shown({ location, art, extra, beside }: ShownProps) {
  const ref = useRef<HTMLDivElement>(null);
  const place = () => {
    if (ref.current) {
      placeClear(ref.current, boxOf(document.querySelector(`.board-svg [data-location="${location}"] .location-hotspot`)), boxOf(beside.current));
    }
  };
  useMeasured(place);
  useLayoutEffect(() => {
    const asks = beside.current;
    // what asks is placed after this, and again as it grows or the board moves
    const moved = new MutationObserver(place);
    const grown = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(place);
    if (asks) {
      moved.observe(asks, { attributes: true, attributeFilter: ['style'] });
      grown?.observe(asks);
    }
    grown?.observe(ref.current!);
    place();
    return () => {
      moved.disconnect();
      grown?.disconnect();
    };
    // it is made anew for another location
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
  useEffect(() => {
    usePreview.getState().pin(art.key);
    return () => usePreview.getState().unpin(art.key);
  }, [art.key]);
  return (
    <div ref={ref} className="destination" role="group" aria-label={constantLabel('Location', location)}>
      <PreviewBox art={art} extra={extra} />
    </div>
  );
}

function placeClear(element: HTMLElement, location: Box | null, asks: Box | null) {
  const room = { width: window.innerWidth, height: window.innerHeight };
  const [beside, stacked] = [false, true].map((stack) => {
    element.classList.toggle('stacked', stack);
    return clearPlace({ width: element.offsetWidth, height: element.offsetHeight }, room, location, asks);
  });
  const { x, y, scale } = stacked.scale > beside.scale ? stacked : beside;
  element.classList.toggle('stacked', stacked.scale > beside.scale);
  element.style.left = `${x}px`;
  element.style.top = `${y}px`;
  element.style.scale = `${scale}`;
}

const GAP = 10;
const MARGIN = 8;
// smaller than this its cards can't be read
const LEAST_SCALE = 0.6;

interface Size {
  width: number;
  height: number;
}

interface Spot {
  x: number;
  y: number;
  scale: number;
}

/** Never over what asks about the move, whose buttons it would hide; over the location only where it can't be read beside it. */
export function clearPlace(size: Size, window: Size, location: Box | null, asks: Box | null): Spot {
  const apart = largestPlace(size, window, location ?? asks, [asks, location]);
  const over = apart.scale < LEAST_SCALE ? largestPlace(size, window, location ?? asks, [asks]) : apart;
  return over.scale > apart.scale ? over : apart;
}

function largestPlace(size: Size, window: Size, near: Box | null, clear: (Box | null)[]): Spot {
  const whole = { x: MARGIN, y: MARGIN, width: window.width - 2 * MARGIN, height: window.height - 2 * MARGIN };
  const rooms = clear.reduce((left, box) => (box ? left.flatMap((room) => around(room, box)) : left), [whole]);
  const at = middleOf(near ?? whole);
  const places = (rooms.length > 0 ? rooms : [whole]).map((room) => {
    const scale = Math.min(1, room.width / size.width, room.height / size.height);
    const [width, height] = [size.width * scale, size.height * scale];
    const x = Math.max(room.x, Math.min(at.x - width / 2, room.x + room.width - width));
    const y = Math.max(room.y, Math.min(at.y - height / 2, room.y + room.height - height));
    return { x, y, scale, away: Math.hypot(x + width / 2 - at.x, y + height / 2 - at.y) };
  });
  const [{ x, y, scale }] = places.sort((one, other) => other.scale - one.scale || one.away - other.away);
  return { x, y, scale };
}

// the rooms a box leaves of a room, which overlap
function around(room: Box, box: Box): Box[] {
  const taken = { x: box.x - GAP, y: box.y - GAP, width: box.width + 2 * GAP, height: box.height + 2 * GAP };
  if (!overlap(room, taken)) {
    return [room];
  }
  const [right, bottom] = [room.x + room.width, room.y + room.height];
  return [
    { ...room, x: taken.x + taken.width, width: right - taken.x - taken.width },
    { ...room, width: taken.x - room.x },
    { ...room, y: taken.y + taken.height, height: bottom - taken.y - taken.height },
    { ...room, height: taken.y - room.y },
  ].filter(({ width, height }) => width > 0 && height > 0);
}
