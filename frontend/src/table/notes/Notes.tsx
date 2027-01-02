import { useEffect, useRef } from 'react';
import { create } from 'zustand';
import { Glyph } from '../../art/Glyph';
import type { ClientMessage, ServerMessage } from '../../wire/types';

// the server's PlayerNotes.MAX_LENGTH
export const MAX_LENGTH = 5000;

interface NotesState {
  open: boolean;
  // as the server keeps them; none until it sent them, as it does to a seat's player only
  saved: string | null;
  // the box's words while they aren't the saved ones: notes closed over them open with them again
  draft: string | null;
  saving: boolean;
  refused: string | null;
  // over the game's socket: false while it is down
  sender: ((message: ClientMessage) => boolean) | null;
  setSender(sender: ((message: ClientMessage) => boolean) | null): void;
  show(): void;
  hide(): void;
  edit(text: string): void;
  save(): void;
  receive(message: ServerMessage): void;
  reset(): void;
}

const NOTHING = { open: false, saved: null, draft: null, saving: false, refused: null };

export const useNotes = create<NotesState>((set, get) => ({
  ...NOTHING,
  sender: null,
  setSender: (sender) => set({ sender }),
  show: () => set({ open: true }),
  hide: () => set({ open: false }),
  edit: (text) => set((state) => ({ draft: text === state.saved ? null : text, saving: false, refused: null })),
  save: () => {
    const { draft, saved, sender } = get();
    const sent = sender?.({ type: 'saveNotes', text: draft ?? saved ?? '' }) ?? false;
    set(sent ? { saving: true, refused: null } : { refused: 'Not connected to the game' });
  },
  receive: (message) => {
    if (message.type === 'notes') {
      const saved = message.text ?? '';
      // another tab of his may have saved them, or he wrote on meanwhile: what he has in the box stays. His own save
      // closes them once the server has it, so that a refusal shows in them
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

/** @param onOpen keeps the mat open that shows them */
export function NotesButton({ onOpen }: { onOpen?(): void }) {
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
      aria-label={unsaved ? 'Notes, unsaved' : 'Notes'}
      title="Your notes in this game, for your eyes only"
      onClick={(event) => {
        // the mat under it may be a target
        event.stopPropagation();
        const notes = useNotes.getState();
        if (open) {
          notes.hide();
        } else {
          onOpen?.();
          notes.show();
        }
      }}
    >
      <Glyph name="NOTES" />
      {unsaved ? 'Notes*' : 'Notes'}
    </button>
  );
}

/** The player's own notes, in his mat in the place of what it holds. */
export function Notes() {
  const { saved, draft, saving, refused, edit, hide, save } = useNotes();
  const field = useRef<HTMLTextAreaElement>(null);

  // the keys go into the box as it opens, after what it holds, and back to the button as it closes
  useEffect(() => {
    const opener = document.activeElement;
    const box = field.current;
    box?.focus();
    box?.setSelectionRange(box.value.length, box.value.length);
    // with its "Save"
    box?.closest('section')?.scrollIntoView?.({ block: 'nearest' });
    return () => {
      if (opener instanceof HTMLElement && document.activeElement === document.body) {
        opener.focus();
      }
    };
  }, []);

  const text = draft ?? saved ?? '';
  return (
    <section
      className="notes"
      aria-label="notes"
      // the mat under them may be a target
      onClick={(event) => event.stopPropagation()}
      onKeyDown={(event) => {
        // the table's keys stay out of the box
        event.stopPropagation();
        if (event.key === 'Escape') {
          hide();
        }
      }}
    >
      <form
        onSubmit={(event) => {
          event.preventDefault();
          save();
        }}
      >
        <textarea
          ref={field}
          value={text}
          maxLength={MAX_LENGTH}
          aria-label="your notes"
          placeholder="Who looked at whose card, who played what into a check…"
          onChange={(event) => edit(event.target.value)}
        />
        {refused && <p className="error">{refused}</p>}
        <div className="toolbar">
          <button type="submit" className="primary" disabled={draft === null || saving}>
            Save
          </button>
          <small className="muted" role="status">
            {saving ? 'Saving…' : draft !== null ? 'Unsaved changes' : saved ? 'Saved' : 'Only you see them'}
          </small>
          <small className="muted notes-left">{MAX_LENGTH - text.length} characters left</small>
        </div>
      </form>
    </section>
  );
}
