// Which mat is open: one at a time, as the column has room for one. The one under the mouse, else the one a click or a
// tap keeps open, else the player's own, which starts open. An open one is as high as what it holds, so the mats under
// it move as another opens: the one that opens under the mouse reaches down to it (`reach`) until the mouse is on what
// it holds, or the mouse would be on another one, which would open next.
import { useCallback, useEffect, useRef, useState, type RefObject } from 'react';
import { isTap } from '../../art/closeOnClick';
import { useSelection } from '../../input/selection';
import { reducedMotion } from '../motion';
import { useNotes } from '../notes/Notes';

export const UNFOLDS = 180;
// so that a mouse that only crosses the mats opens none
const OPENS_AFTER = 90;
const SHUTS_AFTER = 220;
// how soon after the mouse opened it a click on its "Close" is still one on the icons that were there
const MEANS_STRIP = 500;
// what a mat or its cards opened beside them: the mouse goes there without leaving the mat
// how far beyond the mouse a mat reaches
const MARGIN = 16;
const BESIDE = '.reveal-pop, .answer-pop, .destination, .reset-picks';

export interface OpenMat {
  open: number | null;
  /** How high the open part of the one under the mouse is at least. */
  reach: number;
  /** Whether it stays open without the mouse. */
  keeps(playerNumber: number): boolean;
  keep(playerNumber: number): void;
  close(playerNumber: number): void;
}

/** `home` is whose mat is open while no other is: nobody's for an observer. */
export function useOpenMat(panel: RefObject<HTMLElement | null>, home: number | null): OpenMat {
  const [hovered, setHovered] = useState<number | null>(null);
  const [kept, setKept] = useState<number | null>(null);
  // his own one closed, until he opens it again
  const [shut, setShut] = useState<number | null>(null);
  // closed under the mouse, which has to leave it before it opens it again
  const left = useRef<number | null>(null);
  const opened = useRef(-Infinity);
  const [reach, setReach] = useState(0);

  useEffect(() => {
    let shown: number | null = null;
    let wanted: number | null = null;
    let mouse = 0;
    let timer: ReturnType<typeof setTimeout> | undefined;
    const want = (mat: number | null) => {
      if (mat === wanted) {
        return;
      }
      wanted = mat;
      clearTimeout(timer);
      timer = setTimeout(
        () => {
          // closed since the mouse came to it
          const now = mat === left.current ? null : mat;
          if (now !== null && now !== shown) {
            opened.current = performance.now();
            setReach(reachOf(panel.current, now, mouse));
          }
          shown = now;
          setHovered(now);
        },
        mat === null ? SHUTS_AFTER : OPENS_AFTER,
      );
    };
    const move = (event: PointerEvent) => {
      // what a question is about keeps its place, and so do the notes he writes
      if (isTap(event) || !(event.target instanceof Element) || useSelection.getState().asking || useNotes.getState().open) {
        return;
      }
      mouse = event.clientY;
      const at = event.target.closest('[data-player]');
      const mat = at && panel.current?.contains(at) ? Number(at.getAttribute('data-player')) : null;
      // the column itself is its scroll bar
      if (mat === null && (event.target.closest(BESIDE) || event.target === panel.current?.parentElement)) {
        want(shown);
        return;
      }
      const settled = performance.now() - opened.current > UNFOLDS;
      if (mat !== null && mat === shown && settled && mouse + MARGIN < bottomOf(at!)) {
        setReach(0);
      }
      if (mat !== left.current) {
        left.current = null;
      } else if (mat !== null) {
        shown = null;
        want(null);
        return;
      }
      want(mat);
    };
    const gone = () => want(null);
    document.addEventListener('pointermove', move);
    document.documentElement.addEventListener('pointerleave', gone);
    return () => {
      clearTimeout(timer);
      document.removeEventListener('pointermove', move);
      document.documentElement.removeEventListener('pointerleave', gone);
    };
  }, [panel]);

  const keeps = (mat: number) => kept === mat || (kept === null && mat === home && shut !== home);
  const keep = useCallback(
    (mat: number) => {
      left.current = null;
      setHovered((current) => (current === mat ? current : null));
      setKept(mat === home ? null : mat);
      if (mat === home) {
        setShut(null);
      }
    },
    [home],
  );
  const close = (mat: number) => {
    if (hovered === mat && !keeps(mat) && performance.now() - opened.current < MEANS_STRIP) {
      keep(mat);
      return;
    }
    left.current = mat;
    setHovered(null);
    if (kept === mat) {
      setKept(null);
    } else if (kept === null && mat === home) {
      setShut(home);
    }
  };
  return { open: hovered ?? kept ?? (shut === home ? null : home), reach: hovered === null ? 0 : reach, keeps, keep, close };
}

// where what a mat holds ends
function bottomOf(mat: Element): number {
  return mat.querySelector('.mat-open-in')?.lastElementChild?.getBoundingClientRect().bottom ?? 0;
}

// The mats over it are closed once it is open, each as high as its head.
function reachOf(panel: HTMLElement | null, mat: number, mouse: number): number {
  const heads = [...(panel?.querySelectorAll<HTMLElement>('[data-player] > .mat-head') ?? [])];
  const at = heads.findIndex((head) => head.parentElement!.getAttribute('data-player') === String(mat));
  const top = heads[0]?.parentElement!.getBoundingClientRect().top ?? 0;
  const body = heads.slice(0, at + 1).reduce((sum, head) => sum + head.offsetHeight, top);
  return Math.max(0, Math.round(mouse - body + MARGIN));
}

export type Unfolding = 'opening' | 'open' | 'closing' | null;

/** Where what opens and closes is on its way: it stays while it closes. */
export function useUnfolding(open: boolean): Unfolding {
  const [phase, setPhase] = useState<Unfolding>(open ? 'open' : null);
  const moving = open ? phase === null || phase === 'closing' : phase === 'open' || phase === 'opening';
  if (moving) {
    const still = reducedMotion();
    setPhase(open ? (still ? 'open' : 'opening') : still ? null : 'closing');
  }
  useEffect(() => {
    if (phase !== 'opening' && phase !== 'closing') {
      return;
    }
    const timer = setTimeout(() => setPhase(phase === 'opening' ? 'open' : null), UNFOLDS);
    return () => clearTimeout(timer);
  }, [phase]);
  return phase;
}
