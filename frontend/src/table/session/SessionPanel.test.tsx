import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../../api/queries';
import { DEFAULT_OPTIONS } from '../../labels/gameOptions';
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
  options: DEFAULT_OPTIONS,
  optionsProblem: null,
  closedSeats: 0,
  pace: 'PBEM',
  minutesPerPlayer: 60,
  practice: false,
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
  outOfTime: [],
  votes: [{ kind: 'VACATE', playerNumber: 2, voters: ['adama'], needed: 1 }],
  seatHistory: [],
  rematchId: null,
  online: ['adama'],
};

// the game's socket
const sent = vi.fn(() => true);

function renderPanel(myId: string, shown: Room = room) {
  useRoomStore.getState().setSender(sent);
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <Table.Provider value={tableContext(game, false, null, {}, { 2: shown.players.some((player) => player.bot) ? 'bot' : 'away' })}>
          <SessionPanel room={shown} myId={myId} />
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
    expect(seat(2).getByText('1 of 1 votes')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Leave the table' })).toBeVisible();
  });

  it('marks the host and the viewer, and shows each seat by its character, or its initial before it has one', () => {
    renderPanel('roslin');

    expect(seat(1).getByText('host')).toBeVisible();
    expect(seat(1).queryByText('you')).toBeNull();
    expect(seat(2).getByText('you')).toBeVisible();
    expect(document.querySelector('[data-seat="2"] .seat-portrait img')).toHaveAttribute('data-art', 'Character/player-token/LAURA_ROSLIN');
    expect(document.querySelector('[data-seat="3"] .seat-portrait')).toHaveTextContent(/^P$/);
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

describe('a bot at the table', () => {
  // Laura handed seat 2 to a bot, which a vote never takes
  const withBot: Room = {
    ...room,
    players: [room.players[0], { userId: 'bot', name: 'Steady Bot 1', playerNumber: 2, bot: 'STEADY' }],
    observers: [...room.observers, { userId: 'roslin', name: 'Laura', playerNumber: null }],
    votes: [],
  };

  afterEach(() => vi.restoreAllMocks());

  it("is the host's to seat in a vacant seat and to remove, and nobody's to vote out, ban or take", () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    renderPanel('adama', withBot);

    expect(seat(2).getByRole('img', { name: 'bot' })).toBeVisible();
    expect(seat(2).queryByRole('button', { name: 'Hand over' })).toBeNull();
    expect(seat(2).queryByRole('button', { name: 'Ban' })).toBeNull();
    fireEvent.change(seat(3).getByLabelText('Give seat 3 to a bot'), { target: { value: 'WARY' } });
    expect(sent).toHaveBeenLastCalledWith({ type: 'addBot', preset: 'WARY', playerNumber: 3 });
    fireEvent.click(seat(2).getByRole('button', { name: 'Remove bot' }));
    expect(sent).toHaveBeenLastCalledWith({ type: 'removeBot', playerNumber: 2 });
  });

  it('gives an observer no bot tools, and no seat a bot holds', () => {
    renderPanel('dualla', withBot);

    expect(seat(3).getByRole('button', { name: 'Take this seat' })).toBeVisible();
    expect(seat(3).queryByLabelText('Give seat 3 to a bot')).toBeNull();
    expect(seat(2).queryByRole('button', { name: 'Take this seat' })).toBeNull();
    expect(seat(2).queryByRole('button', { name: 'Remove bot' })).toBeNull();
  });

  it('takes the seat of a player who leaves it to a bot', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    renderPanel('roslin');

    fireEvent.change(seat(2).getByLabelText('Leave and let a bot play'), { target: { value: 'BOLD' } });

    expect(window.confirm).toHaveBeenLastCalledWith(expect.not.stringContaining('abandoned'));
    expect(sent).toHaveBeenLastCalledWith({ type: 'leave', toBot: true, preset: 'BOLD' });
  });

  it('warns the last person that leaving abandons the game, and the host who hands his seat over or bans him', () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    renderPanel('adama', withBot);

    fireEvent.click(seat(1).getByRole('button', { name: 'Leave my seat' }));
    expect(confirm).toHaveBeenLastCalledWith(expect.stringContaining('the game is abandoned for everyone'));
    fireEvent.change(seat(1).getByLabelText('Leave and let a bot play'), { target: { value: 'STEADY' } });
    expect(confirm).toHaveBeenLastCalledWith(expect.stringContaining('the game is abandoned for everyone'));
    expect(sent).not.toHaveBeenCalled();
  });

  it("warns the host who watches before he hands the last person's seat over", () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    renderPanel('adama', {
      ...withBot,
      players: [{ userId: 'tigh', name: 'Saul', playerNumber: 1 }, withBot.players[1]],
      observers: [{ userId: 'adama', name: 'Bill', playerNumber: null }],
    });

    fireEvent.click(seat(1).getByRole('button', { name: 'Hand over' }));
    expect(confirm).toHaveBeenLastCalledWith(expect.stringContaining('the game is abandoned for everyone'));
    fireEvent.click(seat(1).getByRole('button', { name: 'Ban' }));
    expect(confirm).toHaveBeenLastCalledWith(expect.stringContaining('the game is abandoned for everyone'));
  });
});

describe('extra time', () => {
  const live: Room = { ...room, pace: 'LIVE', votes: [] };

  it('is only for a live game', () => {
    renderPanel('roslin');

    expect(screen.queryByRole('button', { name: /30 more minutes/ })).toBeNull();
  });

  it('is voted for by a player, who may take it back, and counted for whoever watches', () => {
    const { unmount } = renderPanel('roslin', live);
    fireEvent.click(screen.getByRole('button', { name: 'Vote for 30 more minutes' }));
    expect(sent).toHaveBeenLastCalledWith({ type: 'vote', kind: 'EXTRA_TIME', playerNumber: 0 });
    unmount();

    const voted: Room = { ...live, votes: [{ kind: 'EXTRA_TIME', playerNumber: 0, voters: ['roslin'], needed: 2 }] };
    const watching = renderPanel('dualla', voted);
    expect(screen.getByText('30 more minutes: 1 of 2 votes')).toBeVisible();
    watching.unmount();

    renderPanel('roslin', voted);
    fireEvent.click(screen.getByRole('button', { name: 'Withdraw my vote (1 of 2)' }));
    expect(sent).toHaveBeenLastCalledWith({ type: 'withdrawVote', kind: 'EXTRA_TIME', playerNumber: 0 });
  });

  it('is added by the host at once, after he confirmed it', () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    renderPanel('adama', live);

    fireEvent.click(screen.getByRole('button', { name: 'Add 30 minutes' }));
    expect(sent).not.toHaveBeenCalled();
    confirm.mockReturnValue(true);
    fireEvent.click(screen.getByRole('button', { name: 'Add 30 minutes' }));

    expect(sent).toHaveBeenLastCalledWith({ type: 'vote', kind: 'EXTRA_TIME', playerNumber: 0 });
  });

  it('opens a seat without time again, which nobody but a bot takes before', () => {
    const { unmount } = renderPanel('dualla', { ...live, outOfTime: [3] });
    expect(seat(3).getByText('out of time')).toBeVisible();
    expect(seat(3).queryByRole('button')).toBeNull();
    unmount();

    renderPanel('adama', { ...live, outOfTime: [3] });
    expect(seat(3).getByLabelText('Give seat 3 to a bot')).toBeVisible();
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
