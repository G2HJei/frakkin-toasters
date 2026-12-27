import { useEffect, useId, useRef, type ButtonHTMLAttributes, type ReactNode } from 'react';
import { closesOnClick } from '../art/closeOnClick';

const GAP = 6;
const MARGIN = 8;

export interface TipButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  name: string;
  hotkey: string;
  note?: ReactNode;
}

/**
 * Its name and hotkey show in a tip while a mouse hovers it or the keyboard focuses it, not after a tap, which opens
 * what it opens.
 */
export function TipButton({ name, hotkey, note, children, ...button }: TipButtonProps) {
  const id = useId();
  const anchor = useRef<HTMLButtonElement>(null);
  const pop = useRef<HTMLDivElement>(null);
  const shown = useRef(false);
  const show = (open: boolean) => {
    const tip = pop.current;
    if (!tip?.showPopover || shown.current === open) {
      return;
    }
    shown.current = open;
    if (!open) {
      tip.hidePopover();
      return;
    }
    tip.showPopover();
    const box = anchor.current!.getBoundingClientRect();
    const viewport = document.documentElement.clientWidth;
    const width = tip.offsetWidth;
    const left = Math.max(MARGIN, Math.min(box.left + (box.width - width) / 2, viewport - width - MARGIN));
    tip.style.left = `${left + window.scrollX}px`;
    tip.style.top = `${box.bottom + GAP + window.scrollY}px`;
  };
  useEffect(() => closesOnClick({ shown: () => (shown.current ? pop.current : null), close: () => show(false) }), []);
  return (
    <>
      <button
        ref={anchor}
        type="button"
        aria-describedby={id}
        aria-keyshortcuts={hotkey}
        {...button}
        onPointerEnter={(event) => event.pointerType === 'mouse' && show(true)}
        onPointerLeave={() => show(false)}
        onFocus={(event) => focusVisible(event.currentTarget) && show(true)}
        onBlur={() => show(false)}
        onKeyDown={(event) => event.key === 'Escape' && show(false)}
      >
        {children}
      </button>
      <div ref={pop} id={id} popover="manual" role="tooltip" className="tip-pop">
        <span className="tip-name">{name}</span>
        {note && <span className="tip-note">{note}</span>}
        <span className="tip-key">
          hotkey: <kbd>{hotkey}</kbd>
        </span>
      </div>
    </>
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
