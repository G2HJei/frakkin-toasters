// The hover popovers (a card's preview and a target's hint, a pile's cards, a button's tip) close on a click anywhere, on
// themselves too: on a touch screen a tap is the hover that opens one, and one as large as the window leaves nowhere
// else to tap. A click on one does nothing else, but on a link in it, as the popover lies over what is under it: the preview lets the
// pointer through, so the click would land on what it hides. A mouse's on what the popover shows for goes through: it
// is there to click it, and a character's sheet can be too large to leave his portrait free.

/**
 * A touch's or a pen's tap, which opens a popover as a mouse's hover does. The tap opens it itself, on its pointerup (a
 * touch that scrolls ends without one), not the mouseenter the browser sends after it: that comes only when the tap
 * lands on another element than the last tap did, as the hover stays where a tap leaves it, and React drops it when
 * that element went away meanwhile (e.g. an answer's button). A mouse's pointer events open them on hover, so the
 * emulated mouse events of a tap leave them alone.
 */
export function isTap(event: { pointerType: string }): boolean {
  return event.pointerType === 'touch' || event.pointerType === 'pen';
}

/**
 * The opener of a layer that one element at a time shows: whether a tap opens it here. Of elements in one another the
 * innermost does, as a mouse's hover enters it last, while the tap's pointerup reaches it first.
 */
export function tapOpener(): (event: { pointerType: string; nativeEvent: Event }) => boolean {
  let last: Event | null = null;
  return (event) => {
    if (!isTap(event) || event.nativeEvent === last) {
      return false;
    }
    last = event.nativeEvent;
    return true;
  };
}

export interface HoverLayer {
  // its element while it shows, else null
  shown(): Element | null;
  // the element it shows for, in a layer that shows for one element at a time (else its own element): a click on it
  // is one on what it shows
  showing?(): Element | null;
  close(): void;
}

interface Pressed {
  layer: HoverLayer;
  box: DOMRect;
  showing: Element | null;
}

const layers = new Set<HoverLayer>();
// the layers that showed when the press began, null when none did
let pressed: Pressed[] | null = null;
let tapped = false;

function showing(layer: HoverLayer, element: Element): Element | null {
  return layer.showing ? layer.showing() : element;
}

function press(event: PointerEvent) {
  tapped = isTap(event);
  const shown = [...layers].flatMap((layer) => {
    const element = layer.shown();
    return element ? [{ layer, box: element.getBoundingClientRect(), showing: showing(layer, element) }] : [];
  });
  pressed = shown.length > 0 ? shown : null;
}

// a touch that scrolls, e.g. a pile's cards, ends without a click
function release() {
  pressed = null;
}

function click(event: MouseEvent) {
  const before = pressed;
  pressed = null;
  // a key's click (detail 0) began with no press
  if (!before || event.detail === 0) {
    return;
  }
  // a popover that takes the pointer can hold a link, which leads away from what it shows for
  const link = event.target instanceof Element ? event.target.closest('a') : null;
  if (link && before.some(({ layer }) => layer.shown()?.contains(link))) {
    return;
  }
  const target = event.target instanceof Node ? event.target : null;
  // a tap on a popover closes them all, also what it opened under the preview, which lets the pointer through
  const over = before.filter(({ box }) => event.clientX >= box.left && event.clientX <= box.right && event.clientY >= box.top && event.clientY <= box.bottom);
  const through = ({ layer, showing: was }: Pressed) => !tapped && (was?.contains(target) ?? false) && !layer.shown()?.contains(target);
  if (over.some((one) => !through(one))) {
    event.preventDefault();
    event.stopPropagation();
    layers.forEach((layer) => layer.close());
    return;
  }
  const showingNow = (layer: HoverLayer) => {
    const element = layer.shown();
    return element && showing(layer, element);
  };
  const showingThen = (layer: HoverLayer) => before.find((one) => one.layer === layer)?.showing;
  // the layers that show for what the click is on, which its tap opened on its pointerup or a mouse hovers: several
  // together, e.g. a lit civilian ship's hint and the pile of its cargo
  const on = [...layers].filter((layer) => target !== null && (showingNow(layer)?.contains(target) ?? false));
  // a click on what they all showed for already closes them and the rest
  if (on.length > 0 && on.every((layer) => showingThen(layer) === showingNow(layer))) {
    layers.forEach((layer) => layer.close());
    return;
  }
  // one that opens anything keeps what it opened and closes the others: not one opened since the press for another
  // element, e.g. a tip on the mouseenter a tap sends after its pointerdown
  before.forEach(({ layer, showing: was }) => {
    if (!on.includes(layer) && showingNow(layer) === was) {
      layer.close();
    }
  });
}

/** Closes every popover, e.g. as what they show for goes off the screen. */
export function closeLayers() {
  layers.forEach((layer) => layer.close());
}

/** Closes the layer on the next click; returns the way to stop, for an effect's cleanup. */
export function closesOnClick(layer: HoverLayer): () => void {
  if (layers.size === 0) {
    window.addEventListener('pointerdown', press, true);
    window.addEventListener('pointercancel', release, true);
    window.addEventListener('click', click, true);
  }
  layers.add(layer);
  return () => {
    layers.delete(layer);
    if (layers.size === 0) {
      pressed = null;
      window.removeEventListener('pointerdown', press, true);
      window.removeEventListener('pointercancel', release, true);
      window.removeEventListener('click', click, true);
    }
  };
}
