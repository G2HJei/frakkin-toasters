import { useEffect, useId, useLayoutEffect, useRef, useState, type ToggleEvent } from 'react';
import type { Room } from '../../api/queries';
import type { EventValue } from '../../input/eventModel';
import { SandboxToolbar } from '../../sandbox/SandboxToolbar';
import { ChatPlaceSwitch } from '../chat/chatPlace';
import { LayoutSwitch, useLayout } from '../layout';
import { NotifySwitch } from '../notify';
import { placeAt, placeAtButton } from '../placePopover';
import { useProblem } from '../problem/ProblemDrawer';
import { useReference } from '../reference/ReferenceDrawer';
import { useResults } from '../results/ResultsDialog';
import { HostToolbar } from '../session/HostToolbar';
import { SessionPanel } from '../session/SessionPanel';
import { SoundSwitch } from '../sound';
import { sandboxUser, useTable } from '../tableContext';
import { GameClock } from './GameClock';
import { ZoomHint } from './ZoomHint';

const WIDTH = 420;

export interface SettingsButtonProps {
  gameId: string;
  room: Room | null;
  myId: string | undefined;
  seed: number | null;
  hosting: boolean;
  onUndo(): void;
  onInject(event: EventValue): void;
}

/**
 * A gear at the top right of the board, with everything about the game rather than its play behind it: how long it has
 * run, the sandbox's tools, the host's undo, the seats of a standard game, the table's layout, where the chat shows and
 * how to zoom it, the
 * notifications (the sound and the browser's) and the report of a problem. A native popover in the top layer, like the
 * auto-pass toggles. The gear counts the vacant seats and the open votes, which need the players while the seats are out
 * of sight.
 */
export function SettingsButton({ gameId, room, myId, seed, hosting, onUndo, onInject }: SettingsButtonProps) {
  const table = useTable();
  const id = useId();
  const button = useRef<HTMLButtonElement>(null);
  const pop = useRef<HTMLDivElement>(null);
  const [open, setOpen] = useState(false);
  const seats =room && room.mode === 'STANDARD' && room.status !== 'LOBBY' ? room : null;
  // a sandbox has neither chat nor notifications (its user is always asked), for its watchers neither
  const sandboxGame = table.sandbox || room?.mode === 'SANDBOX';
  const vacant = seats?.vacantSeats.length ?? 0;
  const votes = seats?.votes.length ?? 0;
  const attention = [vacant > 0 ? `${vacant} vacant ${vacant === 1 ? 'seat' : 'seats'}` : '', votes > 0 ? `${votes} ${votes === 1 ? 'vote' : 'votes'}` : '']
    .filter(Boolean)
    .join(', ');
  // the drawers and the results lie under the top layer: the popover gives way to them
  const results = useResults((state) => state.open);
  const problem = useProblem((state) => state.open);
  const reference = useReference((state) => state.open);
  useEffect(() => {
    if (results || problem || reference) {
      pop.current?.hidePopover?.();
    }
  }, [results, problem, reference]);
  // another layout moves the gear, and the open settings with it
  const layout = useLayout();
  useLayoutEffect(() => {
    if (open && pop.current) {
      placeAt(pop.current, button.current, WIDTH);
    }
  }, [layout, open]);

  return (
    <>
      <button
        ref={button}
        type="button"
        className={`settings-open cf ${attention ? 'attention' : ''}`.trim()}
        popoverTarget={id}
        aria-label={attention ? `Settings: ${attention}` : 'Settings'}
        title={attention ? `Settings: ${attention}` : 'Settings'}
      >
        <GearIcon />
        {attention && (
          <span className="unread" aria-hidden="true">
            {vacant + votes}
          </span>
        )}
      </button>
      <div
        ref={pop}
        id={id}
        popover="auto"
        role="dialog"
        aria-label="settings"
        className="settings-pop"
        onBeforeToggle={(event: ToggleEvent<HTMLDivElement>) => placeAtButton(event, button.current, WIDTH)}
        onToggle={(event: ToggleEvent<HTMLDivElement>) => setOpen(event.newState === 'open')}
      >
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
      </div>
    </>
  );
}

// a ring and eight teeth, in the button's color
function GearIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true">
      <circle cx="12" cy="12" r="5.5" strokeWidth="3" />
      <path d="M12 1.5v5M12 17.5v5M1.5 12h5M17.5 12h5M4.6 4.6l3.5 3.5M15.9 15.9l3.5 3.5M4.6 19.4l3.5-3.5M15.9 8.1l3.5-3.5" strokeWidth="3.2" />
    </svg>
  );
}
