import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine, GameProjection, LogEntry, ServerMessage } from '../../wire/types';
import type { TurnStory } from '../log/story';
import { idlePlayback, usePlayback } from '../playback';
import { Table, tableContext } from '../tableContext';
import { useBotLines } from './botLines';
import { ChatPanel } from './ChatPanel';

const game = { players: [{ number: 1, character: 'WILLIAM_ADAMA' }, { number: 2, character: 'LAURA_ROSLIN' }] } as unknown as GameProjection;

// the facts that gave the seats their characters, and took them
function played(at: string, kind: 'CharacterSelected' | 'CharacterRemoved', playerNumber: number, character: string): LogEntry {
  const fact = { kind: `PlayerFact.${kind}`, playerNumber, character };
  return { kind: 'ScopeLog', scopeId: 1, parentId: 0, actor: playerNumber, event: 'NoOpEvent', details: null, facts: [{ kind: 'Shown', fact }], automatic: false, at } as unknown as LogEntry;
}

const SETUP = [played('2026-11-25T11:00:00Z', 'CharacterSelected', 1, 'WILLIAM_ADAMA'), played('2026-11-25T11:01:00Z', 'CharacterSelected', 2, 'LAURA_ROSLIN')];

const line = (id: number, text: string, playerNumber: number | null = 1): ChatLine => ({
  id,
  userId: `u${id}`,
  playerNumber,
  text,
  at: '2026-11-25T12:00:00Z',
  admin: false,
  bot: false,
  understood: false,
  seatChange: null,
  after: null,
});

function renderPanel(props: Partial<Parameters<typeof ChatPanel>[0]> = {}) {
  const send = vi.fn(() => true);
  render(
    <Table.Provider value={tableContext(game, false, null)}>
      <ChatPanel head={null} writes myId="me" send={send} {...props} />
    </Table.Provider>,
  );
  return send;
}

beforeEach(() => {
  useChatStore.getState().reset();
  usePlayback.setState(idlePlayback);
  useBotLines.getState().set('SHOWN');
  useGameStore.setState({ log: SETUP });
});

describe('the chat store', () => {
  it('keeps a message that came both in the log and on its own once, in order', () => {
    const store = useChatStore.getState();
    store.receive({ type: 'chat', message: line(3, 'third') });
    store.receive({ type: 'chatLog', messages: [line(1, 'first'), line(3, 'third')], names: {}, lastSeen: null });
    store.receive({ type: 'chat', message: line(2, 'second') });

    expect(useChatStore.getState().messages.map((message) => message.id)).toEqual([1, 2, 3]);
  });

  it("takes the last messages' word for a line it had: the start gives the lobby's lines the seats their writers play", () => {
    const store = useChatStore.getState();
    store.receive({ type: 'chat', message: line(1, 'Seat 3 is mine', 3) });
    store.receive({ type: 'chatLog', messages: [line(1, 'Seat 3 is mine', 2)], names: {}, lastSeen: null });

    expect(useChatStore.getState().messages.map((message) => message.playerNumber)).toEqual([2]);
  });

  it("learns the writers' names from the last messages and from every room, and keeps them once their users left", () => {
    const store = useChatStore.getState();
    store.receive({ type: 'chatLog', messages: [line(1, 'first')], names: { u1: 'Bill' }, lastSeen: null });
    const room = (players: { userId: string; name: string }[]) => ({ type: 'room', room: { players, observers: [], seatHistory: [] } }) as unknown as ServerMessage;
    store.receive(room([{ userId: 'u2', name: 'Dee' }]));
    store.receive(room([]));

    expect(useChatStore.getState().names).toEqual({ u1: 'Bill', u2: 'Dee' });
  });

  it('keeps the reason of a refused message', () => {
    useChatStore.getState().receive({ type: 'chatRejected', message: 'Slow down' });

    expect(useChatStore.getState().rejected).toBe('Slow down');
  });
});

const said = (id: number, userId: string, at: string, playerNumber: number | null = 1): ChatLine => ({ id, userId, playerNumber, text: `message ${id}`, at, admin: false, bot: false, understood: false, seatChange: null, after: null });

describe('ChatPanel', () => {
  it('marks the first message that is new to the viewer, never his own, until he clicks the mark', () => {
    const items = () => [...document.querySelectorAll('.chat-lines > li')].map((item) => (item.classList.contains('last-seen') ? 'new' : 'message'));
    const at = '2026-11-25T12:00:00Z';
    useChatStore.setState({ messages: [said(1, 'u1', at), said(2, 'me', at), said(3, 'u1', at)], seen: 1, read: 3 });
    renderPanel();

    const mark = screen.getByRole('button', { name: 'new' });
    expect(items()).toEqual(['message', 'message', 'new', 'message']);

    fireEvent.click(mark);
    expect(screen.queryByRole('button', { name: 'new' })).toBeNull();

    // the next one is new again, until the next click
    act(() => useChatStore.getState().receive({ type: 'chat', message: said(4, 'u1', at) }));
    expect(items()).toEqual(['message', 'message', 'message', 'new', 'message']);
  });

  it("keeps a bot's line until the table has played up to it, and shows a person's at once", () => {
    const [draws, moves] = [played('2026-11-25T12:00:00Z', 'CharacterSelected', 1, 'WILLIAM_ADAMA'), played('2026-11-25T12:00:00Z', 'CharacterSelected', 2, 'LAURA_ROSLIN')];
    const story = [{ turn: 1, player: 1, character: null, steps: [{ step: null, at: null, lines: [{ key: 'draws', entry: draws }, { key: 'moves', entry: moves }] }] }] as unknown as TurnStory[];
    const bots = (id: number, after: number) => ({ ...said(id, 'bot', '2026-11-25T12:00:00Z', 2), bot: true, after });
    useGameStore.setState({ log: [draws, moves] });
    usePlayback.setState({ story, told: 2, hidden: new Set(['draws', 'moves']) });
    useChatStore.setState({ messages: [bots(1, 0), bots(2, 1), bots(3, 2), { ...said(4, 'u1', '2026-11-25T12:00:00Z'), after: 2 }, bots(5, 3)] });
    renderPanel();
    const shown = () => screen.queryAllByText(/^message/).map((one) => one.textContent);
    expect(shown()).toEqual(['message 1', 'message 4']);

    act(() => usePlayback.setState({ hidden: new Set(['moves']) }));
    expect(shown()).toEqual(['message 1', 'message 2', 'message 4']);
    act(() => usePlayback.setState({ hidden: new Set() }));
    expect(shown()).toEqual(['message 1', 'message 2', 'message 3', 'message 4']);

    // the entry it came after is in the log, but the table hasn't taken it in yet
    act(() => useGameStore.setState({ log: [draws, moves, draws] }));
    expect(shown()).not.toContain('message 5');
    act(() => usePlayback.setState({ told: 3 }));
    expect(shown()).toContain('message 5');
  });

  describe('with the bots talking', () => {
    beforeEach(() => vi.useFakeTimers());
    afterEach(() => vi.useRealTimers());

    const bots = (id: number, after: number | null = null) => ({ ...said(id, 'bot', '2026-11-25T12:00:00Z', 2), bot: true, after });
    const arrives = (...messages: ChatLine[]) => act(() => messages.forEach((message) => useChatStore.getState().receive({ type: 'chat', message })));
    const passes = (ms: number) => {
      act(() => {
        vi.advanceTimersByTime(ms);
      });
    };
    const shown = () => screen.queryAllByText(/^message/).map((one) => one.textContent);

    it("shows a bot's line a moment after it came, several one after another, and a person's at once", () => {
      useChatStore.getState().receive({ type: 'chatLog', messages: [bots(1)], names: {}, lastSeen: null });
      renderPanel();
      expect(shown()).toEqual(['message 1']);

      arrives(said(2, 'me', '2026-11-25T12:00:00Z'), bots(3), bots(4));
      expect(shown()).toEqual(['message 1', 'message 2']);
      passes(1000);
      expect(shown()).toEqual(['message 1', 'message 2', 'message 3']);
      passes(500);
      expect(shown()).toEqual(['message 1', 'message 2', 'message 3', 'message 4']);
    });

    it('lets none of many wait long', () => {
      renderPanel();
      arrives(...Array.from({ length: 20 }, (_, at) => bots(at + 1)));

      passes(4000);
      expect(shown()).toHaveLength(20);
    });

    it('counts the moment from when the table has played up to the line', () => {
      const entry = played('2026-11-25T12:00:00Z', 'CharacterSelected', 1, 'WILLIAM_ADAMA');
      useGameStore.setState({ log: [entry] });
      usePlayback.setState({ story: [{ turn: 1, player: 1, character: null, steps: [{ step: null, at: null, lines: [{ key: 'draws', entry }] }] }] as unknown as TurnStory[], told: 1, hidden: new Set(['draws']) });
      renderPanel();
      arrives(bots(1, 1));
      passes(5000);
      expect(shown()).toEqual([]);

      act(() => usePlayback.setState({ hidden: new Set() }));
      expect(shown()).toEqual([]);
      passes(1000);
      expect(shown()).toEqual(['message 1']);
    });
  });

  it("leaves out the bots' lines where the user hides them, never a seat line", () => {
    const took = { ...said(2, 'bot', '2026-11-25T12:00:00Z', 2), text: '', seatChange: 'TOOK' } as ChatLine;
    useChatStore.setState({ messages: [{ ...said(1, 'bot', '2026-11-25T12:00:00Z', 2), bot: true }, took, said(3, 'u1', '2026-11-25T12:00:00Z')], names: { bot: 'Bold Bot' } });
    renderPanel();
    expect(screen.getByText('message 1')).toBeVisible();

    act(() => useBotLines.getState().set('HIDDEN'));

    expect(screen.queryByText('message 1')).toBeNull();
    expect(screen.getByText("Bold Bot took Laura Roslin's seat.")).toBeVisible();
    expect(screen.getByText('message 3')).toBeVisible();
  });

  it("shows everyone's messages, and sends on Enter", () => {
    useChatStore.setState({ messages: [line(1, 'So say we all'), line(2, 'He is bluffing', null)] });
    const send = renderPanel();

    expect(screen.getByText('So say we all')).toBeVisible();
    expect(screen.getByText('He is bluffing')).toBeVisible();
    const field = screen.getByLabelText('message');
    fireEvent.change(field, { target: { value: '  Action stations  ' } });
    fireEvent.keyDown(field, { key: 'Enter' });

    expect(send).toHaveBeenCalledWith('Action stations');
    expect(field).toHaveValue('');
  });

  it('names a player by his character and his name, and an observer by his name', () => {
    useChatStore.setState({ messages: [line(1, 'So say we all'), line(2, 'Watching', null)], names: { u1: 'Bill', u2: 'Dee' } });
    renderPanel();

    const head = screen.getByText('So say we all').closest('li')!.querySelector('.chat-head')!;
    expect(head.querySelector('.actor')).toHaveTextContent('William Adama');
    expect(head.textContent).toMatch(/^William Adama Bill/);
    expect(screen.getByText('Watching').closest('li')).toHaveTextContent('Dee observer');
  });

  it('keeps the character a seat played when its writer said a message: an executed one until he chooses the next has none', () => {
    const executed = played('2026-11-25T12:10:00Z', 'CharacterRemoved', 2, 'LAURA_ROSLIN');
    useGameStore.setState({ log: [...SETUP, executed, played('2026-11-25T12:20:00Z', 'CharacterSelected', 2, 'SAUL_TIGH')] });
    const left = { ...said(4, 'u3', '2026-11-25T12:30:00Z', 2), text: '', seatChange: 'LEFT' } as ChatLine;
    useChatStore.setState({
      messages: [said(1, 'u2', '2026-11-25T12:00:00Z', 2), said(2, 'u2', '2026-11-25T12:15:00Z', 2), said(3, 'u2', '2026-11-25T12:25:00Z', 2), left],
      names: { u2: 'Dee', u3: 'Gaeta' },
    });
    // the table plays the character he chose next
    render(
      <Table.Provider value={tableContext({ players: [{ number: 2, character: 'SAUL_TIGH' }] } as unknown as GameProjection, false, null)}>
        <ChatPanel head={null} writes myId="me" send={() => true} />
      </Table.Provider>,
    );

    const actor = (text: string) => screen.getByText(text).closest('li')!.querySelector('.actor')?.textContent?.trim() ?? null;
    expect(actor('message 1')).toBe('Laura Roslin');
    expect(actor('message 2')).toBeNull();
    expect(actor('message 3')).toBe('Saul Tigh');
    expect(screen.getByText("Gaeta left Saul Tigh's seat.")).toBeVisible();
  });

  it('names the writer again above what he says right after he reveals as a Cylon', () => {
    const fact = { kind: 'PlayerFact.LoyaltyCardRevealed', playerNumber: 2, card: 'CYLON_REDUCE_MORALE' };
    const reveals = { ...SETUP[1], facts: [{ kind: 'Shown', fact }] } as unknown as LogEntry;
    useGameStore.setState({ log: [...SETUP, reveals] });
    const says = (id: number, after: number) => ({ ...said(id, 'u2', '2026-11-25T12:00:00Z', 2), after });
    useChatStore.setState({ messages: [says(1, 2), says(2, 2), says(3, 3), says(4, 3)], names: { u2: 'Dee' } });
    renderPanel();

    const named = [1, 2, 3, 4].map((id) => screen.getByText(`message ${id}`).closest('li')!.querySelector('.chat-head') !== null);
    expect(named).toEqual([true, false, true, false]);
  });

  it('only names the writer in the lobby, where nobody plays a character yet', () => {
    useChatStore.setState({ messages: [line(1, 'Seat 2 is mine', 2), line(2, 'Watching', null)], names: { u1: 'Dee', u2: 'Bill' } });
    render(<ChatPanel head={<h2>Chat</h2>} writes myId="me" send={() => true} />);

    const head = screen.getByText('Seat 2 is mine').closest('li')!.querySelector('.chat-head')!;
    expect(head.querySelector('.actor')).toBeNull();
    expect(head.textContent).toMatch(/^Dee/);
    expect(head).not.toHaveTextContent('seat');
    expect(screen.getByText('Watching').closest('li')).toHaveTextContent('observer');
  });

  it("shows the site's own line by its name, as an admin, not an observer", () => {
    const warning = 'This lobby will be deleted in less than 23 hours if its game hasn\'t started by then.';
    useChatStore.setState({ messages: [{ id: 1, userId: null, playerNumber: null, text: warning, at: '2026-11-25T12:00:00Z', admin: true, bot: false, understood: false, seatChange: null, after: null }] });
    renderPanel();

    const item = screen.getByText(warning).closest('li')!;
    expect(item).toHaveClass('admin');
    expect(item.querySelector('.chat-head')!.textContent).toMatch(/^Frakkin Toastersadmin/);
    expect(item).not.toHaveTextContent('observer');
  });

  it("tells who took a seat or left it as the site's own line, naming the seat by its character", () => {
    const seatLine = (id: number, userId: string, seatChange: ChatLine['seatChange'], playerNumber: number | null = 2): ChatLine => ({
      ...said(id, userId, '2026-11-25T12:00:00Z', playerNumber),
      text: '',
      seatChange,
    });
    useChatStore.setState({
      messages: [
        seatLine(1, 'u1', 'LEFT'),
        seatLine(2, 'bot', 'TOOK'),
        seatLine(3, 'bot', 'REMOVED'),
        seatLine(4, 'u2', 'VOTED_OUT', 1),
        seatLine(5, 'u3', 'BANNED', 1),
        seatLine(6, 'u1', 'TIMED_OUT', 1),
      ],
      names: { u1: 'Dee', bot: 'Steady Bot 1', u2: 'Gaeta', u3: 'Zarek' },
    });
    renderPanel();

    expect(screen.getByText("Dee left Laura Roslin's seat.").closest('li')).toHaveClass('admin');
    expect(screen.getByText("Steady Bot 1 took Laura Roslin's seat.")).toBeVisible();
    expect(screen.getByText("The host removed Steady Bot 1 from Laura Roslin's seat.")).toBeVisible();
    expect(screen.getByText("The players voted Gaeta out of William Adama's seat.")).toBeVisible();
    expect(screen.getByText('The host banned Zarek from the game.')).toBeVisible();
    expect(screen.getByText("Dee ran out of time and lost William Adama's seat.")).toBeVisible();
    // under the site's name, with no character or observer of the user it names
    expect(document.querySelector('.chat-head')!.textContent).toMatch(/^Frakkin Toastersadmin/);
    expect(document.querySelector('.actor')).toBeNull();
  });

  it("tells a lobby's seat line by the table, as its seat is no seat of the game", () => {
    const lobbyLine = (id: number, userId: string, seatChange: ChatLine['seatChange']): ChatLine => ({
      ...said(id, userId, '2026-11-25T12:00:00Z', null),
      text: '',
      seatChange,
    });
    useChatStore.setState({
      messages: [lobbyLine(1, 'u1', 'TOOK'), lobbyLine(2, 'u1', 'LEFT'), lobbyLine(3, 'bot', 'TOOK'), lobbyLine(4, 'bot', 'REMOVED'), lobbyLine(5, 'u2', 'KICKED'), lobbyLine(6, 'u3', 'BANNED')],
      names: { u1: 'Dee', bot: 'Steady Bot 1', u2: 'Gaeta', u3: 'Zarek' },
    });
    renderPanel();

    expect(screen.getByText('Dee sat down at the table.').closest('li')).toHaveClass('admin');
    expect(screen.getByText('Dee left the table.')).toBeVisible();
    expect(screen.getByText('Steady Bot 1 sat down at the table.')).toBeVisible();
    expect(screen.getByText('The host removed Steady Bot 1 from the table.')).toBeVisible();
    expect(screen.getByText('The host removed Gaeta from the table.')).toBeVisible();
    expect(screen.getByText('The host banned Zarek from the game.')).toBeVisible();
    // the site's own, not an observer's
    expect(document.querySelector('.chat-line')).not.toHaveTextContent('observer');
  });

  it('lets whoever only watches a finished game read', () => {
    useChatStore.setState({ messages: [line(1, 'at the table')] });
    renderPanel({ writes: false });

    expect(screen.getByText('at the table')).toBeVisible();
    expect(screen.queryByLabelText('message')).toBeNull();
  });
});
