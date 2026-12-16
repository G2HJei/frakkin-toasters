import { create } from 'zustand';
import { api } from '../api/http';
import { findsApp, place } from './install';

const WORKER = '/sw.js';
const SUBSCRIPTIONS = '/api/me/push-subscriptions';

// whether the app on this phone receives the pushes: null until it looked
export const usePushHere = create<{ here: boolean | null }>(() => ({ here: null }));

export function pushSupported(): boolean {
  return 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window;
}

// A browser holds one subscription for the site, whoever is logged in.
async function current(): Promise<PushSubscription | null> {
  const registration = await navigator.serviceWorker.getRegistration();
  return (await registration?.pushManager.getSubscription()) ?? null;
}

export async function lookHere(): Promise<void> {
  usePushHere.setState({ here: pushSupported() && Notification.permission === 'granted' && (await current()) !== null });
}

// base64url, as the server names its key
function bytes(key: string): Uint8Array<ArrayBuffer> {
  const base64 = key.replace(/-/g, '+').replace(/_/g, '/');
  return Uint8Array.from(atob(base64), (char) => char.charCodeAt(0));
}

function hasKey(subscription: PushSubscription, key: string): boolean {
  const own = subscription.options?.applicationServerKey;
  if (!own) {
    return true; // a browser that doesn't tell
  }
  const expected = bytes(key);
  const actual = new Uint8Array(own);
  return actual.length === expected.length && actual.every((byte, at) => byte === expected[at]);
}

async function drop(subscription: PushSubscription): Promise<void> {
  try {
    await api('DELETE', SUBSCRIPTIONS, { endpoint: subscription.endpoint });
  } finally {
    // should the server not hear of it, its next push finds nobody and drops the row
    await subscription.unsubscribe();
    usePushHere.setState({ here: false });
  }
}

async function receive(key: string): Promise<void> {
  await navigator.serviceWorker.register(WORKER);
  const { pushManager } = await navigator.serviceWorker.ready;
  let subscription = await pushManager.getSubscription();
  if (subscription && !hasKey(subscription, key)) {
    // the server has another key pair since: its pushes don't reach this one any more
    await drop(subscription);
    subscription = null;
  }
  subscription ??= await pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: bytes(key) });
  const { endpoint, keys } = subscription.toJSON();
  await api('POST', SUBSCRIPTIONS, { endpoint, keys });
  usePushHere.setState({ here: true });
}

/**
 * The app on this phone receives the user's pushes from now on.
 *
 * @returns whether the phone allows them
 */
export async function subscribe(key: string): Promise<boolean> {
  // first, as a browser asks only on the tap itself
  if ((await Notification.requestPermission()) !== 'granted') {
    return false;
  }
  await receive(key);
  return true;
}

/**
 * Once the user is logged in. The app tells the server again that it receives his pushes: the browser may have dropped
 * its subscription, another user may have had it, or the server's key changed. A tab of Chrome on Android, which shares
 * the app's subscription, drops it once the app is gone: the browser may keep it, and the pushes would go on.
 *
 * @returns whether the server's count of his apps may have changed
 */
export async function syncPush(): Promise<boolean> {
  const here = place();
  if (here === 'COMPUTER' || !pushSupported()) {
    return false;
  }
  if (here === 'PHONE') {
    const subscription = await current();
    if (!subscription || (await findsApp()) !== false) {
      return false;
    }
    await drop(subscription);
    return true;
  }
  if (Notification.permission !== 'granted') {
    return false;
  }
  const [{ push }, { pushKey }] = await Promise.all([
    api<{ push: boolean }>('GET', '/api/me/notifications'),
    api<{ pushKey: string | null }>('GET', '/api/notifications/channels'),
  ]);
  if (!push || !pushKey) {
    return false;
  }
  await receive(pushKey);
  return true;
}

// Before the logout, which the DELETE needs to come first: the phone is nobody's then. It never holds the logout up.
export async function dropPush(): Promise<void> {
  if (!pushSupported()) {
    return;
  }
  try {
    const subscription = await current();
    if (subscription) {
      await drop(subscription);
    }
  } catch {
    // logged out all the same
  }
}
