import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { HomePage } from './HomePage';

function stubServer(name: string | null) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () =>
      name ? new Response(JSON.stringify({ id: 'helo', name, settings: {} }), { status: 200 }) : new Response('{"error":"Unauthorized"}', { status: 401 }),
    ),
  );
}

function renderPage() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter>
        <HomePage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

// in small steps: each timer starts as the page renders what the one before it did
const pass = (millis: number) => {
  for (let passed = 0; passed < millis; passed += 20) {
    act(() => void vi.advanceTimersByTime(20));
  }
};

beforeEach(() => stubServer(null));

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('the first move', () => {
  const region = () => within(screen.getByRole('region', { name: 'Your move' }));

  it.each([
    ['Weapons Control', 'A 7. One raider fewer.', ['Rolled: 7']],
    ['Command', 'A 5 and an 8. Two raiders down.', ['Rolled: 5', 'Rolled: 8']],
    ['FTL Control', 'The fleet jumps. Nobody is left behind.', ['Rolled: 8']],
  ])('is made at %s on the board or in the list, once, until it is taken back', (station, title, rolls) => {
    renderPage();
    const heading = region().getByRole('heading', { level: 1 });
    expect(heading).toHaveTextContent('It’s your move');

    fireEvent.click(region().getByRole('button', { name: station }));

    expect(heading).toHaveTextContent(title);
    expect(heading).toHaveFocus();
    for (const roll of rolls) {
      expect(region().getByRole('img', { name: roll })).toBeInTheDocument();
    }
    expect(region().getByRole('button', { name: station })).toBeDisabled();

    fireEvent.click(region().getByRole('button', { name: 'Take it back' }));

    expect(heading).toHaveTextContent('It’s your move');
    fireEvent.click(region().getByRole('button', { name: new RegExp(`^${station} .+`) }));
    expect(heading).toHaveTextContent(title);
  });
});

describe('the ways in', () => {
  it('sends a visitor to the login', async () => {
    renderPage();

    for (const name of ['Register', 'Log in', 'Host a game', 'Practice vs bots']) {
      expect(await screen.findByRole('link', { name })).toHaveAttribute('href', '/login');
    }
  });

  it('lets a user host a game or practice right there', async () => {
    stubServer('Helo');
    renderPage();

    expect(await screen.findByRole('link', { name: 'Play' })).toHaveAttribute('href', '/play');
    for (const name of ['Host a game', 'Practice vs bots']) {
      fireEvent.click(screen.getByRole('button', { name }));
      const dialog = screen.getByRole('dialog', { name });
      fireEvent.click(within(dialog).getByRole('button', { name: 'Close' }));
    }
  });
});

it('asks nothing of YouTube until the trailer is played', () => {
  renderPage();
  expect(document.querySelector('iframe')).toBeNull();

  fireEvent.click(screen.getByRole('button', { name: 'Play the trailer' }));

  expect(screen.getByTitle('Frakkin Toasters trailer')).toHaveAttribute('src', expect.stringContaining('youtube-nocookie.com'));
});

describe("the ship's log", () => {
  const log = () => screen.getByRole('region', { name: /^Five friends/ });
  const day = () => within(log()).getByRole('article').getAttribute('aria-label');
  const press = (name: string) => fireEvent.click(within(log()).getByRole('button', { name }));

  beforeEach(() => void vi.useFakeTimers());

  it('plays only when asked, to its end, and then from the start again', () => {
    renderPage();
    pass(20_000);
    expect(day()).toBe('Day 1');

    press('Play the log');
    pass(4_300);
    expect(day()).toBe('Day 2');
    pass(35_000);
    expect(day()).toBe('Day 9');

    press('Play the log');
    expect(day()).toBe('Day 1');
    pass(4_300);
    expect(day()).toBe('Day 2');
  });

  it.each([
    ['the pause', 'Pause the log', 'Day 1'],
    ['a day the visitor picks', '6 Sat', 'Day 6'],
  ])('stops at %s', (_, button, left) => {
    renderPage();
    press('Play the log');

    press(button);
    pass(20_000);

    expect(day()).toBe(left);
  });
});

describe('the skill check', () => {
  const check = () => screen.getByRole('region', { name: /^Getting a game together/ });

  it.each(['Around a table', 'Vassal or Tabletop Simulator', 'By forum'])('deals the cards of the way the visitor picks, the ones against first: %s', (way) => {
    vi.useFakeTimers();
    renderPage();
    expect(check()).toHaveTextContent('Difficulty 10. You pass.');

    fireEvent.click(within(check()).getByRole('button', { name: way }));

    expect(within(check()).getByRole('heading', { level: 3, name: way })).toBeInTheDocument();
    pass(4 * 520);
    expect(check()).toHaveTextContent('−8Difficulty 10. This is not going well.');
    pass(4 * 520);
    expect(check()).toHaveTextContent('10Difficulty 10. You pass.');
  });

  it('is dealt at once for reduced motion', () => {
    vi.stubGlobal('matchMedia', () => ({ matches: true }));
    renderPage();

    fireEvent.click(within(check()).getByRole('button', { name: 'Check again' }));

    expect(check()).toHaveTextContent('Difficulty 10. You pass.');
  });
});
