import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, useLocation, useNavigate } from 'react-router';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import type { ListedProfile, UserListPage } from '../api/queries';
import { UsersPage } from './UsersPage';

const USERS: ListedProfile[] = [
  { id: 'athena', name: 'Athena', rank: 3, portrait: 'SHARON_ATHENA_AGATHON', achievements: [{ achievement: 'FALLING_STARS', tier: 2 }] },
  { id: 'helo', name: 'Helo', rank: 0, portrait: null, achievements: [] },
  { id: 'hot-dog', name: 'Hot Dog', rank: 0, portrait: null, achievements: [] },
];

// a page has two of them
function answer(query: URLSearchParams): Omit<UserListPage, 'search'> {
  const found = USERS.filter(({ name }) => name.toLowerCase().includes(query.get('search')!.toLowerCase()));
  const pages = Math.max(1, Math.ceil(found.length / 2));
  const page = Math.min(Number(query.get('page')), pages);
  return { users: found.slice(2 * page - 2, 2 * page), total: found.length, page, pages };
}

const asked = () => vi.mocked(fetch).mock.calls.map(([path]) => String(path)).filter((path) => path.startsWith('/api/users'));

function Address() {
  const navigate = useNavigate();
  return (
    <button type="button" onClick={() => navigate(-1)}>
      {`at ${useLocation().search}`}
    </button>
  );
}

function open(path = '/users') {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[path]}>
        <UsersPage />
        <Address />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

const names = () => within(screen.getByRole('list', { name: 'users' })).queryAllByRole('link').map((link) => link.textContent);
const search = () => screen.getByRole('searchbox', { name: 'Search by name' });

beforeEach(() => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => {
      const { pathname, searchParams } = new URL(path, 'http://local');
      return new Response(JSON.stringify(pathname === '/api/users' ? answer(searchParams) : { id: 'helo', name: 'Helo', settings: {} }), { status: 200 });
    }),
  );
});

afterEach(() => vi.unstubAllGlobals());

it('lists everyone with the rank and the achievements each shows', async () => {
  open();

  const athena = within((await screen.findByRole('link', { name: 'Athena' })).closest('li')!);
  expect(athena.getByText('Captain')).toBeVisible();
  expect(athena.getByRole('listitem', { name: 'Falling Stars' })).toHaveAttribute('data-tip', expect.stringMatching(/^Falling Stars\n/));
  expect(athena.queryByText('you')).toBeNull();
  const helo = within(screen.getByRole('link', { name: 'Helo' }).closest('li')!);
  expect(helo.getByText('No rank yet')).toBeVisible();
  expect(await helo.findByText('you')).toBeVisible();
  expect(helo.queryByRole('list')).toBeNull();
});

it('leads to the other pages, which the address names', async () => {
  open();
  await waitFor(() => expect(names()).toEqual(['Athena', 'Helo']));
  expect(screen.getByRole('status')).toHaveTextContent('3 survivors');
  expect(screen.getByRole('button', { name: 'Previous' })).toBeDisabled();

  fireEvent.click(screen.getByRole('link', { name: 'Next' }));
  await waitFor(() => expect(names()).toEqual(['Hot Dog']));
  expect(screen.getByText('at ?page=2')).toBeInTheDocument();
  expect(screen.getByText('Page 2 of 2')).toBeVisible();
  expect(screen.getByRole('button', { name: 'Next' })).toBeDisabled();

  fireEvent.click(screen.getByRole('link', { name: 'Previous' }));
  await waitFor(() => expect(names()).toEqual(['Athena', 'Helo']));
  expect(screen.getByText('at')).toBeInTheDocument();
});

it('searches once he stops typing, from the first page', async () => {
  open('/users?page=2');
  await waitFor(() => expect(names()).toEqual(['Hot Dog']));

  fireEvent.change(search(), { target: { value: 'h' } });
  fireEvent.change(search(), { target: { value: 'hel' } });
  await waitFor(() => expect(names()).toEqual(['Helo']));
  expect(search()).toHaveValue('hel');
  expect(screen.getByText('at ?search=hel')).toBeInTheDocument();
  expect(screen.getByRole('status')).toHaveTextContent('1 survivor found.');
  expect(screen.queryByRole('navigation', { name: 'pages' })).toBeNull();
  expect(asked()).toEqual(['/api/users?search=&page=2', '/api/users?search=hel&page=1']);

  fireEvent.change(search(), { target: { value: 'cavil' } });
  await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('No survivor goes by that name.'));
  expect(names()).toEqual([]);
});

it('tells how many the users it still shows are until the search is answered', async () => {
  open();
  await waitFor(() => expect(names()).toEqual(['Athena', 'Helo']));
  let release = () => {};
  vi.mocked(fetch).mockImplementationOnce(
    (path) =>
      new Promise((resolve) => {
        release = () => resolve(new Response(JSON.stringify(answer(new URL(String(path), 'http://local').searchParams))));
      }),
  );

  fireEvent.change(search(), { target: { value: 'hel' } });
  await waitFor(() => expect(asked()).toContain('/api/users?search=hel&page=1'));
  expect(names()).toEqual(['Athena', 'Helo']);
  expect(screen.getByRole('status')).toHaveTextContent('3 survivors in search of a home.');

  release();
  await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('1 survivor found.'));
  expect(names()).toEqual(['Helo']);
});

it('keeps the search over the pages, and goes back to an earlier one', async () => {
  open('/users?search=H');
  await waitFor(() => expect(names()).toEqual(['Athena', 'Helo']));
  expect(search()).toHaveValue('H');

  fireEvent.click(screen.getByRole('link', { name: 'Next' }));
  await waitFor(() => expect(names()).toEqual(['Hot Dog']));
  expect(screen.getByText('at ?search=H&page=2')).toBeInTheDocument();
  fireEvent.change(search(), { target: { value: 'ath' } });
  await waitFor(() => expect(names()).toEqual(['Athena']));

  fireEvent.click(screen.getByRole('button', { name: 'at ?search=ath' }));
  await waitFor(() => expect(names()).toEqual(['Athena', 'Helo']));
  expect(search()).toHaveValue('H');
});
