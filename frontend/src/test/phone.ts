import { vi } from 'vitest';

export const AGENTS = {
  computer: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36',
  android: 'Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Mobile Safari/537.36',
  iphone: 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.5 Mobile/15E148 Safari/604.1',
  // opened from the home screen, Safari leaves its own name out
  iphoneApp: 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148',
};

/** Where the page is open: the device, and whether as the installed app. */
export function openOn(agent: keyof typeof AGENTS, installed = false) {
  vi.spyOn(navigator, 'userAgent', 'get').mockReturnValue(AGENTS[agent]);
  vi.stubGlobal('matchMedia', (query: string) => ({ matches: installed && query === '(display-mode: standalone)' }));
}

/** The key as the browser gives it back from a subscription. */
export function keyBytes(key: string): ArrayBuffer {
  return Uint8Array.from(atob(key.replace(/-/g, '+').replace(/_/g, '/')), (char) => char.charCodeAt(0)).buffer;
}

export interface FakePush {
  // the browser's one subscription, by the key it was made with
  subscribed: string | null;
  asked: number;
  registered: string[];
  // what the user answers when the browser asks
  answer: NotificationPermission;
}

/** The browser's side of the pushes: its permission, its service worker and its subscription. */
export function stubPush(permission: NotificationPermission, subscribed: string | null = null): FakePush {
  const push: FakePush = { subscribed, asked: 0, registered: [], answer: 'granted' };
  class FakeNotification {
    static permission = permission;
    static requestPermission() {
      push.asked++;
      if (FakeNotification.permission === 'default') {
        FakeNotification.permission = push.answer;
      }
      return Promise.resolve(FakeNotification.permission);
    }
  }
  const subscription = () => ({
    endpoint: `https://fcm.googleapis.com/fcm/send/${push.subscribed}`,
    options: { applicationServerKey: keyBytes(push.subscribed!) },
    toJSON: () => ({ endpoint: `https://fcm.googleapis.com/fcm/send/${push.subscribed}`, expirationTime: null, keys: { p256dh: 'P256DH', auth: 'AUTH' } }),
    unsubscribe: () => {
      push.subscribed = null;
      return Promise.resolve(true);
    },
  });
  const registration = {
    pushManager: {
      getSubscription: () => Promise.resolve(push.subscribed ? subscription() : null),
      subscribe: ({ userVisibleOnly, applicationServerKey }: { userVisibleOnly: boolean; applicationServerKey: Uint8Array }) => {
        if (!userVisibleOnly || FakeNotification.permission !== 'granted') {
          return Promise.reject(new DOMException('No permission', 'NotAllowedError'));
        }
        push.subscribed = btoa(String.fromCharCode(...applicationServerKey)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
        return Promise.resolve(subscription());
      },
    },
  };
  vi.stubGlobal('Notification', FakeNotification);
  vi.stubGlobal('PushManager', class {});
  Object.defineProperty(navigator, 'serviceWorker', {
    configurable: true,
    value: {
      register: (path: string) => {
        push.registered.push(path);
        return Promise.resolve(registration);
      },
      ready: Promise.resolve(registration),
      getRegistration: () => Promise.resolve(registration),
    },
  });
  return push;
}

export function unstubPush() {
  delete (navigator as { serviceWorker?: unknown }).serviceWorker;
  delete (navigator as { install?: unknown }).install;
  delete (navigator as { getInstalledRelatedApps?: unknown }).getInstalledRelatedApps;
}
