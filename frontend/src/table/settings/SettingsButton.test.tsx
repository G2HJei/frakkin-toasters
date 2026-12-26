import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Room } from '../../api/queries';
import { DEFAULT_OPTIONS } from '../../labels/gameOptions';
import { useGameStore } from '../../live/gameStore';
import type { GameProjection } from '../../wire/types';
import { useChatPlace } from '../chat/chatPlace';
import { useProblem } from '../problem/ProblemDrawer';
import { useReference } from '../reference/ReferenceDrawer';
import { Table, tableContext } from '../tableContext';
import { SettingsButton } from './SettingsButton';
import { SettingsDialog, useSettings } from './SettingsDialog';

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
  observers: [],
  winnerTeam: null,
  openable: true,
  unavailableReason: null,
  seed: 7,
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

// watching: someone else's sandbox, which the viewer observes, seeing every card as its user does
function renderButton({ options = undefined as GameProjection['options'] | undefined, sandbox = false, watching = false, hosting = false, onUndo = () => {}, onRevealWaitedFor = () => {}, times = {} } = {}) {
  const played = { ...game, ...(options && { options, playerBans: ['CAVIL' as const] }) };
  const viewed = sandbox || watching ? ({ ...played, viewer: { kind: watching ? 'SandboxObserver' : 'Sandbox' } } as GameProjection) : played;
  const shown = sandbox || watching ? { ...room, mode: 'SANDBOX' as const, vacantSeats: [], votes: [], ...times } : { ...room, ...times };
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <Table.Provider value={tableContext(viewed, sandbox || watching, null)}>
          <SettingsButton room={shown} />
          <SettingsDialog gameId="g1" room={shown} myId="adama" seed={7} hosting={hosting} onUndo={onUndo} onRevealWaitedFor={onRevealWaitedFor} onInject={() => {}} onBotAnswer={() => {}} />
        </Table.Provider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

function settings() {
  return within(screen.getByRole('dialog', { name: 'settings', hidden: true }));
}

function gear() {
  return screen.getByRole('button', { name: /^Settings/ });
}

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  useProblem.getState().hide();
  useSettings.getState().hide();
  useReference.getState().close();
  useGameStore.getState().reset();
  useChatPlace.getState().set('APART');
});

describe('SettingsButton', () => {
  it('counts what needs the players on the gear, and holds the seats, the host\'s undo and the links', () => {
    const onUndo = vi.fn();
    renderButton({ hosting: true, onUndo });

    expect(gear()).toHaveAccessibleName('Settings: 1 vacant seat, 1 vote');
    expect(gear()).toHaveTextContent('2');
    const tip = document.getElementById(gear().getAttribute('aria-describedby')!)!;
    expect([...tip.children].map((row) => row.textContent)).toEqual(['Settings', '1 vacant seat, 1 vote', 'hotkey: S']);
    expect(settings().getByRole('region', { name: 'seats', hidden: true })).toHaveTextContent('1 vacant');
    fireEvent.click(within(settings().getByRole('region', { name: 'host', hidden: true })).getByRole('button', { name: 'Undo', hidden: true }));
    expect(onUndo).toHaveBeenCalled();
    // the site's settings page has the notifications
    expect(settings().queryByRole('region', { name: 'notifications', hidden: true })).toBeNull();
    const display = settings().getByRole('region', { name: 'display', hidden: true });
    expect(within(display).getByRole('radiogroup', { name: 'Layout', hidden: true })).toBeInTheDocument();
    const chat = within(display).getByRole('radiogroup', { name: 'Chat', hidden: true });
    expect(chat).toHaveAccessibleDescription('The chat in a panel of its own');
    fireEvent.click(within(chat).getByRole('radio', { name: 'In the log', hidden: true }));
    expect(chat).toHaveAccessibleDescription('Each message in the log, after the lines that came before it');
    expect(useChatPlace.getState().place).toBe('IN_LOG');
    expect(window.localStorage.getItem('frakkin:chat')).toBe('IN_LOG');
    expect(display).toHaveTextContent('to zoom in/out');
    expect(settings().queryByRole('region', { name: 'sandbox', hidden: true })).toBeNull();

    fireEvent.click(settings().getByRole('button', { name: 'Report a problem', hidden: true }));
    expect(useProblem.getState().open).toBe(true);
  });

  it('lets the host reveal who a secret pause waits for, and only then', () => {
    const onRevealWaitedFor = vi.fn();
    renderButton({ hosting: true, onRevealWaitedFor });
    const reveal = () => within(settings().getByRole('region', { name: 'host', hidden: true })).getByRole('button', { name: 'Reveal who the game waits for', hidden: true });
    const asks = (input: Record<string, unknown>) => act(() => useGameStore.setState({ game: { ...game, input } as unknown as GameProjection }));

    asks({ kind: 'WaitingFor', players: [2] });
    expect(reveal()).toBeDisabled();
    asks({ kind: 'Decide', player: 1 });
    expect(reveal()).toBeDisabled();
    asks({ kind: 'Waiting', topic: null });
    fireEvent.click(reveal());
    expect(onRevealWaitedFor).toHaveBeenCalledOnce();
  });

  it('opens as a modal from the gear, and closes on Escape, a click outside it, its ✕ and a drawer opened from it', () => {
    renderButton();
    const dialog = screen.getByRole('dialog', { name: 'settings', hidden: true });
    const backdrop = dialog.parentElement!;
    expect(backdrop).not.toBeVisible();
    expect(gear()).toHaveAttribute('aria-expanded', 'false');

    // jsdom's click doesn't focus the button, as a browser's does
    gear().focus();
    fireEvent.click(gear());
    expect(screen.getByRole('dialog', { name: 'settings' })).toHaveAttribute('aria-modal', 'true');
    expect(gear()).toHaveAttribute('aria-expanded', 'true');
    expect(dialog).toHaveFocus();
    fireEvent.click(dialog);
    expect(backdrop).toBeVisible();
    fireEvent.click(backdrop);
    expect(backdrop).not.toBeVisible();
    expect(gear()).toHaveFocus();

    fireEvent.click(gear());
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(backdrop).not.toBeVisible();

    fireEvent.click(gear());
    fireEvent.click(within(dialog).getByRole('button', { name: 'Close' }));
    expect(backdrop).not.toBeVisible();

    fireEvent.click(gear());
    fireEvent.click(within(dialog).getByRole('button', { name: 'Report a problem' }));
    expect(backdrop).not.toBeVisible();
    expect(useProblem.getState().open).toBe(true);
  });

  it('opens and closes on S, but not with Ctrl or typed into a field, and closes the reference as it opens', () => {
    renderButton();
    const backdrop = screen.getByRole('dialog', { name: 'settings', hidden: true }).parentElement!;

    fireEvent.keyDown(window, { key: 's', code: 'KeyS' });
    expect(backdrop).toBeVisible();
    fireEvent.keyDown(window, { key: 'S', code: 'KeyS', shiftKey: true });
    expect(backdrop).not.toBeVisible();
    // Ctrl+S is the browser's
    fireEvent.keyDown(window, { key: 's', code: 'KeyS', ctrlKey: true });
    expect(backdrop).not.toBeVisible();
    const field = document.body.appendChild(document.createElement('input'));
    fireEvent.keyDown(field, { key: 's', code: 'KeyS' });
    expect(backdrop).not.toBeVisible();
    field.remove();

    // the S key of a Cyrillic layout
    act(() => useReference.getState().show());
    fireEvent.keyDown(window, { key: 'ы', code: 'KeyS' });
    expect(backdrop).toBeVisible();
    expect(useReference.getState().open).toBe(false);
  });

  it('tells everyone the options the game started with and whom the players banned, a watcher of a sandbox too', () => {
    const options = { ...DEFAULT_OPTIONS, cylonHandicap: true, waitForInterrupts: true };
    for (const watching of [false, true]) {
      const { unmount } = renderButton({ options, watching });
      const list = settings().getByRole('region', { name: 'game options', hidden: true });
      expect(list).toHaveTextContent('Solo Cylon handicap');
      expect(list).toHaveTextContent('Wait for interrupt cards');
      expect(within(list).getByRole('list', { name: 'Banned by the players', hidden: true })).toHaveTextContent('Cavil');
      unmount();
    }
  });

  it('holds the sandbox\'s tools in a sandbox, without the seats', () => {
    renderButton({ sandbox: true });

    expect(screen.getByRole('button', { name: 'Settings' })).not.toHaveTextContent(/\d/);
    const sandbox = settings().getByRole('region', { name: 'sandbox', hidden: true });
    expect(sandbox).toHaveTextContent('seed 7');
    expect(within(sandbox).getByRole('button', { name: 'Undo', hidden: true })).toBeInTheDocument();
    expect(within(sandbox).getByText('Setup', { selector: 'summary' })).toBeInTheDocument();
    expect(settings().queryByRole('region', { name: 'seats', hidden: true })).toBeNull();
    expect(settings().queryByRole('region', { name: 'host', hidden: true })).toBeNull();
    expect(settings().getByRole('region', { name: 'display', hidden: true })).toBeInTheDocument();
    // a sandbox has no chat
    expect(settings().queryByRole('radiogroup', { name: 'Chat', hidden: true })).toBeNull();
  });

  it("gives someone else's sandbox's watcher none of its tools, and no chat", () => {
    renderButton({ watching: true });

    expect(settings().queryByRole('region', { name: 'sandbox', hidden: true })).toBeNull();
    expect(settings().queryByRole('region', { name: 'seats', hidden: true })).toBeNull();
    expect(settings().queryByRole('radiogroup', { name: 'Chat', hidden: true })).toBeNull();
    expect(settings().getByRole('button', { name: 'Report a problem', hidden: true })).toBeInTheDocument();
  });

  it('leaves a sandbox that ended without undo and setup, as any finished game', () => {
    useGameStore.setState({ game: { ...game, outcome: { winner: 'CYLONS', winners: [] } } as unknown as GameProjection });
    renderButton({ sandbox: true });

    const sandbox = within(settings().getByRole('region', { name: 'sandbox', hidden: true }));
    expect(sandbox.queryByRole('button', { name: 'Undo', hidden: true })).toBeNull();
    expect(sandbox.queryByText('Setup')).toBeNull();
    expect(sandbox.getByRole('link', { name: 'Export', hidden: true })).toBeInTheDocument();
    expect(sandbox.getByRole('button', { name: 'Restart with this seed', hidden: true })).toBeInTheDocument();
    expect(sandbox.getByRole('button', { name: 'Abandon and delete', hidden: true })).toBeInTheDocument();
  });

  // the server closes the table's socket once it deleted the sandbox: the page says so
  it("deletes the sandbox once its user confirms, and says why the server didn't", async () => {
    const fetch = vi.fn(async (path: string, init?: RequestInit) =>
      path === '/api/sandbox/g1' && init?.method === 'DELETE'
        ? new Response(JSON.stringify({ message: 'Not your sandbox' }), { status: 403 })
        : new Response('null', { status: 200 }),
    );
    vi.stubGlobal('fetch', fetch);
    const confirm = vi.fn(() => false);
    vi.stubGlobal('confirm', confirm);
    renderButton({ sandbox: true });
    const deletes = () => fetch.mock.calls.filter(([, init]) => init?.method === 'DELETE');
    const button = within(settings().getByRole('region', { name: 'sandbox', hidden: true })).getByRole('button', {
      name: 'Abandon and delete',
      hidden: true,
    });

    fireEvent.click(button);
    expect(confirm).toHaveBeenCalledWith('Abandon this sandbox and delete it? Export its journal first to keep it.');
    expect(deletes()).toHaveLength(0);

    confirm.mockReturnValue(true);
    fireEvent.click(button);

    expect(await settings().findByRole('alert', { hidden: true })).toHaveTextContent('Not your sandbox');
    expect(deletes()).toHaveLength(1);
  });

  it('shows how long the game has run, ticking while it is open', () => {
    vi.useFakeTimers({ toFake: ['Date', 'setInterval', 'clearInterval'] });
    vi.setSystemTime(new Date('2026-11-26T13:02:05Z'));
    renderButton({ times: { startedAt: '2026-11-26T12:00:00Z' } });
    const clock = () => settings().getByRole('timer', { name: 'Game time', hidden: true });
    expect(clock()).toHaveTextContent('1:02:05');

    vi.setSystemTime(new Date('2026-11-26T13:10:00Z'));
    fireEvent.click(gear());
    expect(clock()).toHaveTextContent('1:10:00');
    act(() => void vi.advanceTimersByTime(2000));
    expect(clock()).toHaveTextContent('1:10:02');
    expect(clock().querySelector('time')).toHaveAttribute('datetime', 'PT1H10M2S');

    fireEvent.keyDown(window, { key: 'Escape' });
    act(() => void vi.advanceTimersByTime(5000));
    expect(clock()).toHaveTextContent('1:10:02');
  });

  it('shows how long a game that ended lasted, days first, and nothing before the start', () => {
    const { unmount } = renderButton({ times: { status: 'FINISHED', startedAt: '2026-11-26T12:00:00Z', endedAt: '2026-11-28T15:04:05Z' } });
    expect(settings().getByRole('timer', { name: 'Game lasted', hidden: true })).toHaveTextContent('2 days, 3:04:05');
    unmount();

    renderButton({ sandbox: true, times: { startedAt: null } });
    expect(settings().queryByRole('timer', { hidden: true })).toBeNull();
  });
});
