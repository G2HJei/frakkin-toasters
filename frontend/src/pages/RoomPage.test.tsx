import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Participant, Room } from '../api/queries';
import { useChatStore } from '../live/chatStore';
import { useRoomStore } from '../live/roomStore';
import { RoomPage } from './RoomPage';

const host: Participant = { userId: 'host', name: 'Adama', playerNumber: 1 };

const room = (changes: Partial<Room> = {}): Room => ({
  id: 'g1',
  name: 'Galactica',
  status: 'LOBBY',
  mode: 'STANDARD',
  hostUserId: 'host',
  objective: 'KOBOL',
  closedSeats: 0,
  pace: 'PBEM',
  minutesPerPlayer: 60,
  practice: false,
  players: [host],
  observers: [],
  winnerTeam: null,
  openable: true,
  unavailableReason: null,
  seed: null,
  endReason: null,
  startedAt: null,
  endedAt: null,
  playerCount: null,
  vacantSeats: [],
  outOfTime: [],
  votes: [],
  seatHistory: [],
  rematchId: null,
  online: ['host'],
  ...changes,
});

function renderRoom(me: string, shown: Room, onSay = vi.fn(() => true)) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => new Response(JSON.stringify({ id: me, name: me, settings: {} }), { status: 200 })),
  );
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter>
        <RoomPage room={shown} connection="open" onReconnect={() => {}} onSay={onSay} />
      </MemoryRouter>
    </QueryClientProvider>,
  );
  return onSay;
}

beforeEach(() => {
  useChatStore.getState().reset();
  useRoomStore.getState().reset();
  window.localStorage.clear();
});

afterEach(() => vi.unstubAllGlobals());

describe('the room', () => {
  it('lets the host pick any of the four objectives by its card', async () => {
    const sender = vi.fn(() => true);
    useRoomStore.getState().setSender(sender);
    renderRoom('host', room());

    const objective = screen.getByRole('region', { name: 'objective' });
    const earth = await within(objective).findByRole('radio', { name: 'Earth' });
    expect(within(objective).getAllByRole('radio')).toHaveLength(4);
    expect(within(objective).getByRole('radio', { name: 'Kobol' })).toBeChecked();
    for (const radio of within(objective).getAllByRole('radio')) {
      expect(radio).toBeEnabled();
      expect(radio.closest('label')?.querySelector('img')).not.toBeNull();
    }

    fireEvent.click(earth);
    expect(sender).toHaveBeenCalledWith({ type: 'objective', objective: 'EARTH' });
    fireEvent.click(within(objective).getByRole('radio', { name: 'Ionian Nebula' }));
    expect(sender).toHaveBeenCalledWith({ type: 'objective', objective: 'IONIAN_NEBULA' });
    fireEvent.click(within(objective).getByRole('radio', { name: 'New Caprica' }));
    expect(sender).toHaveBeenCalledWith({ type: 'objective', objective: 'NEW_CAPRICA' });
  });

  it("shows everyone else the host's pick alone", async () => {
    renderRoom('dee', room({ objective: 'EARTH', observers: [{ userId: 'dee', name: 'Dualla', playerNumber: null }] }));

    const objective = screen.getByRole('region', { name: 'objective' });
    expect(await within(objective).findByText('The host picks the objective.')).toBeVisible();
    expect(within(objective).queryAllByRole('radio')).toHaveLength(0);
    expect(within(objective).getByText('Earth')).toBeVisible();
    expect(within(objective).queryByText('Kobol')).toBeNull();
  });

  describe('the game type', () => {
    const panel = () => within(screen.getByRole('region', { name: 'game type' }));

    it('is the host\'s to pick, with the time per player of a live game', async () => {
      const sender = vi.fn(() => true);
      useRoomStore.getState().setSender(sender);
      renderRoom('host', room());

      const live = await panel().findByRole('radio', { name: 'Live' });
      expect(panel().getByRole('radio', { name: 'Play by email' })).toBeChecked();
      expect(panel().queryByRole('radiogroup', { name: 'Time per player' })).toBeNull();
      fireEvent.click(live);
      expect(sender).toHaveBeenLastCalledWith({ type: 'pace', pace: 'LIVE', minutesPerPlayer: 60 });

      cleanup();
      renderRoom('host', room({ pace: 'LIVE' }));
      await panel().findByRole('radiogroup', { name: 'Time per player' });
      const times = within(panel().getByRole('radiogroup', { name: 'Time per player' }));
      expect(times.getAllByRole('radio').map((radio) => radio.closest('label')!.textContent)).toEqual(['30 minutes', '1 hour', '2 hours', '3 hours']);
      expect(times.getByRole('radio', { name: '1 hour' })).toBeChecked();
      fireEvent.click(times.getByRole('radio', { name: '3 hours' }));
      expect(sender).toHaveBeenLastCalledWith({ type: 'pace', pace: 'LIVE', minutesPerPlayer: 180 });
    });

    it("is the host's pick alone to everyone else", async () => {
      renderRoom('dee', room({ pace: 'LIVE', minutesPerPlayer: 120, observers: [{ userId: 'dee', name: 'Dualla', playerNumber: null }] }));

      expect(await panel().findByText('2 hours per player')).toBeVisible();
      expect(panel().getByText('Live')).toBeVisible();
      expect(panel().queryByText('Play by email')).toBeNull();
      expect(panel().queryByRole('radio')).toBeNull();
    });

    it('is always by email in a practice game', async () => {
      renderRoom('host', room({ practice: true }));

      await screen.findByRole('button', { name: /^Start/ });
      expect(panel().getByText('A practice game is always played by email.')).toBeVisible();
      expect(panel().queryByRole('radio')).toBeNull();
    });

    it('starts a live game only once every person seated is here, and says who is away', async () => {
      const players: Participant[] = [host, { userId: 'laura', name: 'Roslin', playerNumber: 2 }, { userId: 'b1', name: 'Steady Bot 1', playerNumber: 3, bot: 'STEADY' }];
      const observers: Participant[] = [{ userId: 'dee', name: 'Dualla', playerNumber: null }];
      renderRoom('host', room({ pace: 'LIVE', players, observers }));

      expect(await screen.findByRole('button', { name: /^Start/ })).toBeDisabled();
      expect(screen.getByText('A live game starts with everyone here. Away: Roslin')).toBeVisible();

      cleanup();
      renderRoom('host', room({ pace: 'LIVE', players, observers, online: ['host', 'laura'] }));
      expect(await screen.findByRole('button', { name: /^Start/ })).toBeEnabled();
      expect(screen.queryByText(/Away:/)).toBeNull();

      cleanup();
      renderRoom('host', room({ players, observers }));
      expect(await screen.findByRole('button', { name: /^Start/ })).toBeEnabled();
    });
  });

  it("has the game's chat beside the seats, which the players and observers write in and which the table counts as read", async () => {
    useChatStore.setState({ messages: [{ id: 7, userId: 'host', playerNumber: 1, text: 'Welcome aboard', at: '2026-12-05T12:00:00Z', admin: false, seatChange: null }] });
    const onSay = renderRoom('dee', room({ observers: [{ userId: 'dee', name: 'Dualla', playerNumber: null }] }));

    const chat = screen.getByRole('region', { name: 'chat' });
    expect(within(chat).getByText('Welcome aboard')).toBeVisible();
    const field = await within(chat).findByLabelText('message');
    fireEvent.change(field, { target: { value: 'Good hunting' } });
    fireEvent.keyDown(field, { key: 'Enter' });

    expect(onSay).toHaveBeenCalledWith('Good hunting');
    expect(useChatStore.getState().read).toBe(7);
  });

  it("offers an observer a seat at the right of the seats' heading, and a player none", async () => {
    const sender = vi.fn(() => true);
    useRoomStore.getState().setSender(sender);
    renderRoom('dee', room({ observers: [{ userId: 'dee', name: 'Dualla', playerNumber: null }] }));

    const take = await within(screen.getByRole('region', { name: 'seats' })).findByRole('button', { name: 'Take a seat' });
    expect(take.parentElement).toHaveClass('seats-head');
    expect(within(take.parentElement as HTMLElement).getByRole('heading', { name: 'Seats' })).toBeVisible();
    fireEvent.click(take);
    expect(sender).toHaveBeenCalledWith({ type: 'join', as: 'PLAYER' });
  });

  it('has no seat to offer the players', async () => {
    renderRoom('host', room());

    await screen.findByRole('button', { name: 'Start with 1 players' });
    expect(screen.queryByRole('button', { name: 'Take a seat' })).toBeNull();
  });

  it('lets a visitor read the chat, not write in it', async () => {
    renderRoom('gaeta', room());

    await screen.findByRole('button', { name: 'Take a seat' });
    expect(within(screen.getByRole('region', { name: 'chat' })).queryByLabelText('message')).toBeNull();
  });

  it('lets the host seat a bot of a preset in a free seat and remove it, and shows a bot as a bot, never away', async () => {
    const sender = vi.fn(() => true);
    useRoomStore.getState().setSender(sender);
    const bold: Participant = { userId: 'b1', name: 'Bold Bot 1', playerNumber: 3, bot: 'BOLD' };
    renderRoom('host', room({ players: [host, bold] }));

    const seats = screen.getByRole('region', { name: 'seats' });
    const third = within(seats).getByText('Bold Bot 1').closest('li')!;
    expect(within(third).getByRole('img', { name: 'bot' })).toBeVisible();
    expect(within(third).queryByRole('img', { name: 'away' })).toBeNull();
    expect(within(third).queryByRole('button', { name: 'Ban' })).toBeNull();
    expect(await screen.findByRole('button', { name: 'Start with 2 players (1 bot)' })).toBeDisabled();

    // one menu at the right of the seats' heading, for the first free seat
    const menu = within(seats).getByLabelText('Add a bot');
    expect(menu.closest('.seats-head')).not.toBeNull();
    fireEvent.change(menu, { target: { value: 'STEADY' } });
    fireEvent.click(within(third).getByRole('button', { name: 'Remove' }));

    expect(sender).toHaveBeenCalledWith({ type: 'addBot', preset: 'STEADY', playerNumber: 2 });
    expect(sender).toHaveBeenCalledWith({ type: 'removeBot', playerNumber: 3 });
  });

  it('offers the bot tools to the host alone, and starts no game of bots alone', async () => {
    const bots: Participant[] = [1, 2, 3].map((seat) => ({ userId: `b${seat}`, name: `Wary Bot ${seat}`, playerNumber: seat, bot: 'WARY' }));
    renderRoom('host', room({ players: bots, observers: [{ ...host, playerNumber: null }] }));

    expect(await screen.findByRole('button', { name: 'Start with 3 players (3 bots)' })).toBeDisabled();
  });

  it('gives a player no bot tools', async () => {
    renderRoom('tigh', room({ players: [host, { userId: 'tigh', name: 'Tigh', playerNumber: 2 }] }));

    await screen.findByRole('button', { name: 'Leave' });
    expect(screen.queryByLabelText('Add a bot')).toBeNull();
  });

  it('lets the host close the last open seat and open the first closed one, the highest free seats', async () => {
    const sender = vi.fn(() => true);
    useRoomStore.getState().setSender(sender);
    const tigh: Participant = { userId: 'tigh', name: 'Tigh', playerNumber: 7 };
    renderRoom('host', room({ players: [host, tigh], closedSeats: 2 }));

    const seats = screen.getByRole('region', { name: 'seats' });
    await screen.findByRole('button', { name: 'Start with 2 players' });
    const rows = within(seats).getAllByRole('listitem');
    expect(rows.map((row) => row.className)).toEqual(['taken', 'free', 'free', 'free', 'closed', 'closed', 'taken']);
    expect(within(rows[4]).getByText('closed')).toBeVisible();
    // one of each, at the edge between the open seats and the closed ones
    expect(within(seats).getAllByRole('button', { name: /^Close seat/ })).toHaveLength(1);
    expect(within(seats).getAllByRole('button', { name: /^Open seat/ })).toHaveLength(1);

    fireEvent.click(within(rows[3]).getByRole('button', { name: 'Close seat 4' }));
    fireEvent.click(within(rows[4]).getByRole('button', { name: 'Open seat 5' }));
    fireEvent.change(within(seats).getByLabelText('Add a bot'), { target: { value: 'STEADY' } });

    expect(sender).toHaveBeenCalledWith({ type: 'closeSeats', count: 3 });
    expect(sender).toHaveBeenCalledWith({ type: 'closeSeats', count: 1 });
    expect(sender).toHaveBeenCalledWith({ type: 'addBot', preset: 'STEADY', playerNumber: 2 });
  });

  it('closes no seat past 3 seats, and a full lobby offers neither a bot nor a seat', async () => {
    const players: Participant[] = [host, { userId: 'tigh', name: 'Tigh', playerNumber: 2 }, { userId: 'b3', name: 'Wary Bot 3', playerNumber: 3, bot: 'WARY' }];
    renderRoom('host', room({ players, closedSeats: 4 }));

    await screen.findByRole('button', { name: 'Start with 3 players (1 bot)' });
    expect(screen.queryByRole('button', { name: /^Close seat/ })).toBeNull();
    expect(screen.getByRole('button', { name: 'Open seat 4' })).toBeVisible();
    expect(screen.queryByLabelText('Add a bot')).toBeNull();
    cleanup();

    renderRoom('dee', room({ players, closedSeats: 4, observers: [{ userId: 'dee', name: 'Dualla', playerNumber: null }] }));
    expect(await screen.findByRole('button', { name: 'Take a seat' })).toBeDisabled();
    expect(screen.getAllByText('closed')).toHaveLength(4);
    expect(screen.queryByRole('button', { name: /^(Open|Close) seat/ })).toBeNull();
  });

  it('offers no bot once every seat is taken', async () => {
    const bots: Participant[] = [2, 3, 4, 5, 6, 7].map((seat) => ({ userId: `b${seat}`, name: `Wary Bot ${seat}`, playerNumber: seat, bot: 'WARY' }));
    renderRoom('host', room({ players: [host, ...bots] }));

    await screen.findByRole('button', { name: 'Start with 7 players (6 bots)' });
    expect(screen.queryByLabelText('Add a bot')).toBeNull();
  });
});
