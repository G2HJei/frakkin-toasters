import { type FormEvent, type MouseEvent, type PointerEvent, useEffect, useId, useRef, useState } from 'react';
import { useHoldReload } from '../live/newBuild';

// to tell the open lobbies apart: only this dialog asks for it, the server takes any name
const MIN_GAME_NAME = 8;
// the lobby's (Lobby.MAX_NAME)
const MAX_GAME_NAME = 60;

interface GameNameDialogProps {
  // its heading: the button that opened it
  title: string;
  // its button
  action: string;
  pending: boolean;
  error: Error | null;
  onSubmit(name: string): void;
  onClose(): void;
}

/**
 * Hosting a game and a practice game ask for its name first, in a modal dialog edged as the name tip, its ✕ first: the
 * user names it, nothing is suggested. Escape, the ✕ and a click outside close it.
 */
export function GameNameDialog({ title, action, pending, error, onSubmit, onClose }: GameNameDialogProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const field = useRef<HTMLInputElement>(null);
  const heading = useId();
  const [name, setName] = useState('');
  const pressedOutside = useRef(false);
  useHoldReload(true);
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
    field.current?.focus();
  }, []);
  // the spaces around it don't count, as the server strips them; the browser says why it doesn't send the form
  useEffect(() => {
    field.current?.setCustomValidity(name.trim().length < MIN_GAME_NAME ? `A game name has at least ${MIN_GAME_NAME} characters` : '');
  }, [name]);
  const close = () => {
    ref.current?.close?.();
    onClose();
  };
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (event.currentTarget.reportValidity()) {
      onSubmit(name);
    }
  };
  // a click outside the panel lands on the dialog itself, which only the backdrop shows; one that started in the field
  // (a selection dragged past the panel) lands there too, and keeps it open
  const pressed = (event: PointerEvent) => {
    pressedOutside.current = event.target === event.currentTarget;
  };
  const outside = (event: MouseEvent) => event.target === event.currentTarget && pressedOutside.current && close();
  return (
    <dialog ref={ref} className="site-modal" aria-labelledby={heading} onClose={onClose} onPointerDown={pressed} onClick={outside}>
      <form className="site-modal-body game-name-form" onSubmit={submit}>
        <header className="site-modal-head">
          <button type="button" className="modal-close" aria-label="Close" title="Close" onClick={close}>
            ✕
          </button>
          <h2 id={heading}>{title}</h2>
        </header>
        <label className="field">
          <span className="field-name">Game name</span>
          <input
            ref={field}
            value={name}
            onChange={(event) => setName(event.target.value)}
            placeholder={`At least ${MIN_GAME_NAME} characters`}
            maxLength={MAX_GAME_NAME}
          />
        </label>
        <div className="actions">
          <button type="submit" className="primary" disabled={pending}>
            {action}
          </button>
        </div>
        {error && <p className="error">{error.message}</p>}
      </form>
    </dialog>
  );
}
