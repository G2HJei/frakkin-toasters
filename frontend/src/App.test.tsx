import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';
import { RETRY_AFTER } from './live/GameSocket';

// who is logged in, as the server answers: null is nobody, 'away' no answer
let me: { id: string; name: string; settings: object } | null | 'away';
let asked: number;

const settle = async (time = 0) => {
  await act(() => vi.advanceTimersByTimeAsync(time));
  await act(() => vi.advanceTimersByTimeAsync(1)); // the answer to what it asked then, which React Query tells a tick later
};
const giveUp = async () => {
  await settle();
  for (const wait of RETRY_AFTER) {
    await settle(wait);
  }
};

function open(path: string) {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false, refetchOnWindowFocus: false } } })}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.useFakeTimers();
  vi.spyOn(window, 'scrollTo').mockImplementation(() => {});
  asked = 0;
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => {
      if (path === '/api/me') {
        asked += 1;
        return me === 'away' ? new Response('Bad Gateway', { status: 502 }) : new Response(JSON.stringify(me ?? {}), { status: me ? 200 : 401 });
      }
      if (path === '/api/login/providers' && me !== 'away') {
        return new Response(JSON.stringify({ providers: ['google'], devLogin: false, email: true }), { status: 200 });
      }
      return new Response('{}', { status: 502 });
    }),
  );
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('a page for logged in users', () => {
  it('sends nobody but a user the server calls logged out to the login', async () => {
    me = null;
    open('/settings');
    await settle();

    expect(screen.getByRole('heading', { name: 'Log in or register' })).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('opens once the server answers again, as it restarts', async () => {
    me = 'away';
    open('/settings');
    await settle();
    expect(screen.getByText('Reconnecting…')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Log in' })).toBeNull();

    me = { id: 'u1', name: 'Starbuck', settings: {} };
    await settle(RETRY_AFTER[0]);

    expect(screen.getByRole('heading', { name: 'Settings' })).toBeInTheDocument();
  });

  it('says that the server is gone after as many tries as a game, and asks again on "Reconnect"', async () => {
    me = 'away';
    open('/settings');
    await giveUp();

    expect(asked).toBe(1 + RETRY_AFTER.length);
    expect(screen.getByRole('dialog', { name: 'Disconnected' })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Log in or register' })).toBeNull();
    expect(screen.queryByRole('link', { name: 'Log in' })).toBeNull();

    me = { id: 'u1', name: 'Starbuck', settings: {} };
    fireEvent.click(screen.getByRole('button', { name: 'Reconnect' }));
    await settle();

    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.getByRole('heading', { name: 'Settings' })).toBeInTheDocument();
  });
});

describe('the login page', () => {
  it('offers the logins once the server is back', async () => {
    me = 'away';
    open('/login');
    await giveUp();
    expect(screen.getByRole('dialog', { name: 'Disconnected' })).toBeInTheDocument();

    me = null;
    fireEvent.click(screen.getByRole('button', { name: 'Reconnect' }));
    await settle();

    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.getByRole('link', { name: 'Log in with Google' })).toBeInTheDocument();
  });
});
