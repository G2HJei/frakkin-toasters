import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CardRow } from './CardRow';

// jsdom lays nothing out: a row 250 wide of cards 100 wide, side by side
const ROW = 250;
const CARD = 100;
const COUNT = 6;

const isCard = (element: Element) => element.classList.contains('card-pick');
let scrolled = 0;

function layout(name: 'offsetLeft' | 'offsetWidth' | 'clientWidth' | 'scrollWidth' | 'scrollLeft', of: (element: Element) => number) {
  const owner = name.startsWith('offset') ? HTMLElement.prototype : Element.prototype;
  return vi.spyOn(owner, name as 'scrollWidth', 'get').mockImplementation(function (this: Element) {
    return of(this);
  });
}

beforeEach(() => {
  scrolled = 0;
  layout('offsetLeft', (element) => (isCard(element) ? [...element.parentElement!.children].indexOf(element) * CARD : 0));
  layout('offsetWidth', (element) => (isCard(element) ? CARD : 0));
  layout('clientWidth', () => ROW);
  layout('scrollWidth', () => COUNT * CARD);
  layout('scrollLeft', () => scrolled);
  Element.prototype.scrollTo = function (this: Element, to?: unknown) {
    scrolled = Math.min((to as ScrollToOptions).left!, COUNT * CARD - ROW);
    this.dispatchEvent(new Event('scroll'));
  };
});

afterEach(() => {
  vi.restoreAllMocks();
  delete (Element.prototype as Partial<Element>).scrollTo;
});

function row(picked: number[]) {
  return (
    <CardRow className="picker" picked={picked.join()}>
      {Array.from({ length: COUNT }, (_, at) => (
        <button key={at} type="button" className={picked.includes(at) ? 'card-pick picked' : 'card-pick'}>
          {at}
        </button>
      ))}
    </CardRow>
  );
}

const next = () => screen.queryByRole('button', { name: 'Next cards' });
const previous = () => screen.queryByRole('button', { name: 'Previous cards' });

describe("the row of a picker's cards", () => {
  it('goes on by its arrows from the card cut off, each there only while cards are left its way', () => {
    render(row([]));

    expect(previous()).toBeNull();
    fireEvent.click(next()!);
    expect(scrolled).toBe(200);
    fireEvent.click(next()!);
    expect(scrolled).toBe(350);
    expect(next()).toBeNull();
    // the fourth card is cut off now: back to where it and the one before it show
    fireEvent.click(previous()!);
    expect(scrolled).toBe(200);
    fireEvent.click(previous()!);
    expect(scrolled).toBe(0);
    expect(previous()).toBeNull();
  });

  it('brings a card picked out of its sight in, and stays where it is for one in sight and one let go of', () => {
    const { rerender } = render(row([]));

    rerender(row([1]));
    expect(scrolled).toBe(0);
    rerender(row([1, 4]));
    expect(scrolled).toBe(300);
    rerender(row([1]));
    expect(scrolled).toBe(300);
    rerender(row([1, 0]));
    expect(scrolled).toBe(0);
  });
});
