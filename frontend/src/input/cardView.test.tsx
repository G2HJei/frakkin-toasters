import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';

const size = { width: window.innerWidth, height: window.innerHeight };

afterEach(() => {
  window.localStorage.clear();
  screenOf(size.width, size.height);
});

function screenOf(width: number, height: number) {
  Object.assign(window, { innerWidth: width, innerHeight: height });
}

// the module as a new visit loads it
async function visit() {
  vi.resetModules();
  const { CardViewSwitch } = await import('./cardView');
  return render(<CardViewSwitch />);
}

// the button names the view it switches to
const next = (name: string) => screen.getByRole('button', { name });

it('starts as a carousel in the mobile layout and as a stack in the others', async () => {
  screenOf(390, 800);
  const phone = await visit();
  expect(next('Tiles')).toBeInTheDocument();
  phone.unmount();

  screenOf(1600, 900);
  await visit();
  expect(next('Carousel')).toBeInTheDocument();
});

it('goes over the three views and keeps the one picked for the next visit, on any screen', async () => {
  screenOf(390, 800);
  const first = await visit();
  fireEvent.click(next('Tiles'));
  fireEvent.click(next('Stacked'));
  fireEvent.click(next('Carousel'));
  fireEvent.click(next('Tiles'));
  first.unmount();

  screenOf(1600, 900);
  await visit();
  expect(next('Stacked')).toBeInTheDocument();
});
