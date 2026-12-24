import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { GameSummary, Games, LastGame } from '../api/queries';
import { PlayPage } from './PlayPage';

const game = (id: string, name: string, mode: 'STANDARD' | 'SANDBOX', participant: boolean, changes: Partial<GameSummary> = {}): GameSummary => ({
  id,
  name,
  status: 'RUNNING',
  mode,
  turn: 3,
  hostUserId: 'adama',
  hostName: 'Adama',
  players: 4,
  seats: 4,
  participant,
  myPlayerNumber: participant ? 1 : null,
  waitingForMe: false,
  updatedAt: '2026-11-26T12:00:00Z',
  openable: true,
  vacantSeats: 0,
  createdAt: '2026-11-26T11:00:00Z',
  practice: false,
  pace: 'PBEM',
  newChat: false,
  objective: 'KOBOL',
  character: null,
  waitingFor: null,
  waitingForCount: 0,
  ...changes,
});

const lobby = (id: string, name: string, createdAt: string, changes: Partial<GameSummary> = {}) =>
  game(id, name, 'STANDARD', false, { status: 'LOBBY', turn: 0, players: 2, seats: 7, vacantSeats: 5, createdAt, ...changes });

const lastGame: LastGame = {
  id: 'g0',
  name: 'Kobol',
  objective: 'KOBOL',
  winnerTeam: 'CYLONS',
  turn: 14,
  playerCount: 3,
  endedAt: '2026-11-25T20:00:00Z',
  seats: [
    { playerNumber: 1, userId: 'adama', name: 'Adama', character: 'WILLIAM_ADAMA', won: false, cylon: false },
    { playerNumber: 2, userId: 'tigh', name: 'Tigh', character: 'SAUL_TIGH', won: true, cylon: true },
    { playerNumber: 3, userId: null, name: null, character: 'LAURA_ROSLIN', won: false, cylon: false },
  ],
};

// refusal: the server's answer to hosting
function stubServer(games: Omit<Games, 'online'> & Partial<Games>, name = 'Starbuck', refusal?: string) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string, init?: RequestInit) => {
      if (path === '/api/games' && init?.method === 'POST' && refusal) {
        return new Response(JSON.stringify({ message: refusal }), { status: 400 });
      }
      if (path === '/api/games') {
        return new Response(JSON.stringify({ online: [], ...games }), { status: 200 });
      }
      if (path === '/api/me') {
        return new Response(JSON.stringify({ id: 'u1', name, settings: {} }), { status: 200 });
      }
      return new Response('[]', { status: 200 });
    }),
  );
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.useRealTimers();
});

// the names the page sent to a path
function posted(path: string): string[] {
  return vi
    .mocked(fetch)
    .mock.calls.filter(([to, init]) => to === path && init?.method === 'POST')
    .map(([, init]) => JSON.parse(String((init as RequestInit).body)).name);
}

function renderPage() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter>
        <PlayPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('the play page', () => {
  it('asks a user still named "Pilot …", in any case, to change his name in the settings, its ✕ first', async () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame: null }, 'pILOT 4821');
    renderPage();

    const tip = await screen.findByRole('dialog', { name: 'Choose your name' });
    expect(tip).toHaveTextContent('You fly as pILOT 4821');
    // the keys go into it, not onto its ✕
    expect(tip).toHaveFocus();
    const close = within(tip).getAllByRole('button')[0];
    expect(close).toHaveAccessibleName('Close');
    expect(close).toHaveClass('modal-close');
    expect(close.compareDocumentPosition(within(tip).getByRole('heading')) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(within(tip).getByRole('link', { name: 'Go to settings' })).toHaveAttribute('href', '/settings');

    fireEvent.click(close);

    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('gives no tip to a user who has a name of his own', async () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame: null }, 'Starbuck the pilot');
    renderPage();
    await vi.waitFor(() => expect(vi.mocked(fetch).mock.calls.some(([path]) => path === '/api/me')).toBe(true));
    await act(() => new Promise((resolve) => setTimeout(resolve, 10)));

    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('asks for the name of a game to host in a modal, its ✕ first, and hosts it only by a name of 8 characters, the spaces around it not counted', async () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame: null });
    renderPage();
    const lobbies = within(screen.getByRole('region', { name: 'All games' }));
    // no field beside the button
    expect(lobbies.queryByRole('textbox')).toBeNull();

    fireEvent.click(lobbies.getByRole('button', { name: 'Host a game' }));

    const dialog = screen.getByRole('dialog', { name: 'Host a game' });
    const close = within(dialog).getAllByRole('button')[0];
    expect(close).toHaveAccessibleName('Close');
    expect(close).toHaveClass('modal-close');
    const field = within(dialog).getByLabelText<HTMLInputElement>('Game name');
    expect(field).toHaveFocus();
    expect(field).toHaveValue('');
    fireEvent.change(field, { target: { value: '  Short   ' } });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Host' }));

    expect(field.validity.valid).toBe(false);
    expect(field.validationMessage).toBe('A game name has at least 8 characters');
    expect(posted('/api/games')).toEqual([]);
    fireEvent.change(field, { target: { value: 'Galactica' } });
    expect(field.validity.valid).toBe(true);
    fireEvent.click(within(dialog).getByRole('button', { name: 'Host' }));

    await vi.waitFor(() => expect(posted('/api/games')).toEqual(['Galactica']));
  });

  it('closes the name of a game to host by its ✕ or a click outside, but not by a press in its field let go outside, and hosts nothing', () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame: null });
    renderPage();
    const host = screen.getByRole('button', { name: 'Host a game' });

    fireEvent.click(host);
    fireEvent.click(within(screen.getByRole('dialog', { name: 'Host a game' })).getByRole('button', { name: 'Close' }));
    expect(screen.queryByRole('dialog')).toBeNull();

    fireEvent.click(host);
    const dialog = screen.getByRole('dialog', { name: 'Host a game' });
    fireEvent.pointerDown(within(dialog).getByLabelText('Game name'));
    fireEvent.click(dialog);
    expect(screen.getByRole('dialog', { name: 'Host a game' })).toBe(dialog);
    fireEvent.pointerDown(dialog);
    fireEvent.click(dialog);
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(posted('/api/games')).toEqual([]);
  });

  it("shows the server's refusal to host in the modal, and not once it opens again", async () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame: null }, 'Starbuck', 'A name has at most 60 characters');
    renderPage();
    const host = screen.getByRole('button', { name: 'Host a game' });

    fireEvent.click(host);
    const dialog = screen.getByRole('dialog', { name: 'Host a game' });
    fireEvent.change(within(dialog).getByLabelText('Game name'), { target: { value: 'Galactica' } });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Host' }));

    expect(await within(dialog).findByText('A name has at most 60 characters')).toHaveClass('error');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Close' }));
    fireEvent.click(host);
    expect(within(screen.getByRole('dialog', { name: 'Host a game' })).queryByText('A name has at most 60 characters')).toBeNull();
  });

  it('asks for the name of a practice game, suggesting none, and opens its lobby only by a name of 8 characters', async () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame: null });
    renderPage();
    const myGames = within(screen.getByRole('region', { name: 'My games' }));
    await vi.waitFor(() => expect(vi.mocked(fetch).mock.calls.some(([path]) => path === '/api/me')).toBe(true));
    // the user's name has come in, and still names nothing
    await act(() => new Promise((resolve) => setTimeout(resolve, 10)));

    fireEvent.click(myGames.getByRole('button', { name: 'Practice vs bots' }));

    const dialog = screen.getByRole('dialog', { name: 'Practice vs bots' });
    const field = within(dialog).getByLabelText<HTMLInputElement>('Game name');
    expect(field).toHaveValue('');
    expect(field).toHaveFocus();
    fireEvent.click(within(dialog).getByRole('button', { name: 'Practice' }));
    expect(field.validationMessage).toBe('A game name has at least 8 characters');
    expect(posted('/api/practice')).toEqual([]);

    fireEvent.change(field, { target: { value: 'Toaster drill' } });
    fireEvent.click(within(dialog).getByRole('button', { name: 'Practice' }));

    await vi.waitFor(() => expect(posted('/api/practice')).toEqual(['Toaster drill']));
  });

  it('lists who is online over the chat, each name a link to his page, the user himself among them', async () => {
    const online = [{ id: 'adama', name: 'Adama' }, { id: 'u1', name: 'Starbuck' }];
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame: null, online });
    renderPage();

    const chat = within(screen.getByRole('region', { name: 'Chat' }));
    const names = within(await chat.findByRole('list', { name: 'Online' })).getAllByRole('link');
    expect(names.map((name) => [name.textContent, name.getAttribute('href')])).toEqual([
      ['Adama', '/users/adama'],
      ['Starbuck', '/users/u1'],
    ]);
    expect(chat.getByText('2 online')).toBeVisible();
    await vi.waitFor(() => expect(names.map((name) => name.classList.contains('me'))).toEqual([false, true]));
  });

  it('offers practice vs bots and a new sandbox side by side, each explained by its tip', () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame: null });
    renderPage();
    const myGames = within(screen.getByRole('region', { name: 'My games' }));

    const practice = myGames.getByRole('button', { name: 'Practice vs bots' });
    const sandbox = myGames.getByRole('link', { name: 'New sandbox' });
    expect(sandbox).toHaveAttribute('href', '/sandbox/new');
    expect(practice.closest('.panel-tools')).toBe(sandbox.closest('.panel-tools'));
    expect(practice).toHaveAccessibleDescription(/^A lobby of yours with two bots/);
    expect(sandbox).toHaveAccessibleDescription(/^A game of your own to try things out/);
    expect(screen.queryByRole('button', { name: /^What is/ })).toBeNull();
    expect(screen.queryByRole('region', { name: 'My sandboxes' })).toBeNull();
  });

  it('marks my games whose chat has something new, among my games alone', async () => {
    const galactica = game('g1', 'Galactica', 'STANDARD', true, { newChat: true });
    const pegasus = game('g2', 'Pegasus', 'STANDARD', true);
    stubServer({ open: [], mine: [galactica, pegasus], running: [galactica, pegasus], sandboxes: [], lastGame: null });
    renderPage();

    const myGames = within(await screen.findByRole('region', { name: 'My games' }));
    const row = (await myGames.findByRole('link', { name: 'Galactica' })).closest('li')!;
    const mark = within(row).getByRole('img', { name: 'new chat message' });
    expect(mark).toHaveClass('badge', 'alert');
    expect(mark).toHaveAttribute('title', 'new chat message');
    expect(screen.getAllByRole('img', { name: 'new chat message' })).toHaveLength(1);
  });

  it('lists my sandboxes among my games, each with a chip that says so', async () => {
    const scenario = game('s1', 'Scenario', 'SANDBOX', true);
    stubServer({ mine: [scenario, game('g1', 'Galactica', 'STANDARD', true)], open: [], running: [], sandboxes: [scenario], lastGame: null });
    renderPage();
    const myGames = within(screen.getByRole('region', { name: 'My games' }));

    const row = async (name: string) => (await myGames.findByRole('link', { name })).closest('li') as HTMLElement;
    expect(within(await row('Scenario')).getByText('sandbox')).toHaveClass('status-chip', 'sandbox');
    expect(within(await row('Galactica')).queryByText('sandbox')).toBeNull();
    // the active sandboxes are all sandboxes
    const active = within(screen.getByRole('region', { name: 'Active sandboxes' }));
    expect(within((await active.findByRole('link', { name: 'Scenario' })).closest('li')!).queryByText('sandbox')).toBeNull();
  });

  it('shows the practice games among all games while no other game is open or running, each with a chip that says so', async () => {
    const drill = game('p1', 'Toaster drill', 'STANDARD', true, { practice: true });
    stubServer({ mine: [drill], open: [{ ...lobby('p2', 'Bot lobby', '2026-11-26T14:00:00Z'), practice: true }], running: [drill], sandboxes: [], lastGame: null });
    renderPage();
    const all = within(screen.getByRole('region', { name: 'All games' }));

    const running = within(all.getByRole('region', { name: 'Running games' }));
    expect(within((await running.findByRole('link', { name: 'Toaster drill' })).closest('li')!).getByText('practice')).toHaveClass('status-chip', 'practice');
    expect(within(all.getByRole('region', { name: 'Open lobbies' })).getByRole('link', { name: 'Bot lobby' })).toBeVisible();
    expect(all.getByRole('button', { name: 'Hide practice games' })).toBeVisible();
    const mine = within(screen.getByRole('region', { name: 'My games' }));
    expect(within(mine.getByRole('link', { name: 'Toaster drill' }).closest('li')!).getByText('practice')).toBeVisible();
  });

  it('tells the type of every standard game by a chip, a live one with the dot of a user who is there', async () => {
    const live = game('g2', 'Pegasus', 'STANDARD', true, { pace: 'LIVE' });
    const byEmail = game('g3', 'Galactica', 'STANDARD', false);
    const drill = game('p1', 'Toaster drill', 'STANDARD', true, { practice: true });
    const sandbox = game('s1', 'Scenario', 'SANDBOX', true);
    stubServer({
      mine: [live, drill, sandbox],
      open: [lobby('l1', 'Caprica', '2026-11-26T14:00:00Z', { pace: 'LIVE' })],
      running: [live, byEmail],
      sandboxes: [sandbox],
      lastGame: null,
    });
    renderPage();
    const mine = within(screen.getByRole('region', { name: 'My games' }));
    const all = within(screen.getByRole('region', { name: 'All games' }));
    await mine.findByRole('link', { name: 'Pegasus' });
    const chips = (list: typeof all, name: string) =>
      [...list.getByRole('link', { name }).closest('.game-name')!.querySelectorAll('.status-chip')].map((chip) => chip.textContent);

    expect(chips(mine, 'Pegasus')).toEqual(['live']);
    expect(chips(mine, 'Toaster drill')).toEqual(['practice']);
    expect(chips(mine, 'Scenario')).toEqual(['sandbox']);
    expect(chips(all, 'Caprica')).toEqual(['live']);
    expect(chips(all, 'Pegasus')).toEqual(['live']);
    expect(chips(all, 'Galactica')).toEqual(['pbem']);
    expect(chips(all, 'Scenario')).toEqual([]);
    expect(all.getAllByText('live')[0].querySelector('.presence.online')).not.toBeNull();
    expect(all.getByText('pbem').querySelector('.presence')).toBeNull();
  });

  it('hides the practice games among all games while another game is open or running, never among mine, until asked', async () => {
    const drill = game('p1', 'Toaster drill', 'STANDARD', true, { practice: true });
    for (const others of [{ open: [lobby('l1', 'Caprica', '2026-11-26T14:00:00Z')], running: [drill] }, { open: [], running: [drill, game('g2', 'Pegasus', 'STANDARD', false)] }]) {
      stubServer({ mine: [drill], ...others, sandboxes: [], lastGame: null });
      renderPage();
      const all = within(screen.getByRole('region', { name: 'All games' }));
      const mine = within(screen.getByRole('region', { name: 'My games' }));

      expect(await mine.findByRole('link', { name: 'Toaster drill' })).toBeVisible();
      expect(all.queryByRole('link', { name: 'Toaster drill' })).toBeNull();

      fireEvent.click(all.getByRole('button', { name: 'Show practice games' }));

      expect(within(all.getByRole('region', { name: 'Running games' })).getByRole('link', { name: 'Toaster drill' })).toBeVisible();

      fireEvent.click(all.getByRole('button', { name: 'Hide practice games' }));

      expect(all.queryByRole('link', { name: 'Toaster drill' })).toBeNull();
      expect(all.getByRole('button', { name: 'Show practice games' })).toBeVisible();
      cleanup();
      vi.unstubAllGlobals();
    }
  });

  it("links each game by its name, in this tab: a lobby makes the visitor an observer there, someone else's running game is watched", async () => {
    const galactica = game('g1', 'Galactica', 'STANDARD', true);
    const scenario = game('s1', 'Scenario', 'SANDBOX', true);
    stubServer({
      mine: [galactica, scenario],
      open: [lobby('l1', 'Caprica', '2026-11-26T14:00:00Z')],
      running: [galactica, game('g2', 'Pegasus', 'STANDARD', false)],
      sandboxes: [scenario],
      lastGame: null,
    });
    renderPage();

    for (const [list, name, href] of [
      ['My games', 'Galactica', '/games/g1'],
      ['My games', 'Scenario', '/games/s1'],
      ['All games', 'Caprica', '/games/l1'],
      ['Open lobbies', 'Caprica', '/games/l1'],
      ['Running games', 'Galactica', '/games/g1'],
      ['Running games', 'Pegasus', '/games/g2'],
      ['Active sandboxes', 'Scenario', '/games/s1'],
    ]) {
      const link = await within(screen.getByRole('region', { name: list })).findByRole('link', { name });
      expect(link).toHaveAttribute('href', href);
      expect(link).not.toHaveAttribute('target');
    }
    expect(screen.queryByRole('link', { name: /^(Open|Join|Observe|Watch)$/ })).toBeNull();
    const caprica = within(screen.getByRole('region', { name: 'Open lobbies' })).getByRole('link', { name: 'Caprica' }).closest('li')!;
    expect(within(caprica).getByRole('link', { name: 'Adama' })).toHaveAttribute('href', '/users/adama');
    // no box for a last game when there is none
    expect(screen.queryByRole('region', { name: 'Last game' })).toBeNull();
  });

  it("lists everyone's sandboxes, and links someone else's to watch it", async () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [game('s2', 'Their scenario', 'SANDBOX', false)], lastGame: null });
    renderPage();

    const sandboxes = screen.getByRole('region', { name: 'Active sandboxes' });
    const link = await within(sandboxes).findByRole('link', { name: 'Their scenario' });
    expect(link).toHaveAttribute('href', '/games/s2');
    expect(within(link.closest('li')!).getByRole('link', { name: 'Adama' })).toHaveAttribute('href', '/users/adama');
  });

  it('hosts from the open lobbies, which go first, the running games under them, then the active sandboxes', async () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame: null });
    renderPage();

    const lobbies = screen.getByRole('region', { name: 'All games' });
    expect(within(lobbies).getByRole('button', { name: 'Host a game' })).toBeVisible();
    expect(within(screen.getByRole('region', { name: 'My games' })).queryByRole('button', { name: 'Host a game' })).toBeNull();
    const open = within(lobbies).getByRole('region', { name: 'Open lobbies' });
    const running = within(lobbies).getByRole('region', { name: 'Running games' });
    const sandboxes = within(lobbies).getByRole('region', { name: 'Active sandboxes' });
    expect(within(open).getByText('No lobby is open right now.')).toBeVisible();
    expect(open.compareDocumentPosition(running) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(running.compareDocumentPosition(sandboxes) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(await within(running).findByText('No game is running right now.')).toBeVisible();
    expect(within(sandboxes).getByText('No sandbox is active right now.')).toBeVisible();
  });

  it('shows how long ago a lobby was created and a game had its last move, and its badges at its right, the status last', async () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime('2026-11-26T15:00:00Z');
    stubServer({
      mine: [game('s1', 'Scenario', 'SANDBOX', true, { updatedAt: '2026-11-26T14:59:30Z' })],
      open: [lobby('l1', 'Caprica', '2026-11-26T14:55:00Z')],
      running: [game('g2', 'Pegasus', 'STANDARD', false, { vacantSeats: 1 }), game('g3', 'Kobol', 'STANDARD', false, { vacantSeats: 2 })],
      sandboxes: [],
      lastGame: null,
    });
    renderPage();

    const row = async (name: string) => (await screen.findByRole('link', { name })).closest('li') as HTMLElement;
    expect(within(await row('Caprica')).getByText('created 5 minutes ago')).toHaveAttribute('dateTime', '2026-11-26T14:55:00Z');
    expect(within(await row('Scenario')).getByText('last active just now')).toBeVisible();
    const pegasus = await row('Pegasus');
    expect(within(pegasus).getByText('last active 3 hours ago')).toBeVisible();
    const badges = [...(pegasus.querySelector('.game-actions')?.children ?? [])].map((badge) => badge.textContent);
    expect(badges).toEqual(['vacant seat', 'running']);
    expect(within(await row('Kobol')).getByText('2 vacant seats')).toBeVisible();
  });

  it("shows a lobby's players of its seats, the closed ones left out, and its vacant seats, a running game's players alone", async () => {
    stubServer({
      mine: [],
      open: [
        lobby('l1', 'Caprica', '2026-11-26T14:55:00Z', { players: 3, seats: 6, vacantSeats: 3 }),
        lobby('l2', 'Picon', '2026-11-26T14:50:00Z', { players: 4, seats: 4, vacantSeats: 0 }),
      ],
      running: [game('g2', 'Pegasus', 'STANDARD', false)],
      sandboxes: [],
      lastGame: null,
    });
    renderPage();

    const row = async (name: string) => (await screen.findByRole('link', { name })).closest('li') as HTMLElement;
    const caprica = await row('Caprica');
    expect(caprica.querySelector('.game-facts')).toHaveTextContent(/^Kobol · 3\/6 players · host Adama · created /);
    expect(within(caprica).getByText('3 vacant seats')).toBeVisible();
    const picon = await row('Picon');
    expect(picon.querySelector('.game-facts')).toHaveTextContent(/^Kobol · 4\/4 players/);
    expect(within(picon).queryByText(/vacant seat/)).toBeNull();
    expect((await row('Pegasus')).querySelector('.game-facts')).toHaveTextContent(/^Kobol · 4 players · turn 3 · last active /);
  });

  it("tells each game's objective, and the host of a lobby or a sandbox, never of a running game", async () => {
    const pegasus = game('g2', 'Pegasus', 'STANDARD', true, { objective: 'IONIAN_NEBULA' });
    stubServer({
      mine: [pegasus],
      open: [lobby('l1', 'Caprica', '2026-11-26T14:55:00Z', { objective: 'EARTH' })],
      running: [pegasus],
      sandboxes: [game('s1', 'Scenario', 'SANDBOX', false)],
      lastGame: null,
    });
    renderPage();

    const facts = async (list: string, name: string) =>
      (await within(screen.getByRole('region', { name: list })).findByRole('link', { name })).closest('li')!.querySelector('.game-facts');
    expect(await facts('Open lobbies', 'Caprica')).toHaveTextContent(/^Earth · .* · host Adama/);
    expect(await facts('Active sandboxes', 'Scenario')).toHaveTextContent(/^Kobol · .* · host Adama/);
    for (const list of ['My games', 'Running games']) {
      expect(await facts(list, 'Pegasus')).toHaveTextContent(/^Ionian Nebula · /);
      expect(await facts(list, 'Pegasus')).not.toHaveTextContent('Adama');
    }
  });

  it('shows the character I play among my games alone, an empty ring where I play none yet', async () => {
    const galactica = game('g1', 'Galactica', 'STANDARD', true, { character: 'LAURA_ROSLIN' });
    stubServer({
      mine: [galactica, lobby('l1', 'Caprica', '2026-11-26T14:55:00Z')],
      open: [],
      running: [galactica],
      sandboxes: [],
      lastGame: null,
    });
    renderPage();

    const row = async (list: string, name: string) =>
      (await within(screen.getByRole('region', { name: list })).findByRole('link', { name })).closest('li')!;
    const mine = await row('My games', 'Galactica');
    expect(mine.querySelector('.history-portrait img')).toHaveAttribute('alt', 'Laura Roslin');
    expect(mine.querySelector('.game-facts')).toHaveTextContent(/^Kobol · /);
    expect(mine.querySelector('.game-facts')).not.toHaveTextContent('Laura Roslin');
    expect((await row('My games', 'Caprica')).querySelector('.history-portrait')).toBeEmptyDOMElement();
    const listed = await row('Running games', 'Galactica');
    expect(listed.querySelector('.history-portrait')).toBeNull();
    expect(listed).not.toHaveTextContent('Laura Roslin');
  });

  it('names whom a running game waits for by his character, his seat while it is vacant, and nobody while it asks in secret', async () => {
    stubServer({
      mine: [],
      open: [lobby('l1', 'Caprica', '2026-11-26T14:55:00Z')],
      running: [
        game('g1', 'Galactica', 'STANDARD', false, { waitingFor: { playerNumber: 2, userId: 'tigh', name: 'Tigh', character: 'SAUL_TIGH' } }),
        game('g2', 'Pegasus', 'STANDARD', false, { waitingFor: { playerNumber: 3, userId: null, name: null, character: 'LAURA_ROSLIN' } }),
        game('g3', 'Setup', 'STANDARD', false, { waitingFor: { playerNumber: 1, userId: 'helo', name: 'Helo', character: null } }),
        game('g4', 'Secret', 'STANDARD', false),
        game('g5', 'Picks', 'STANDARD', false, { waitingForCount: 3 }),
      ],
      sandboxes: [game('s1', 'Scenario', 'SANDBOX', false)],
      lastGame: null,
    });
    renderPage();

    const facts = async (name: string) => (await screen.findByRole('link', { name })).closest('li')!.querySelector<HTMLElement>('.game-facts')!;
    const galactica = await facts('Galactica');
    expect(galactica).toHaveTextContent(/ · waiting for Tigh$/);
    const tigh = within(galactica).getByRole('link', { name: 'Tigh' });
    expect(tigh).toHaveAttribute('href', '/users/tigh');
    expect(tigh.querySelector('.history-portrait img')).toHaveAttribute('alt', 'Saul Tigh');
    const pegasus = await facts('Pegasus');
    expect(pegasus).toHaveTextContent(/ · waiting for Seat 3$/);
    expect(pegasus.querySelector('.history-portrait img')).toHaveAttribute('alt', 'Laura Roslin');
    const setup = await facts('Setup');
    expect(setup).toHaveTextContent(/ · waiting for Helo$/);
    expect(setup.querySelector('.history-portrait')).toBeNull();
    expect(await facts('Secret')).toHaveTextContent(/ · waiting for someone$/);
    expect(await facts('Picks')).toHaveTextContent(/ · waiting for 3 players$/);
    expect(await facts('Caprica')).not.toHaveTextContent('waiting');
    expect(await facts('Scenario')).not.toHaveTextContent('waiting');
  });

  it('shows the beta and the Discord together in one box under the title, and the last game in its own box under it', async () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame });
    renderPage();

    const last = await screen.findByRole('region', { name: 'Last game' });
    const announcements = screen.getByRole('region', { name: 'Announcements' });
    expect(announcements.compareDocumentPosition(last) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(announcements.contains(last)).toBe(false);
    expect([...announcements.querySelectorAll('.notice-kicker')].map((kicker) => kicker.textContent)).toEqual(['Beta', 'Discord']);
    expect(announcements).toHaveTextContent('a game may need to be deleted, even if it is unfinished');
    expect(within(announcements).getByRole('link', { name: 'Join the Discord' })).toHaveAttribute('href', 'https://discord.gg/Uen76Q3rN');
    // nothing rotates or is hidden any more
    expect(within(announcements).queryByRole('button')).toBeNull();
    expect(document.querySelector('[inert]')).toBeNull();
  });

  it("announces the site's last game above the panels, its winners and its Cylons marked", async () => {
    stubServer({ mine: [], open: [], running: [], sandboxes: [], lastGame });
    renderPage();

    const last = await screen.findByRole('region', { name: 'Last game' });
    expect(last.compareDocumentPosition(screen.getByRole('region', { name: 'My games' })) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(within(last).getByRole('link', { name: 'Kobol' })).toHaveAttribute('href', '/games/g0');
    expect(within(last).getByText('The Cylons won')).toBeVisible();
    const seats = within(last).getAllByRole('listitem');
    expect(seats.map((seat) => seat.className)).toEqual(['', 'won', '']);
    expect(within(seats[1]).getByRole('link', { name: 'Tigh' })).toHaveAttribute('href', '/users/tigh');
    // the winners' trophy
    expect(seats.map((seat) => within(seat).queryByRole('img', { name: 'Winner' }) !== null)).toEqual([false, true, false]);
    expect(seats[1].querySelector('.history-portrait')).toHaveClass('cylon');
    expect(seats[0].querySelector('.history-portrait')).not.toHaveClass('cylon');
    // left vacant at the end
    expect(within(seats[2]).getByText('Seat 3')).toBeVisible();
  });
});
