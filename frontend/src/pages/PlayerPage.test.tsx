import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { FinishedGame, Profile } from '../api/queries';
import { sentStatistics } from '../test/statistics';
import { PlayerPage } from './PlayerPage';

const played = (id: string, overrides: Partial<FinishedGame>): FinishedGame => ({
  id,
  name: `Game ${id}`,
  objective: 'KOBOL',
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
  statistics: sentStatistics({
    KOBOL: {
      sandboxes: 2,
      regular: {
        left: 1,
        playedIn: 3,
        table: { games: 3, humanWins: 2, lengths: { 15: 3 } },
        results: { won: { HUMAN: 2 }, lost: { CYLON: 1 } },
        play: { locationsActivated: { COMMAND: 9 }, characters: { WILLIAM_ADAMA: 2, SHARON_ATHENA_AGATHON: 1 } },
      },
    },
  }),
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
    played('g4', { character: null, won: null, cylon: null, playerNumber: 3 }),
  ],
};

function stubServer(me: string, profile: Partial<Profile> = {}) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => {
      if (path === '/api/users/athena') {
        return new Response(JSON.stringify({ ...athena, ...profile }), { status: 200 });
      }
      if (path === '/api/statistics') {
        const site = sentStatistics({ KOBOL: { regular: { playedIn: 10, table: { games: 2 }, play: { locationsActivated: { COMMAND: 20 } } } } });
        return new Response(JSON.stringify(site), { status: 200 });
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

    expect(await screen.findByRole('heading', { name: 'Athena' })).toBeVisible();
    expect(screen.getByText(`Joined ${new Date('2026-11-02T10:00:00Z').toLocaleDateString()}`)).toBeVisible();
    expect(screen.queryByRole('link', { name: 'Change your name' })).toBeNull();
    const items = within(screen.getByRole('region', { name: 'Finished games' })).getAllByRole('listitem');
    expect(items.map((item) => item.querySelector('.outcome')?.textContent ?? null)).toEqual(['won', 'lost', 'left before the end', null]);
    expect(within(items[0]).getByText('The humans won')).toBeVisible();
    expect(within(items[0]).getByText(/William Adama/)).toBeVisible();
    expect(within(items[0]).getByRole('link', { name: 'Game g1' })).toHaveAttribute('href', '/games/g1');
    expect(within(items[1]).getByText(/Cylon/)).toBeVisible();
    // a game of an older version doesn't tell the character
    expect(within(items[3]).getByText(/Seat 3/)).toBeVisible();
  });

  it('lists the games he plays, with the character each seat plays and nothing hidden', async () => {
    stubServer('helo');
    renderPage();

    const ongoing = await screen.findByRole('region', { name: 'Ongoing games' });
    const [game] = within(ongoing).getAllByRole('listitem');
    expect(within(game).getByRole('link', { name: 'Game g5' })).toHaveAttribute('href', '/games/g5');
    expect(within(game).getByText('running')).toBeVisible();
    expect(within(game).getByText(/Sharon "Boomer" Valerii · Earth · 4 players · turn 6/)).toBeVisible();
    // a running game hides who is a Cylon and who wins
    expect(game.querySelector('.history-portrait')).not.toHaveClass('cylon');
    expect(game.querySelector('.outcome')).toBeNull();
  });

  it('shows what his games come to, against the average of the site', async () => {
    stubServer('helo');
    renderPage();

    const results = within(await screen.findByRole('region', { name: 'Results' }));
    expect(results.getByText('won and 1 lost, of 3 finished games')).toBeVisible();
    expect(results.getByText('Left before the end')).toBeVisible();
    expect(results.queryByText('Vacant seats filled')).toBeNull();
    expect(await results.findByText('site’s average')).toBeVisible();
    const play = within(screen.getByRole('region', { name: 'Play' }));
    expect(play.getByText('site’s average')).toBeInTheDocument();
    expect(play.getByText('locations activated, 3.0 per game, 50% above the site’s average of 2.0')).toBeVisible();
    expect(play.getByText('Command').closest('li')).toHaveAttribute('data-tip', expect.stringContaining('site’s average: 2.0'));
    fireEvent.click(screen.getByRole('tab', { name: 'Characters and titles' }));
    fireEvent.click(screen.getByRole('button', { name: 'Sharon "Athena" Agathon' }));
    expect(screen.getByText('Played in 1 game, 33%. Won none of them.')).toBeVisible();
  });

  it('has no statistics before his first game', async () => {
    stubServer('helo', { games: [], statistics: sentStatistics({}) });
    renderPage();

    expect(await screen.findByText(/No finished games yet\.$/)).toBeVisible();
    expect(screen.queryByRole('region', { name: 'Results' })).toBeNull();
    expect(screen.queryByRole('combobox')).toBeNull();
  });

  it('tells of the games he only left', async () => {
    stubServer('helo', { games: [], statistics: sentStatistics({ EARTH: { regular: { left: 2 } } }) });
    renderPage();

    const results = within(await screen.findByRole('region', { name: 'Results' }));
    expect(results.getByText('No finished games here yet.')).toBeVisible();
    expect(results.getByText('Left before the end').nextSibling).toHaveTextContent('2');
    expect(screen.queryByRole('region', { name: 'Play' })).toBeNull();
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
