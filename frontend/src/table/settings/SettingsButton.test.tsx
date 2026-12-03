import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../../api/queries';
import type { GameProjection } from '../../wire/types';
import { useProblem } from '../problem/ProblemDrawer';
import { Table, tableContext } from '../tableContext';
import { SettingsButton } from './SettingsButton';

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
  players: [
    { userId: 'adama', name: 'Bill', playerNumber: 1 },
    { userId: 'roslin', name: 'Laura', playerNumber: 2 },
  ],
  observers: [],
  winnerTeam: null,
  openable: true,
  unavailableReason: null,
  seed: 7,
  endReason: null,
  playerCount: 3,
  vacantSeats: [3],
  votes: [{ kind: 'VACATE', playerNumber: 2, voters: ['adama'], needed: 1 }],
  seatHistory: [],
  rematchId: null,
  online: ['adama'],
};

function renderButton({ sandbox = false, hosting = false, onUndo = () => {} } = {}) {
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <Table.Provider value={tableContext(game, sandbox, null)}>
          <SettingsButton
            gameId="g1"
            room={sandbox ? { ...room, mode: 'SANDBOX', vacantSeats: [], votes: [] } : room}
            myId="adama"
            seed={7}
            hosting={hosting}
            onUndo={onUndo}
            onInject={() => {}}
          />
        </Table.Provider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

function settings() {
  return within(screen.getByRole('dialog', { name: 'settings', hidden: true }));
}

afterEach(() => {
  vi.unstubAllGlobals();
  useProblem.getState().hide();
});

describe('SettingsButton', () => {
  it('counts what needs the players on the gear, and holds the seats, the host\'s undo and the links', () => {
    vi.stubGlobal('Notification', { permission: 'default', requestPermission: async () => 'default' });
    const onUndo = vi.fn();
    renderButton({ hosting: true, onUndo });

    const gear = screen.getByRole('button', { name: 'Settings: 1 vacant seat, 1 vote' });
    expect(gear).toHaveTextContent('2');
    expect(settings().getByRole('region', { name: 'seats', hidden: true })).toHaveTextContent('1 vacant');
    fireEvent.click(within(settings().getByRole('region', { name: 'host', hidden: true })).getByRole('button', { name: 'Undo', hidden: true }));
    expect(onUndo).toHaveBeenCalled();
    const notifications = within(settings().getByRole('region', { name: 'notifications', hidden: true }));
    expect(notifications.getByRole('radiogroup', { name: 'Sound', hidden: true })).toBeInTheDocument();
    expect(notifications.getByRole('radiogroup', { name: 'Browser notifications', hidden: true })).toBeInTheDocument();
    expect(settings().queryByRole('region', { name: 'sandbox', hidden: true })).toBeNull();

    fireEvent.click(settings().getByRole('button', { name: 'Report a problem', hidden: true }));
    expect(useProblem.getState().open).toBe(true);
  });

  it('holds the sandbox\'s tools in a sandbox, without the seats and the notifications', () => {
    vi.stubGlobal('Notification', { permission: 'default', requestPermission: async () => 'default' });
    renderButton({ sandbox: true });

    expect(screen.getByRole('button', { name: 'Settings' })).not.toHaveTextContent(/\d/);
    expect(settings().getByRole('region', { name: 'sandbox', hidden: true })).toHaveTextContent('seed 7');
    expect(settings().queryByRole('region', { name: 'seats', hidden: true })).toBeNull();
    expect(settings().queryByRole('region', { name: 'host', hidden: true })).toBeNull();
    expect(settings().queryByRole('region', { name: 'notifications', hidden: true })).toBeNull();
  });
});
