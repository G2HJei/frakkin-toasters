import { type ReactNode, useEffect, useId, useRef } from 'react';
import { Link } from 'react-router';
import { DOWN_NOTICE, SERVER_LOST } from '../labels/connection';
import type { DownState } from '../live/GameSocket';

/**
 * A connection that is down, over the lobby or the table. It stays until the page connects again, so the only ways on
 * are connecting again and leaving the game.
 */
export function ConnectionLost({ connection, onReconnect }: { connection: DownState; onReconnect: () => void }) {
  const notice = DOWN_NOTICE[connection];
  return (
    <LostDialog
      heading={notice.heading}
      reconnect={connection === 'replaced' ? 'Connect here' : 'Reconnect'}
      onReconnect={onReconnect}
      leave={<Link to="/play">Back to the games</Link>}
    >
      <p>{notice.sentence}</p>
      <p className="muted">Nothing here changes until it connects again.</p>
    </LostDialog>
  );
}

/** The server didn't say who is logged in, so a page that needs to know can't open: that is no logout. */
export function ServerLost({ onReconnect }: { onReconnect: () => void }) {
  return (
    <LostDialog heading={SERVER_LOST.heading} reconnect="Reconnect" onReconnect={onReconnect} leave={<Link to="/">Back to the home page</Link>}>
      <p>{SERVER_LOST.sentence}</p>
    </LostDialog>
  );
}

interface LostDialogProps {
  heading: string;
  reconnect: string;
  onReconnect: () => void;
  leave: ReactNode;
  children: ReactNode;
}

function LostDialog({ heading, reconnect, onReconnect, leave, children }: LostDialogProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const headingId = useId();
  const show = () => {
    const dialog = ref.current;
    if (!dialog || dialog.open) {
      return;
    }
    // jsdom has no showModal
    if (typeof dialog.showModal === 'function') {
      dialog.showModal();
    } else {
      dialog.setAttribute('open', '');
    }
  };
  useEffect(show, []);
  return (
    // Escape doesn't close it, and should the browser close it anyway (a second Escape), it opens again
    <dialog ref={ref} className="connection-lost" aria-labelledby={headingId} onCancel={(event) => event.preventDefault()} onClose={show}>
      <div className="connection-lost-body panel cf">
        <h2 id={headingId}>{heading}</h2>
        {children}
        <div className="actions">
          <button type="button" className="primary" onClick={onReconnect}>
            {reconnect}
          </button>
          {leave}
        </div>
      </div>
    </dialog>
  );
}
