// The cards the last game message moved fly between their places (table/flights.ts says which): each leaves where it
// was, grows to full size on its way and stops there a moment beside the others of its move, to be read, then shrinks
// into where it went. The places are the elements marked data-flight: where a card was is measured as the message
// comes, before the table shows it, and where it went once the table shows it. A card that leaves a face-up hand takes
// off from its own tile, and one that comes into a face-up hand lands on its own tile, which shows once it lands.
import { useEffect, useLayoutEffect, useRef } from 'react';
import type { ArtRef } from '../art/images';
import type { GameProjection } from '../wire/types';
import { useGameStore } from '../live/gameStore';
import { reducedMotion } from './board/motion';
import { flightGroups, spotKey, type FlyingCard, type Spot } from './flights';
import { useTable } from './tableContext';

// a card's center and height on the screen
interface Point {
  x: number;
  y: number;
  height: number;
}

interface Places {
  spots: Map<string, Point>;
  // the cards of the face-up hands, by the hand's place and the card's image
  tiles: Map<string, Point[]>;
}

interface Leg {
  art: ArtRef;
  from: Point;
  to: Point;
  // the tile it lands on, hidden until it does, and its hand
  tile: Element | null;
  spot: string;
}

// a card on its way to a tile of a hand
interface Landing {
  spot: string;
  art: string;
  until: number;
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
const LANDING = 'landing';

export function CardFlights() {
  const layer = useRef<HTMLDivElement>(null);
  const before = useRef<Places | null>(null);
  // when the cards already flying have left their stop, so the next message's cards don't stop on them
  const free = useRef(0);
  const landings = useRef<Landing[]>([]);
  const version = useGameStore((state) => state.version);
  const table = useTable();
  // a game message is in the store before React shows it
  useEffect(
    () =>
      useGameStore.subscribe((state, previous) => {
        if (state.version !== previous.version) {
          before.current = measure();
        }
      }),
    [],
  );
  useLayoutEffect(() => {
    const root = layer.current;
    const was = before.current;
    before.current = null;
    const { previous, fresh } = useGameStore.getState();
    const now = performance.now();
    // the next message shows a hand anew (its new cards are no longer new): the cards still on their way to it stay
    // hidden until they land; a snapshot takes them back
    landings.current = previous ? landings.current.filter((landing) => landing.until > now) : [];
    hideLandings(landings.current, now);
    // a snapshot has nothing to fly from
    if (!root || !was || !previous || typeof root.animate !== 'function' || reducedMotion()) {
      return;
    }
    const game = table.game;
    const president = game?.players?.find((player) => !!player.character && player.character === game.titles?.president)?.number ?? null;
    const asked = [askedIn(previous), table.askedPlayer].filter((player): player is number => player !== null);
    const groups = flightGroups(fresh, { sandbox: table.sandbox, asked, president });
    if (groups.length === 0) {
      return;
    }
    // a long backlog starts at once rather than lag behind the table
    const wait = Math.min(Math.max(free.current - now, 0), 1500);
    free.current = now + fly(root, groups, was, wait, (landing) => landings.current.push({ ...landing, until: now + landing.until }));
  }, [version]); // eslint-disable-line react-hooks/exhaustive-deps -- once per game message
  return <div ref={layer} className="card-flights" aria-hidden="true" />;
}

// Flies the groups one after another, each leaving while the one before goes in; returns when the last leaves its stop.
function fly(root: HTMLElement, groups: FlyingCard[][], was: Places, wait: number, land: (landing: Landing) => void): number {
  // many moves in one message hold shorter
  const hold = groups.length > 2 ? Math.max(400, (HOLD * 2) / groups.length) : HOLD;
  const takenFrom = new Map<string, number>();
  const takenTo = new Set<Element>();
  let start = wait;
  for (const group of groups) {
    const legs = group.flatMap((card): Leg[] => {
      const art = card.face ?? card.back;
      const from = placeBefore(card.from, card.face, was, takenFrom);
      const to = placeAfter(card.to, card.face, takenTo);
      return art && from && to ? [{ art, from, to: to.point, tile: to.tile, spot: spotKey(card.to) }] : [];
    });
    if (legs.length === 0) {
      continue;
    }
    const row = rowOf(legs);
    legs.forEach((leg, index) => {
      const end = launch(root, leg, row, index, start + index * DEAL, hold);
      if (leg.tile) {
        land({ spot: leg.spot, art: leg.art.key, until: end });
      }
    });
    start += LEAVE + hold + DEAL * (legs.length - 1);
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
function launch(root: HTMLElement, leg: Leg, row: Row, index: number, delay: number, hold: number): number {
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
  const total = LEAVE + hold + ENTER;
  const animation = ghost.animate(
    [
      { transform: at(leg.from, leg.from.height / row.height), opacity: 1, easing: 'cubic-bezier(0.2, 0.7, 0.3, 1)' },
      { transform: at(stop, 1), opacity: 1, offset: LEAVE / total },
      { transform: at(stop, 1), opacity: 1, offset: (LEAVE + hold) / total, easing: 'cubic-bezier(0.6, 0, 0.8, 0.5)' },
      { transform: at(leg.to, leg.to.height / row.height), opacity: 1 },
    ],
    { duration: total, delay },
  );
  animation.finished.then(
    () => ghost.remove(),
    () => ghost.remove(),
  );
  if (leg.tile) {
    hide(leg.tile, delay + total);
  }
  return delay + total;
}

// The tiles of the cards still flying to a hand stay hidden until they land, the same ones while the hand keeps them.
function hideLandings(landings: Landing[], now: number) {
  const taken = new Set<Element>();
  for (const landing of landings) {
    const images = [...(find(landing.spot)?.querySelectorAll(`img[data-art="${landing.art}"]`) ?? [])].filter((image) => !taken.has(image));
    const tile = images.find(hidden) ?? images[0];
    if (tile) {
      taken.add(tile);
      if (!hidden(tile)) {
        hide(tile, landing.until - now);
      }
    }
  }
}

function hide(tile: Element, duration: number) {
  tile.animate([{ opacity: 0 }, { opacity: 0 }], { duration, id: LANDING });
}

function hidden(tile: Element): boolean {
  return tile.getAnimations().some((animation) => animation.id === LANDING && animation.playState === 'running');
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

// Where a card went: its own new tile in a face-up hand (marked drawn, PlayersPanel), else its place, else what
// stands for it.
function placeAfter(spot: Spot, face: ArtRef | null, taken: Set<Element>): { point: Point; tile: Element | null } | null {
  const key = spotKey(spot);
  const element = find(key);
  if (element && face) {
    const tile = [...element.querySelectorAll(`.drawn img[data-art="${face.key}"]`)].find((candidate) => !taken.has(candidate));
    const point = tile ? pointOf(tile) : null;
    if (tile && point) {
      taken.add(tile);
      return { point, tile };
    }
  }
  for (const candidate of [element, ...fallbacks(spot).map(find)]) {
    const point = candidate ? pointOf(candidate) : null;
    if (point) {
      return { point, tile: null };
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

function measure(): Places {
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
    if (key.endsWith('-SKILL')) {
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

function find(key: string): Element | null {
  return [...document.querySelectorAll(`[data-flight="${key}"]`)].find((element) => !element.closest(POPOVERS)) ?? null;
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

function askedIn(game: GameProjection): number | null {
  return game.input?.kind === 'Decide' || game.input?.kind === 'Choose' ? game.input.player : null;
}

function clamp(value: number, low: number, high: number): number {
  return low > high ? (low + high) / 2 : Math.min(Math.max(value, low), high);
}
