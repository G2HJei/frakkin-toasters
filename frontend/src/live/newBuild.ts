import { useIsMutating } from '@tanstack/react-query';
import { useEffect } from 'react';
import { create } from 'zustand';
import { mayReloadFrom, pageBuild, servedBuild } from './build';

export const CHECK_EVERY = 30_000;

// how many parts of the page have something a reload would lose
const useHolds = create<{ holds: number }>(() => ({ holds: 0 }));

/** Keeps the page from reloading for a new build while the user has something in it that isn't saved. */
export function useHoldReload(unsaved: boolean): void {
  useEffect(() => {
    if (!unsaved) {
      return;
    }
    useHolds.setState(({ holds }) => ({ holds: holds + 1 }));
    return () => useHolds.setState(({ holds }) => ({ holds: holds - 1 }));
  }, [unsaved]);
}

const reloadPage = () => window.location.reload();

/**
 * Reloads the page once the server serves another build than the page's. It asks as the page opens (a browser that
 * restores a tab may take index.html from its cache without asking the server), whenever the user comes back to the
 * tab, and every 30 seconds while it is visible. While something is unsaved (useHoldReload) or being sent it waits, and
 * asks anew after: the server may be restarting by then, and a reload would leave the browser's error page.
 *
 * @param watches false while the game socket does it (GameSocket's 4002)
 */
export function useReloadOnNewBuild(watches = true, reload: () => void = reloadPage): void {
  const held = useHolds((state) => state.holds > 0);
  const sending = useIsMutating() > 0;
  const mayReload = watches && !held && !sending;
  useEffect(() => {
    const build = pageBuild();
    if (!mayReload || build === null) {
      return;
    }
    let stopped = false;
    const check = async () => {
      if (document.visibilityState === 'hidden') {
        return;
      }
      const served = await servedBuild();
      if (!stopped && served !== null && served !== build && mayReloadFrom(build)) {
        reload();
      }
    };
    const ask = () => void check();
    ask();
    const timer = setInterval(ask, CHECK_EVERY);
    document.addEventListener('visibilitychange', ask);
    return () => {
      stopped = true;
      clearInterval(timer);
      document.removeEventListener('visibilitychange', ask);
    };
  }, [mayReload, reload]);
}
