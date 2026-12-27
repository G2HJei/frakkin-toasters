import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { sentStatistics } from '../test/statistics';
import type { Location, Statistics } from '../wire/types';
import { StatisticsPage } from './StatisticsPage';

const TWELVE: Location[] = [
  'COMMAND',
  'COMMUNICATIONS',
  'ADMIRALS_QUARTERS',
  'RESEARCH_LAB',
  'HANGAR_DECK',
  'ARMORY',
  'SICKBAY',
  'BRIG',
  'FTL_CONTROL',
  'WEAPONS_CONTROL',
  'PRESS_ROOM',
  'QUORUM_CHAMBER',
];

const statistics = sentStatistics({
  KOBOL: {
    regular: {
      playedIn: 10,
      table: { games: 2, humanWins: 1, lengths: { 30: 2 } },
      results: { won: { HUMAN: 4, CYLON: 2 }, lost: { HUMAN: 3, CYLON: 1 } },
      play: { locationsActivated: Object.fromEntries(TWELVE.map((location, index) => [location, 40 - index])), characters: { WILLIAM_ADAMA: 2 } },
    },
    practice: { playedIn: 1, table: { games: 1, lengths: { 25: 1 } }, results: { lost: { HUMAN: 1 } }, play: { civilianShipsEscorted: 3 } },
  },
  EARTH: { regular: { playedIn: 5, table: { games: 1, humanWins: 1, lengths: { 40: 1 } }, results: { won: { HUMAN: 5 } }, play: { locationsActivated: { COMMAND: 10 } } } },
});

function renderPage(sent: Statistics) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => (path === '/api/statistics' ? new Response(JSON.stringify(sent), { status: 200 }) : new Response('{}', { status: 404 }))),
  );
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter>
        <StatisticsPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

afterEach(() => vi.unstubAllGlobals());

const headline = () => within(screen.getByRole('region', { name: 'Results' })).getByText(/won by the humans/).parentElement?.textContent;
const tabs = () => screen.getAllByRole('tab').map((tab) => tab.textContent);

describe("the site's statistics", () => {
  it('add up every game, and compare the objectives with each other', async () => {
    renderPage(statistics);

    expect(await screen.findByRole('region', { name: 'Results' })).toBeVisible();
    expect(headline()).toBe('4 finished games, 2 won by the humans and 2 by the Cylons');
    expect(screen.getByRole('group', { name: 'Kobol, per game' })).toBeVisible();
    expect(screen.getByRole('group', { name: 'Earth, per game' })).toBeVisible();
    expect(screen.getByText('average of all objectives')).toBeVisible();
    // the objectives nobody finished a game of aren't offered
    expect(within(screen.getByRole('combobox', { name: 'Objective' })).getAllByRole('option').map((option) => option.textContent)).toEqual(['All objectives', 'Kobol', 'Earth']);
  });

  it('show the games of an objective, without the practice ones, and per game', async () => {
    renderPage(statistics);
    fireEvent.change(await screen.findByRole('combobox', { name: 'Objective' }), { target: { value: 'KOBOL' } });
    expect(headline()).toBe('3 finished games, 1 won by the humans and 2 by the Cylons');
    expect(tabs()).toEqual(['In space', 'Aboard', 'Characters and titles']);

    fireEvent.click(screen.getByRole('checkbox', { name: 'Include practice games' }));
    expect(headline()).toBe('2 finished games, 1 won by the humans and 1 by the Cylons');
    // nothing happened in space in the others
    expect(tabs()).toEqual(['Aboard', 'Characters and titles']);

    fireEvent.click(screen.getByRole('checkbox', { name: 'Per game' }));
    expect(headline()).toBe('50% won by the humans and 50% by the Cylons, of 2 finished games');
    expect(screen.getByText(/Per game is what one player does in one/)).toBeVisible();
  });

  it('show the ten most activated locations, and all of them when asked', async () => {
    renderPage(statistics);
    const locations = () => within(screen.getByRole('heading', { name: 'Locations activated' }).parentElement!).getAllByRole('listitem');
    await screen.findByRole('region', { name: 'Play' });

    expect(locations()).toHaveLength(10);
    expect(locations()[0]).toHaveTextContent('50Command');
    fireEvent.click(screen.getByRole('button', { name: 'Show all 12' }));
    expect(locations()).toHaveLength(12);
    fireEvent.click(screen.getByRole('button', { name: 'Show fewer' }));
    expect(locations()).toHaveLength(10);
  });

  it('open the part of the play a sector of the DRADIS stands for, but no part without anything', async () => {
    renderPage(statistics);
    const kobol = within(await screen.findByRole('group', { name: 'Kobol, per game' }));

    fireEvent.click(kobol.getByRole('button', { name: /^Escorts, 3 civilian ships escorted/ }));
    expect(screen.getByRole('tab', { name: 'In space' })).toHaveAttribute('aria-selected', 'true');
    expect(within(screen.getByRole('tabpanel')).getByText('Civilian ships escorted')).toBeVisible();
    expect(kobol.queryByRole('button', { name: /^Combat/ })).toBeNull();
  });

  it('say so while there are none, and offer no filter', async () => {
    renderPage(sentStatistics({}));

    expect(await screen.findByText('No finished games yet.')).toBeVisible();
    expect(screen.queryByRole('combobox')).toBeNull();
    expect(screen.queryByRole('region')).toBeNull();
  });
});
