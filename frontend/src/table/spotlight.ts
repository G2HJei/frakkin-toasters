// What a line of the log is about glows on the table while the line shows, in the light the line has in the log: the
// pieces, places and players its facts and its event name. An attack draws a tracer from the attacker to its target.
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
const TRACER = 900;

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
export function attackOf(line: LogLine): { from: string; to: string } | null {
  const attack = detailsOf(line);
  switch (attack?.kind) {
    case 'AttackViperEvent':
      return { from: shipSpot(attack.raiderId), to: shipSpot(attack.humanFighterId) };
    case 'AttackGalacticaEvent':
      return { from: shipSpot(attack.cylonShipId), to: GALACTICA };
    case 'AttackCylonShipEvent':
      return { from: attack.humanFighterId === null ? GALACTICA : shipSpot(attack.humanFighterId), to: shipSpot(attack.cylonShipId) };
    case 'LaunchNukeEvent':
      return { from: GALACTICA, to: `.board-svg [data-location="${attack.area}"]` };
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

/** Draws the attack from the middle of the one to the middle of the other. */
export function trace({ from, to }: { from: string; to: string }) {
  const [start, end] = [from, to].map((one) => middleOf(document.querySelector(one)));
  if (!start || !end) {
    return;
  }
  const line = document.createElementNS('http://www.w3.org/2000/svg', 'line');
  line.setAttribute('class', 'tracer');
  Object.entries({ x1: start.x, y1: start.y, x2: end.x, y2: end.y, pathLength: 1 }).forEach(([name, value]) => line.setAttribute(name, String(value)));
  document.querySelector('.board-svg')?.append(line);
  // a dash a quarter of the way long, from before the start to past the end (styles.css: .tracer)
  const flight = line.animate([{ strokeDashoffset: 0.25 }, { strokeDashoffset: -1 }], { duration: TRACER, easing: 'ease-in' });
  const remove = () => line.remove();
  flight.finished.then(remove, remove);
}

function middleOf(element: Element | null): { x: number; y: number } | null {
  const image = element?.querySelector('image') ?? element;
  if (!(image instanceof SVGGraphicsElement)) {
    return null;
  }
  const { x, y, width, height } = image.getBBox();
  return { x: x + width / 2, y: y + height / 2 };
}
