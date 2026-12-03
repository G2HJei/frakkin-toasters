import { useEffect, useId, useRef, useState } from 'react';
import { create } from 'zustand';

const FLASH_EVERY = 1000;
const KEY = 'frakkin:notify';
const HINT = "A notification from the browser when it's your move while this tab is in the background";

function notificationsSupported(): boolean {
  return typeof window !== 'undefined' && 'Notification' in window;
}

// a page can't take back the browser's permission, so turning them off is kept here, in this browser for every game;
// storage can be off or full (a private window), and the table then forgets
function readOn(): boolean {
  try {
    return window.localStorage.getItem(KEY) !== 'OFF';
  } catch {
    return true;
  }
}

interface NotifyState {
  on: boolean;
  set(on: boolean): void;
}

export const useNotify = create<NotifyState>((set) => ({
  on: readOn(),
  set: (on) => {
    try {
      window.localStorage.setItem(KEY, on ? 'ON' : 'OFF');
    } catch {
      // forgotten, see above
    }
    set({ on });
  },
}));

/**
 * Nothing while the tab is in front, and nothing in a sandbox, whose user is always asked. The favicon changes too, see
 * `TablePage`.
 */
export function useYourMoveNotice(yourMove: boolean, title: string, body: string | null, tag: string, sandbox: boolean) {
  const was = useRef(yourMove);
  const [hidden, setHidden] = useState(() => typeof document !== 'undefined' && document.visibilityState === 'hidden');

  useEffect(() => {
    const onVisibility = () => setHidden(document.visibilityState === 'hidden');
    document.addEventListener('visibilitychange', onVisibility);
    return () => document.removeEventListener('visibilitychange', onVisibility);
  }, []);

  // the notification, once per new move, while the tab is hidden
  useEffect(() => {
    const became = yourMove && !was.current;
    was.current = yourMove;
    if (
      !became ||
      sandbox ||
      document.visibilityState !== 'hidden' ||
      !notificationsSupported() ||
      Notification.permission !== 'granted' ||
      !useNotify.getState().on
    ) {
      return;
    }
    try {
      const notification = new Notification(`Your move · ${title}`, { body: body ?? undefined, tag, icon: '/favicon-move.svg' });
      notification.onclick = () => {
        window.focus();
        notification.close();
      };
    } catch {
      // a browser that only notifies from a service worker: the title still flashes
    }
  }, [yourMove, title, body, tag, sandbox]);

  // the title flashes while the tab is hidden and the move waits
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

/**
 * On, Off as one control, like the sound's. On asks the browser to allow them, on the click: never on load. On only while
 * the browser allows them too, and a browser that blocks them says so instead. Nothing in a browser without them.
 */
export function NotifySwitch() {
  const on = useNotify((state) => state.on);
  const name = useId();
  const [permission, setPermission] = useState<NotificationPermission | null>(() => (notificationsSupported() ? Notification.permission : null));

  // the user can allow or block them in the browser's own settings while the table is open
  useEffect(() => {
    if (!notificationsSupported() || !navigator.permissions) {
      return;
    }
    let status: PermissionStatus | null = null;
    let gone = false;
    const sync = () => setPermission(Notification.permission);
    navigator.permissions.query({ name: 'notifications' }).then(
      (found) => {
        if (!gone) {
          status = found;
          found.addEventListener('change', sync);
        }
      },
      () => {},
    );
    return () => {
      gone = true;
      status?.removeEventListener('change', sync);
    };
  }, []);

  if (permission === null) {
    return null;
  }
  const shown = permission === 'granted' && on;
  const turnOn = () => {
    if (permission === 'granted') {
      useNotify.getState().set(true);
      return;
    }
    void Notification.requestPermission().then((answer) => {
      setPermission(answer);
      if (answer === 'granted') {
        useNotify.getState().set(true);
      }
    });
  };
  return (
    <div className="settings-row" title={HINT}>
      <span>Browser notifications</span>
      {permission === 'denied' ? (
        <span title="Allow notifications for this site in the browser's settings">Blocked by the browser</span>
      ) : (
        <div className="pass-modes" role="radiogroup" aria-label="Browser notifications">
          {[true, false].map((option) => (
            <label key={String(option)} className={option === shown ? 'on' : undefined}>
              <input
                type="radio"
                name={name}
                value={option ? 'ON' : 'OFF'}
                checked={option === shown}
                onChange={() => (option ? turnOn() : useNotify.getState().set(false))}
              />
              {option ? 'On' : 'Off'}
            </label>
          ))}
        </div>
      )}
    </div>
  );
}
