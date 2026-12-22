import { useEffect, useId, useRef, type KeyboardEvent, type ReactNode, type ToggleEvent } from 'react';
import { closesOnClick } from '../art/closeOnClick';

const WIDTH = 300;
const GAP = 6;
const MARGIN = 8;

/**
 * A short explanation by a button or a link while it is hovered or focused: spread `anchor` on it and put `tip`
 * beside it. A native popover, in the top layer: a panel's chamfer (a clip-path) would cut off anything inside it.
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
  // a click closes it, its anchor's own too, until the pointer or the focus comes back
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
  // placed before it shows, in the document's coordinates (absolute in the top layer), so it scrolls with its anchor
  const place = (event: ToggleEvent<HTMLDivElement>) => {
    const box = anchor.current?.getBoundingClientRect();
    if (event.newState !== 'open' || !box) {
      return;
    }
    const viewport = document.documentElement.clientWidth;
    const width = Math.min(WIDTH, viewport - 2 * MARGIN);
    const left = Math.max(MARGIN, Math.min(box.left, viewport - width - MARGIN));
    const style = event.currentTarget.style;
    style.width = `${width}px`;
    style.left = `${left + window.scrollX}px`;
    // over an anchor at the window's bottom, e.g. a mat's, as the window would cut it off under it
    const height = document.documentElement.clientHeight;
    const over = box.bottom > height * 0.75;
    style.top = over ? 'auto' : `${box.bottom + GAP + window.scrollY}px`;
    style.bottom = over ? `${height - box.top - window.scrollY + GAP}px` : 'auto';
  };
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
      <div ref={pop} id={id} popover="manual" role="tooltip" className="info-tip-pop cf" onBeforeToggle={place}>
        {children}
      </div>
    ),
  };
}
