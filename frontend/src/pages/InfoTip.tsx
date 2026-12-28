import { useEffect, useId, useRef, type KeyboardEvent, type ReactNode, type ToggleEvent } from 'react';
import { closesOnClick } from '../art/closeOnClick';

const WIDTH = 300;
const GAP = 6;
const MARGIN = 8;

/** Puts a tip that opens under its anchor, or over one low in the window, with their `side` edges in line. */
export function placeTip(event: ToggleEvent<HTMLElement>, anchor: HTMLElement | null, side: 'left' | 'right' = 'left') {
  const box = anchor?.getBoundingClientRect();
  if (event.newState !== 'open' || !box) {
    return;
  }
  const viewport = document.documentElement.clientWidth;
  const width = Math.min(WIDTH, viewport - 2 * MARGIN);
  const left = Math.max(MARGIN, Math.min(side === 'left' ? box.left : box.right - width, viewport - width - MARGIN));
  const style = event.currentTarget.style;
  style.width = `${width}px`;
  style.left = `${left + window.scrollX}px`;
  const height = document.documentElement.clientHeight;
  const over = box.bottom > height * 0.75;
  style.top = over ? 'auto' : `${box.bottom + GAP + window.scrollY}px`;
  style.bottom = over ? `${height - box.top - window.scrollY + GAP}px` : 'auto';
}

/**
 * Mouse events, not pointer events: a tap sends its pointerleave at once but its mouseleave only on a tap elsewhere, so
 * on a touch screen the tip stays until then.
 */
export function useInfoTip<T extends HTMLElement>(children: ReactNode) {
  const id = useId();
  const anchor = useRef<T>(null);
  const pop = useRef<HTMLDivElement>(null);
  const show = (open: boolean) => {
    const tip = pop.current;
    if (tip && tip.matches(':popover-open') !== open) {
      tip.togglePopover(open);
    }
  };
  useEffect(
    () =>
      closesOnClick({
        shown: () => (pop.current?.matches(':popover-open') ? pop.current : null),
        close: () => {
          if (pop.current?.matches(':popover-open')) {
            pop.current.hidePopover();
          }
        },
      }),
    [],
  );
  return {
    anchor: {
      ref: anchor,
      'aria-describedby': id,
      onMouseEnter: () => show(true),
      onMouseLeave: () => show(false),
      onFocus: () => show(true),
      onBlur: () => show(false),
      onKeyDown: (event: KeyboardEvent<T>) => {
        if (event.key === 'Escape') {
          show(false);
        }
      },
    },
    tip: (
      <div ref={pop} id={id} popover="manual" role="tooltip" className="info-tip-pop cf" onBeforeToggle={(event) => placeTip(event, anchor.current)}>
        {children}
      </div>
    ),
  };
}
