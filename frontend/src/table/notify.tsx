import { useEffect, useState } from 'react';

const FLASH_EVERY = 1000;

/**
 * The tab's title flashes while the tab is hidden and the move waits: nothing while it is in front, and nothing in a
 * sandbox, whose user is always asked.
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
      document.title = on ? '▶ Your move' : title;
    }, FLASH_EVERY);
    return () => {
      window.clearInterval(timer);
      document.title = title;
    };
  }, [yourMove, hidden, title, sandbox]);
}

/** The tab's icon marks a move that waits, in front too, until the move is made or the user leaves the table. */
export function useYourMoveIcon(yourMove: boolean) {
  useEffect(() => {
    const icon = document.querySelector<HTMLLinkElement>('link[rel="icon"]');
    if (!yourMove || !icon) {
      return;
    }
    icon.href = '/favicon-move.svg';
    return () => {
      icon.href = '/logo.svg';
    };
  }, [yourMove]);
}
