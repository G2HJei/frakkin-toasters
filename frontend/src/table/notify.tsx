import { useEffect, useState } from 'react';

const FLASH_EVERY = 1000;

/**
 * The tab's title flashes while the tab is hidden and the move waits: nothing while it is in front, and nothing in a
 * sandbox, whose user is always asked. The favicon changes too, see `TablePage`.
 */
export function useYourMoveNotice(yourMove: boolean, title: string, sandbox: boolean) {
  const [hidden, setHidden] = useState(() => typeof document !== 'undefined' && document.visibilityState === 'hidden');

  useEffect(() => {
    const onVisibility = () => setHidden(document.visibilityState === 'hidden');
    document.addEventListener('visibilitychange', onVisibility);
    return () => document.removeEventListener('visibilitychange', onVisibility);
  }, []);

  useEffect(() => {
    if (!yourMove || !hidden || sandbox) {
      return;
    }
    let on = false;
    const timer = window.setInterval(() => {
      on = !on;
      document.title = on ? '▶ Your move' : `● ${title}`;
    }, FLASH_EVERY);
    return () => {
      window.clearInterval(timer);
      document.title = `${yourMove ? '● ' : ''}${title}`;
    };
  }, [yourMove, hidden, title, sandbox]);
}
