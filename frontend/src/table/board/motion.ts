// The pieces on the board follow the game. A ship or a standee that changed its place glides there from where it was,
// growing or shrinking from its size there (FLIP: its last box is kept by its key, and the new one starts on it), between
// space areas, the reserves, the damaged vipers and the locations alike. A snapshot (no previous game) only notes the
// places.
import { useLayoutEffect, useRef, type RefObject } from 'react';
import { useGameStore } from '../../live/gameStore';

interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

const PIECES = '[data-ship], [data-character]';
// slow enough that a move across the board can be followed
export const GLIDE_DURATION = 1600;
const GLIDE: KeyframeAnimationOptions = { duration: GLIDE_DURATION, easing: 'ease-in-out' };

export function useBoardMotion(svg: RefObject<SVGSVGElement | null>, version: number) {
  const seen = useRef(new Map<string, Box>());
  useLayoutEffect(() => {
    const root = svg.current;
    if (!root) {
      return;
    }
    const animate = useGameStore.getState().previous !== null && typeof root.animate === 'function' && !reducedMotion();
    const now = new Map<string, Box>();
    root.querySelectorAll<SVGGraphicsElement>(PIECES).forEach((element) => {
      const key = keyOf(element);
      const box = key ? boxOf(element, key) : null;
      if (!key || !box) {
        return;
      }
      now.set(key, box);
      const before = seen.current.get(key);
      if (animate && before) {
        glide(element, before, box);
      }
    });
    seen.current = now;
  }, [svg, version]);
}

function keyOf(element: Element): string | null {
  const ship = element.getAttribute('data-ship');
  if (ship) {
    return `ship:${ship}`;
  }
  const character = element.getAttribute('data-character');
  return character ? `character:${character}` : null;
}

// The piece's own image, without the rings, hints, pilot and damage tokens that come and go with the answers and the
// fight. jsdom lays nothing out.
function boxOf(element: SVGGraphicsElement, key: string): Box | null {
  const image = element.querySelector<SVGGraphicsElement>(key.startsWith('ship:') ? 'image[data-art^="ShipType/"]' : 'image[data-art^="Character/"]');
  try {
    const { x, y, width, height } = (image ?? element).getBBox();
    return width > 0 && height > 0 ? { x, y, width, height } : null;
  } catch {
    return null;
  }
}

// From the box it had to the one it has: scaled and moved in the board's coordinates (the piece's transform origin is
// the board's corner).
function glide(element: SVGGraphicsElement, from: Box, to: Box) {
  const sx = from.width / to.width;
  const sy = from.height / to.height;
  if (Math.abs(from.x - to.x) < 0.5 && Math.abs(from.y - to.y) < 0.5 && Math.abs(sx - 1) < 0.01 && Math.abs(sy - 1) < 0.01) {
    return;
  }
  const dx = from.x - sx * to.x;
  const dy = from.y - sy * to.y;
  element.animate([{ transform: `translate(${dx}px, ${dy}px) scale(${sx}, ${sy})` }, { transform: 'translate(0px, 0px) scale(1, 1)' }], GLIDE);
}

export function reducedMotion(): boolean {
  return window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
}
