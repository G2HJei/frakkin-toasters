import { act, fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useChatStore } from '../../live/chatStore';
import { useGameStore } from '../../live/gameStore';
import type { ChatLine, GameProjection, LogEntry, ServerMessage } from '../../wire/types';
import { Table, tableContext } from '../tableContext';
import { ChatPanel, continues } from './ChatPanel';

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
  seatChange: null,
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

// whether each message shows its writer's token and name, top to bottom
function heads(): boolean[] {
  return [...document.querySelectorAll('.chat-line')].map((item) => item.querySelector('.chat-head') !== null && item.querySelector('.line-token')!.childElementCount > 0);
}

const said = (id: number, userId: string, at: string, playerNumber: number | null = 1): ChatLine => ({ id, userId, playerNumber, text: `message ${id}`, at, admin: false, seatChange: null });

describe('a message that continues the one before', () => {
  it('has the same writer in the same seat, and comes less than 5 minutes after it', () => {
    const first = said(1, 'u1', '2026-11-25T12:00:00Z');

    expect(continues(first, said(2, 'u1', '2026-11-25T12:04:59Z'))).toBe(true);
    expect(continues(first, said(2, 'u1', '2026-11-25T12:05:00Z'))).toBe(false);
    expect(continues(first, said(2, 'u2', '2026-11-25T12:01:00Z'))).toBe(false);
    // the lobby's observer took a seat
    expect(continues(said(1, 'u1', '2026-11-25T12:00:00Z', null), said(2, 'u1', '2026-11-25T12:01:00Z'))).toBe(false);
    expect(continues(undefined, first)).toBe(false);
    expect(continues(first, { ...said(2, 'u1', '2026-11-25T12:01:00Z'), at: null })).toBe(false);
  });

  it("is the site's own as the one before, whoever its seat lines name", () => {
    const took = (id: number, userId: string, at: string): ChatLine => ({ ...said(id, userId, at), text: '', seatChange: 'TOOK' });

    expect(continues(took(1, 'u1', '2026-11-25T12:00:00Z'), took(2, 'u2', '2026-11-25T12:01:00Z'))).toBe(true);
    expect(continues(took(1, 'u1', '2026-11-25T12:00:00Z'), said(2, 'u1', '2026-11-25T12:01:00Z'))).toBe(false);
    expect(continues(said(1, 'u1', '2026-11-25T12:00:00Z'), took(2, 'u1', '2026-11-25T12:01:00Z'))).toBe(false);
  });
});

describe('ChatPanel', () => {
  it("shows a writer's messages in a row under his token and name once, until 5 minutes pass, someone else writes or the red line comes", () => {
    useChatStore.setState({
      messages: [
        said(1, 'u1', '2026-11-25T12:00:00Z'),
        said(2, 'u1', '2026-11-25T12:04:59Z'),
        said(3, 'u1', '2026-11-25T12:09:59Z'),
        said(4, 'u2', '2026-11-25T12:10:00Z', 2),
        said(5, 'u2', '2026-11-25T12:10:30Z', 2),
        said(6, 'u2', '2026-11-25T12:11:00Z', 2),
      ],
      seen: 5,
    });
    renderPanel();

    expect(heads()).toEqual([true, false, true, true, false, true]);
    expect(screen.getByText('message 2')).toBeVisible();
  });

  it('marks the first message that is new to the viewer, never his own, until he clicks the mark', () => {
    const items = () => [...document.querySelectorAll('.chat-lines > li')].map((item) => (item.classList.contains('last-seen') ? 'new' : 'message'));
    const at = '2026-11-25T12:00:00Z';
    useChatStore.setState({ messages: [said(1, 'u1', at), said(2, 'me', at), said(3, 'u1', at)], seen: 1, read: 3 });
    renderPanel();

    const mark = screen.getByRole('button', { name: 'new' });
    expect(mark).toHaveAttribute('title', 'Mark all as seen');
    expect(items()).toEqual(['message', 'message', 'new', 'message']);

    fireEvent.click(mark);
    expect(screen.queryByRole('button', { name: 'new' })).toBeNull();

    // the next one is new again, until the next click
    act(() => useChatStore.getState().receive({ type: 'chat', message: said(4, 'u1', at) }));
    expect(items()).toEqual(['message', 'message', 'message', 'new', 'message']);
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

  it('leads with the character in amber, then the name, and an observer by his name', () => {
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

    const portrait = (text: string) => screen.getByText(text).closest('li')!.querySelector('.line-token img')?.getAttribute('src') ?? null;
    const actor = (text: string) => screen.getByText(text).closest('li')!.querySelector('.actor')?.textContent?.trim() ?? null;
    expect(actor('message 1')).toBe('Laura Roslin');
    expect(portrait('message 1')).toMatch(/Laura/i);
    expect(actor('message 2')).toBeNull();
    expect(screen.getByText('message 2').closest('li')!.querySelector('.initial')).toHaveTextContent('D');
    expect(actor('message 3')).toBe('Saul Tigh');
    expect(portrait('message 3')).toMatch(/Tigh/i);
    expect(screen.getByText("Gaeta left Saul Tigh's seat.")).toBeVisible();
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

  it("shows the site's own line by its mark and name, as an admin, not an observer", () => {
    const warning = 'This lobby will be deleted in less than 23 hours if its game hasn\'t started by then.';
    useChatStore.setState({ messages: [{ id: 1, userId: null, playerNumber: null, text: warning, at: '2026-11-25T12:00:00Z', admin: true, seatChange: null }] });
    renderPanel();

    const item = screen.getByText(warning).closest('li')!;
    expect(item).toHaveClass('admin');
    expect(item.querySelector('.line-token img')).toHaveAttribute('src', '/logo.svg');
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
    // under the site's name once, with no character or observer of the user it names
    expect(heads()).toEqual([true, false, false, false, false, false]);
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
