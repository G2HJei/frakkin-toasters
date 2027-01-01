// Where an outcome (outcome.ts) is on the screen: the boxes of its pieces as the board draws them now, and a free place
// for the one that arrives. Null where the board doesn't show them: a phone on another panel, the Crossroads board in
// its place, a location of the ship board that is hidden.
import { layoutFor } from '../table/board/layout';
import { GALACTICA, shipSpot } from '../table/spotlight';
import type { Location } from '../wire/types';
import type { Target } from './answers';
import type { Outcome, Spot } from './outcome';
import type { Anchor } from './selection';

export interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface Drawing {
  outcome: Outcome;
  from: Box | null;
  to: Box;
  // the image of the piece that arrives; null for an attack
  ghost: string | null;
}

const SPACE = new Set(['galacticaSpace', 'cylonFleetSpace']);

function elementOf(spot: Spot): Element | null {
  switch (spot.type) {
    case 'ship':
      return document.querySelector(shipSpot(spot.id));
    case 'character':
      // on a location, or piloting a viper
      return document.querySelector(`.board-svg [data-character="${spot.character}"], .board-svg [data-motion="pilot:${spot.character}"]`);
    case 'location':
      return document.querySelector(`.board-svg [data-location="${spot.location}"]`);
    case 'pile':
      return document.querySelector(`.board-svg [data-pile-of="${spot.pile}"]`);
    case 'hull':
      return document.querySelector(spot.hull === 'galactica' ? GALACTICA : `.board-svg [data-piece="${spot.hull}"]`);
  }
}

function imageOf(element: Element | null): Element | null {
  return element?.matches('image') ? element : (element?.querySelector('image') ?? null);
}

function boxOf(element: Element | null): Box | null {
  const { x, y, width, height } = element?.getBoundingClientRect() ?? { x: 0, y: 0, width: 0, height: 0 };
  return width > 0 && height > 0 ? { x, y, width, height } : null;
}

export function boardBox(): Box | null {
  return boxOf(document.querySelector('.board-svg'));
}

/** Where a click is once the board it was on moved or changed its size. */
export function moved(click: Anchor, was: Box | null, now: Box | null): Anchor {
  return was && now ? { x: now.x + ((click.x - was.x) * now.width) / was.width, y: now.y + ((click.y - was.y) * now.height) / was.height } : click;
}

/** The place of a location on the screen: a space area's is where its ships lie, not its whole sector. */
function placeOf(name: string, objective: string | null): { box: Box; space: boolean } | null {
  const place = layoutFor(objective).locations[name as Location];
  const board = document.querySelector<SVGSVGElement>('.board-svg');
  const matrix = place && elementOf({ type: 'location', location: name }) ? board?.getScreenCTM?.() : null;
  if (!matrix || !boxOf(board)) {
    return null;
  }
  return {
    box: { x: matrix.a * place.x + matrix.e, y: matrix.d * place.y + matrix.f, width: matrix.a * place.width, height: matrix.d * place.height },
    space: SPACE.has(place.area),
  };
}

export function drawingOf(outcome: Outcome, objective: string | null, click: Anchor | null): Drawing | null {
  const source = outcome.from ? elementOf(outcome.from) : null;
  const image = imageOf(source);
  const whole = boxOf(image ?? source);
  // the space areas lie within the box of Galactica's image: its guns fire from inside it
  const from = whole && outcome.from?.type === 'hull' ? inner(whole) : whole;
  const place = outcome.to.type === 'location' ? placeOf(outcome.to.location, objective) : null;
  const target = elementOf(outcome.to);
  const at = place ? place.box : outcome.to.type === 'location' ? null : boxOf(imageOf(target) ?? target);
  if (!at) {
    return null;
  }
  if (outcome.act === 'attack') {
    return { outcome, from, to: place ? inner(at) : at, ghost: null };
  }
  const ghost = image?.getAttribute('href') ?? null;
  if (!from || !ghost) {
    return null;
  }
  if (!place) {
    return { outcome, from, to: centered(middleOf(at), from), ghost };
  }
  const pieces = [...(target?.querySelectorAll('.ship image, .character image, .ally-token image') ?? [])].flatMap((piece) => boxOf(piece) ?? []);
  const near = place.space && click ? click : { x: at.x + at.width / 2, y: at.y + at.height - from.height / 2 };
  return { outcome, from, to: freeSpot(at, pieces, from, near), ghost };
}

/** What the buttons of a click lie beside: its target where the board shows it, and the click itself. */
export function clickedBox(target: Target, click: Anchor | null, drawing: Drawing | null): Box | null {
  const arrives = drawing && target.type === 'location' && drawing.outcome.to.type === 'location' && drawing.outcome.to.location === target.location;
  const shown = arrives ? drawing.to : target.type === 'ship' ? boxOf(imageOf(elementOf({ type: 'ship', id: target.id }))) : null;
  return shown && click ? around(shown, { ...click, width: 0, height: 0 }) : (shown ?? (click ? { ...click, width: 0, height: 0 } : null));
}

const STEPS = 24;

/** The place for a piece of `size` in the area nearest to a point that covers no other piece; over them where none is left. */
export function freeSpot(area: Box, pieces: Box[], size: { width: number; height: number }, near: Anchor): Box {
  const room = { width: Math.max(area.width - size.width, 0), height: Math.max(area.height - size.height, 0) };
  const clamped = {
    x: Math.min(Math.max(near.x - size.width / 2, area.x), area.x + room.width),
    y: Math.min(Math.max(near.y - size.height / 2, area.y), area.y + room.height),
    width: size.width,
    height: size.height,
  };
  let best: { spot: Box; away: number } | null = null;
  const spots = [clamped];
  for (let column = 0; column <= STEPS; column++) {
    for (let row = 0; row <= STEPS; row++) {
      spots.push({ x: area.x + (room.width * column) / STEPS, y: area.y + (room.height * row) / STEPS, width: size.width, height: size.height });
    }
  }
  for (const spot of spots) {
    const away = Math.hypot(spot.x - clamped.x, spot.y - clamped.y);
    if ((!best || away < best.away) && !pieces.some((piece) => overlap(spot, piece))) {
      best = { spot, away };
    }
  }
  return best?.spot ?? clamped;
}

/** The line from one box to another, from edge to edge; null for boxes that touch, or nearly. */
export function lineBetween(from: Box, to: Box, gap: number): { start: Anchor; end: Anchor } | null {
  const [a, b] = [middleOf(from), middleOf(to)];
  const way = Math.hypot(b.x - a.x, b.y - a.y);
  if (way === 0) {
    return null;
  }
  const [ux, uy] = [(b.x - a.x) / way, (b.y - a.y) / way];
  const reach = (box: Box) => Math.min(ux === 0 ? Infinity : box.width / 2 / Math.abs(ux), uy === 0 ? Infinity : box.height / 2 / Math.abs(uy)) + gap;
  const [leaves, arrives] = [reach(from), way - reach(to)];
  return arrives - leaves < SHORTEST ? null : { start: { x: a.x + ux * leaves, y: a.y + uy * leaves }, end: { x: a.x + ux * arrives, y: a.y + uy * arrives } };
}

const SHORTEST = 8;

export function middleOf({ x, y, width, height }: Box): Anchor {
  return { x: x + width / 2, y: y + height / 2 };
}

function centered(middle: Anchor, { width, height }: { width: number; height: number }): Box {
  return { x: middle.x - width / 2, y: middle.y - height / 2, width, height };
}

function inner(box: Box): Box {
  const side = Math.min(box.width, box.height) / 2;
  return centered(middleOf(box), { width: side, height: side });
}

function overlap(one: Box, other: Box): boolean {
  return one.x < other.x + other.width && other.x < one.x + one.width && one.y < other.y + other.height && other.y < one.y + one.height;
}

function around(one: Box, other: Box): Box {
  const [x, y] = [Math.min(one.x, other.x), Math.min(one.y, other.y)];
  return { x, y, width: Math.max(one.x + one.width, other.x + other.width) - x, height: Math.max(one.y + one.height, other.y + other.height) - y };
}
