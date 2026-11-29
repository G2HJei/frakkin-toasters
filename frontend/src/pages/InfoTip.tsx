import { useId, useRef, type ReactNode, type ToggleEvent } from 'react';

const WIDTH = 300;
const GAP = 6;
const MARGIN = 8;

/**
 * A "?" whose click opens a short explanation under it. A native popover, in the top layer: a panel's chamfer
 * (a clip-path) would cut off anything inside it, and the browser closes it on Escape and on a click elsewhere.
 */
export function InfoTip({ label, children }: { label: string; children: ReactNode }) {
  const id = useId();
  const button = useRef<HTMLButtonElement>(null);
  // placed before it shows, in the document's coordinates (absolute in the top layer), so it scrolls with the "?"
  const place = (event: ToggleEvent<HTMLDivElement>) => {
    const anchor = button.current?.getBoundingClientRect();
    if (event.newState !== 'open' || !anchor) {
      return;
    }
    const viewport = document.documentElement.clientWidth;
    const width = Math.min(WIDTH, viewport - 2 * MARGIN);
    const left = Math.max(MARGIN, Math.min(anchor.left, viewport - width - MARGIN));
    const pop = event.currentTarget.style;
    pop.width = `${width}px`;
    pop.left = `${left + window.scrollX}px`;
    pop.top = `${anchor.bottom + GAP + window.scrollY}px`;
  };
  return (
    <>
      <button ref={button} type="button" className="info-tip" popoverTarget={id} aria-label={label}>
        ?
      </button>
      <div id={id} popover="auto" className="info-tip-pop cf" onBeforeToggle={place}>
        {children}
      </div>
    </>
  );
}
