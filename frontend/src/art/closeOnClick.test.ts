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

  it("ignores a key's click and a touch that scrolled", () => {
    const { button, close } = setUp(() => true);
    button.dispatchEvent(new MouseEvent('click', { bubbles: true, detail: 0 }));
    button.dispatchEvent(new MouseEvent('pointerdown', { bubbles: true }));
    button.dispatchEvent(new MouseEvent('pointercancel', { bubbles: true }));
    button.dispatchEvent(new MouseEvent('click', { bubbles: true, detail: 1 }));
    expect(close).not.toHaveBeenCalled();
  });
});
