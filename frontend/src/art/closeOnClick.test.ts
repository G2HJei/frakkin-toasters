import { afterEach, describe, expect, it, vi } from 'vitest';
import { closesOnClick } from './closeOnClick';

const stops: (() => void)[] = [];

afterEach(() => {
  stops.splice(0).forEach((stop) => stop());
  document.body.innerHTML = '';
});

// a popover over the window's top left 100 by 100, and a button beside it
function setUp(shown: () => boolean) {
  const popover = document.createElement('div');
  popover.getBoundingClientRect = () => new DOMRect(0, 0, 100, 100);
  const button = document.createElement('button');
  const clicked = vi.fn();
  button.addEventListener('click', clicked);
  document.body.append(popover, button);
  const close = vi.fn();
  stops.push(closesOnClick({ shown: () => (shown() ? popover : null), close }));
  return { button, clicked, close };
}

function tap(target: Element, x: number, y: number) {
  target.dispatchEvent(new MouseEvent('pointerdown', { bubbles: true, clientX: x, clientY: y }));
  return target.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, detail: 1, clientX: x, clientY: y }));
}

describe('closesOnClick', () => {
  it('closes on a tap on the popover, which goes no further: the preview lets it through to what it hides', () => {
    const { button, clicked, close } = setUp(() => true);
    expect(tap(button, 50, 50)).toBe(false);
    expect(close).toHaveBeenCalledOnce();
    expect(clicked).not.toHaveBeenCalled();
  });

  it('closes on a tap elsewhere, which still does what it does', () => {
    const { button, clicked, close } = setUp(() => true);
    expect(tap(button, 150, 50)).toBe(true);
    expect(close).toHaveBeenCalledOnce();
    expect(clicked).toHaveBeenCalledOnce();
  });

  it('stays open after the tap that opened it, whose press came before it showed', () => {
    let open = false;
    const { button, clicked, close } = setUp(() => open);
    button.dispatchEvent(new MouseEvent('pointerdown', { bubbles: true, clientX: 50, clientY: 50 }));
    open = true;
    button.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, detail: 1, clientX: 50, clientY: 50 }));
    expect(close).not.toHaveBeenCalled();
    expect(clicked).toHaveBeenCalledOnce();
  });

  // a layer that shows for one element at a time, over the window's top left 100 by 100
  function showingFor(element: () => Element | null) {
    const popover = document.createElement('div');
    popover.getBoundingClientRect = () => new DOMRect(0, 0, 100, 100);
    document.body.append(popover);
    const close = vi.fn();
    stops.push(closesOnClick({ shown: () => (element() ? popover : null), showing: element, close }));
    return { popover, close };
  }

  // a tap whose pointerup shows what `opens` makes it show, between its press and its click
  function tapOpening(target: Element, opens: () => void, x = 150, y = 50) {
    target.dispatchEvent(new MouseEvent('pointerdown', { bubbles: true, clientX: x, clientY: y }));
    opens();
    target.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, detail: 1, clientX: x, clientY: y }));
  }

  it("lets a mouse's click through to what the popover shows for, though it lies over it, and not to anything else or a tap", () => {
    const [target, other] = [document.createElement('button'), document.createElement('button')];
    document.body.append(target, other);
    const { close } = showingFor(() => target);
    const click = (element: Element, pointerType: string) => {
      element.dispatchEvent(Object.assign(new MouseEvent('pointerdown', { bubbles: true, clientX: 50, clientY: 50 }), { pointerType }));
      return element.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, detail: 1, clientX: 50, clientY: 50 }));
    };
    expect(click(target, 'mouse')).toBe(true);
    expect(close).toHaveBeenCalledOnce();
    expect(click(other, 'mouse')).toBe(false);
    expect(click(target, 'touch')).toBe(false);
  });

  it('leaves a tap on a link in the popover to the link', () => {
    const { popover, close } = showingFor(() => document.body);
    const link = popover.appendChild(document.createElement('a'));
    expect(tap(link, 50, 50)).toBe(true);
    expect(close).not.toHaveBeenCalled();
    expect(tap(popover, 50, 50)).toBe(false);
    expect(close).toHaveBeenCalledOnce();
  });

  it('stays open when a tap shows it for another element, and closes on a tap on the element it shows for', () => {
    const [first, second] = [document.createElement('button'), document.createElement('button')];
    document.body.append(first, second);
    let shownFor: Element | null = first;
    const { close } = showingFor(() => shownFor);
    tapOpening(second, () => (shownFor = second));
    expect(close).not.toHaveBeenCalled();
    tapOpening(second, () => (shownFor = second));
    expect(close).toHaveBeenCalledOnce();
  });

  it('closes on a tap on the popover even when the tap showed what lies under it', () => {
    const under = document.createElement('button');
    let shownFor: Element | null = document.body;
    const { popover, close } = showingFor(() => shownFor);
    popover.append(under);
    tapOpening(under, () => (shownFor = under), 50, 50);
    expect(close).toHaveBeenCalledOnce();
  });

  it('opens the layers of one element together: a tap on it closes them only when they all showed for it', () => {
    // a lit civilian ship's hint, in the pile of its cargo
    const pile = document.createElement('div');
    const ship = document.createElement('img');
    pile.append(ship);
    document.body.append(pile);
    let hint: Element | null = ship;
    let cargo: Element | null = null;
    const hintLayer = showingFor(() => hint);
    const pileLayer = showingFor(() => cargo);
    tapOpening(ship, () => {
      hint = ship;
      cargo = pile;
    });
    expect(hintLayer.close).not.toHaveBeenCalled();
    expect(pileLayer.close).not.toHaveBeenCalled();
    tapOpening(ship, () => {});
    expect(hintLayer.close).toHaveBeenCalledOnce();
    expect(pileLayer.close).toHaveBeenCalledOnce();
  });

  it("ignores a key's click and a touch that scrolled", () => {
    const { button, close } = setUp(() => true);
    button.dispatchEvent(new MouseEvent('click', { bubbles: true, detail: 0 }));
    button.dispatchEvent(new MouseEvent('pointerdown', { bubbles: true }));
    button.dispatchEvent(new MouseEvent('pointercancel', { bubbles: true }));
    button.dispatchEvent(new MouseEvent('click', { bubbles: true, detail: 1 }));
    expect(close).not.toHaveBeenCalled();
  });
});
