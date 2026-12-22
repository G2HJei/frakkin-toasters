import { act, fireEvent, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { ArtImg, ArtPreview, CardTile, previewHandlers, usePreview } from './Art';
import type { ArtRef } from './images';

function ref(key: string): ArtRef {
  return { key, url: `/${key}.webp`, label: key, shape: 'card', preview: [`/${key}.webp`] };
}

// jsdom has no PointerEvent: a mouse event of its type, with the pointer's type
function pointer(type: string, pointerType: string, init: MouseEventInit = {}): MouseEvent {
  const event = new MouseEvent(type, { bubbles: true, cancelable: true, clientX: 5, clientY: 5, ...init });
  Object.defineProperty(event, 'pointerType', { value: pointerType });
  return event;
}

// a finger's tap as a phone sends it: the pointer's events, then the emulated mouse's, whose enter the hover doesn't
// send again on the element the last tap left it on
function tap(element: Element) {
  act(() => {
    element.dispatchEvent(pointer('pointerdown', 'touch'));
    element.dispatchEvent(pointer('pointerup', 'touch'));
    element.dispatchEvent(pointer('click', 'touch', { detail: 1 }));
  });
}

const shown = () => usePreview.getState().art?.key ?? null;

// jsdom neither loads nor lays out an image
function drawn(image: Element, width: number, naturalWidth: number) {
  Object.defineProperty(image, 'width', { value: width, configurable: true });
  Object.defineProperty(image, 'naturalWidth', { value: naturalWidth, configurable: true });
}

afterEach(() => usePreview.getState().dismiss());

describe('the preview on a touch screen', () => {
  it('opens on every tap on an image, the one after the tap that closed it too', () => {
    const view = render(
      <>
        <ArtImg art={ref('A')} />
        <ArtImg art={ref('B')} />
        <ArtPreview />
      </>,
    );
    const [a, b] = view.container.querySelectorAll('img[data-art]');
    tap(a);
    expect(shown()).toBe('A');
    expect(view.container.querySelector('.hover-pop')).not.toBeNull();
    // a tap on it again closes it, the next opens it again
    tap(a);
    expect(shown()).toBeNull();
    tap(a);
    expect(shown()).toBe('A');
    // a tap on another image shows that one's, which its click doesn't close
    tap(b);
    expect(shown()).toBe('B');
    tap(a);
    expect(shown()).toBe('A');
  });

  it('opens anew for another element of the same image', () => {
    const view = render(
      <>
        <ArtImg art={ref('A')} />
        <ArtImg art={ref('A')} />
        <ArtPreview />
      </>,
    );
    const [first, second] = view.container.querySelectorAll('img[data-art]');
    tap(first);
    tap(second);
    expect(usePreview.getState().source).toBe(second);
  });

  it("shows the innermost element's, as a mouse's hover does", () => {
    const view = render(
      <>
        <span data-testid="badge" {...previewHandlers(ref('OUTER'))}>
          <ArtImg art={ref('INNER')} />
        </span>
        <ArtPreview />
      </>,
    );
    tap(view.container.querySelector('img[data-art="INNER"]')!);
    expect(shown()).toBe('INNER');
    tap(view.getByTestId('badge'));
    expect(shown()).toBe('OUTER');
  });

  it("leaves it to the mouse's hover, whose leave hides it", () => {
    const view = render(
      <>
        <ArtImg art={ref('A')} />
        <ArtPreview />
      </>,
    );
    const image = view.container.querySelector('img[data-art]')!;
    fireEvent.pointerEnter(image);
    expect(shown()).toBe('A');
    // a mouse's click closes it
    act(() => {
      image.dispatchEvent(pointer('pointerdown', 'mouse'));
      image.dispatchEvent(pointer('pointerup', 'mouse'));
      image.dispatchEvent(pointer('click', 'mouse', { detail: 1 }));
    });
    expect(shown()).toBeNull();
    fireEvent.pointerLeave(image);
    fireEvent.pointerEnter(image);
    expect(shown()).toBe('A');
    fireEvent.pointerLeave(image);
    expect(shown()).toBeNull();
  });
});

describe('the preview of a card at full size', () => {
  const card = (art: ArtRef) => {
    const view = render(
      <>
        <CardTile art={art} label="A" size="full" />
        <ArtPreview />
      </>,
    );
    return view.container.querySelector('img[data-art]')!;
  };

  it('shows only while its place draws the card smaller than its image', () => {
    const image = card(ref('A'));
    drawn(image, 275, 275);
    fireEvent.pointerEnter(image);
    expect(shown()).toBeNull();
    tap(image);
    expect(shown()).toBeNull();
    fireEvent.pointerLeave(image);
    // the skill check beside it takes some of its place
    drawn(image, 180, 275);
    fireEvent.pointerEnter(image);
    expect(shown()).toBe('A');
    fireEvent.pointerLeave(image);
    expect(shown()).toBeNull();
    tap(image);
    expect(shown()).toBe('A');
  });

  it('shows at any size where it has more parts than the card', () => {
    const image = card({ ...ref('A'), preview: ['/A.webp', '/B.webp'] });
    drawn(image, 275, 275);
    fireEvent.pointerEnter(image);
    expect(shown()).toBe('A');
  });
});
