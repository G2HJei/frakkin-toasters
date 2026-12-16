import { create } from 'zustand';
import { thisDevice } from '../device';

// Only the app installed on a phone or tablet receives pushes: a browser's tab doesn't, nor does a computer, not even
// with the site installed there.
export type Place = 'APP' | 'PHONE' | 'COMPUTER';

// what the DOM's types don't have yet: Chrome's event, the newer install() that takes its place, and Safari's sign of a
// site opened from the home screen
interface InstallPromptEvent extends Event {
  prompt(): Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

type InstallNavigator = Navigator & {
  install?(): Promise<unknown>;
  getInstalledRelatedApps?(): Promise<unknown[]>;
  standalone?: boolean;
};

const browser = () => navigator as InstallNavigator;

interface InstallState {
  // the browser's event, good for one prompt
  prompt: InstallPromptEvent | null;
  // navigator.install() failed, though nobody dismissed it
  failed: boolean;
  installed: boolean;
}

export const useInstall = create<InstallState>(() => ({ prompt: null, failed: false, installed: false }));

export function place(): Place {
  const device = thisDevice();
  if (device === 'PC' || device === 'MAC') {
    return 'COMPUTER';
  }
  const standalone = window.matchMedia?.('(display-mode: standalone)').matches || browser().standalone === true;
  return standalone ? 'APP' : 'PHONE';
}

// Before React starts: the event may come as the page loads, and comes once.
export function watchInstall(): void {
  window.addEventListener('beforeinstallprompt', (event) => {
    event.preventDefault(); // the settings page opens it, not the browser by itself
    useInstall.setState({ prompt: event as InstallPromptEvent });
  });
  window.addEventListener('appinstalled', () => useInstall.setState({ prompt: null, installed: true }));
}

export function opensInstall(state: InstallState): boolean {
  return (typeof browser().install === 'function' && !state.failed) || state.prompt !== null;
}

// The browser's own install dialog, on the user's tap.
export async function install(): Promise<void> {
  const { prompt, failed } = useInstall.getState();
  if (typeof browser().install === 'function' && !failed) {
    try {
      await browser().install!();
      useInstall.setState({ installed: true });
    } catch (error) {
      if ((error as DOMException)?.name !== 'AbortError') {
        useInstall.setState({ failed: true });
      }
    }
    return;
  }
  if (prompt) {
    useInstall.setState({ prompt: null });
    await prompt.prompt();
  }
}

/** Whether the app is on this phone, as Chrome on Android tells its site: null where the browser doesn't. */
export async function findsApp(): Promise<boolean | null> {
  const find = browser().getInstalledRelatedApps;
  return typeof find === 'function' ? (await find.call(navigator)).length > 0 : null;
}

export async function lookForApp(): Promise<void> {
  if (await findsApp()) {
    useInstall.setState({ installed: true });
  }
}
