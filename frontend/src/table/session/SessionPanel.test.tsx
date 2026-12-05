import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../../api/queries';
import { useRoomStore } from '../../live/roomStore';
import { Table, tableContext } from '../tableContext';
import type { GameProjection } from '../../wire/types';
import { SessionPanel } from './SessionPanel';

const game = {
  players: [
    { number: 1, character: 'WILLIAM_ADAMA' },
    { number: 2, character: 'LAURA_ROSLIN' },
    { number: 3, character: null },
  ],
} as unknown as GameProjection;

// seat 3 is vacant, and a vote to hand seat 2 over is open
const room: Room = {
  id: 'g1',
  name: 'Galactica',
  status: 'RUNNING',
  mode: 'STANDARD',
  hostUserId: 'adama',
  objective: 'KOBOL',
  players: [
    { userId: 'adama', name: 'Bill', playerNumber: 1 },
    { userId: 'roslin', name: 'Laura', playerNumber: 2 },
  ],
  observers: [{ userId: 'dualla', name: 'Dee', playerNumber: null }],
  winnerTeam: null,
  openable: true,
  unavailableReason: null,
  seed: null,
  endReason: null,
  startedAt: '2026-11-26T12:00:00Z',
  endedAt: null,
  playerCount: 3,
  vacantSeats: [3],
  votes: [{ kind: 'VACATE', playerNumber: 2, voters: ['adama'], needed: 1 }],
  seatHistory: [],
  rematchId: null,
  online: ['adama'],
};

// the game's socket
const sent = vi.fn(() => true);

function renderPanel(myId: string) {
  useRoomStore.getState().setSender(sent);
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <Table.Provider value={tableContext(game, false, null)}>
          <SessionPanel room={room} myId={myId} />
        </Table.Provider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

function seat(number: number) {
  return within(document.querySelector(`[data-seat="${number}"]`) as HTMLElement);
}

afterEach(() => {
  useRoomStore.getState().setSender(null);
  useRoomStore.getState().reset();
  sent.mockClear();
});

describe('SessionPanel', () => {
  it('shows a vacant seat, which an observer may take', () => {
    renderPanel('dualla');

    expect(screen.getByText('1 vacant')).toBeVisible();
    expect(seat(3).getByText('vacant')).toBeVisible();
    fireEvent.click(seat(3).getByRole('button', { name: 'Take this seat' }));

    expect(sent).toHaveBeenLastCalledWith({ type: 'takeSeat', playerNumber: 3 });
    // an observer has no vote, only the tally
    expect(seat(2).getByText('1 of 1')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Leave the table' })).toBeVisible();
  });

  it('lets a player vote on another seat and leave their own', () => {
    renderPanel('roslin');

    fireEvent.click(seat(1).getByRole('button', { name: 'Vote to hand over' }));
    expect(sent).toHaveBeenLastCalledWith({ type: 'vote', kind: 'VACATE', playerNumber: 1 });
    expect(seat(2).getByRole('button', { name: 'Leave my seat' })).toBeVisible();
    expect(seat(3).queryByRole('button', { name: 'Take this seat' })).toBeNull();
    expect(screen.getByRole('button', { name: 'Vote to abandon' })).toBeVisible();
  });

  it('gives the host the actions that pass at once', () => {
    renderPanel('adama');

    expect(seat(2).getByRole('button', { name: 'Hand over' })).toBeVisible();
    expect(seat(2).getByRole('button', { name: 'Ban' })).toBeVisible();
    expect(screen.getByRole('button', { name: 'Abandon the game' })).toBeVisible();
  });
});

describe('a refused command', () => {
  it('says why under the seats until the next one goes out', () => {
    renderPanel('roslin');

    act(() => useRoomStore.getState().receive({ type: 'refused', message: 'The seat is taken' }));

    expect(screen.getByText('The seat is taken')).toBeVisible();
    fireEvent.click(seat(1).getByRole('button', { name: 'Vote to hand over' }));
    expect(screen.queryByText('The seat is taken')).toBeNull();
  });
});
