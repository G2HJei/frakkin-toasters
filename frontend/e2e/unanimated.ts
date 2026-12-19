import type { Page } from '@playwright/test';

// What changed on the table since the last call without an animation, each kind of change with an example. The table
// animates what carries a data-motion key (src/table/motion.ts), so a change goes unseen by it where a text, a picture
// or a place on the board comes or goes outside any mark, where a mark shows something else under the same key, or where
// a color changes without a transition. The first call only looks.
export function unanimated(page: Page): Promise<Record<string, string>> {
  return page.evaluate(look);
}

interface Seen {
  // what lies outside any mark, with how many alike there are and where one is
  loose: Map<string, { count: number; kind: string }>;
  marks: Map<string, string>;
  colors: Map<Element, { keys: string; values: string[] }>;
}

function look(): Record<string, string> {
  // the answers' lights and hints, what the room draws, the tooltips and what only takes the pointer
  const NOT_THE_GAME =
    '.hover-pop, .reveal-pop, .tab, .user, .presence, .presence-chip, .notes-open, .target-ring, .picked-ring, .act, .space-sector, .hotspot, [hidden], desc, title, defs';
  const STATES = ['target', 'picked', 'unpick', 'lit', 'acting', 'just-damaged', 'damaged', 'destroyed'];
  const ANSWERS = '.target, .picked, .unpick, .playable, .lit';
  const PLACE = ['x', 'y', 'width', 'height', 'points', 'd', 'cx', 'cy', 'r', 'transform'];
  const COLORS = ['color', 'background-color', 'border-top-color', 'fill', 'stroke', 'opacity'];

  const store = window as unknown as { seenTable?: Seen };
  const before = store.seenTable;
  const now: Seen = { loose: new Map(), marks: new Map(), colors: new Map() };
  // alike marks of a scope by their order, as alike cards of a hand
  const names = new Map<Element, string>();
  const alike = new Map<string, number>();
  document.querySelectorAll('[data-motion-in] [data-motion]').forEach((element) => {
    const name = element.getAttribute('data-motion')!;
    const key = `${element.closest('[data-motion-in]')!.getAttribute('data-motion-in')}/${name}`;
    alike.set(key, (alike.get(key) ?? 0) + 1);
    names.set(element, name && alike.get(key)! > 1 ? `${name}#${alike.get(key)}` : name);
  });
  const marksOf = (element: Element) => {
    const marks: string[] = [];
    for (let at: Element | null = element; at; at = at.hasAttribute('data-motion-in') ? null : at.parentElement) {
      const name = names.get(at);
      if (name !== undefined) {
        marks.push(name);
      }
    }
    return marks;
  };
  const nameOf = (element: Element): string => {
    const parts: string[] = [];
    for (let at: Element | null = element; at && parts.length < 3; at = at.hasAttribute('data-motion-in') ? null : at.parentElement) {
      parts.unshift([at.tagName.toLowerCase(), ...[...at.classList].filter((name) => !STATES.includes(name))].join('.'));
    }
    return parts.join(' > ');
  };
  const colored: { element: Element; keys: string; style: CSSStyleDeclaration; values: string[] }[] = [];

  document.querySelectorAll('[data-motion-in], [data-motion-in] *').forEach((element) => {
    if (element.closest(NOT_THE_GAME)) {
      return;
    }
    const scope = element.closest('[data-motion-in]')!.getAttribute('data-motion-in');
    const marks = marksOf(element);
    if (marks.includes('')) {
      return;
    }
    const words = [...element.childNodes].filter((node) => node.nodeType === Node.TEXT_NODE).map((node) => node.textContent!.trim()).join(' ').trim();
    const picture = element.getAttribute('src') ?? element.getAttribute('href') ?? '';
    const what = [words, picture].filter((part) => part).join(' ');
    if (marks.length > 0) {
      const key = `${scope}/${marks.join(' in ')}`;
      now.marks.set(key, `${now.marks.get(key) ?? ''}${what && `[${what}]`}`);
    } else {
      const place = element instanceof SVGElement && element.childElementCount === 0 ? PLACE.map((name) => element.getAttribute(name) ?? '').join(' ').trim() : '';
      if (what || place) {
        const one = `${scope} ${element.tagName} ${what} ${place}`;
        now.loose.set(one, { count: (now.loose.get(one)?.count ?? 0) + 1, kind: nameOf(element) });
      }
    }
    if (!element.closest(ANSWERS)) {
      const style = getComputedStyle(element);
      const values = COLORS.map((name) => style.getPropertyValue(name));
      const keys = `${scope}/${marks.join('/')}`;
      now.colors.set(element, { keys, values });
      colored.push({ element, keys, style, values });
    }
  });

  const found: Record<string, string> = {};
  if (before) {
    for (const [one, { count, kind }] of now.loose) {
      if ((before.loose.get(one)?.count ?? 0) < count) {
        found[`came outside a mark: ${kind}`] = one;
      }
    }
    for (const [one, { count, kind }] of before.loose) {
      if ((now.loose.get(one)?.count ?? 0) < count) {
        found[`went outside a mark: ${kind}`] = one;
      }
    }
    for (const [key, what] of now.marks) {
      const was = before.marks.get(key);
      if (was !== undefined && was !== what) {
        found[`changed under the mark ${key.replace(/\d+/g, 'N')}`] = `${key}: ${was} to ${what}`;
      }
    }
    const moves = (style: CSSStyleDeclaration) => style.transitionDuration.split(',').some((time) => parseFloat(time) > 0);
    const soft = new Set<Element>();
    for (const { element, keys, style, values } of colored) {
      const was = before.colors.get(element);
      const changed = was && was.keys === keys ? COLORS.filter((_, index) => was.values[index] !== values[index]) : [];
      if (changed.length === 0) {
        continue;
      }
      // a color comes down from what it lies in, which comes first
      if (moves(style) || (element.parentElement && soft.has(element.parentElement))) {
        soft.add(element);
      } else {
        found[`changed its ${changed.join(', ')} at once: ${nameOf(element)}`] = keys;
      }
    }
  }
  store.seenTable = now;
  return found;
}
