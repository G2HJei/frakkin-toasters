// What a line of the log is about glows on the table while the line shows, in the light the line has in the log: the
// pieces, places and players its facts and its event name. An attack fires a burst of tracer rounds from the attacker
// at its target.
import type { LogLine } from './log/story';

// the marks (motion.ts) and places by the fields that name them, of any fact and event
const PIECE = /^(ship|civilianShip|cylonShip|viper|unmannedViper|raider|basestar|humanFighter|centurion)Ids?$/i;
const PLACE = /^(location|destination|area|spaceLocation)$/;
const PLAYER = /^(player|targetPlayer|otherPlayer)(Number)?$/;
const TRACK = /^BoardFact\.(Pursuit|JumpPreparation|BoardingParty)/;

const GALACTICA = '.board-svg [data-piece="galactica"]';

// the id of every animation here, by which the next line ends them
const SPOT = 'spot';
const FADE = 250;

const SVG = 'http://www.w3.org/2000/svg';
// in board pixels and ms: three rounds a beat apart, an even speed; a nuke is one big round, slower
const BURST = { rounds: 3, gap: 110, speed: 1.7, length: 34, width: 6, flash: 22, sparks: 4, reach: 18, jolt: 3 };
const NUKE = { rounds: 1, gap: 0, speed: 1.2, length: 70, width: 12, flash: 44, sparks: 10, reach: 44, jolt: 0 };
type Gun = typeof BURST;
// so a near target still sees a round fly and a far one is hit while the line shows
const FLIGHT_MIN = 160;
const FLIGHT_MAX = 420;
const FLASH_TIME = 110;
const SPARK_TIME = 260;
const JOLT_TIME = 240;
// a round leaves this far out of the attacker's middle and hits this far short of the target's, as parts of the way to
// the edge of each one's box, so it flies from hull to hull; a nuke goes off in the middle of its area
const MUZZLE = 0.5;
const HULL = 0.35;
// a star of fire with its long spike forward: angle and reach of each spike, as parts of the flash's size
const FLASH_SPIKES = [
  [-180, 0.18],
  [-90, 0.32],
  [-38, 0.5],
  [0, 1],
  [38, 0.5],
  [90, 0.32],
];
const FLASH_WAIST = 0.1;

type Point = { x: number; y: number };
type Attack = { from: string; to: string; nuke?: boolean };

/** What the line is about, as selectors. */
export function spotsOf(line: LogLine): string[] {
  const spots = new Set<string>();
  for (const told of [detailsOf(line), ...line.told.map((fact) => (fact.kind === 'Shown' ? fact.fact : fact))]) {
    for (const [field, value] of Object.entries(told ?? {})) {
      for (const one of Array.isArray(value) ? value : [value]) {
        const spot = one === null ? null : spotOf(field, one);
        if (spot) {
          spots.add(spot);
        }
      }
    }
    const track = TRACK.exec(told?.kind ?? '')?.[1];
    if (track) {
      spots.add(`.board-svg [data-track="${track}"]`);
    }
  }
  return [...spots];
}

function spotOf(field: string, value: unknown): string | null {
  if (PIECE.test(field)) {
    return shipSpot(value as number);
  }
  if (PLACE.test(field)) {
    return `.board-svg [data-location="${value}"] .frame`;
  }
  if (PLAYER.test(field)) {
    return `.mat[data-player="${value}"] .avatar-frame`;
  }
  switch (field) {
    case 'character':
      return `.board-svg [data-motion="character:${value}"]`;
    case 'resource':
      return `.board-svg [data-gauge="${String(value).toLowerCase()}"]`;
    default:
      return null;
  }
}

/** Who attacks whom, on the line that tells the attack: the die and the hit have lines of their own. */
export function attackOf(line: LogLine): Attack | null {
  const attack = detailsOf(line);
  switch (attack?.kind) {
    case 'AttackViperEvent':
      return { from: shipSpot(attack.raiderId), to: shipSpot(attack.humanFighterId) };
    case 'AttackGalacticaEvent':
      return { from: shipSpot(attack.cylonShipId), to: GALACTICA };
    case 'AttackCylonShipEvent':
      return { from: attack.humanFighterId === null ? GALACTICA : shipSpot(attack.humanFighterId), to: shipSpot(attack.cylonShipId) };
    case 'LaunchNukeEvent':
      return { from: GALACTICA, to: `.board-svg [data-location="${attack.area}"]`, nuke: true };
    default:
      return null;
  }
}

function shipSpot(id: number): string {
  return `.board-svg [data-motion="ship:${id}"]`;
}

function detailsOf({ entry }: LogLine) {
  return entry.kind === 'ScopeLog' ? entry.details : null;
}

/** Lights the line and what it is about for as long as it shows, instead of the line before it. */
export function spotlight(line: LogLine | null, duration: number) {
  endSpotlight();
  if (!line) {
    return;
  }
  const still = { duration, easing: 'linear', id: SPOT };
  const on = Math.min(FADE / duration, 0.5);
  const dark = 'drop-shadow(0 0 0 rgba(143, 208, 255, 0))';
  const lit = 'drop-shadow(0 0 7px rgba(143, 208, 255, 0.95)) drop-shadow(0 0 2px rgba(143, 208, 255, 0.9))';
  const twice = `${dark} ${dark}`;
  for (const element of spotsOf(line).flatMap((spot) => [...document.querySelectorAll(spot)])) {
    // on top of the filter it has, as the acting player's glow
    element.animate([{ filter: twice }, { filter: lit, offset: on }, { filter: lit, offset: 1 - on }, { filter: twice }], { ...still, composite: 'add' });
  }
  const [off, light] = ['rgba(143, 208, 255, 0)', 'rgba(143, 208, 255, 0.14)'];
  document
    .querySelector(`.log [data-line="${CSS.escape(line.key)}"]`)
    ?.animate([{ backgroundColor: light }, { backgroundColor: light, offset: 1 - on }, { backgroundColor: off }], still);
}

export function endSpotlight() {
  const running = typeof document.getAnimations === 'function' ? document.getAnimations() : [];
  running.filter((animation) => animation.id === SPOT).forEach((animation) => animation.cancel());
}

/**
 * Fires the attack from the attacker's hull at the target's: each round with a flash at the muzzle, flying at an even
 * speed, and sparks thrown back where it hits, which jolt a ship (styles.css: .shot, its paint in BoardSvg's ShotDefs).
 */
export function trace({ from, to, nuke = false }: Attack) {
  const board = document.querySelector('.board-svg');
  const target = document.querySelector(to);
  const [start, end] = [document.querySelector(from), target].map(boxOf);
  if (!board || !start || !end) {
    return;
  }
  const way = Math.hypot(end.middle.x - start.middle.x, end.middle.y - start.middle.y);
  if (way === 0) {
    return;
  }
  const gun = nuke ? NUKE : BURST;
  const [ux, uy] = [(end.middle.x - start.middle.x) / way, (end.middle.y - start.middle.y) / way];
  const muzzle = along(start.middle, ux, uy, MUZZLE * start.reach(ux, uy));
  const hit = along(end.middle, ux, uy, nuke ? 0 : -HULL * end.reach(ux, uy));
  const angle = (Math.atan2(uy, ux) * 180) / Math.PI;
  const flight = Math.min(Math.max(Math.hypot(hit.x - muzzle.x, hit.y - muzzle.y) / gun.speed, FLIGHT_MIN), FLIGHT_MAX);
  const shot = svg('g', { class: 'shot' }, board);
  const animations: Animation[] = [];
  for (let round = 0; round < gun.rounds; round++) {
    const fired = round * gun.gap;
    animations.push(flash(shot, muzzle, angle, gun.flash, fired), slug(shot, muzzle, hit, angle, gun, fired, flight));
    animations.push(...sparks(shot, hit, angle, gun, fired + flight));
    if (gun.jolt > 0 && target?.getAttribute('data-motion')?.startsWith('ship:')) {
      jolt(target, ux * gun.jolt, uy * gun.jolt, fired + flight);
    }
  }
  const remove = () => shot.remove();
  Promise.all(animations.map((animation) => animation.finished)).then(remove, remove);
}

function boxOf(element: Element | null) {
  const image = element?.querySelector('image') ?? element;
  if (!(image instanceof SVGGraphicsElement)) {
    return null;
  }
  const { x, y, width, height } = image.getBBox();
  // the way from the middle to the box's edge, going the given way
  const reach = (ux: number, uy: number) => Math.min(ux === 0 ? Infinity : width / 2 / Math.abs(ux), uy === 0 ? Infinity : height / 2 / Math.abs(uy));
  return { middle: { x: x + width / 2, y: y + height / 2 }, reach };
}

const along = ({ x, y }: Point, ux: number, uy: number, distance: number): Point => ({ x: x + ux * distance, y: y + uy * distance });

function svg(tag: string, attributes: Record<string, string | number>, parent: Element): SVGElement {
  const element = document.createElementNS(SVG, tag);
  Object.entries(attributes).forEach(([name, value]) => element.setAttribute(name, String(value)));
  parent.append(element);
  return element;
}

// a slug with a hot head and a tail that fades, hidden until it is fired
function slug(shot: Element, from: Point, to: Point, angle: number, gun: Gun, delay: number, flight: number): Animation {
  const { length, width } = gun;
  const round = svg('polygon', { class: 'round', points: `0,${-width / 2} ${width * 0.7},0 0,${width / 2} ${-length},0`, fill: 'url(#shot-round)', opacity: 0 }, shot);
  return round.animate(
    [
      { transform: `translate(${from.x}px, ${from.y}px) rotate(${angle}deg)`, opacity: 1 },
      { transform: `translate(${to.x}px, ${to.y}px) rotate(${angle}deg)`, opacity: 1 },
    ],
    { duration: flight, delay, easing: 'linear' },
  );
}

function flash(shot: Element, at: Point, angle: number, size: number, delay: number): Animation {
  const place = svg('g', { transform: `translate(${at.x} ${at.y}) rotate(${angle})` }, shot);
  const fire = svg('g', { opacity: 0 }, place);
  svg('circle', { r: size * 0.55, fill: 'url(#shot-flash)' }, fire);
  const points = FLASH_SPIKES.flatMap(([spike, reach], index) => {
    const next = index + 1 < FLASH_SPIKES.length ? FLASH_SPIKES[index + 1][0] : FLASH_SPIKES[0][0] + 360;
    return [polar(spike, size * reach), polar((spike + next) / 2, size * FLASH_WAIST)];
  });
  svg('polygon', { class: 'flash', points: points.join(' ') }, fire);
  return fire.animate(
    [
      { transform: 'scale(0.3)', opacity: 1 },
      { transform: 'scale(1)', opacity: 1, offset: 0.3 },
      { transform: 'scale(1.1)', opacity: 0 },
    ],
    { duration: FLASH_TIME, delay, easing: 'ease-out' },
  );
}

function polar(degrees: number, distance: number): string {
  const radians = (degrees * Math.PI) / 180;
  return `${Math.cos(radians) * distance},${Math.sin(radians) * distance}`;
}

// a flash where the round hits, and sparks thrown back toward the gun
function sparks(shot: Element, at: Point, angle: number, gun: Gun, delay: number): Animation[] {
  const place = svg('g', { transform: `translate(${at.x} ${at.y})` }, shot);
  const glow = svg('circle', { r: gun.reach / 2, fill: 'url(#shot-flash)', opacity: 0 }, place);
  const animations = [glow.animate([{ transform: 'scale(0.2)', opacity: 1 }, { transform: 'scale(1)', opacity: 0 }], { duration: SPARK_TIME * 0.65, delay, easing: 'ease-out' })];
  for (let index = 0; index < gun.sparks; index++) {
    const turn = svg('g', { transform: `rotate(${angle + 180 + (Math.random() - 0.5) * 150})` }, place);
    const spark = svg('line', { class: 'spark', x2: 5 + Math.random() * 4, opacity: 0 }, turn);
    const far = gun.reach * (0.6 + Math.random() * 0.7);
    animations.push(
      spark.animate([{ transform: 'translate(0px, 0px)', opacity: 1 }, { transform: `translate(${far}px, 0px)`, opacity: 0 }], {
        duration: SPARK_TIME * (0.9 + Math.random() * 0.3),
        delay,
        easing: 'cubic-bezier(0.2, 0.7, 0.4, 1)',
      }),
    );
  }
  return animations;
}

// the ship knocked along the line of fire and back; `translate` adds to the transform the ship has and its glide's
function jolt(ship: Element, dx: number, dy: number, delay: number) {
  ship.animate(
    [
      { translate: '0px 0px' },
      { translate: `${dx}px ${dy}px`, offset: 0.25 },
      { translate: `${-dx * 0.35}px ${-dy * 0.35}px`, offset: 0.6 },
      { translate: '0px 0px' },
    ],
    { duration: JOLT_TIME, delay, easing: 'ease-out' },
  );
}
