import { useEffect, useId, useRef } from 'react';
import { Link } from 'react-router';
import { DOWN_NOTICE } from '../labels/connection';
import type { DownState } from '../live/GameSocket';

/**
 * A connection that is down, over the lobby or the table: a modal dialog whose backdrop greys out the page, which stands
 * still until it connects again. It stays until then, so the only ways on are connecting again and leaving the game.
 */
export function ConnectionLost({ connection, onReconnect }: { connection: DownState; onReconnect: () => void }) {
  const ref = useRef<HTMLDialogElement>(null);
  const heading = useId();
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
  const notice = DOWN_NOTICE[connection];
  return (
    // Escape doesn't close it, and should the browser close it anyway (a second Escape), it opens again
    <dialog ref={ref} className="connection-lost" aria-labelledby={heading} onCancel={(event) => event.preventDefault()} onClose={show}>
      <div className="connection-lost-body panel cf">
        <h2 id={heading}>{notice.heading}</h2>
        <p>{notice.sentence}</p>
        <p className="muted">Nothing here changes until it connects again.</p>
        <div className="actions">
          <button type="button" className="primary" onClick={onReconnect}>
            {connection === 'replaced' ? 'Connect here' : 'Reconnect'}
          </button>
          <Link to="/play">Back to the games</Link>
        </div>
      </div>
    </dialog>
  );
}
