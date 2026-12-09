import { useEffect, useRef } from 'react';
import { create } from 'zustand';
import type { Room } from '../../api/queries';
import type { EventValue } from '../../input/eventModel';
import { SandboxToolbar } from '../../sandbox/SandboxToolbar';
import { ChatPlaceSwitch } from '../chat/chatPlace';
import { LayoutSwitch } from '../layout';
import { NotifySwitch } from '../notify';
import { useProblem } from '../problem/ProblemDrawer';
import { useReference } from '../reference/ReferenceDrawer';
import { useResults } from '../results/ResultsDialog';
import { HostToolbar } from '../session/HostToolbar';
import { SessionPanel } from '../session/SessionPanel';
import { SoundSwitch } from '../sound';
import { sandboxUser, useTable } from '../tableContext';
import { GameClock } from './GameClock';
import { ZoomHint } from './ZoomHint';

interface SettingsState {
  open: boolean;
  show(): void;
  hide(): void;
}

/** Whether the settings lie over the table; the gear on the board opens them. */
export const useSettings = create<SettingsState>((set) => ({
  open: false,
  show: () => set({ open: true }),
  hide: () => set({ open: false }),
}));

export interface SettingsDialogProps {
  gameId: string;
  room: Room | null;
  myId: string | undefined;
  seed: number | null;
  hosting: boolean;
  onUndo(): void;
  onInject(event: EventValue): void;
}

/**
 * Everything about the game rather than its play: how long it has run, the sandbox's tools, the host's undo, the seats
 * of a standard game, the table's layout, where the chat shows and how to zoom it, the notifications (the sound and the
 * browser's) and the report of a problem. A modal over the table, like the decks, and not in the top layer, so that a
 * card's or a character's preview and a pile's popover lie over it. It stays in the page while closed, so that what it
 * holds opens as it was left, e.g. the sandbox's Setup and the setup picked. Escape, a click outside it or its ✕ close it.
 */
export function SettingsDialog({ gameId, room, myId, seed, hosting, onUndo, onInject }: SettingsDialogProps) {
  const table = useTable();
  const open = useSettings((state) => state.open);
  const dialog = useRef<HTMLElement>(null);
  const seats = room && room.mode === 'STANDARD' && room.status !== 'LOBBY' ? room : null;
  // a sandbox has neither chat nor notifications (its user is always asked), for its watchers neither
  const sandboxGame = table.sandbox || room?.mode === 'SANDBOX';
  const hide = () => useSettings.getState().hide();

  // one over the table at a time: the results and the drawers, opened from the settings or over them, take their place
  const results = useResults((state) => state.open);
  const problem = useProblem((state) => state.open);
  const reference = useReference((state) => state.open);
  useEffect(() => {
    if (results || problem || reference) {
      useSettings.getState().hide();
    }
  }, [results, problem, reference]);

  useEffect(() => {
    if (!open) {
      return;
    }
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        useSettings.getState().hide();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open]);
  // the keys go into the settings as they open, and back to the gear as they close, unless something else took them
  useEffect(() => {
    if (!open) {
      return;
    }
    const opener = document.activeElement;
    dialog.current?.focus();
    return () => {
      const focused = document.activeElement;
      if (opener instanceof HTMLElement && (focused === document.body || dialog.current?.contains(focused))) {
        opener.focus();
      }
    };
  }, [open]);
  // a table left with the settings open doesn't open the next one with them
  useEffect(() => () => useSettings.getState().hide(), []);

  return (
    <div className="settings-backdrop" hidden={!open} onClick={(event) => event.target === event.currentTarget && hide()}>
      <section ref={dialog} className="settings-dialog" role="dialog" aria-modal="true" aria-label="settings" tabIndex={-1}>
        <header className="settings-title">
          <button type="button" className="modal-close" aria-label="Close" title="Close" onClick={hide}>
            ✕
          </button>
          <h2>Settings</h2>
        </header>
        {room && <GameClock startedAt={room.startedAt} endedAt={room.endedAt} ticking={open} />}
        {sandboxUser(table) && <SandboxToolbar gameId={gameId} seed={seed} onUndo={onUndo} onInject={onInject} />}
        {hosting && <HostToolbar onUndo={onUndo} />}
        {seats && <SessionPanel room={seats} myId={myId} />}
        <section aria-label="display" className="settings-grid">
          <h3 className="settings-head">Display</h3>
          <LayoutSwitch />
          {!sandboxGame && <ChatPlaceSwitch />}
          <ZoomHint />
        </section>
        {!sandboxGame && (
          <section aria-label="notifications">
            <h3 className="settings-head">Notifications</h3>
            <SoundSwitch />
            <NotifySwitch />
          </section>
        )}
        <div className="settings-links">
          <button type="button" className="link" onClick={() => useProblem.getState().show()}>
            Report a problem
          </button>
        </div>
      </section>
    </div>
  );
}
