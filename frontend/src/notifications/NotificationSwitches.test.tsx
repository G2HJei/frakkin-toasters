import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { openOn, stubPush, unstubPush } from '../test/phone';
import { useInstall, watchInstall } from './install';
import { NotificationSwitches } from './NotificationSwitches';
import { usePushHere } from './push';

const KEY = 'BCVxsr7N';

interface Server {
  settings: { sound: boolean; push: boolean; email: boolean; pushApps: number };
  channels: { email: boolean; pushKey: string | null };
  email: string | null;
}

// the settings the server keeps, the PUTs it got and what it answers them with
let puts: unknown[] = [];
let refuses = false;

function stubServer(given: Partial<Server> = {}) {
  const server: Server = {
    settings: { sound: true, push: false, email: true, pushApps: 0, ...given.settings },
    channels: { email: true, pushKey: KEY, ...given.channels },
    email: given.email === undefined ? 'kara@example.com' : given.email,
  };
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string, init?: { method?: string; body?: string }) => {
      const json = (body: unknown) => new Response(JSON.stringify(body), { status: 200 });
      if (path === '/api/me') {
        return json({ id: 'kara', name: 'Kara', email: server.email, settings: {} });
      }
      if (path === '/api/notifications/channels') {
        return json(server.channels);
      }
      if (path === '/api/me/push-subscriptions') {
        server.settings.pushApps = init?.method === 'POST' ? 1 : 0;
        return new Response(null, { status: 204 });
      }
      if (path === '/api/me/notifications' && init?.method === 'PUT') {
        if (refuses) {
          return new Response(JSON.stringify({ message: 'The server is away' }), { status: 500 });
        }
        puts.push(JSON.parse(init.body ?? '{}'));
        Object.assign(server.settings, puts.at(-1));
      }
      return json(server.settings);
    }),
  );
}

async function open() {
  const page = render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <NotificationSwitches />
    </QueryClientProvider>,
  );
  await screen.findByRole('group', { name: 'Sound' });
  return page;
}

const row = (name: string) => screen.findByRole('group', { name });
const pushRow = () => row('Push notifications');
const radio = (group: HTMLElement, name: 'On' | 'Off') => within(group).getByRole('radio', { name });
const tap = async (element: HTMLElement) => act(async () => void fireEvent.click(element));

let played = 0;

beforeEach(() => {
  puts = [];
  refuses = false;
  played = 0;
  document.cookie = 'XSRF-TOKEN=token';
  useInstall.setState({ prompt: null, failed: false, installed: false });
  usePushHere.setState({ here: null });
  vi.stubGlobal(
    'Audio',
    class {
      volume = 1;
      play() {
        played++;
        return Promise.resolve();
      }
    },
  );
  openOn('computer');
});

afterEach(() => {
  unstubPush();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('the sound and the emails', () => {
  it('come before the pushes', async () => {
    stubServer();
    await open();
    await pushRow();

    expect(screen.getAllByRole('group').map((group) => group.getAttribute('aria-label'))).toEqual(['Sound', 'Email notifications', 'Push notifications']);
  });

  it('are saved at once, all three together, and the sound plays as it is turned on', async () => {
    stubServer();
    await open();
    const sound = await row('Sound');
    expect(radio(sound, 'On')).toBeChecked();

    await tap(radio(sound, 'Off'));
    await waitFor(() => expect(puts).toEqual([{ sound: false, push: false, email: true }]));
    expect(played).toBe(0);
    await tap(radio(sound, 'On'));
    await waitFor(() => expect(puts).toHaveLength(2));
    expect(played).toBe(1);

    await tap(radio(await row('Email notifications'), 'Off'));
    await waitFor(() => expect(puts.at(-1)).toEqual({ sound: true, push: false, email: false }));
    expect(radio(await row('Email notifications'), 'Off')).toBeChecked();
  });

  it('go back when the server refuses', async () => {
    stubServer();
    await open();
    refuses = true;

    await tap(radio(await row('Sound'), 'Off'));

    expect(await screen.findByText('The server is away')).toBeInTheDocument();
    expect(radio(await row('Sound'), 'On')).toBeChecked();
  });

  it('say that the account has no email address', async () => {
    stubServer({ email: null });
    await open();

    expect(await row('Email notifications')).toHaveTextContent('Your account has no email address');
    expect(within(await row('Email notifications')).queryByRole('radiogroup')).toBeNull();
  });

  it('are left out where the server sends none, as the pushes are', async () => {
    stubServer({ channels: { email: false, pushKey: null } });
    await open();
    await waitFor(() => expect(fetch).toHaveBeenCalledWith('/api/notifications/channels', expect.anything()));

    expect(screen.queryByRole('group', { name: 'Email notifications' })).toBeNull();
    expect(screen.queryByRole('group', { name: 'Push notifications' })).toBeNull();
  });
});

describe('the pushes in the installed app', () => {
  it('ask for the permission on the tap, subscribe with the server’s key and are on', async () => {
    openOn('iphoneApp', true);
    stubServer();
    const push = stubPush('default');
    await open();
    expect(radio(await pushRow(), 'Off')).toBeChecked();
    expect(push.asked).toBe(0);

    await tap(radio(await pushRow(), 'On'));

    await waitFor(() => expect(puts).toEqual([{ sound: true, push: true, email: true }]));
    expect(push).toMatchObject({ asked: 1, subscribed: KEY, registered: ['/sw.js'] });
    expect(fetch).toHaveBeenCalledWith('/api/me/push-subscriptions', expect.objectContaining({ method: 'POST' }));
    expect(radio(await pushRow(), 'On')).toBeChecked();
    expect(await pushRow()).not.toHaveTextContent("doesn't receive them yet");

    // off only stops them: the app stays subscribed
    await tap(radio(await pushRow(), 'Off'));
    await waitFor(() => expect(puts.at(-1)).toEqual({ sound: true, push: false, email: true }));
    expect(push.subscribed).toBe(KEY);
  });

  it('stay off when the user refuses, and say where the phone allows them again', async () => {
    openOn('iphoneApp', true);
    stubServer();
    const push = stubPush('default');
    push.answer = 'denied';
    await open();

    await tap(radio(await pushRow(), 'On'));

    expect(await within(await pushRow()).findByText('Blocked')).toBeInTheDocument();
    expect(await pushRow()).toHaveTextContent('Settings › Notifications › Frakkin Toasters');
    expect(puts).toEqual([]);
    expect(push.subscribed).toBeNull();
  });

  it('say so when they are on for another phone, and this one can join', async () => {
    openOn('android', true);
    stubServer({ settings: { sound: true, push: true, email: true, pushApps: 1 } });
    const push = stubPush('default');
    await open();
    expect(await within(await pushRow()).findByRole('note')).toHaveTextContent("On for another device. This phone doesn't receive them yet. Receive here");
    expect(radio(await pushRow(), 'On')).toBeChecked();

    await tap(within(await pushRow()).getByRole('button', { name: 'Receive here' }));

    expect(push.subscribed).toBe(KEY);
    await waitFor(async () => expect(within(await pushRow()).queryByRole('note')).toBeNull());
  });

  it('are none on a phone whose system knows none', async () => {
    openOn('iphoneApp', true);
    stubServer();
    await open();

    expect(await pushRow()).toHaveTextContent('needs iOS 16.4 or later');
    expect(within(await pushRow()).queryByRole('radiogroup')).toBeNull();
  });
});

describe("the pushes in a phone's browser", () => {
  const button = async () => within(await pushRow()).queryByRole('button', { name: 'Install' });
  const firstStep = async () => within(await pushRow()).getAllByRole('listitem')[0];

  it('lead to the app by the menus where the browser has no prompt, and subscribe nothing', async () => {
    openOn('iphone');
    stubServer();
    const push = stubPush('granted');
    await open();

    expect(await firstStep()).toHaveTextContent('Install the app: Share › Add to Home Screen');
    expect(await button()).toBeNull();
    expect(within(await pushRow()).queryByRole('radiogroup')).toBeNull();
    expect(push.subscribed).toBeNull();
  });

  it('open the browser’s prompt, once for each event, and check the step off once it is installed', async () => {
    openOn('android');
    stubServer();
    watchInstall();
    await open();
    expect(await firstStep()).toHaveTextContent('⋮ › Add to Home screen › Install');

    const offer = () => {
      const event = Object.assign(new Event('beforeinstallprompt', { cancelable: true }), { prompt: vi.fn(() => Promise.resolve({ outcome: 'dismissed' })) });
      act(() => void window.dispatchEvent(event));
      return event;
    };
    const first = offer();
    expect(first.defaultPrevented).toBe(true);
    await tap((await button())!);
    expect(first.prompt).toHaveBeenCalledTimes(1);
    expect(await button()).toBeNull();
    expect(await firstStep()).toHaveTextContent('⋮ › Add to Home screen › Install');

    offer();
    await tap((await button())!);
    act(() => void window.dispatchEvent(new Event('appinstalled')));
    expect(await firstStep()).toHaveTextContent('Install the app ✓');
    expect(await button()).toBeNull();
  });

  it('use navigator.install() where the browser has it, and the steps once it fails', async () => {
    openOn('android');
    stubServer();
    const install = vi.fn((): Promise<unknown> => Promise.reject(new DOMException('dismissed', 'AbortError')));
    Object.defineProperty(navigator, 'install', { configurable: true, value: install });
    await open();

    await tap((await button())!);
    expect(install).toHaveBeenCalledTimes(1);
    expect(await button()).toBeInTheDocument(); // dismissed: he may think again

    install.mockImplementationOnce(() => Promise.reject(new DOMException('no id', 'DataError')));
    await tap((await button())!);
    expect(await button()).toBeNull();
    expect(await firstStep()).toHaveTextContent('⋮ › Add to Home screen › Install');

    act(() => useInstall.setState({ failed: false }));
    install.mockImplementationOnce(() => Promise.resolve({}));
    await tap((await button())!);
    expect(await firstStep()).toHaveTextContent('Install the app ✓');
  });

  it('know an app that is there already', async () => {
    openOn('android');
    stubServer();
    Object.defineProperty(navigator, 'getInstalledRelatedApps', { configurable: true, value: () => Promise.resolve([{ platform: 'webapp' }]) });
    await open();

    await waitFor(async () => expect(await firstStep()).toHaveTextContent('Install the app ✓'));
  });

  it('can be turned off there once an app receives them', async () => {
    openOn('android');
    stubServer({ settings: { sound: true, push: true, email: true, pushApps: 1 } });
    const push = stubPush('granted', KEY);
    await open();
    expect(within(await pushRow()).getByRole('note')).toHaveTextContent("On for the app on 1 device. This browser doesn't receive them.");
    expect(await firstStep()).toBeInTheDocument();

    await tap(radio(await pushRow(), 'Off'));

    await waitFor(() => expect(puts).toEqual([{ sound: true, push: false, email: true }]));
    expect(push.subscribed).toBe(KEY);
    expect(within(await pushRow()).queryByRole('note')).toBeNull();
  });
});

describe('the pushes on a computer', () => {
  it('point to the phone, with the site installed there too', async () => {
    for (const installed of [false, true]) {
      openOn('computer', installed);
      stubServer();
      const push = stubPush('granted');
      const { unmount } = await open();

      expect(await pushRow()).toHaveTextContent(`Push notifications come to the app on your phone or tablet. Open ${window.location.host} there and go to Settings.`);
      expect(within(await pushRow()).queryByRole('radiogroup')).toBeNull();
      expect(push.subscribed).toBeNull();
      unmount();
    }
  });

  it('can be turned off there once an app receives them', async () => {
    stubServer({ settings: { sound: true, push: true, email: true, pushApps: 2 } });
    await open();
    expect(within(await pushRow()).getByRole('note')).toHaveTextContent("On for 2 other devices. This computer doesn't receive them.");

    await tap(radio(await pushRow(), 'Off'));

    await waitFor(() => expect(puts).toEqual([{ sound: true, push: false, email: true }]));
    expect(within(await pushRow()).queryByRole('note')).toBeNull();
    expect(await pushRow()).toHaveTextContent('Push notifications come to the app on your phone or tablet');
  });
});
