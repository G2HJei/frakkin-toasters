import type { ToggleEvent } from 'react';

const GAP = 6;
const MARGIN = 8;
// less room than this under the button, and more above it, opens it upward
const LEAST_HEIGHT = 260;

/**
 * Places a native popover at the button that opens it, before it shows: under the button and ending with it, in the
 * document's coordinates (absolute in the top layer); above it where the screen leaves more room there.
 */
export function placeAtButton(event: ToggleEvent<HTMLElement>, button: HTMLElement | null, preferredWidth: number) {
  if (event.newState === 'open') {
    placeAt(event.currentTarget, button, preferredWidth);
  }
}

/** The same for an open popover whose button moved (the table changed its layout). */
export function placeAt(popover: HTMLElement, button: HTMLElement | null, preferredWidth: number) {
  const anchor = button?.getBoundingClientRect();
  if (!anchor) {
    return;
  }
  const viewport = document.documentElement.clientWidth;
  const width = Math.min(preferredWidth, viewport - 2 * MARGIN);
  const left = Math.max(MARGIN, Math.min(anchor.right - width, viewport - width - MARGIN));
  const below = window.innerHeight - anchor.bottom - GAP - MARGIN;
  const above = anchor.top - GAP - MARGIN;
  const up = below < LEAST_HEIGHT && above > below;
  const style = popover.style;
  style.width = `${width}px`;
  style.left = `${left + window.scrollX}px`;
  style.top = `${(up ? anchor.top - GAP : anchor.bottom + GAP) + window.scrollY}px`;
  style.translate = up ? '0 -100%' : 'none';
  style.maxHeight = `${Math.max(up ? above : below, 120)}px`;
}
