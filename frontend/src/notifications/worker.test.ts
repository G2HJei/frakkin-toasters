import { readFileSync } from 'node:fs';
import { describe, expect, it, vi } from 'vitest';

// public/sw.js, which the build copies as it is
function worker(openAt: string[] = []) {
  const handlers: Record<string, (event: unknown) => void> = {};
  const windows = openAt.map((url) => ({ url, focus: vi.fn(() => Promise.resolve()) }));
  const self = {
    addEventListener: (type: string, handler: (event: unknown) => void) => (handlers[type] = handler),
    registration: { showNotification: vi.fn(() => Promise.resolve()) },
    clients: { matchAll: () => Promise.resolve(windows), openWindow: vi.fn(() => Promise.resolve()) },
  };
  new Function('self', readFileSync('public/sw.js', 'utf8'))(self);
  const fire = async (type: string, event: Record<string, unknown>) => {
    let done: unknown;
    handlers[type]({ ...event, waitUntil: (promise: unknown) => (done = promise) });
    await done;
  };
  return { self, windows, fire };
}

describe('the service worker', () => {
  // as the backend's Notification.push() writes it
  const payload = { title: 'Your move', body: 'Colonial One waits for you', url: '/games/g1', tag: 'move-g1' };

  it('shows the push, in place of the one with its tag', async () => {
    const { self, fire } = worker();

    await fire('push', { data: { json: () => payload } });

    expect(self.registration.showNotification).toHaveBeenCalledExactlyOnceWith('Your move', {
      body: 'Colonial One waits for you',
      tag: 'move-g1',
      renotify: true,
      icon: '/logo.png',
      data: { url: '/games/g1' },
    });
  });

  it('brings the game in front on a tap, or opens it', async () => {
    const tap = { notification: { data: { url: '/games/g1' }, close: vi.fn() } };
    const open = worker(['https://frakkin.example.com/play', 'https://frakkin.example.com/games/g1']);
    await open.fire('notificationclick', tap);
    expect(open.windows[1].focus).toHaveBeenCalledTimes(1);
    expect(open.self.clients.openWindow).not.toHaveBeenCalled();
    expect(tap.notification.close).toHaveBeenCalledTimes(1);

    const elsewhere = worker(['https://frakkin.example.com/play']);
    await elsewhere.fire('notificationclick', tap);
    expect(elsewhere.self.clients.openWindow).toHaveBeenCalledExactlyOnceWith('/games/g1');
  });
});
