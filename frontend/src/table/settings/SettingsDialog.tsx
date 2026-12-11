import { create } from 'zustand';
import type { Room } from '../../api/queries';
import type { EventValue } from '../../input/eventModel';
import { SandboxToolbar } from '../../sandbox/SandboxToolbar';
import { ChatPlaceSwitch } from '../chat/chatPlace';
import { useHotkey } from '../hotkey';
import { LayoutSwitch } from '../layout';
import { NotifySwitch } from '../notify';
import { useProblem } from '../problem/ProblemDrawer';
import { useReference } from '../reference/ReferenceDrawer';
import { HostToolbar } from '../session/HostToolbar';
import { SessionPanel } from '../session/SessionPanel';
import { SoundSwitch } from '../sound';
import { TableDialog } from '../TableDialog';
import { sandboxUser, useTable } from '../tableContext';
import { GameClock } from './GameClock';
import { ZoomHint } from './ZoomHint';

interface SettingsState {
  open: boolean;
  show(): void;
  hide(): void;
}

/**
 * Whether the settings lie over the table; the gear on the turn panel and the S key open them. One over the table at a
 * time: the reference, which the turn panel leaves in sight, closes.
 */
export const useSettings = create<SettingsState>((set) => ({
  open: false,
  show: () => {
    useReference.getState().close();
    set({ open: true });
  },
  hide: () => set({ open: false }),
}));

const hide = () => useSettings.getState().hide();

// S opens the settings and closes them again
function toggleSettings() {
  const settings = useSettings.getState();
  if (settings.open) {
    settings.hide();
  } else {
    settings.show();
  }
}

export interface SettingsDialogProps {
  gameId: string;
  room: Room | null;
  myId: string | undefined;
  seed: number | null;
  hosting: boolean;
  onUndo(): void;
  onInject(event: EventValue): void;
  onBotAnswer(): void;
}

/**
 * Everything about the game rather than its play: how long it has run, the sandbox's tools, the host's undo, the seats
 * of a standard game, the table's layout, where the chat shows and how to zoom it, the notifications (the sound and the
 * browser's) and the report of a problem. A modal over the table (`TableDialog`), in the page while closed, so that the
 * sandbox's Setup and the setup picked open as they were left.
 */
export function SettingsDialog({ gameId, room, myId, seed, hosting, onUndo, onInject, onBotAnswer }: SettingsDialogProps) {
  const table = useTable();
  const open = useSettings((state) => state.open);
  useHotkey('s', toggleSettings);
  const seats = room && room.mode === 'STANDARD' && room.status !== 'LOBBY' ? room : null;
  // a sandbox has neither chat nor notifications (its user is always asked), for its watchers neither
  const sandboxGame = table.sandbox || room?.mode === 'SANDBOX';

  return (
    <TableDialog open={open} label="settings" title="Settings" className="settings-dialog" onClose={hide}>
      {room && <GameClock startedAt={room.startedAt} endedAt={room.endedAt} ticking={open} />}
      {sandboxUser(table) && <SandboxToolbar gameId={gameId} seed={seed} onUndo={onUndo} onInject={onInject} onBotAnswer={onBotAnswer} />}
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
    </TableDialog>
  );
}
