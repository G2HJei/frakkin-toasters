import { useEffect, useRef, type KeyboardEvent as ReactKeyboardEvent, type ReactNode } from 'react';
import { useProblem } from './problem/ProblemDrawer';
import { useReference } from './reference/ReferenceDrawer';
import { useResults } from './results/ResultsDialog';

export interface TableDialogProps {
  open: boolean;
  // its accessible name, and the name in its head
  label: string;
  title: string;
  // a line beside the name, e.g. what is happening in it
  note?: ReactNode;
  className: string;
  // a function that stays the same from render to render
  onClose(): void;
  // the keys pressed in it, its own included as it takes them when it opens
  onKeyDown?(event: ReactKeyboardEvent<HTMLElement>): void;
  children: ReactNode;
}

/**
 * A modal over the table, like the decks: the settings (`SettingsDialog`) and the auto-pass toggles (`AutoPassDialog`).
 * Not in the top layer, so that a card's or a character's preview and a pile's popover lie over it. It stays in the page
 * while closed, so that what it holds opens as it was left. Escape, a click outside it, its ✕, or the results or a drawer
 * opening close it.
 */
export function TableDialog({ open, label, title, note, className, onClose, onKeyDown, children }: TableDialogProps) {
  const dialog = useRef<HTMLElement>(null);

  // one over the table at a time: the results and the drawers, opened from it or over it, take its place
  const results = useResults((state) => state.open);
  const problem = useProblem((state) => state.open);
  const reference = useReference((state) => state.open);
  useEffect(() => {
    if (results || problem || reference) {
      onClose();
    }
  }, [results, problem, reference, onClose]);

  useEffect(() => {
    if (!open) {
      return;
    }
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);
  // the keys go into it as it opens, and back to its button as it closes, unless something else took them
  useEffect(() => {
    if (!open) {
      return;
    }
    const opener = document.activeElement;
    const section = dialog.current;
    section?.focus();
    return () => {
      const focused = document.activeElement;
      if (opener instanceof HTMLElement && (focused === document.body || section?.contains(focused))) {
        opener.focus();
      }
    };
  }, [open]);
  // a table left with it open doesn't open the next one with it
  useEffect(() => onClose, [onClose]);

  return (
    <div className="table-dialog-backdrop" hidden={!open} onClick={(event) => event.target === event.currentTarget && onClose()}>
      <section ref={dialog} className={`table-dialog ${className}`} role="dialog" aria-modal="true" aria-label={label} tabIndex={-1} onKeyDown={onKeyDown}>
        {/* the head stays in place, its ✕ in reach, while what is under it scrolls */}
        <header className="table-dialog-title">
          <button type="button" className="modal-close" aria-label="Close" title="Close" onClick={onClose}>
            ✕
          </button>
          <h2>{title}</h2>
          {note && <p className="table-dialog-note">{note}</p>}
        </header>
        <div className="table-dialog-body">{children}</div>
      </section>
    </div>
  );
}
