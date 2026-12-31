import { useEffect, useId, useLayoutEffect, useRef, useState, type FocusEvent, type KeyboardEvent, type PointerEvent, type ReactNode, type RefObject } from 'react';
import { closesOnClick, isTap } from '../art/closeOnClick';

const GAP = 6;
const MARGIN = 8;

/**
 * A tip that shows at once, while a mouse hovers its element or the keyboard focuses it. A tap does what the element
 * does and shows none, but for `onTap`, for an element that does nothing.
 */
export function useTip<T extends HTMLElement>(children: ReactNode, { onTap = false }: { onTap?: boolean } = {}) {
  const id = useId();
  const ref = useRef<T>(null);
  const [shown, setShown] = useState(false);
  return {
    anchor: {
      ref,
      'aria-describedby': shown ? id : undefined,
      onPointerEnter: (event: PointerEvent<T>) => {
        if (!isTap(event)) {
          setShown(true);
        }
      },
      // the finger leaves with every tap
      onPointerLeave: (event: PointerEvent<T>) => {
        if (!isTap(event)) {
          setShown(false);
        }
      },
      onPointerUp: (event: PointerEvent<T>) => {
        if (onTap && isTap(event)) {
          setShown(true);
        }
      },
      onFocus: (event: FocusEvent<T>) => {
        if (focusVisible(event.currentTarget)) {
          setShown(true);
        }
      },
      onBlur: () => setShown(false),
      onKeyDown: (event: KeyboardEvent<T>) => {
        if (event.key === 'Escape') {
          setShown(false);
        }
      },
    },
    tip: shown && (
      <TipPop id={id} anchor={ref} show={setShown}>
        {children}
      </TipPop>
    ),
  };
}

// Only there while it shows: the chat has one for each of its lines.
function TipPop({ id, anchor, show, children }: { id: string; anchor: RefObject<HTMLElement | null>; show(shown: boolean): void; children: ReactNode }) {
  const pop = useRef<HTMLSpanElement>(null);
  useLayoutEffect(() => {
    const tip = pop.current;
    const box = anchor.current?.getBoundingClientRect();
    if (!tip?.showPopover || !box) {
      return;
    }
    tip.showPopover();
    const { clientWidth, clientHeight } = document.documentElement;
    const left = Math.max(MARGIN, Math.min(box.left + (box.width - tip.offsetWidth) / 2, clientWidth - tip.offsetWidth - MARGIN));
    const under = box.bottom + GAP;
    const top = under + tip.offsetHeight + MARGIN <= clientHeight ? under : box.top - GAP - tip.offsetHeight;
    tip.style.left = `${left + window.scrollX}px`;
    tip.style.top = `${top + window.scrollY}px`;
  }, [anchor]);
  useEffect(() => closesOnClick({ shown: () => pop.current, close: () => show(false) }), [show]);
  return (
    <span ref={pop} id={id} popover="manual" role="tooltip" className="tip-pop">
      {children}
    </span>
  );
}

// the keyboard's focus, not a click's
function focusVisible(element: Element): boolean {
  try {
    return element.matches(':focus-visible');
  } catch {
    return false;
  }
}
