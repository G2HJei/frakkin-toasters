import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Customization, FinishedGame, Profile, Standing } from '../api/queries';
import { NOTHING_CHOSEN } from '../test/profile';
import { sentStatistics } from '../test/statistics';
import { Achievement_VALUES, type Achievement } from '../wire/types';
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
  eliminated: false,
  won: true,
  cylon: false,
  ...overrides,
});

const athena: Profile = {
  achievements: [],
  averagePbemResponseSeconds: null,
  customization: NOTHING_CHOSEN,
  unlocks: null,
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
      eliminated: false,
    },
  ],
  games: [
    played('g1', {}),
    played('g2', { character: 'SHARON_ATHENA_AGATHON', won: false, cylon: true }),
    played('g3', { heldToTheEnd: false, character: 'LEE_APOLLO_ADAMA' }),
    played('g4', { character: null, won: null, cylon: null, playerNumber: 3 }),
  ],
};

// what the page asked the server to keep
const saved: Customization[] = [];

function stubServer(me: string, profile: Partial<Profile> = {}) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string, init?: RequestInit) => {
      if (path === '/api/me/profile' && init?.method === 'PUT') {
        saved.push(JSON.parse(String(init.body)));
        return new Response(String(init.body), { status: 200 });
      }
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

afterEach(() => {
  vi.unstubAllGlobals();
  saved.length = 0;
});

function renderPage(tab = '') {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[`/users/athena${tab && `?tab=${tab}`}`]}>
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
    expect(screen.getByText('Joined').nextSibling).toHaveTextContent(new Date('2026-11-02T10:00:00Z').toLocaleDateString());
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

  it('opens on the profile and leads to the other tabs', async () => {
    stubServer('helo');
    renderPage();

    expect(await screen.findByRole('tab', { name: 'Profile' })).toHaveAttribute('aria-selected', 'true');
    expect(screen.queryByRole('region', { name: 'Results' })).toBeNull();
    fireEvent.click(screen.getByRole('tab', { name: 'Statistics' }));
    expect(screen.getByRole('region', { name: 'Results' })).toBeVisible();
    expect(screen.queryByRole('region', { name: 'Finished games' })).toBeNull();
  });

  it('shows what his games come to, against the average of the site', async () => {
    stubServer('helo');
    renderPage('statistics');

    const results = within(await screen.findByRole('region', { name: 'Results' }));
    expect(results.getByText('won and 1 lost, of 3 finished games')).toBeVisible();
    expect(results.getByText('Left before the end')).toBeVisible();
    expect(results.queryByText('Vacant seats filled')).toBeNull();
    expect(await results.findByText('Frakkin Toasters average')).toBeVisible();
    const play = within(screen.getByRole('region', { name: 'Play' }));
    expect(play.getByText('locations activated, 3.0 per game, 50% above the Frakkin Toasters average of 2.0')).toBeVisible();
    expect(play.getByText('Command').closest('li')).toHaveAttribute('data-tip', expect.stringContaining('Frakkin Toasters average: 2.0'));
    fireEvent.click(screen.getByRole('tab', { name: 'Characters and titles' }));
    fireEvent.click(screen.getByRole('button', { name: 'Sharon "Athena" Agathon' }));
    expect(screen.getByText('Played in 1 game, 33%. Won none of them.')).toBeVisible();
  });

  it('has no statistics before his first game', async () => {
    stubServer('helo', { games: [], statistics: sentStatistics({}) });
    renderPage('statistics');

    expect(await screen.findByText(/No finished games yet\.$/)).toBeVisible();
    expect(screen.queryByRole('region', { name: 'Results' })).toBeNull();
    expect(screen.queryByRole('combobox')).toBeNull();
  });

  it('tells of the games he only left', async () => {
    stubServer('helo', { games: [], statistics: sentStatistics({ EARTH: { regular: { left: 2 } } }) });
    renderPage('statistics');

    const results = within(await screen.findByRole('region', { name: 'Results' }));
    expect(results.getByText('No finished games here yet.')).toBeVisible();
    expect(results.getByText('Left before the end').nextSibling).toHaveTextContent('2');
    expect(screen.queryByRole('region', { name: 'Play' })).toBeNull();
  });

  it('shows his own achievements with the locked ones, how far each is, and the group he switches to', async () => {
    const standings = Achievement_VALUES.map((achievement) => ({ achievement, tier: 0, at: null, count: 0 }));
    const earned: Partial<Record<Achievement, Partial<Standing>>> = {
      CHAIN_OF_COMMAND: { tier: 3, count: 7 },
      WILLIAM_ADAMA: { tier: 1, count: 3 },
      FALLING_STARS: { tier: 3, count: 12 },
      JUST_ANOTHER_TUESDAY: { count: 4 },
      THE_GRAND_TOUR: { count: 2 },
    };
    const at = '2026-12-20T18:00:00Z';
    stubServer('athena', { achievements: standings.map((standing) => ({ ...standing, ...earned[standing.achievement], at: earned[standing.achievement]?.tier ? at : null })) });
    renderPage('achievements');

    const rank = within(await screen.findByRole('region', { name: 'Rank' }));
    expect(rank.getByRole('heading', { name: 'Captain' })).toBeVisible();
    expect(rank.getByText('Finish games to climb the military ladder.')).toBeVisible();
    expect(rank.getByText('7/10')).toBeVisible();

    const panel = screen.getByRole('region', { name: 'Achievements' });
    const row = (name: string) => within(panel).getByRole('heading', { name }).closest('li')!;
    expect(panel).toHaveTextContent('1 of 33');
    expect(row('Model Ship, Slightly Broken')).toHaveTextContent(`William AdamaCopper: 1 game · ${new Date(at).toLocaleDateString()}3 of 5 for silver`);
    expect(row('Union Dues')).toHaveTextContent(/Tyrol$/);

    fireEvent.click(within(panel).getByRole('tab', { name: 'Career' }));
    expect(panel).toHaveTextContent('1 of 17');
    expect(row('Falling Stars')).not.toHaveTextContent(' of ');
    expect(row('Just Another Tuesday')).toHaveTextContent('4 of 10 for copper');
    fireEvent.click(within(panel).getByRole('tab', { name: 'Milestones' }));
    expect(row('The Grand Tour')).toHaveTextContent('2 of 4');
    expect(screen.queryByText(/Your earlier games count too/)).toBeNull();
  });

  it('tells its own user that his earlier games count with the next one he finishes', async () => {
    stubServer('athena', { achievements: [{ achievement: 'CHAIN_OF_COMMAND', tier: 0, at: null, count: 12 }] });
    renderPage('achievements');

    expect(await screen.findByText(/Your earlier games count too/)).toBeVisible();
    const rank = within(screen.getByRole('region', { name: 'Rank' }));
    expect(rank.getByRole('heading', { name: 'No rank yet' })).toBeVisible();
    expect(rank.queryByText(/^\d+\/\d+$/)).toBeNull();
  });

  it("shows only the unlocked achievements on someone else's page, without how far he is", async () => {
    stubServer('helo', { achievements: [{ achievement: 'CHAIN_OF_COMMAND', tier: 3, at: '2026-12-20T18:00:00Z', count: 7 }, { achievement: 'FALLING_STARS', tier: 1, at: '2026-12-20T18:00:00Z', count: 3 }] });
    renderPage('achievements');

    const panel = await screen.findByRole('region', { name: 'Achievements' });
    expect(within(panel).getAllByRole('tab').map((tab) => tab.textContent)).toEqual(['Career']);
    expect(panel).not.toHaveTextContent(' of ');
    expect(screen.queryByText(/climb the military ladder/)).toBeNull();
  });

  it('has no achievements to show before the first', async () => {
    stubServer('helo');
    renderPage('achievements');

    expect(await screen.findByText('No achievements yet.')).toBeVisible();
  });

  it('tells how fast he responds by email, once he completed such a game', async () => {
    stubServer('helo', { averagePbemResponseSeconds: 5 * 3600 + 12 * 60 + 30 });
    renderPage();

    expect((await screen.findByText('Response time')).nextSibling).toHaveTextContent('5 hours 12 minutes');
  });

  it('leads its own user to where he changes his name', async () => {
    stubServer('athena');
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: 'Customize' }));
    fireEvent.click(screen.getByRole('tab', { name: 'About you' }));
    expect(screen.getByRole('link', { name: 'Change your name' })).toHaveAttribute('href', '/settings');
  });

  const earned = (achievement: Achievement, tier: number): Standing => ({ achievement, tier, at: '2026-12-20T18:00:00Z', count: tier });

  it('shows what someone chose for his page, and neither what is empty nor what is locked', async () => {
    stubServer('helo', { achievements: [earned('CHAIN_OF_COMMAND', 3), earned('FALLING_STARS', 2)], customization: { ...NOTHING_CHOSEN, achievements: ['FALLING_STARS'], bio: 'Night shifts only' } });
    renderPage();

    const file = within(await screen.findByRole('region', { name: 'Personnel file' }));
    expect(file.getByText('Captain')).toBeVisible();
    expect(file.getByText('Night shifts only')).toBeVisible();
    expect(file.getByRole('img', { name: 'Falling Stars' })).toHaveAttribute('data-tip', expect.stringMatching(/^Falling Stars\n.+\nSilver/));
    expect(file.queryByText('Record')).toBeNull();
    expect(file.queryByText('Time zone')).toBeNull();
    expect(file.queryByRole('img', { name: 'Locked slot' })).toBeNull();
    expect(file.queryByRole('button')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Customize' })).toBeNull();
  });

  const unlocks = { achievements: { open: 2, nextAt: 30, have: 25 }, statistics: { open: 1, nextAt: 10, have: 7 } };

  it('shows its own user his free slots, and what opens the next', async () => {
    stubServer('athena', { achievements: [earned('FALLING_STARS', 2)], unlocks, customization: { ...NOTHING_CHOSEN, achievements: ['FALLING_STARS'] } });
    renderPage();

    const file = within(await screen.findByRole('region', { name: 'Personnel file' }));
    expect(await file.findAllByRole('button', { name: 'Choose an achievement' })).toHaveLength(1);
    expect(file.getByRole('img', { name: 'Locked slot' })).toHaveAttribute('data-tip', 'Slot 3 is locked\nIt opens at 30 achievements.\nYou have 25.');
    expect(file.getByRole('button', { name: 'Choose a statistic' })).toBeVisible();
    expect(file.getByText('Finish 10 games to show a second statistic')).toBeVisible();
    expect(file.getByRole('button', { name: 'Add a short bio' })).toBeVisible();
  });

  it('shows what he chooses at once, up to his slots, and saves all of it together', async () => {
    const achievements = [earned('FALLING_STARS', 2), earned('WILLIAM_ADAMA', 1), earned('SAUL_TIGH', 1), { ...earned('LAURA_ROSLIN', 0), at: null }];
    stubServer('athena', { achievements, unlocks });
    renderPage();
    fireEvent.click(await screen.findByRole('button', { name: 'Choose your portrait' }));

    const panel = within(screen.getByRole('region', { name: 'Customize' }));
    fireEvent.click(panel.getByRole('button', { name: 'Laura Roslin' }));
    expect(panel.getByRole('button', { name: 'Laura Roslin' })).toHaveAttribute('aria-pressed', 'false');
    fireEvent.click(panel.getByRole('button', { name: 'William Adama' }));

    fireEvent.click(panel.getByRole('tab', { name: 'Achievements' }));
    const [first, second, third] = panel.getAllByRole('button', { pressed: false });
    fireEvent.click(second);
    fireEvent.click(first);
    fireEvent.click(third);
    expect(third).toHaveAttribute('aria-disabled', 'true');
    expect(panel.getByText('2 of 2 slots filled. The next slot opens at 30 achievements, you have 25.')).toBeVisible();

    fireEvent.click(panel.getByRole('tab', { name: 'Statistics' }));
    fireEvent.click(panel.getByRole('button', { name: /^Won as a human/ }));
    fireEvent.click(panel.getByRole('tab', { name: 'About you' }));
    fireEvent.change(panel.getByRole('textbox', { name: /Bio/ }), { target: { value: 'Night shifts only' } });
    fireEvent.change(panel.getByRole('combobox', { name: /Time zone/ }), { target: { value: 'America/Toronto' } });
    const file = within(screen.getByRole('region', { name: 'Personnel file' }));
    expect(file.getByText('Night shifts only')).toBeVisible();
    expect(file.getByText('Won as a human')).toBeVisible();
    expect(file.getByText(/^\d\d:\d\d in Toronto$/)).toBeVisible();

    fireEvent.click(panel.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(screen.queryByRole('region', { name: 'Customize' })).toBeNull());
    expect(saved).toHaveLength(1);
    expect(saved[0]).toMatchObject({ portrait: 'WILLIAM_ADAMA', statistics: ['WON_AS_HUMAN'], timeZone: 'America/Toronto', bio: 'Night shifts only' });
    expect(new Set(saved[0].achievements).size).toBe(2);
    expect(file.getByText('Night shifts only')).toBeVisible();
  });

  it('keeps the page as it was when he cancels', async () => {
    stubServer('athena', { customization: { ...NOTHING_CHOSEN, bio: 'Night shifts only' } });
    renderPage();
    fireEvent.click(await screen.findByRole('button', { name: 'Customize' }));
    fireEvent.click(screen.getByRole('tab', { name: 'About you' }));
    fireEvent.change(screen.getByRole('textbox', { name: /Bio/ }), { target: { value: 'Something else' } });
    expect(screen.queryByText('Night shifts only')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(screen.getByText('Night shifts only')).toBeVisible();
    expect(saved).toEqual([]);
  });
});
