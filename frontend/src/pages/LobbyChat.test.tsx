import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { LobbyLine } from '../api/queries';
import { LobbyChat } from './LobbyChat';

const line = (id: number, userId: string, name: string, text: string): LobbyLine => ({ id, userId, name, text, at: '2026-11-26T12:00:00Z', admin: false });
const welcome: LobbyLine = { id: 1, userId: null, name: 'Frakkin Toasters', text: 'Welcome to the fleet. Good hunting.', at: '2026-11-26T11:00:00Z', admin: true };

// the server: who is logged in, the chat's lines, and what a post answers (a line, or a refusal)
function stubServer(lines: LobbyLine[], post: (text: string) => Response) {
  const fetch = vi.fn(async (path: string, init?: RequestInit) => {
    if (path === '/api/me') {
      return new Response(JSON.stringify({ id: 'u1', name: 'Starbuck', settings: {} }), { status: 200 });
    }
    if (path === '/api/lobby/chat' && init?.method === 'POST') {
      return post((JSON.parse(String(init.body)) as { text: string }).text);
    }
    if (path === '/api/lobby/chat') {
      return new Response(JSON.stringify(lines), { status: 200 });
    }
    return new Response('{}', { status: 200 });
  });
  vi.stubGlobal('fetch', fetch);
  return fetch;
}

function renderChat() {
  return render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter>
        <LobbyChat online={[]} />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

const shown = () => [...document.querySelectorAll('.lobby-chat-lines li')].map((li) => [li.querySelector('.lobby-chat-name')?.textContent, li.querySelector('.lobby-chat-text')?.textContent, li.classList.contains('mine')]);
const chatAsks = (fetch: ReturnType<typeof stubServer>) => fetch.mock.calls.filter(([path, init]) => path === '/api/lobby/chat' && !init?.method?.startsWith('P')).length;

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('the play page chat', () => {
  it("shows the last messages, the viewer's own marked, and sends one on Enter", async () => {
    const lines = [line(1, 'u2', 'Apollo', 'Anyone for a game?'), line(2, 'u1', 'Starbuck', 'Me')];
    stubServer(lines, (text) => {
      const posted = line(3, 'u1', 'Starbuck', text);
      lines.push(posted);
      return new Response(JSON.stringify(posted), { status: 200 });
    });
    renderChat();

    await waitFor(() =>
      expect(shown()).toEqual([
        ['Apollo', 'Anyone for a game?', false],
        ['Starbuck', 'Me', true],
      ]),
    );
    const box = screen.getByRole('textbox', { name: 'message' });
    fireEvent.change(box, { target: { value: '  Two seats left  ' } });
    fireEvent.keyDown(box, { key: 'Enter' });

    await waitFor(() => expect(shown().at(-1)).toEqual(['Starbuck', 'Two seats left', true]));
    expect(box).toHaveValue('');
  });

  it("shows each writer's initial, and the site's welcome as an admin line that opens no user's page", async () => {
    stubServer([welcome, line(2, 'u2', 'apollo', 'Anyone for a game?')], () => new Response('{}', { status: 200 }));
    renderChat();

    await waitFor(() => expect(document.querySelectorAll('.lobby-chat-lines li')).toHaveLength(2));
    const [site, apollo] = document.querySelectorAll('.lobby-chat-lines li');
    expect(site).toHaveClass('admin');
    expect(site.querySelector('.lobby-chat-name')).toHaveTextContent('Frakkin Toasters');
    expect(site.querySelector('a')).toBeNull();
    expect(site.querySelector('.badge.admin')).toHaveTextContent('admin');
    expect(site.querySelector('.lobby-chat-token img')).toHaveAttribute('src', '/logo.svg');
    expect(site.querySelector('.lobby-chat-text')).toHaveTextContent('Welcome to the fleet. Good hunting.');
    expect(apollo).not.toHaveClass('admin');
    expect(apollo.querySelector('.lobby-chat-token')).toHaveTextContent('A');
    expect(apollo.querySelector('a.lobby-chat-name')).toHaveAttribute('href', '/users/u2');
  });

  it('shows why the server refused a message and keeps it in the box', async () => {
    stubServer([], () => new Response(JSON.stringify({ message: 'Slow down: at most 5 messages in 10 seconds' }), { status: 429 }));
    renderChat();

    expect(await screen.findByText('Nothing said yet.')).toBeInTheDocument();
    const box = screen.getByRole('textbox', { name: 'message' });
    fireEvent.change(box, { target: { value: 'Frak' } });
    fireEvent.keyDown(box, { key: 'Enter' });
    expect(screen.queryByRole('button', { name: 'Send' })).toBeNull();

    expect(await screen.findByRole('alert')).toHaveTextContent('Slow down: at most 5 messages in 10 seconds');
    expect(box).toHaveValue('Frak');
  });

  it('asks for the messages again every 10 seconds', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const fetch = stubServer([], () => new Response('{}', { status: 200 }));
    renderChat();
    await waitFor(() => expect(chatAsks(fetch)).toBe(1));

    await act(() => vi.advanceTimersByTimeAsync(9_000));
    expect(chatAsks(fetch)).toBe(1);
    await act(() => vi.advanceTimersByTimeAsync(1_500));
    expect(chatAsks(fetch)).toBe(2);
  });
});
