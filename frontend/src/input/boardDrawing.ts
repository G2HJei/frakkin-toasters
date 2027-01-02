// Where the effects of a move (outcome.ts) are on the screen: the boxes of their pieces as the table draws them now, and a
// free place for one that arrives. None where the table doesn't show them: a phone on another panel, the Crossroads
// board in the board's place, a location of the ship board that is hidden.
import { useEffect, useRef } from 'react';
import { titleIcon, type TitleName } from '../art/images';
import { BOARDING_TRACK, JUMP_TRACK, JUMP_WORD, layoutFor, SLOTS } from '../table/board/layout';
import { GALACTICA, shipSpot } from '../table/spotlight';
import type { Location } from '../wire/types';
import type { Target } from './answers';
import type { Effect, Outcome, Spot } from './outcome';
import type { Anchor } from './selection';

export interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface Drawing {
  effect: Effect;
  from: Box | null;
  to: Box;
  // the image of the piece that arrives, where one does
  ghost: string | null;
}

const SPACE = new Set(['galacticaSpace', 'cylonFleetSpace']);

function elementOf(spot: Spot): Element | null {
  switch (spot.type) {
    case 'ship':
      return document.querySelector(shipSpot(spot.id));
    case 'character':
      // on a location, piloting a viper, or off the board, where his mat shows him
      return (
        document.querySelector(`.board-svg [data-character="${spot.character}"], .board-svg [data-motion="pilot:${spot.character}"]`) ??
        inView(onMats(spot))
      );
    case 'location':
      return document.querySelector(`.board-svg [data-location="${spot.location}"]`);
    case 'pile':
      return document.querySelector(`.board-svg [data-pile-of="${spot.pile}"]`);
    case 'hull':
      return document.querySelector(spot.hull === 'galactica' ? GALACTICA : `.board-svg [data-piece="${spot.hull}"]`);
    case 'reserves':
      return document.querySelector('.board-svg [data-slot="reserves"]');
    case 'forces':
      return document.querySelector(`.board-svg [data-forces="${spot.location}"]`);
    case 'track':
      return document.querySelector(`.board-svg [data-track="${spot.track}"]`);
    case 'resource':
      return document.querySelector(`.board-svg [data-gauge="${spot.resource.toLowerCase()}"] .gauge-hit`);
    case 'title':
      return inView(onMats(spot));
    case 'mat':
      // with his mat scrolled away, where he stands on the board
      return (
        inView(onMats(spot)) ??
        (spot.character === null ? null : elementOf({ type: 'character', character: spot.character }))
      );
    case 'trauma':
      // he has no pile of them before his first
      return inView(onMats(spot)) ?? inView(onMats({ type: 'mat', playerNumber: spot.playerNumber, character: null }));
    case 'location-trauma':
      return document.querySelector(`.board-svg [data-motion^="trauma:${spot.location}:"]`);
    case 'ally':
      return document.querySelector(`.board-svg [data-ally="${spot.card}"]`);
  }
}

function onMats(spot: Spot): Element | null {
  switch (spot.type) {
    case 'character':
      return document.querySelector(`.players [data-motion="portrait:${spot.character}"]`);
    case 'title':
      return document.querySelector(`.players [data-title="${spot.title}"]`);
    case 'mat':
      return document.querySelector(`.players [data-player="${spot.playerNumber}"] .avatar-frame`);
    case 'trauma':
      return document.querySelector(`.players [data-flight="pile-${spot.playerNumber}-TRAUMA"]`);
    default:
      return null;
  }
}

/** Scrolls the mats, never the page, to whom an effect is about, where nothing in sight stands for him. */
export function scrollMatsTo(outcome: Outcome) {
  for (const { to } of outcome.effects) {
    const mat = elementOf(to) ? null : onMats(to.type === 'trauma' ? { type: 'mat', playerNumber: to.playerNumber, character: null } : to)?.closest('[data-player]');
    const column = mat?.closest('.table-side');
    if (mat && column) {
      const [at, over] = [mat.getBoundingClientRect(), column.getBoundingClientRect()];
      column.scrollTop += at.bottom > over.bottom ? at.bottom - over.bottom : Math.min(at.top - over.top, 0);
    }
  }
}

// the mats scroll, out of the window or under what lies over their ends
function inView(element: Element | null): Element | null {
  const box = boxOf(element);
  const over = boxOf(element?.closest('.players') ?? null);
  if (!box || !over) {
    return null;
  }
  const { x, y } = middleOf(box);
  return x > over.x && x < over.x + over.width && y > Math.max(over.y, 0) && y < Math.min(over.y + over.height, window.innerHeight) ? element : null;
}

function imageOf(element: Element | null): Element | null {
  return element?.matches('image, img') ? element : (element?.querySelector('image, img') ?? null);
}

export function boxOf(element: Element | null): Box | null {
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

export interface PickedSpot {
  element: Element;
  // where of its box, in fractions of it
  x: number;
  y: number;
}

const PICKED = '.board-svg .picked, .board-svg .picked-ring, .players .picked';
const IN_SPACE = '[data-location*="_SPACE_"]';

/** What a click picked, as the table shows it: a corner of it, or where the click was in a space area. */
export function pickedSpot(click: Anchor): PickedSpot | null {
  const shown = [...document.querySelectorAll(PICKED)]
    .map((element) => element.querySelector('.avatar-frame') ?? element)
    .flatMap((element) => {
      const box = boxOf(element);
      return box ? [{ element, box, away: distance(click, box), size: box.width * box.height }] : [];
    })
    .sort((a, b) => a.away - b.away || a.size - b.size);
  if (shown.length === 0) {
    return null;
  }
  const [{ element, box, away }] = shown;
  return element.matches(IN_SPACE) && away === 0 ? { element, x: (click.x - box.x) / box.width, y: (click.y - box.y) / box.height } : { element, x: 1, y: 1 };
}

/** Where the spot is on the screen now, null while it is out of sight. */
export function pointOf({ element, x, y }: PickedSpot): Anchor | null {
  const box = boxOf(element.closest('.players') ? inView(element) : element);
  return box && { x: box.x + x * box.width, y: box.y + y * box.height };
}

function distance({ x, y }: Anchor, box: Box): number {
  return Math.hypot(Math.max(box.x - x, 0, x - box.x - box.width), Math.max(box.y - y, 0, y - box.y - box.height));
}

/** Calls `measure` again whenever the components may have moved on the screen. */
export function useMeasured(measure: () => void) {
  const latest = useRef(measure);
  latest.current = measure;
  useEffect(() => {
    const again = () => latest.current();
    window.addEventListener('resize', again);
    // a scroll doesn't bubble: the board's own, on a phone that lies on its side
    window.addEventListener('scroll', again, true);
    // the phone's panels take turns, so another one hides the board
    const board = document.querySelector('.board-svg');
    const observer = board && typeof ResizeObserver !== 'undefined' ? new ResizeObserver(again) : null;
    observer?.observe(board!);
    return () => {
      observer?.disconnect();
      window.removeEventListener('resize', again);
      window.removeEventListener('scroll', again, true);
    };
  }, []);
}

const TRACK_SPACES: Record<'JumpPreparation' | 'BoardingParty', Record<string, Anchor>> = {
  JumpPreparation: { ...JUMP_TRACK, JUMP: { x: JUMP_WORD.x + JUMP_WORD.width / 2, y: JUMP_TRACK.START.y } },
  BoardingParty: BOARDING_TRACK,
};
const TRACK_SPACE = 88;

interface Place extends Box {
  // it takes a piece anywhere on it, beside the ones there: a space area and the Reserves
  space: boolean;
}

/** The place the board has for what arrives at a spot, by its layout: a space area's is where its ships lie. */
function placeOf(spot: Spot, objective: string | null): Place | null {
  const board = document.querySelector<SVGSVGElement>('.board-svg');
  const matrix = elementOf(spot) && boxOf(board) ? board?.getScreenCTM?.() : null;
  if (!matrix) {
    return null;
  }
  const onScreen = (box: Box, space = false): Place => ({
    x: matrix.a * box.x + matrix.e,
    y: matrix.d * box.y + matrix.f,
    width: matrix.a * box.width,
    height: matrix.d * box.height,
    space,
  });
  switch (spot.type) {
    case 'location': {
      const place = layoutFor(objective).locations[spot.location as Location];
      return place ? onScreen(place, SPACE.has(place.area)) : null;
    }
    case 'reserves':
      return onScreen(SLOTS.shipReserves);
    case 'track': {
      const at = TRACK_SPACES[spot.track][spot.position];
      return at ? onScreen(centered(at, { width: TRACK_SPACE, height: TRACK_SPACE })) : null;
    }
    default:
      return null;
  }
}

const PLACES: ReadonlySet<Spot['type']> = new Set(['location', 'reserves', 'track']);

/** The effects the screen shows now, each with room beside what the ones before it bring. `whole`: nothing is left to tell. */
export function drawingsOf(outcome: Outcome, objective: string | null, click: Anchor | null): { drawings: Drawing[]; whole: boolean } {
  const drawings: Drawing[] = [];
  for (const effect of outcome.effects) {
    const drawing = drawingOf(effect, objective, click, drawings.flatMap(({ ghost, to }) => (ghost ? [to] : [])));
    if (drawing) {
      drawings.push(drawing);
    }
  }
  return { drawings, whole: outcome.whole && drawings.length === outcome.effects.length };
}

function drawingOf(effect: Effect, objective: string | null, click: Anchor | null, arrived: Box[]): Drawing | null {
  const source = effect.from ? elementOf(effect.from) : null;
  // an open mat shows the title's card, which is no piece to move
  const icon = effect.from?.type === 'title' ? titleIcon(effect.from.title as TitleName) : undefined;
  const image = icon ? null : imageOf(source);
  const track = effect.from?.type === 'track' ? placeOf(effect.from, objective) : null;
  const whole = track ? boxOnly(track) : boxOf(image ?? source);
  // the space areas lie within the box of Galactica's image: its guns fire from inside it
  const from = whole && effect.from?.type === 'hull' ? inner(whole) : whole;
  const place = placeOf(effect.to, objective);
  const target = elementOf(effect.to);
  const at = place ? boxOnly(place) : PLACES.has(effect.to.type) ? null : boxOf(imageOf(target) ?? target);
  if (!at) {
    return null;
  }
  if (effect.act === 'attack') {
    return { effect, from, to: place || effect.to.type === 'hull' ? inner(at) : at, ghost: null };
  }
  if (!effect.image && (!effect.from || (effect.from.type === 'title' && !from))) {
    return { effect, from: null, to: at, ghost: null };
  }
  const ghost = effect.image ?? icon ?? image?.getAttribute('href') ?? image?.getAttribute('src') ?? null;
  const size = effect.image || icon ? tokenSize(at) : from;
  if (!size || (!ghost && !track)) {
    return null;
  }
  if (!place || effect.to.type === 'track') {
    return { effect, from, to: track ? at : beside(centered(middleOf(at), size), arrived), ghost };
  }
  const pieces = [...(target?.querySelectorAll('.ship image, .character image, .ally-token image, .deck-slot image') ?? [])].flatMap((piece) => boxOf(piece) ?? []);
  const near = place.space && click ? click : { x: at.x + at.width / 2, y: at.y + at.height - size.height / 2 };
  return { effect, from, to: freeSpot(at, [...pieces, ...arrived], size, near), ghost };
}

const TOKEN_SIZE = 0.6;
const LEAST_TOKEN = 26;

function tokenSize({ width, height }: Box): { width: number; height: number } {
  const side = Math.max(Math.min(width, height) * TOKEN_SIZE, LEAST_TOKEN);
  return { width: side, height: side };
}

// of several that come to one mat each shows
function beside(box: Box, arrived: Box[]): Box {
  const there = arrived.filter((other) => overlap(box, other)).length;
  return { ...box, x: box.x + there * box.width * TOKEN_SIZE };
}

/** What the buttons of a click lie beside: its target where the board shows it, and the click itself. */
export function clickedBox(target: Target, click: Anchor | null, drawings: Drawing[]): Box | null {
  const arrives = drawings.find(({ effect: { to } }) => target.type === 'location' && to.type === 'location' && to.location === target.location);
  const shown = arrives ? arrives.to : target.type === 'ship' ? boxOf(imageOf(elementOf({ type: 'ship', id: target.id }))) : null;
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

const boxOnly = ({ x, y, width, height }: Box): Box => ({ x, y, width, height });

function centered(middle: Anchor, { width, height }: { width: number; height: number }): Box {
  return { x: middle.x - width / 2, y: middle.y - height / 2, width, height };
}

function inner(box: Box): Box {
  const side = Math.min(box.width, box.height) / 2;
  return centered(middleOf(box), { width: side, height: side });
}

export function overlap(one: Box, other: Box): boolean {
  return one.x < other.x + other.width && other.x < one.x + one.width && one.y < other.y + other.height && other.y < one.y + one.height;
}

function around(one: Box, other: Box): Box {
  const [x, y] = [Math.min(one.x, other.x), Math.min(one.y, other.y)];
  return { x, y, width: Math.max(one.x + one.width, other.x + other.width) - x, height: Math.max(one.y + one.height, other.y + other.height) - y };
}
