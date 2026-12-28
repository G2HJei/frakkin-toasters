import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, render, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { NOTHING_CHOSEN } from '../test/profile';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from '../App';
import type { Room } from '../api/queries';
import { useRoomStore } from '../live/roomStore';

// a socket that never opens: the tests bring the room themselves
class SilentSocket {
  addEventListener() {}
  close() {}
  send() {}
}

function stubServer(loggedIn: boolean) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => {
      if (path === '/api/me' && loggedIn) {
        return new Response(JSON.stringify({ id: 'helo', name: 'Helo', settings: {} }), { status: 200 });
      }
      if (path === '/api/users/athena') {
        return new Response(JSON.stringify({ id: 'athena', name: 'Athena', createdAt: '2026-11-02T10:00:00Z', ongoing: [], games: [], achievements: [], statistics: { objectives: {} }, customization: NOTHING_CHOSEN }), { status: 200 });
      }
      return new Response('{}', { status: path === '/api/me' ? 401 : 404 });
    }),
  );
}

function open(path: string) {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  document.title = '';
  vi.stubGlobal('WebSocket', SilentSocket);
});

afterEach(() => {
  vi.unstubAllGlobals();
  useRoomStore.getState().reset();
});

describe("the tab's title", () => {
  it.each([
    ['/', 'Home'],
    ['/roadmap', 'Roadmap'],
    ['/about', 'About'],
    ['/play', 'Play'],
    ['/users', 'Users'],
    ['/users/athena', 'Athena'],
    ['/statistics', 'Statistics'],
    ['/settings', 'Settings'],
    ['/sandbox/new', 'New sandbox'],
    ['/games/g1', 'Game'],
  ])('names the page at %s', async (path, name) => {
    stubServer(true);
    open(path);

    await waitFor(() => expect(document.title).toBe(`Frakkin Toasters - ${name}`));
  });

  it('names the login page', async () => {
    stubServer(false);
    open('/login');

    await waitFor(() => expect(document.title).toBe('Frakkin Toasters - Log in'));
  });

  it("names a game's tab after the game once its room comes", async () => {
    stubServer(true);
    open('/games/g1');
    await waitFor(() => expect(document.title).toBe('Frakkin Toasters - Game'));

    const room = { id: 'g1', name: 'Colonial One', status: 'FINISHED', mode: 'STANDARD', players: [], observers: [], unavailableReason: 'An old game.' };
    act(() => useRoomStore.setState({ room: room as unknown as Room }));

    expect(document.title).toBe('Frakkin Toasters - Colonial One');
  });
});
