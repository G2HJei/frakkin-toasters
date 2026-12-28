import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, expect, it, vi } from 'vitest';
import type { ListedProfile } from '../api/queries';
import { UsersPage } from './UsersPage';

const USERS: ListedProfile[] = [
  { id: 'athena', name: 'Athena', rank: 3, portrait: 'SHARON_ATHENA_AGATHON', achievements: [{ achievement: 'FALLING_STARS', tier: 2 }] },
  { id: 'helo', name: 'Helo', rank: 0, portrait: null, achievements: [] },
];

afterEach(() => vi.unstubAllGlobals());

it('lists everyone with the rank and the achievements each shows', async () => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => new Response(JSON.stringify(path === '/api/users' ? USERS : { id: 'helo', name: 'Helo', settings: {} }), { status: 200 })),
  );
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter>
        <UsersPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );

  const athena = within((await screen.findByRole('link', { name: 'Athena' })).closest('li')!);
  expect(athena.getByText('Captain')).toBeVisible();
  expect(athena.getByRole('listitem', { name: 'Falling Stars' })).toHaveAttribute('data-tip', expect.stringMatching(/^Falling Stars\n/));
  expect(athena.queryByText('you')).toBeNull();
  const helo = within(screen.getByRole('link', { name: 'Helo' }).closest('li')!);
  expect(helo.getByText('No rank yet')).toBeVisible();
  expect(await helo.findByText('you')).toBeVisible();
  expect(helo.queryByRole('list')).toBeNull();
});
