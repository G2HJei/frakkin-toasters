// What the game draws on the table carries a data-motion key that says what it is and what it shows ("ship:12",
// "damaged:ARMORY", "strength:9"), inside a data-motion-in scope. The marks are noted right before the table shows a
// line and compared once it does. An empty data-motion is for what has an animation of its own.

interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

interface Mark {
  element: Element;
  copy: Element | null;
  inside: Element[];
  box: Box | null;
  onBoard: boolean;
  outer: string | null;
  home: string | null;
}

export interface Marks {
  byKey: Map<string, Mark>;
  piles: Map<string, Box>;
  holders?: Map<string, { holds: string; size: number }>;
}

export interface Difference {
  before: Marks;
  after: Marks;
  fresh: Set<Element>;
}

export interface Told {
  destroyed: Set<number>;
  order: string[];
  flown: Element[];
  landing: Element[];
  landed: number;
}

const SCOPE = '[data-motion-in]';
const MARKED = '[data-motion]:not([data-motion=""])';
const POPOVERS = '.hover-pop, .reveal-pop';

export const GLIDE_DURATION = 1600;
const FADE = 400;
const BURST = 700;
const STAGGER = 100;
const LONGEST_STAGGER = 1200;

export function reducedMotion(): boolean {
  return window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
}

export function playingNow(): Animation[] {
  const running = typeof document.getAnimations === 'function' ? document.getAnimations() : [];
  return running.filter((animation) => !(animation instanceof CSSTransition) && animation.effect?.getTiming().iterations !== Infinity);
}

export function settle() {
  playingNow().forEach((animation) => animation.finish());
}

/** Those about to change need `copies`, for what will be gone. */
export function marksNow(copies: boolean): Marks {
  const byKey = new Map<string, Mark>();
  const keys = new Map<Element, string>();
  document.querySelectorAll(`${SCOPE} ${MARKED}`).forEach((element) => {
    const scope = element.closest(SCOPE);
    if (!scope || element.closest(POPOVERS)) {
      return;
    }
    const name = `${scope.getAttribute('data-motion-in')}/${element.getAttribute('data-motion')}`;
    let key = name;
    for (let again = 2; byKey.has(key); again++) {
      key = `${name}#${again}`;
    }
    const inside: Element[] = [];
    let outer: string | null = null;
    for (let at = element.parentElement; at; at = at === scope ? null : at.parentElement) {
      inside.push(at);
      outer ??= keys.get(at) ?? null;
    }
    keys.set(element, key);
    const onBoard = element instanceof SVGElement;
    byKey.set(key, {
      element,
      copy: copies ? (element.cloneNode(true) as Element) : null,
      inside,
      box: onBoard ? boardBox(element) : screenBox(element),
      onBoard,
      outer,
      home: element.getAttribute('data-home'),
    });
  });
  const piles = new Map<string, Box>();
  const holders = new Map<string, { holds: string; size: number }>();
  document.querySelectorAll('[data-pile-of]').forEach((pile) => {
    const name = pile.getAttribute('data-pile-of') ?? '';
    const box = pile.querySelector('image') && boardBox(pile);
    if (box) {
      piles.set(name, box);
    }
    const holds = pile.getAttribute('data-pile-holds');
    if (holds) {
      holders.set(name, { holds, size: Number(pile.getAttribute('data-pile-size') ?? 0) });
    }
  });
  return { byKey, piles, holders };
}

function holderOf(kind: string, before: Marks, after: Marks, grew: boolean): Box | undefined {
  for (const [name, now] of after.holders ?? []) {
    const was = before.holders?.get(name);
    if (now.holds === kind && was && now.size !== was.size && now.size > was.size === grew) {
      return grew ? (after.piles.get(name) ?? before.piles.get(name)) : (before.piles.get(name) ?? after.piles.get(name));
    }
  }
  return undefined;
}

export function compare(before: Marks): Difference {
  const after = marksNow(false);
  return { before, after, fresh: new Set([...after.byKey].filter(([key]) => !before.byKey.has(key)).map(([, mark]) => mark.element)) };
}

/** Animates what changed; returns how long until the pieces and the cards have arrived. */
export function animateChanges({ before, after }: Difference, { destroyed, order, flown, landing, landed }: Told): number {
  let arrives = landed;
  const places = new Map(order.map((name, index) => [`board/${name}`, index]));
  const step = Math.min(STAGGER, LONGEST_STAGGER / Math.max(places.size - 1, 1));
  const inTurn = (key: string, duration: number, easing: string): KeyframeAnimationOptions => {
    const delay = (places.get(key) ?? 0) * step;
    arrives = Math.max(arrives, delay + duration);
    return { duration, delay, easing, fill: 'both' };
  };
  const fades: (() => void)[] = [];
  for (const [key, mark] of after.byKey) {
    const was = before.byKey.get(key);
    if (was) {
      if (mark.onBoard && !mark.outer && was.box && mark.box && !same(was.box, mark.box)) {
        mark.element.animate([{ transform: between(mark.box, was.box) }, { transform: STILL }], { ...inTurn(key, GLIDE_DURATION, GLIDE), fill: 'backwards' });
      }
      continue;
    }
    if (!mark.box || (mark.outer && !before.byKey.has(mark.outer))) {
      continue;
    }
    const home = mark.home ? (holderOf(mark.home, before, after, false) ?? before.piles.get(mark.home) ?? after.piles.get(mark.home)) : undefined;
    if (home) {
      mark.element.animate([{ transform: between(mark.box, home) }, { transform: STILL }], { ...inTurn(key, GLIDE_DURATION, GLIDE), fill: 'backwards' });
    } else {
      const landsOn = landing.some((tile) => mark.element.contains(tile));
      fades.push(() => mark.element.animate([{ opacity: 0, offset: 0 }], { duration: FADE, delay: landsOn ? 0 : arrives, easing: 'ease-out', fill: 'backwards' }));
    }
  }
  for (const { key, mark, copy, box } of leave(before, after, flown)) {
    const home = mark.home ? (holderOf(mark.home, before, after, true) ?? after.piles.get(mark.home) ?? before.piles.get(mark.home)) : undefined;
    const ship = Number(/ship:(\d+)$/.exec(key)?.[1] ?? NaN);
    const gone = (leaving: Animation) => {
      const remove = () => copy.remove();
      leaving.finished.then(remove, remove);
    };
    if (destroyed.has(ship)) {
      gone(copy.animate(
        [
          { transform: STILL, opacity: 1, filter: 'brightness(1)' },
          { opacity: 1, filter: 'brightness(3)', offset: 0.35 },
          { transform: between(box, grown(box, 1.6)), opacity: 0, filter: 'brightness(3)' },
        ],
        inTurn(key, BURST, 'ease-out'),
      ));
    } else if (home) {
      gone(copy.animate([{ transform: STILL }, { transform: between(box, home) }], inTurn(key, GLIDE_DURATION, GLIDE)));
    } else {
      const covered = !mark.onBoard && isCovered(key, box, before, after);
      fades.push(() => gone(copy.animate([{ opacity: 1 }, { opacity: 0 }], { duration: FADE, delay: covered ? 0 : arrives, easing: 'ease-in', fill: 'both' })));
    }
  }
  fades.forEach((fade) => fade());
  return arrives;
}

function isCovered(gone: string, box: Box, before: Marks, after: Marks): boolean {
  const scope = gone.slice(0, gone.indexOf('/') + 1);
  return [...after.byKey].some(([key, mark]) => {
    const was = before.byKey.get(key)?.box;
    return key.startsWith(scope) && was && mark.box && !same(was, mark.box) && overlap(box, mark.box);
  });
}

interface Leaving {
  key: string;
  mark: Mark;
  copy: Element;
  box: Box;
}

function leave(before: Marks, after: Marks, flown: Element[]): Leaving[] {
  const leaving: Leaving[] = [];
  for (const [key, mark] of before.byKey) {
    const { copy, box, onBoard, inside } = mark;
    if (after.byKey.has(key) || !copy || !box || (mark.outer && !after.byKey.has(mark.outer))) {
      continue;
    }
    const parent = inside.find((one) => one.isConnected && !(onBoard && one.closest(MARKED)));
    if (!parent) {
      continue;
    }
    flown.filter((image) => mark.element.contains(image)).forEach((image) => hideIn(copy, image));
    strip(copy);
    copy.classList.add('leaving');
    parent.append(copy);
    leaving.push({ key, mark, copy, box });
  }
  placeOnScreen(leaving.filter(({ mark }) => !mark.onBoard));
  return leaving;
}

function placeOnScreen(leaving: Leaving[]) {
  const styled = leaving.flatMap(({ copy, box }) => (copy instanceof HTMLElement ? [{ copy, box }] : []));
  styled.forEach(({ copy, box }) => {
    Object.assign(copy.style, {
      position: 'absolute',
      boxSizing: 'border-box',
      margin: '0',
      left: '0px',
      top: '0px',
      width: `${box.width}px`,
      height: `${box.height}px`,
    });
  });
  const corners = styled.map(({ copy }) => copy.getBoundingClientRect());
  styled.forEach(({ copy, box }, index) => {
    copy.style.left = `${box.x - corners[index].x}px`;
    copy.style.top = `${box.y - corners[index].y}px`;
  });
}

// A copy is only a picture: nothing finds it, reads it or clicks it.
function strip(copy: Element) {
  copy.setAttribute('aria-hidden', 'true');
  for (const element of [copy, ...copy.querySelectorAll('*')]) {
    [...element.attributes]
      .map(({ name }) => name)
      .filter((name) => name === 'id' || name === 'role' || name === 'tabindex' || name.startsWith('data-') || (name.startsWith('aria-') && name !== 'aria-hidden'))
      .forEach((name) => element.removeAttribute(name));
  }
}

function hideIn(copy: Element, image: Element) {
  const alike = [copy, ...copy.querySelectorAll('[data-art]')].find(
    (one) => one.getAttribute('data-art') === image.getAttribute('data-art') && (one as HTMLElement).style.visibility !== 'hidden',
  );
  if (alike) {
    (alike as HTMLElement).style.visibility = 'hidden';
  }
}

const GLIDE = 'ease-in-out';
const STILL = 'translate(0px, 0px) scale(1, 1)';

function between(box: Box, shown: Box): string {
  const sx = shown.width / box.width;
  const sy = shown.height / box.height;
  return `translate(${shown.x - sx * box.x}px, ${shown.y - sy * box.y}px) scale(${sx}, ${sy})`;
}

function grown({ x, y, width, height }: Box, by: number): Box {
  return { x: x - (width * (by - 1)) / 2, y: y - (height * (by - 1)) / 2, width: width * by, height: height * by };
}

function same(one: Box, other: Box): boolean {
  return (['x', 'y', 'width', 'height'] as const).every((side) => Math.abs(one[side] - other[side]) < 0.5);
}

function overlap(one: Box, other: Box): boolean {
  return one.x < other.x + other.width && other.x < one.x + one.width && one.y < other.y + other.height && other.y < one.y + one.height;
}

function boardBox(element: Element): Box | null {
  try {
    const { x, y, width, height } = ((element.querySelector('image') ?? element) as SVGGraphicsElement).getBBox();
    return width > 0 && height > 0 ? { x, y, width, height } : null;
  } catch {
    return null;
  }
}

function screenBox(element: Element): Box | null {
  const { x, y, width, height } = element.getBoundingClientRect();
  return width > 0 && height > 0 ? { x, y, width, height } : null;
}
