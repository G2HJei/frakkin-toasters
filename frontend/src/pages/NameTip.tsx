import {type MouseEvent, useEffect, useId, useRef, useState} from 'react';
import {Link} from 'react-router';
import {useMe} from '../api/queries';

// a new user is named "Pilot 1234" (the backend's SecurityConfiguration.defaultName)
const DEFAULT_NAME = /^pilot/i;

/**
 * Each time the play page opens while the user's name still starts with "Pilot", a modal tip asks him to change it in
 * his settings. Closing it keeps it closed until the page opens again.
 */
export function NameTip() {
    const me = useMe().data;
    const [closed, setClosed] = useState(false);
    if (closed || !me || !DEFAULT_NAME.test(me.name)) {
        return null;
    }
    return <NameTipDialog name={me.name} onClose={() => setClosed(true)}/>;
}

function NameTipDialog({name, onClose}: { name: string; onClose(): void }) {
    const ref = useRef<HTMLDialogElement>(null);
    const heading = useId();
    useEffect(() => {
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
        // the keys go into it, as into the table's dialogs, not onto its ✕, which would light up
        dialog.focus();
    }, []);
    const close = () => {
        ref.current?.close?.();
        onClose();
    };
    // a click outside the panel lands on the dialog itself, which only the backdrop shows
    const outside = (event: MouseEvent) => event.target === event.currentTarget && close();
    return (
        <dialog ref={ref} className="site-modal" aria-labelledby={heading} tabIndex={-1} onClose={onClose}
                onClick={outside}>
            <div className="site-modal-body">
                <header className="site-modal-head">
                    <button type="button" className="modal-close" aria-label="Close" title="Close" onClick={close}>
                        ✕
                    </button>
                    <h2 id={heading}>Choose your name</h2>
                </header>
                <p>
                    You fly as <strong>{name}</strong>, the name Frakkin Toasters gave you.
                </p>
                <p>You can pick one of your own in your settings.</p>
                <div className="actions">
                    <Link className="button primary" to="/settings">
                        Go to settings
                    </Link>
                </div>
            </div>
        </dialog>
    );
}
