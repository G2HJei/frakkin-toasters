// The hover popovers (a card's preview and a target's hint, a pile's cards, a button's tip) close on a click anywhere, on
// themselves too: on a touch screen a tap is the hover that opens one, and one as large as the window leaves nowhere
// else to tap. A click on one does nothing else, as the popover lies over what is under it: the preview lets the
// pointer through, so the click would land on what it hides.

export interface HoverLayer {
  // its element while it shows, else null
  shown(): Element | null;
  close(): void;
}

const layers = new Set<HoverLayer>();
// the boxes of the layers that showed when the press began, null when none did: the tap that opens one doesn't close it,
// as its mouseenter comes after its pointerdown
let pressed: DOMRect[] | null = null;

function press() {
  const boxes = [...layers].flatMap((layer) => {
    const element = layer.shown();
    return element ? [element.getBoundingClientRect()] : [];
  });
  pressed = boxes.length > 0 ? boxes : null;
}

// a touch that scrolls, e.g. a pile's cards, ends without a click
function release() {
  pressed = null;
}

function click(event: MouseEvent) {
  const boxes = pressed;
  pressed = null;
  // a key's click (detail 0) began with no press
  if (!boxes || event.detail === 0) {
    return;
  }
  if (boxes.some((box) => event.clientX >= box.left && event.clientX <= box.right && event.clientY >= box.top && event.clientY <= box.bottom)) {
    event.preventDefault();
    event.stopPropagation();
  }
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
