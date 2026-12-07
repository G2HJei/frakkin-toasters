import { useEffect, useId, useRef, type ReactNode, type ToggleEvent } from 'react';
import { closesOnClick } from '../art/closeOnClick';

const WIDTH = 300;
const GAP = 6;
const MARGIN = 8;

/**
 * A "?" that shows a short explanation under it while hovered or focused. A native popover, in the top layer: a
 * panel's chamfer (a clip-path) would cut off anything inside it. Mouse events, not pointer events: a tap sends its
 * pointerleave at once but its mouseleave only on a tap elsewhere, so on a touch screen the tip stays until then.
 */
export function InfoTip({ label, children }: { label: string; children: ReactNode }) {
  const id = useId();
  const button = useRef<HTMLButtonElement>(null);
  const pop = useRef<HTMLDivElement>(null);
  const show = (open: boolean) => {
    const tip = pop.current;
    if (tip && tip.matches(':popover-open') !== open) {
      tip.togglePopover(open);
    }
  };
  // a click closes it, the "?"'s own too, until the pointer or the focus comes back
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
  // placed before it shows, in the document's coordinates (absolute in the top layer), so it scrolls with the "?"
  const place = (event: ToggleEvent<HTMLDivElement>) => {
    const anchor = button.current?.getBoundingClientRect();
    if (event.newState !== 'open' || !anchor) {
      return;
    }
    const viewport = document.documentElement.clientWidth;
    const width = Math.min(WIDTH, viewport - 2 * MARGIN);
    const left = Math.max(MARGIN, Math.min(anchor.left, viewport - width - MARGIN));
    const style = event.currentTarget.style;
    style.width = `${width}px`;
    style.left = `${left + window.scrollX}px`;
    style.top = `${anchor.bottom + GAP + window.scrollY}px`;
  };
  return (
    <>
      <button
        ref={button}
        type="button"
        className="info-tip"
        aria-label={label}
        aria-describedby={id}
        onMouseEnter={() => show(true)}
        onMouseLeave={() => show(false)}
        onFocus={() => show(true)}
        onBlur={() => show(false)}
        onKeyDown={(event) => event.key === 'Escape' && show(false)}
      >
        ?
      </button>
      <div ref={pop} id={id} popover="manual" role="tooltip" className="info-tip-pop cf" onBeforeToggle={place}>
        {children}
      </div>
    </>
  );
}
