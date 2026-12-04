// The cards fly between their places (flights.ts says which, playback.ts when): each leaves where it was, grows to full
// size on its way and stops there a moment beside the others of its move, to be read, then shrinks into where it went.
// The places are the elements marked data-flight: where a card was is measured as its message comes, before the table
// shows it, and where it went as it flies. A card that leaves a face-up hand or the turn's Crisis Cards takes off from
// its own tile, and one that comes into them lands on its own tile, which the table shows from the message on but hides
// until it lands.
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
  // the cards of the face-up hands and the turn's Crisis Cards, by their place and the card's image
  tiles: Map<string, Point[]>;
}

// a card on its way to its tile in a face-up hand or the turn's Crisis Cards
export interface Landing {
  spot: string;
  art: string;
  tile: Element | null;
  // when it lands: unknown while its line waits
  until: number;
}

// a card of a message, ready to fly when its line comes
export interface Flight {
  card: FlyingCard;
  art: ArtRef;
  from: Point;
  landing: Landing | null;
}

interface Leg {
  art: ArtRef;
  from: Point;
  to: Point;
  landing: Landing | null;
}

interface Timing {
  leave: number;
  hold: number;
  enter: number;
  // between the cards of a move, as dealt
  deal: number;
}

const LEAVE = 450;
const HOLD = 900;
const ENTER = 450;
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
const CRISIS = 'crisis';
const LANDING = 'landing';
// longer than any line waits
const WAITING = 10 * 60_000;

/** Where the cards are now: measured as a message comes, before the table shows it. */
export function measure(): Places {
  const spots = new Map<string, Point>();
  const tiles = new Map<string, Point[]>();
  document.querySelectorAll('[data-flight]').forEach((element) => {
    const key = element.getAttribute('data-flight');
    if (!key || spots.has(key) || element.closest(POPOVERS)) {
      return;
    }
    const point = pointOf(element);
    if (point) {
      spots.set(key, point);
    }
    if (key.endsWith('-SKILL') || key === CRISIS) {
      element.querySelectorAll('img[data-art]').forEach((image) => {
        const at = pointOf(image);
        const tile = `${key}|${image.getAttribute('data-art')}`;
        if (at) {
          tiles.set(tile, [...(tiles.get(tile) ?? []), at]);
        }
      });
    }
  });
  return { spots, tiles };
}

/**
 * The cards of a message, ready to fly once the table shows it: where each was, and the new tile it lands on in a
 * face-up hand or the turn's Crisis Cards, hidden from now on. A card with no place to leave from doesn't fly.
 */
export function prepare(cards: FlyingCard[], was: Places, landings: Landing[]): Map<FlyingCard, Flight> {
  const flights = new Map<FlyingCard, Flight>();
  const takenFrom = new Map<string, number>();
  const taken = new Set(landings.flatMap((landing) => (landing.tile ? [landing.tile] : [])));
  for (const card of cards) {
    const art = card.face ?? card.back;
    const from = placeBefore(card.from, card.face, was, takenFrom);
    if (!art || !from) {
      continue;
    }
    const spot = spotKey(card.to);
    const tile = card.face ? (tilesOf(spot, card.face.key, true).find((one) => !taken.has(one)) ?? null) : null;
    let landing: Landing | null = null;
    if (card.face && tile) {
      taken.add(tile);
      landing = { spot, art: card.face.key, tile, until: Infinity };
      landings.push(landing);
      hide(tile, WAITING);
    }
    flights.set(card, { card, art, from, landing });
  }
  return flights;
}

/**
 * Flies the groups of a line one after another, each once the one before has landed, in `pace` of their time; returns
 * how long until the last lands.
 */
export function fly(root: HTMLElement, groups: Flight[][], pace: number): number {
  const now = performance.now();
  const timing: Timing = { leave: LEAVE * pace, hold: HOLD * pace, enter: ENTER * pace, deal: DEAL * pace };
  let start = 0;
  for (const group of groups) {
    const legs = group.flatMap((flight): Leg[] => {
      const to = placeAfter(flight);
      return to ? [{ art: flight.art, from: flight.from, to, landing: flight.landing }] : [];
    });
    if (legs.length === 0) {
      continue;
    }
    const row = rowOf(legs);
    let end = start;
    legs.forEach((leg, index) => {
      const lands = launch(root, leg, row, index, start + index * timing.deal, timing);
      end = Math.max(end, lands);
      if (leg.landing) {
        leg.landing.until = now + lands;
        if (leg.landing.tile) {
          hide(leg.landing.tile, lands);
        }
      }
    });
    start = end;
  }
  return start;
}

/**
 * Once the table shows a message: the tiles of the cards still on their way to a hand stay hidden, also where the hand
 * shows them anew (its new cards are no longer new then). Returns the landings still to come.
 */
export function keepLandings(landings: Landing[], now: number): Landing[] {
  const ahead = landings.filter((landing) => landing.until > now);
  const taken = new Set(ahead.flatMap((landing) => (landing.tile?.isConnected ? [landing.tile] : [])));
  for (const landing of ahead) {
    if (landing.tile?.isConnected) {
      continue;
    }
    const tile = tilesOf(landing.spot, landing.art, false).find((one) => !taken.has(one)) ?? null;
    landing.tile = tile;
    if (tile) {
      taken.add(tile);
      hide(tile, landing.until - now);
    }
  }
  return ahead;
}

/** Shows the tiles of the cards that won't land: a snapshot shows the table as it is. */
export function dropLandings(landings: Landing[]) {
  landings.forEach((landing) => landing.tile && show(landing.tile));
}

function hide(tile: Element, duration: number) {
  show(tile);
  tile.animate([{ opacity: 0 }, { opacity: 0 }], { duration: Math.min(duration, WAITING), id: LANDING });
}

function show(tile: Element) {
  tile
    .getAnimations()
    .filter((animation) => animation.id === LANDING)
    .forEach((animation) => animation.cancel());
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
function rowOf(legs: Leg[]): Row {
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
  const mean = (pick: (leg: Leg) => number) => legs.reduce((sum, leg) => sum + pick(leg), 0) / count;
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
function launch(root: HTMLElement, leg: Leg, row: Row, index: number, delay: number, timing: Timing): number {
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
  const total = timing.leave + timing.hold + timing.enter;
  const animation = ghost.animate(
    [
      { transform: at(leg.from, leg.from.height / row.height), opacity: 1, easing: 'cubic-bezier(0.2, 0.7, 0.3, 1)' },
      { transform: at(stop, 1), opacity: 1, offset: timing.leave / total },
      { transform: at(stop, 1), opacity: 1, offset: (timing.leave + timing.hold) / total, easing: 'cubic-bezier(0.6, 0, 0.8, 0.5)' },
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

// Where a card was: its own tile in a face-up hand, else its place, else its player's mat.
function placeBefore(spot: Spot, face: ArtRef | null, was: Places, taken: Map<string, number>): Point | null {
  const key = spotKey(spot);
  if (face) {
    const tile = `${key}|${face.key}`;
    const used = taken.get(tile) ?? 0;
    const point = was.tiles.get(tile)?.[used];
    if (point) {
      taken.set(tile, used + 1);
      return point;
    }
  }
  return was.spots.get(key) ?? fallbacks(spot).map((other) => was.spots.get(other)).find((point) => point) ?? null;
}

// Where a card goes, as it flies: its tile in a face-up hand, else its place, else what stands for it.
function placeAfter(flight: Flight): Point | null {
  const tile = flight.landing?.tile;
  const own = tile?.isConnected ? pointOf(tile) : null;
  if (own) {
    return own;
  }
  for (const candidate of [find(spotKey(flight.card.to)), ...fallbacks(flight.card.to).map(find)]) {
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

// The tiles of a card's image in a place, the one it lands on first: in a hand one of the cards it just drew, if
// `drawn`; among the turn's Crisis Cards the last, as a card played comes after the turn's others.
function tilesOf(spot: string, art: string, drawn: boolean): Element[] {
  if (spot === CRISIS) {
    return [...(find(spot)?.querySelectorAll(`img[data-art="${art}"]`) ?? [])].reverse();
  }
  return [...(find(spot)?.querySelectorAll(`${drawn ? '.drawn ' : ''}img[data-art="${art}"]`) ?? [])];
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
