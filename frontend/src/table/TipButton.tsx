import { useEffect, useId, useRef, type ButtonHTMLAttributes, type ReactNode } from 'react';
import { closesOnClick } from '../art/closeOnClick';

const GAP = 6;
const MARGIN = 8;

export interface TipButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  // the tip's first row: what the button opens
  name: string;
  // the key that does the same, the tip's last row
  hotkey: string;
  // a row between them, e.g. what needs the players
  note?: ReactNode;
}

/**
 * An icon button whose name and hotkey show in a tip under it while a mouse hovers it or the keyboard focuses it, not
 * after a tap, which opens what it opens. A native popover, in the top layer: a panel's chamfer would cut it off.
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
    // centered under the button, in the document's coordinates (absolute in the top layer), measured once it shows
    tip.showPopover();
    const box = anchor.current!.getBoundingClientRect();
    const viewport = document.documentElement.clientWidth;
    const width = tip.offsetWidth;
    const left = Math.max(MARGIN, Math.min(box.left + (box.width - width) / 2, viewport - width - MARGIN));
    tip.style.left = `${left + window.scrollX}px`;
    tip.style.top = `${box.bottom + GAP + window.scrollY}px`;
  };
  // a click closes it, the button's own too, until the pointer or the focus comes back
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
