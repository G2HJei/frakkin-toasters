// The cards fly between their places (flights.ts says which, playback.ts when): each leaves where it was, grows to full
// size on its way and stops there a moment beside the others of its move, to be read, then shrinks into where it went.
// The places are the elements marked data-flight: where a card was is measured right before the table shows its line,
// and where it went once it does. A card that lies face up in its place takes off from its own tile, and one that comes
// to lie so lands on its own tile, which hides until it lands.
import type { ArtRef } from '../art/images';
import { spotKey, type FlyingCard, type Spot } from './flights';

// a card's center and height on the screen
interface Point {
  x: number;
  y: number;
  height: number;
}

export interface Places {
  spots: Map<string, Point>;
  // the cards that lie face up, by their place and the card's image
  tiles: Map<string, Tile[]>;
}

interface Tile {
  element: Element;
  point: Point;
}

// a card ready to fly
export interface Flight {
  art: ArtRef;
  from: Point;
  to: Point;
  // the tile it left, and the one it lands on, where it lies or lay face up
  left: Element | null;
  tile: Element | null;
}

const LEAVE = 450;
const HOLD = 900;
const ENTER = 450;
// between the cards of a move, as dealt
const DEAL = 90;
// a card's height to its width
const ASPECT = 1.45;
// the height of a card where a place shows none, as a mat's
const SMALL = 56;
const MARGIN = 12;
// how far the stop moves from halfway toward the middle of the window
const TO_MIDDLE = 0.4;
// the hover popovers show a mat again
const POPOVERS = '.hover-pop, .reveal-pop';

/** Where the cards are now: measured right before the table shows their line. */
export function measure(): Places {
  const spots = new Map<string, Point>();
  const tiles = new Map<string, Tile[]>();
  document.querySelectorAll('[data-flight]').forEach((element) => {
    const key = element.getAttribute('data-flight');
    if (!key || spots.has(key) || element.closest(POPOVERS)) {
      return;
    }
    const point = pointOf(element);
    if (point) {
      spots.set(key, point);
    }
    element.querySelectorAll('[data-art]').forEach((image) => {
      const at = pointOf(image);
      const tile = `${key}|${image.getAttribute('data-art')}`;
      if (at) {
        tiles.set(tile, [...(tiles.get(tile) ?? []), { element: image, point: at }]);
      }
    });
  });
  return { spots, tiles };
}

/**
 * The cards of a line, ready to fly as the table shows it: from where each was to where it is. One without a place to
 * leave from or to go to doesn't fly.
 * @param fresh the marks new on the table (motion.ts): a card lands on a new tile, not on one alike that lay there
 */
export function prepare(cards: FlyingCard[], was: Places, fresh: Set<Element>): Map<FlyingCard, Flight> {
  const flights = new Map<FlyingCard, Flight>();
  const taken = new Set<Element>();
  for (const card of cards) {
    const art = card.face ?? card.back;
    const left = card.face ? (was.tiles.get(`${spotKey(card.from)}|${card.face.key}`)?.find((one) => !taken.has(one.element)) ?? null) : null;
    const from = left?.point ?? placeBefore(card.from, was);
    const tile = card.face ? (tilesOf(spotKey(card.to), card.face.key, fresh).find((one) => !taken.has(one)) ?? null) : null;
    const to = (tile && pointOf(tile)) ?? placeAfter(card.to);
    if (!art || !from || !to) {
      continue;
    }
    [left?.element, tile].forEach((one) => one && taken.add(one));
    flights.set(card, { art, from, to, left: left?.element ?? null, tile });
  }
  return flights;
}

/**
 * Flies the groups of a line one after another, each once the one before has landed; returns how long until the last
 * lands.
 */
export function fly(root: HTMLElement, groups: Flight[][]): number {
  let start = 0;
  for (const legs of groups) {
    const row = rowOf(legs);
    let end = start;
    legs.forEach((leg, index) => {
      const lands = launch(root, leg, row, index, start + index * DEAL);
      end = Math.max(end, lands);
      leg.tile?.animate([{ opacity: 0 }, { opacity: 0 }], { duration: lands });
    });
    start = end;
  }
  return start;
}

interface Row {
  x: number;
  y: number;
  width: number;
  height: number;
  gap: number;
  span: number;
}

// The stop: the cards side by side at full size, halfway between where they come from and where they go, drawn
// toward the middle of the window, where they are easier to read and cover less of the places at the edges.
function rowOf(legs: Flight[]): Row {
  const count = legs.length;
  let height = Math.min(300, window.innerHeight * 0.42);
  let gap = 14;
  const fits = (window.innerWidth - 2 * MARGIN) / (count * (height / ASPECT) + (count - 1) * gap);
  if (fits < 1) {
    height *= fits;
    gap *= fits;
  }
  const width = height / ASPECT;
  const span = count * width + (count - 1) * gap;
  const mean = (pick: (leg: Flight) => number) => legs.reduce((sum, leg) => sum + pick(leg), 0) / count;
  const toMiddle = (half: number, middle: number) => half + (middle - half) * TO_MIDDLE;
  const x = toMiddle((mean((leg) => leg.from.x) + mean((leg) => leg.to.x)) / 2, window.innerWidth / 2);
  const y = toMiddle((mean((leg) => leg.from.y) + mean((leg) => leg.to.y)) / 2, window.innerHeight / 2);
  return {
    x: clamp(x, MARGIN + span / 2, window.innerWidth - MARGIN - span / 2),
    y: clamp(y, MARGIN + height / 2, window.innerHeight - MARGIN - height / 2),
    width,
    height,
    gap,
    span,
  };
}

// Flies a card; returns when it lands.
function launch(root: HTMLElement, leg: Flight, row: Row, index: number, delay: number): number {
  const ghost = document.createElement('div');
  ghost.className = 'flight-card';
  ghost.style.width = `${row.width}px`;
  ghost.style.height = `${row.height}px`;
  const image = document.createElement('img');
  image.src = leg.art.url;
  image.alt = '';
  image.draggable = false;
  ghost.append(image);
  root.append(ghost);
  const stop = { x: row.x - row.span / 2 + row.width / 2 + index * (row.width + row.gap), y: row.y };
  const at = (point: { x: number; y: number }, scale: number) => `translate(${point.x - row.width / 2}px, ${point.y - row.height / 2}px) scale(${scale})`;
  const total = LEAVE + HOLD + ENTER;
  const animation = ghost.animate(
    [
      { transform: at(leg.from, leg.from.height / row.height), opacity: 1, easing: 'cubic-bezier(0.2, 0.7, 0.3, 1)' },
      { transform: at(stop, 1), opacity: 1, offset: LEAVE / total },
      { transform: at(stop, 1), opacity: 1, offset: (LEAVE + HOLD) / total, easing: 'cubic-bezier(0.6, 0, 0.8, 0.5)' },
      { transform: at(leg.to, leg.to.height / row.height), opacity: 1 },
    ],
    { duration: total, delay },
  );
  animation.finished.then(
    () => ghost.remove(),
    () => ghost.remove(),
  );
  return delay + total;
}

// Where a card was if it didn't lie face up: its place, else what stands for it.
function placeBefore(spot: Spot, was: Places): Point | null {
  return [spotKey(spot), ...fallbacks(spot)].map((key) => was.spots.get(key)).find((point) => point) ?? null;
}

function placeAfter(spot: Spot): Point | null {
  for (const candidate of [find(spotKey(spot)), ...fallbacks(spot).map(find)]) {
    const point = candidate ? pointOf(candidate) : null;
    if (point) {
      return point;
    }
  }
  return null;
}

// a face-down discard pile lies in its deck; a pile a player has no card in shows on his mat
function fallbacks(spot: Spot): string[] {
  switch (spot.at) {
    case 'discard':
      return [`draw-${spot.deck}`];
    case 'pile':
      return [`mat-${spot.player}`];
    default:
      return [];
  }
}

function find(key: string): Element | null {
  return [...document.querySelectorAll(`[data-flight="${key}"]`)].find((element) => !element.closest(POPOVERS)) ?? null;
}

// the new tiles of a card's image in a place
function tilesOf(spot: string, art: string, fresh: Set<Element>): Element[] {
  return [...(find(spot)?.querySelectorAll(`[data-art="${art}"]`) ?? [])].filter((image) => {
    const mark = image.closest('[data-motion]');
    return mark !== null && fresh.has(mark);
  });
}

// A place's middle, with the height of its card: a board pile's slot or image (not its count), the first card of a
// panel's place, or an image itself. One that isn't shown (a closed panel) has none. An image still loading has its
// height but no width yet: a card's.
function pointOf(element: Element): Point | null {
  const box = element.getBoundingClientRect();
  if (box.width === 0 && box.height === 0) {
    return null;
  }
  if (element instanceof SVGElement) {
    const card = element.querySelector('rect.hotspot, image')?.getBoundingClientRect() ?? box;
    return { x: card.x + card.width / 2, y: card.y + card.height / 2, height: card.height };
  }
  const width = box.width || box.height / ASPECT;
  const card = element.matches('img') ? box : element.querySelector('.art')?.getBoundingClientRect();
  return { x: box.x + width / 2, y: box.y + box.height / 2, height: card && card.height > 0 ? card.height : SMALL };
}

function clamp(value: number, low: number, high: number): number {
  return low > high ? (low + high) / 2 : Math.min(Math.max(value, low), high);
}
