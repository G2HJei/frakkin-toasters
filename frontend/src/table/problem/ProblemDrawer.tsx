import { useEffect, useRef, useState } from 'react';
import { create } from 'zustand';
import type { ServerMessage } from '../../wire/types';

export const MAX_LENGTH = 1000;

interface ProblemState {
  open: boolean;
  // sending: the report went out over the game's socket and waits for the server's answer; sent: it is stored
  status: 'writing' | 'sending' | 'sent';
  refused: string | null;
  show(): void;
  hide(): void;
  sending(sent: boolean): void;
  receive(message: ServerMessage): void;
}

export const useProblem = create<ProblemState>((set) => ({
  open: false,
  status: 'writing',
  refused: null,
  show: () => set({ open: true, status: 'writing', refused: null }),
  hide: () => set({ open: false }),
  sending: (sent) => set(sent ? { status: 'sending', refused: null } : { refused: 'Not connected to the game' }),
  receive: (message) => {
    if (message.type === 'problemReported') {
      set({ status: 'sent' });
    } else if (message.type === 'problemRefused') {
      set({ status: 'writing', refused: message.message ?? 'The report was refused' });
    }
  },
}));

export function isProblemMessage(message: ServerMessage): boolean {
  return message.type === 'problemReported' || message.type === 'problemRefused';
}

// send: over the game's socket, false while it is down
export function ProblemDrawer({ send }: { send: (text: string) => boolean }) {
  const open = useProblem((state) => state.open);
  const status = useProblem((state) => state.status);
  const refused = useProblem((state) => state.refused);
  const [text, setText] = useState('');
  const field = useRef<HTMLTextAreaElement>(null);

  useEffect(() => {
    if (open) {
      field.current?.focus();
    }
  }, [open]);
  useEffect(() => {
    if (status === 'sent') {
      setText('');
    }
  }, [status]);

  if (!open) {
    return null;
  }
  const close = () => useProblem.getState().hide();
  return (
    <aside
      className="problem panel cf"
      role="dialog"
      aria-label="report a problem"
      onKeyDown={(event) => {
        // the table's keys stay out of the box
        event.stopPropagation();
        if (event.key === 'Escape') {
          close();
        }
      }}
    >
      <h2>Report a problem</h2>
      {status === 'sent' ? (
        <p role="status">Thank you: the report is stored with this game and where it stands now.</p>
      ) : (
        <form
          onSubmit={(event) => {
            event.preventDefault();
            if (text.trim()) {
              useProblem.getState().sending(send(text.trim()));
            }
          }}
        >
          <label className="problem-field">
            <span className="muted">What went wrong, and what did you expect?</span>
            <textarea ref={field} value={text} maxLength={MAX_LENGTH} rows={6} aria-label="problem" onChange={(event) => setText(event.target.value)} />
          </label>
          <div className="toolbar">
            <button type="submit" className="primary" disabled={!text.trim() || status === 'sending'}>
              Send
            </button>
            <small className="muted">{MAX_LENGTH - text.length} characters left</small>
          </div>
          {refused && <p className="error">{refused}</p>}
        </form>
      )}
      <button type="button" className="link problem-close" onClick={close}>
        Close
      </button>
    </aside>
  );
}
