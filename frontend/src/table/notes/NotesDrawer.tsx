import { useEffect, useRef } from 'react';
import { create } from 'zustand';
import { Glyph } from '../../art/Glyph';
import type { ServerMessage } from '../../wire/types';

// the server's PlayerNotes.MAX_LENGTH
export const MAX_LENGTH = 5000;

interface NotesState {
  open: boolean;
  // as the server keeps them; none until it sent them, as it does to a seat's player only
  saved: string | null;
  // the box's words while they aren't the saved ones: a drawer closed over them opens with them again
  draft: string | null;
  saving: boolean;
  refused: string | null;
  show(): void;
  hide(): void;
  edit(text: string): void;
  sending(sent: boolean): void;
  receive(message: ServerMessage): void;
  reset(): void;
}

const NOTHING = { open: false, saved: null, draft: null, saving: false, refused: null };

export const useNotes = create<NotesState>((set) => ({
  ...NOTHING,
  show: () => set({ open: true }),
  hide: () => set({ open: false }),
  edit: (text) => set((state) => ({ draft: text === state.saved ? null : text, saving: false, refused: null })),
  sending: (sent) => set(sent ? { saving: true, refused: null } : { refused: 'Not connected to the game' }),
  receive: (message) => {
    if (message.type === 'notes') {
      const saved = message.text ?? '';
      // another tab of his may have saved them, or he wrote on meanwhile: what he has in the box stays. His own save
      // closes the drawer once the server has it, so that a refusal shows in it
      set((state) => ({
        saved,
        draft: state.draft === saved ? null : state.draft,
        saving: false,
        open: state.open && !(state.saving && state.draft === saved),
      }));
    } else if (message.type === 'notesRefused') {
      set({ saving: false, refused: message.message ?? 'The notes were refused' });
    }
  },
  reset: () => set(NOTHING),
}));

export function isNotesMessage(message: ServerMessage): boolean {
  return message.type === 'notes' || message.type === 'notesRefused';
}

export function NotesButton() {
  const open = useNotes((state) => state.open);
  const known = useNotes((state) => state.saved !== null);
  const unsaved = useNotes((state) => state.draft !== null);
  const written = useNotes((state) => !!state.saved);
  if (!known) {
    return null;
  }
  return (
    <button
      type="button"
      className={['notes-open', 'cf', written && 'written', unsaved && 'unsaved'].filter(Boolean).join(' ')}
      aria-expanded={open}
      title="Your notes in this game, for your eyes only"
      onClick={(event) => {
        // the mat under it may be a target
        event.stopPropagation();
        const notes = useNotes.getState();
        if (open) {
          notes.hide();
        } else {
          notes.show();
        }
      }}
    >
      <Glyph name="NOTES" />
      {unsaved ? 'Notes · unsaved' : 'Notes'}
    </button>
  );
}

/**
 * The player's own notes, over the mats' column and as wide as it, or over the whole screen in the mobile layout
 * (styles.css). Not a modal: the board and the decision stay in use beside it.
 *
 * @param hidden the mobile layout shows another panel than the mats'
 * @param save over the game's socket, false while it is down
 */
export function NotesDrawer({ hidden = false, save }: { hidden?: boolean; save: (text: string) => boolean }) {
  const { open, saved, draft, saving, refused } = useNotes();
  const field = useRef<HTMLTextAreaElement>(null);

  // the keys go into the box as it opens, after what it holds, and back to the button as it closes
  useEffect(() => {
    if (!open) {
      return;
    }
    const opener = document.activeElement;
    const box = field.current;
    box?.focus();
    box?.setSelectionRange(box.value.length, box.value.length);
    return () => {
      if (opener instanceof HTMLElement && document.activeElement === document.body) {
        opener.focus();
      }
    };
  }, [open]);

  if (!open || saved === null) {
    return null;
  }
  const text = draft ?? saved;
  const close = () => useNotes.getState().hide();
  return (
    <aside
      className="notes panel cf"
      role="dialog"
      aria-label="notes"
      hidden={hidden}
      onKeyDown={(event) => {
        // the table's keys stay out of the box
        event.stopPropagation();
        if (event.key === 'Escape') {
          close();
        }
      }}
    >
      <header className="notes-head">
        <button type="button" className="modal-close" aria-label="Close the notes" title="Close" onClick={close}>
          ✕
        </button>
        <h2>Notes</h2>
        <small className="muted">Only you see them</small>
      </header>
      <form
        onSubmit={(event) => {
          event.preventDefault();
          useNotes.getState().sending(save(text));
        }}
      >
        <textarea
          ref={field}
          value={text}
          maxLength={MAX_LENGTH}
          aria-label="your notes"
          placeholder="Who looked at whose card, who played what into a check…"
          onChange={(event) => useNotes.getState().edit(event.target.value)}
        />
        {refused && <p className="error">{refused}</p>}
        <div className="toolbar">
          <button type="submit" className="primary" disabled={draft === null || saving}>
            Save
          </button>
          <small className="muted" role="status">
            {saving ? 'Saving…' : draft !== null ? 'Unsaved changes' : saved ? 'Saved' : ''}
          </small>
          <small className="muted notes-left">{MAX_LENGTH - text.length} characters left</small>
        </div>
      </form>
    </aside>
  );
}
