import { fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useChatStore } from '../../live/chatStore';
import type { ChatLine, GameProjection, ServerMessage } from '../../wire/types';
import { Table, tableContext } from '../tableContext';
import { ChatPanel, continues } from './ChatPanel';

const game = { players: [{ number: 1, character: 'WILLIAM_ADAMA' }, { number: 2, character: 'LAURA_ROSLIN' }] } as unknown as GameProjection;

const line = (id: number, text: string, playerNumber: number | null = 1): ChatLine => ({
  id,
  userId: `u${id}`,
  playerNumber,
  text,
  at: '2026-11-25T12:00:00Z',
  admin: false,
});

function renderPanel(props: Partial<Parameters<typeof ChatPanel>[0]> = {}) {
  const send = vi.fn(() => true);
  render(
    <Table.Provider value={tableContext(game, false, null)}>
      <ChatPanel head={null} writes seenBefore={null} send={send} {...props} />
    </Table.Provider>,
  );
  return send;
}

beforeEach(() => useChatStore.getState().reset());

describe('the chat store', () => {
  it('keeps a message that came both in the log and on its own once, in order', () => {
    const store = useChatStore.getState();
    store.receive({ type: 'chat', message: line(3, 'third') });
    store.receive({ type: 'chatLog', messages: [line(1, 'first'), line(3, 'third')], names: {} });
    store.receive({ type: 'chat', message: line(2, 'second') });

    expect(useChatStore.getState().messages.map((message) => message.id)).toEqual([1, 2, 3]);
  });

  it("takes the last messages' word for a line it had: the start gives the lobby's lines the seats their writers play", () => {
    const store = useChatStore.getState();
    store.receive({ type: 'chat', message: line(1, 'Seat 3 is mine', 3) });
    store.receive({ type: 'chatLog', messages: [line(1, 'Seat 3 is mine', 2)], names: {} });

    expect(useChatStore.getState().messages.map((message) => message.playerNumber)).toEqual([2]);
  });

  it("learns the writers' names from the last messages and from every room, and keeps them once their users left", () => {
    const store = useChatStore.getState();
    store.receive({ type: 'chatLog', messages: [line(1, 'first')], names: { u1: 'Bill' } });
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

const said = (id: number, userId: string, at: string, playerNumber: number | null = 1): ChatLine => ({ id, userId, playerNumber, text: `message ${id}`, at, admin: false });

describe('a message that continues the one before', () => {
  it('has the same writer in the same seat, and comes less than 5 minutes after it', () => {
    const first = said(1, 'u1', '2026-11-25T12:00:00Z');

    expect(continues(first, said(2, 'u1', '2026-11-25T12:04:59Z'))).toBe(true);
    expect(continues(first, said(2, 'u1', '2026-11-25T12:05:00Z'))).toBe(false);
    expect(continues(first, said(2, 'u2', '2026-11-25T12:01:00Z'))).toBe(false);
    // the lobby's observer took a seat
    expect(continues(said(1, 'u1', '2026-11-25T12:00:00Z', null), said(2, 'u1', '2026-11-25T12:01:00Z'))).toBe(false);
    expect(continues(undefined, first)).toBe(false);
    expect(continues(first, { ...said(2, 'u1', '2026-11-25T12:01:00Z'), at: null } as unknown as ChatLine)).toBe(false);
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
    });
    renderPanel({ seenBefore: 5 });

    expect(heads()).toEqual([true, false, true, true, false, true]);
    expect(screen.getByText('message 2')).toBeVisible();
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

  it('only names the writer in the lobby, where nobody plays a character yet', () => {
    useChatStore.setState({ messages: [line(1, 'Seat 2 is mine', 2), line(2, 'Watching', null)], names: { u1: 'Dee', u2: 'Bill' } });
    render(<ChatPanel head={<h2>Chat</h2>} writes seenBefore={null} send={() => true} />);

    const head = screen.getByText('Seat 2 is mine').closest('li')!.querySelector('.chat-head')!;
    expect(head.querySelector('.actor')).toBeNull();
    expect(head.textContent).toMatch(/^Dee/);
    expect(head).not.toHaveTextContent('seat');
    expect(screen.getByText('Watching').closest('li')).toHaveTextContent('observer');
  });

  it("shows the site's own line by its mark and name, as an admin, not an observer", () => {
    const warning = 'This lobby will be deleted in less than 23 hours if its game hasn\'t started by then.';
    useChatStore.setState({ messages: [{ id: 1, userId: null, playerNumber: null, text: warning, at: '2026-11-25T12:00:00Z', admin: true }] });
    renderPanel();

    const item = screen.getByText(warning).closest('li')!;
    expect(item).toHaveClass('admin');
    expect(item.querySelector('.line-token img')).toHaveAttribute('src', '/logo.svg');
    expect(item.querySelector('.chat-head')!.textContent).toMatch(/^Frakkin Toastersadmin/);
    expect(item).not.toHaveTextContent('observer');
  });

  it('lets whoever only watches a finished game read', () => {
    useChatStore.setState({ messages: [line(1, 'at the table')] });
    renderPanel({ writes: false });

    expect(screen.getByText('at the table')).toBeVisible();
    expect(screen.queryByLabelText('message')).toBeNull();
  });
});
