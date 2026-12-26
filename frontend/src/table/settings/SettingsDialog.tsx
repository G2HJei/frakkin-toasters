import { create } from 'zustand';
import type { Room } from '../../api/queries';
import type { EventValue } from '../../input/eventModel';
import { SandboxToolbar } from '../../sandbox/SandboxToolbar';
import { ChatPlaceSwitch } from '../chat/chatPlace';
import { useHotkey } from '../hotkey';
import { LayoutSwitch } from '../layout';
import { PlaybackSpeedSwitch } from '../playbackSpeed';
import { useProblem } from '../problem/ProblemDrawer';
import { useReference } from '../reference/ReferenceDrawer';
import { HostToolbar } from '../session/HostToolbar';
import { wholeOptions } from '../../labels/gameOptions';
import { GameOptionsList } from '../../pages/GameOptionsPicker';
import { SessionPanel } from '../session/SessionPanel';
import { TableDialog } from '../TableDialog';
import { sandboxUser, useTable } from '../tableContext';
import { GameClock } from './GameClock';
import { SpotifySetting } from './SpotifyPlayer';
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
  onRevealWaitedFor(): void;
  onInject(event: EventValue): void;
  onBotAnswer(): void;
}

/**
 * Everything about the game rather than its play. What changes the game for everyone is in one column: the sandbox's
 * tools, the host's, the seats of a standard game and the options it started with. What only this browser shows is in the other: the table's layout,
 * how fast it plays, where the chat shows and how to zoom it, with the user's music and the report of a problem under
 * them. A modal over the table (`TableDialog`), in the page while closed, so that the sandbox's Setup and the setup
 * picked open as they were left, and the music plays on.
 */
export function SettingsDialog({ gameId, room, myId, seed, hosting, onUndo, onRevealWaitedFor, onInject, onBotAnswer }: SettingsDialogProps) {
  const table = useTable();
  const open = useSettings((state) => state.open);
  useHotkey('s', toggleSettings);
  const seats = room && room.mode === 'STANDARD' && room.status !== 'LOBBY' ? room : null;
  // a sandbox has no chat, for its watchers neither
  const sandboxGame = table.sandbox || room?.mode === 'SANDBOX';
  const sandboxTools = sandboxUser(table);
  const gameColumn = sandboxTools || hosting || seats !== null;
  const options = table.game?.options && (
    <section aria-label="game options">
      <h3 className="settings-head">Game options</h3>
      <GameOptionsList options={wholeOptions(table.game.options)} playerBans={table.game.playerBans ?? []} />
    </section>
  );

  return (
    <TableDialog
      open={open}
      label="settings"
      title="Settings"
      note={room && <GameClock startedAt={room.startedAt} endedAt={room.endedAt} ticking={open} />}
      className={gameColumn ? 'settings-dialog two-columns' : 'settings-dialog'}
      onClose={hide}
    >
      {gameColumn && (
        <div className="settings-column">
          {sandboxTools && <SandboxToolbar gameId={gameId} seed={seed} onUndo={onUndo} onInject={onInject} onBotAnswer={onBotAnswer} />}
          {hosting && <HostToolbar onUndo={onUndo} onRevealWaitedFor={onRevealWaitedFor} />}
          {seats && <SessionPanel room={seats} myId={myId} />}
          {options}
        </div>
      )}
      <div className="settings-column">
        <section aria-label="display">
          <h3 className="settings-head">Display</h3>
          <LayoutSwitch />
          <PlaybackSpeedSwitch />
          {!sandboxGame && <ChatPlaceSwitch />}
          <ZoomHint />
        </section>
        <SpotifySetting />
        {!gameColumn && options}
        <div className="toolbar settings-foot">
          <button type="button" onClick={() => useProblem.getState().show()}>
            Report a problem
          </button>
        </div>
      </div>
    </TableDialog>
  );
}
