import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { openOn, stubPush, unstubPush } from '../test/phone';
import { dropPush, subscribe, syncPush, usePushHere } from './push';

const KEY = 'BCVxsr7N';
const OLD_KEY = 'BP4z9KsN';

const endpoint = (key: string) => `https://fcm.googleapis.com/fcm/send/${key}`;

// the calls that change something, by method and body
let calls: [string, unknown][] = [];

function stubServer({ push = true, pushKey = KEY, refuses = false }: { push?: boolean; pushKey?: string | null; refuses?: boolean } = {}) {
  calls = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string, init?: { method?: string; body?: string }) => {
      if (path === '/api/me/notifications') {
        return new Response(JSON.stringify({ sound: true, push, email: true, pushApps: 0 }), { status: 200 });
      }
      if (path === '/api/notifications/channels') {
        return new Response(JSON.stringify({ email: true, pushKey }), { status: 200 });
      }
      if (path === '/api/me/push-subscriptions') {
        calls.push([init!.method!, JSON.parse(init!.body!)]);
        return refuses ? new Response('{}', { status: 500 }) : new Response(null, { status: 204 });
      }
      return new Response('{}', { status: 200 });
    }),
  );
}

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=token';
  usePushHere.setState({ here: null });
});

afterEach(() => {
  unstubPush();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

const saved = ['POST', { endpoint: endpoint(KEY), keys: { p256dh: 'P256DH', auth: 'AUTH' } }];

describe('syncPush', () => {
  it('subscribes the installed app anew when it has no subscription, and tells the server each time', async () => {
    openOn('android', true);
    stubServer();
    const push = stubPush('granted');

    expect(await syncPush()).toBe(true);
    expect(push.subscribed).toBe(KEY);
    expect(push.registered).toEqual(['/sw.js']);
    expect(calls).toEqual([saved]);
    expect(usePushHere.getState().here).toBe(true);

    await syncPush();
    expect(calls).toEqual([saved, saved]);
    expect(push.asked).toBe(0);
  });

  it("drops a subscription with the server's old key first", async () => {
    openOn('iphoneApp', true);
    stubServer();
    const push = stubPush('granted', OLD_KEY);

    await syncPush();

    expect(push.subscribed).toBe(KEY);
    expect(calls).toEqual([['DELETE', { endpoint: endpoint(OLD_KEY) }], saved]);
  });

  it('asks for nothing: not without the permission, with push off or on a server that sends none', async () => {
    openOn('android', true);
    stubServer();
    expect(stubPush('default').asked).toBe(0);
    expect(await syncPush()).toBe(false);

    for (const server of [{ push: false }, { pushKey: null }]) {
      stubServer(server);
      const push = stubPush('granted');
      expect(await syncPush()).toBe(false);
      expect(push.subscribed).toBeNull();
    }
    expect(calls).toEqual([]);
  });

  it('subscribes neither a tab of a phone nor a computer, not even with the site installed there', async () => {
    stubServer();
    for (const open of [() => openOn('android'), () => openOn('iphone'), () => openOn('computer'), () => openOn('computer', true)]) {
      open();
      const push = stubPush('granted');
      expect(await syncPush()).toBe(false);
      expect(push.subscribed).toBeNull();
    }
    expect(calls).toEqual([]);
  });

  it("drops an uninstalled app's subscription from a tab, and leaves an installed one's", async () => {
    openOn('android');
    stubServer();
    const push = stubPush('granted', KEY);
    let installed: unknown[] = [{ platform: 'webapp' }];
    Object.defineProperty(navigator, 'getInstalledRelatedApps', { configurable: true, value: () => Promise.resolve(installed) });

    expect(await syncPush()).toBe(false);
    expect(push.subscribed).toBe(KEY);

    installed = [];
    expect(await syncPush()).toBe(true);
    expect(push.subscribed).toBeNull();
    expect(calls).toEqual([['DELETE', { endpoint: endpoint(KEY) }]]);
  });
});

describe('subscribe', () => {
  it('asks for the permission first, and leaves the app as it was when refused', async () => {
    openOn('iphoneApp', true);
    stubServer();
    const push = stubPush('default');
    push.answer = 'denied';

    expect(await subscribe(KEY)).toBe(false);

    expect(push.asked).toBe(1);
    expect(push.registered).toEqual([]);
    expect(calls).toEqual([]);
  });
});

describe('dropPush', () => {
  it('tells the server and unsubscribes, whatever the server says', async () => {
    stubServer({ refuses: true });
    const push = stubPush('granted', KEY);

    await dropPush();

    expect(calls).toEqual([['DELETE', { endpoint: endpoint(KEY) }]]);
    expect(push.subscribed).toBeNull();
  });

  it('does nothing in a browser without pushes', async () => {
    stubServer();
    await dropPush();
    expect(calls).toEqual([]);
  });
});
