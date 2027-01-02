import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import { CardStack } from './CardStack';

afterEach(() => vi.restoreAllMocks());

const room = (width: number) => vi.spyOn(Element.prototype, 'clientWidth', 'get').mockReturnValue(width);

function stack(cards: string[], picked: string[] = [], onPick: (card: string) => void = () => undefined) {
  return (
    <CardStack className="picker">
      {cards.map((card) => (
        <button key={card} type="button" aria-pressed={picked.includes(card)} onClick={() => onPick(card)}>
          {card}
        </button>
      ))}
      <div key="left">left</div>
    </CardStack>
  );
}

const open = (container: HTMLElement) => [...container.querySelectorAll('.card-slot.open')].map((slot) => slot.firstElementChild!.textContent);
const slot = (card: string) => screen.getByText(card).closest('.card-slot')!;

// jsdom has no PointerEvent: a mouse event of its type, with the pointer's type, and the click that follows it
function click(element: Element, pointerType: 'touch' | 'mouse') {
  fireEvent(element, Object.assign(new MouseEvent('pointerdown', { bubbles: true }), { pointerType }));
  fireEvent.click(element, { detail: 1 });
}
const tap = (element: Element) => click(element, 'touch');

it('lays the cards in order in as many piles as there is room for', () => {
  room(400);
  const { container } = render(stack(['a', 'b', 'c', 'd']));

  expect([...container.querySelectorAll('.card-pile')].map((pile) => pile.textContent)).toEqual(['abc', 'dleft']);
  expect(open(container)).toEqual(['c', 'left']);
});

it('opens the card under the mouse, and goes back to the one picked last', () => {
  const { container, rerender } = render(stack(['a', 'b', 'c']));
  expect(open(container)).toEqual(['left']);

  fireEvent.pointerEnter(slot('b'), { pointerType: 'mouse' });
  expect(open(container)).toEqual(['b']);
  fireEvent.pointerLeave(container.querySelector('.card-pile')!);
  expect(open(container)).toEqual(['left']);

  // picked in the hand
  rerender(stack(['a', 'b', 'c'], ['a']));
  expect(open(container)).toEqual(['a']);
  rerender(stack(['a', 'b', 'c'], ['a', 'c']));
  expect(open(container)).toEqual(['c']);
});

it('only opens a covered card on a tap, whose next one picks it, as does the button under it', () => {
  const onPick = vi.fn();
  const { container } = render(stack(['a', 'b', 'c'], [], onPick));

  tap(screen.getByText('a'));
  expect(open(container)).toEqual(['a']);
  expect(onPick).not.toHaveBeenCalled();
  tap(screen.getByText('a'));
  expect(onPick).toHaveBeenLastCalledWith('a');

  tap(screen.getByText('b'));
  expect(onPick).toHaveBeenCalledTimes(1);
  tap(screen.getByRole('button', { name: 'Select' }));
  expect(onPick).toHaveBeenLastCalledWith('b');
  expect(open(container)).toEqual(['b']);
});

it('has no button under a card that is not to be picked', () => {
  const { container } = render(stack(['a']));
  tap(screen.getByText('a'));

  tap(slot('left'));
  expect(open(container)).toEqual(['left']);
  expect(screen.queryByRole('button', { name: 'Select' })).toBeNull();
});

it('picks with a click of the mouse or a key at once', () => {
  const onPick = vi.fn();
  render(stack(['a', 'b'], [], onPick));

  click(screen.getByText('a'), 'mouse');
  expect(onPick).toHaveBeenLastCalledWith('a');
  fireEvent.click(screen.getByText('b'), { detail: 0 });
  expect(onPick).toHaveBeenLastCalledWith('b');
});
