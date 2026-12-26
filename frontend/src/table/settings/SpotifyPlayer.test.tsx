import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { UserSettings } from '../../api/queries';
import { SpotifySetting } from './SpotifyPlayer';

// the user the server keeps, and the PUTs it got; `refuses` answers them with an error
function stubServer(settings: UserSettings & Record<string, unknown>, refuses = false) {
  let me = { id: 'helo', name: 'Helo', settings };
  const puts: unknown[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (_path: string, init?: RequestInit) => {
      if (init?.method === 'PUT') {
        const body = JSON.parse(init.body as string);
        puts.push(body);
        if (refuses) {
          return new Response(JSON.stringify({ message: 'Not now' }), { status: 500 });
        }
        me = { ...me, ...body };
      }
      return new Response(JSON.stringify(me), { status: 200 });
    }),
  );
  return puts;
}

async function open() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <SpotifySetting />
    </QueryClientProvider>,
  );
  await screen.findByRole('radiogroup', { name: 'Spotify player' });
}

const radio = (name: string) => screen.getByRole('radio', { name });
const player = () => screen.queryByTitle<HTMLIFrameElement>('Spotify player');

// the embed's message to the page, and what the page answers it
function says(type: string, origin = 'https://open.spotify.com') {
  const frame = player()!.contentWindow!;
  const answers = vi.spyOn(frame, 'postMessage').mockImplementation(() => {});
  window.dispatchEvent(new MessageEvent('message', { data: { type }, origin, source: frame }));
  const answered = [...answers.mock.calls];
  answers.mockRestore();
  return answered;
}

afterEach(() => vi.unstubAllGlobals());

describe('the Spotify player', () => {
  it('is off by default, and embeds nothing', async () => {
    stubServer({});
    await open();

    expect(radio('Off')).toBeChecked();
    expect(player()).toBeNull();
  });

  it('is embedded and played once the user turns it on, saved beside his other settings, and gone once turned off', async () => {
    const puts = stubServer({ other: 1 });
    await open();

    fireEvent.click(radio('On'));
    await waitFor(() => expect(player()).not.toBeNull());
    expect(player()!.src).toContain('https://open.spotify.com/embed/playlist/7yAtGQ2dnicIJIDaC8CY2X?');
    expect(player()!.getAttribute('allow')).toContain('autoplay');
    // it loads out of sight too, or it wouldn't play at once
    expect(player()).toHaveAttribute('loading', 'eager');
    const embedded = player();
    await waitFor(() => expect(puts).toEqual([{ name: 'Helo', settings: { other: 1, spotify: true } }]));

    expect(says('playback_update')).toEqual([]);
    expect(says('ready', 'https://example.com')).toEqual([]);
    expect(says('ready')).toEqual([[{ command: 'play' }, 'https://open.spotify.com']]);
    // the save doesn't embed it anew, which would stop the music
    expect(player()).toBe(embedded);

    fireEvent.click(radio('Off'));
    await waitFor(() => expect(player()).toBeNull());
    await waitFor(() => expect(puts).toHaveLength(2));
    expect(puts[1]).toEqual({ name: 'Helo', settings: { other: 1, spotify: false } });
  });

  it('waits for its own play button at a table opened later', async () => {
    stubServer({ spotify: true });
    await open();

    expect(radio('On')).toBeChecked();
    expect(player()).toHaveAttribute('loading', 'lazy');
    expect(says('ready')).toEqual([]);
  });

  it('is taken back when the server refuses the setting', async () => {
    stubServer({}, true);
    await open();

    fireEvent.click(radio('On'));

    expect(await screen.findByText('Not now')).toBeInTheDocument();
    expect(radio('Off')).toBeChecked();
    expect(player()).toBeNull();
  });
});
