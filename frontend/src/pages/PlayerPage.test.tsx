import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { FinishedGame, Profile } from '../api/queries';
import { PlayerPage } from './PlayerPage';

const played = (id: string, overrides: Partial<FinishedGame>): FinishedGame => ({
  id,
  name: `Game ${id}`,
  objective: 'KOBOL',
  endReason: 'WON',
  winnerTeam: 'HUMANS',
  turn: 12,
  playerCount: 5,
  endedAt: '2026-11-30T21:00:00Z',
  playerNumber: 1,
  heldToTheEnd: true,
  character: 'WILLIAM_ADAMA',
  won: true,
  cylon: false,
  ...overrides,
});

const athena: Profile = {
  averagePbemResponseSeconds: null,
  id: 'athena',
  name: 'Athena',
  createdAt: '2026-11-02T10:00:00Z',
  ongoing: [
    {
      id: 'g5',
      name: 'Game g5',
      objective: 'EARTH',
      turn: 6,
      playerCount: 4,
      startedAt: '2026-12-05T19:00:00Z',
      playerNumber: 2,
      character: 'SHARON_BOOMER_VALERII',
    },
  ],
  games: [
    played('g1', {}),
    played('g2', { character: 'SHARON_ATHENA_AGATHON', won: false, cylon: true }),
    played('g3', { heldToTheEnd: false, character: 'LEE_APOLLO_ADAMA' }),
    played('g4', { endReason: 'ABANDONED', winnerTeam: null, character: null, won: null, cylon: null, playerNumber: 3 }),
  ],
};

function stubServer(me: string, profile: Partial<Profile> = {}) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => {
      if (path === '/api/users/athena') {
        return new Response(JSON.stringify({ ...athena, ...profile }), { status: 200 });
      }
      if (path === '/api/me') {
        return new Response(JSON.stringify({ id: me, name: me, settings: {} }), { status: 200 });
      }
      return new Response('{}', { status: 404 });
    }),
  );
}

afterEach(() => vi.unstubAllGlobals());

function renderPage() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={['/users/athena']}>
        <Routes>
          <Route path="/users/:id" element={<PlayerPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("a user's page", () => {
  it('lists the finished games he played, each with its ending, his character and how his seat ended', async () => {
    stubServer('helo');
    renderPage();

    const name = await screen.findByRole('heading', { name: 'Athena' });
    // beside the name, which has no plate
    expect(name.nextElementSibling?.textContent).toBe(
      `Joined ${new Date('2026-11-02T10:00:00Z').toLocaleDateString()} · 4 finished games, 1 won.`,
    );
    expect(document.querySelector('.monogram')).toBeNull();
    expect(screen.queryByRole('link', { name: 'Change your name' })).toBeNull();
    const items = within(screen.getByRole('region', { name: 'Finished games' })).getAllByRole('listitem');
    expect(items.map((item) => item.querySelector('.outcome')?.textContent ?? null)).toEqual(['won', 'lost', 'left before the end', null]);
    expect(items.map((item) => item.querySelector('.outcome .winner-mark') !== null)).toEqual([true, false, false, false]);
    expect(within(items[0]).getByText('The humans won')).toBeVisible();
    expect(within(items[0]).getByText(/William Adama/)).toBeVisible();
    expect(within(items[0]).getByRole('link', { name: 'Game g1' })).toHaveAttribute('href', '/games/g1');
    // a Cylon's token is ringed in red
    expect(items.map((item) => item.querySelector('.history-portrait')?.classList.contains('cylon'))).toEqual([false, true, false, false]);
    expect(within(items[1]).getByText(/Cylon/)).toBeVisible();
    // an abandoned game reveals nothing, and this one ended before the seat picked a character
    expect(within(items[3]).getByText('Abandoned')).toBeVisible();
    expect(within(items[3]).getByText(/Seat 3/)).toBeVisible();
  });

  it('lists the games he plays above the finished ones, with the character each seat plays and nothing hidden', async () => {
    stubServer('helo');
    renderPage();

    const ongoing = await screen.findByRole('region', { name: 'Ongoing games' });
    const finished = screen.getByRole('region', { name: 'Finished games' });
    expect(ongoing.compareDocumentPosition(finished) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    const [game] = within(ongoing).getAllByRole('listitem');
    expect(within(game).getByRole('link', { name: 'Game g5' })).toHaveAttribute('href', '/games/g5');
    expect(within(game).getByText('running')).toBeVisible();
    expect(within(game).getByText(/Sharon "Boomer" Valerii · Earth · 4 players · turn 6/)).toBeVisible();
    // a running game hides who is a Cylon and who wins
    expect(game.querySelector('.history-portrait')).not.toHaveClass('cylon');
    expect(game.querySelector('.outcome')).toBeNull();
  });

  it('tells how fast he responds by email, once he completed such a game', async () => {
    stubServer('helo', { averagePbemResponseSeconds: 5 * 3600 + 12 * 60 + 30 });
    renderPage();

    expect(await screen.findByText('Average PBEM response time: 5 hours 12 minutes')).toBeVisible();
  });

  it('leads its own user to where he changes his name', async () => {
    stubServer('athena');
    renderPage();

    expect(await screen.findByRole('link', { name: 'Change your name' })).toHaveAttribute('href', '/settings');
  });
});
