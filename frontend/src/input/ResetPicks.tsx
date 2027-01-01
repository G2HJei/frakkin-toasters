// What is picked on the board or a mat while its answer still wants another component can be taken back where it is: by
// a button on the component picked last, or with Escape.
import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { TipButton } from '../table/TipButton';
import { pickedSpot, pointOf, useMeasured, type PickedSpot } from './boardDrawing';
import { useSelection, type Anchor } from './selection';

// the ships of a stack are asked about before one is picked
function reset() {
  const { stack, back, clear } = useSelection.getState();
  return stack ? back() : clear();
}

// room for the button at the edges of the window
const ROOM = 40;

/** `anchor` is the click that picked the component. */
export function ResetPicks({ anchor }: { anchor: Anchor }) {
  // found once per click, as the click is no longer on it when the mats scroll
  const found = useRef<{ click: Anchor; spot: PickedSpot | null } | null>(null);
  const [at, setAt] = useState<Anchor | null>(null);
  const measure = () => {
    if (found.current?.click !== anchor || !found.current.spot?.element.isConnected) {
      found.current = { click: anchor, spot: pickedSpot(anchor) };
    }
    const { spot } = found.current;
    setAt(spot && pointOf(spot));
  };
  useLayoutEffect(measure, [anchor]);
  useMeasured(measure);
  return (
    at && (
      <TipButton name="Reset" hotkey="Esc" aria-label="Reset" className="reset-picks" style={{ left: Math.min(at.x, window.innerWidth - ROOM), top: Math.min(at.y, window.innerHeight - ROOM) }} onClick={reset}>
        ✕
      </TipButton>
    )
  );
}

const WRITES = 'input, textarea, [contenteditable]';
const DIALOGS = '[aria-modal="true"], dialog[open]';

/** Escape resets while something is picked, unless it is meant for what is written in or for a dialog over the table. */
export function useEscapeResets(active: boolean) {
  useEffect(() => {
    if (!active) {
      return;
    }
    const key = (event: KeyboardEvent) => {
      const writes = event.target instanceof Element && event.target.closest(WRITES) !== null;
      const dialog = [...document.querySelectorAll(DIALOGS)].some((candidate) => !candidate.closest('[hidden]'));
      if (event.key === 'Escape' && !event.defaultPrevented && !writes && !dialog) {
        reset();
      }
    };
    window.addEventListener('keydown', key);
    return () => window.removeEventListener('keydown', key);
  }, [active]);
}
