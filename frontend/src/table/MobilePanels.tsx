import { useEffect, useId, useRef, useState, type CSSProperties, type MouseEvent, type ReactNode } from 'react';
import { Link } from 'react-router';
import type { Room } from '../api/queries';
import { closeLayers } from '../art/closeOnClick';
import { useSelection } from '../input/selection';
import { resourceIconUrl } from './board/resources';
import { GearIcon, settingsAttention } from './settings/SettingsButton';
import { useSettings } from './settings/SettingsDialog';

/** The mobile layout's panels, one on the screen at a time: the mats, the chat apart from the log, the log, the board, the turn. */
export type MobilePanel = 'players' | 'chat' | 'log' | 'board' | 'turn';

const LABELS: Record<MobilePanel, string> = { players: 'Players', chat: 'Chat', log: 'Log', board: 'Board', turn: 'Turn' };

// a second tap on the switch this soon after the first goes back to the panel open before; a mouse's double click goes by
// the system's own timing
const DOUBLE_TAP_MS = 350;

/** The switch's panels from the top: the chat's only while it is apart from the log. */
export function mobilePanels(chatApart: boolean): MobilePanel[] {
  return chatApart ? ['players', 'chat', 'log', 'board', 'turn'] : ['players', 'log', 'board', 'turn'];
}

/**
 * The mobile layout's open panel, the board at first, and the one open before it, which the switch's double tap goes
 * back to. The chat's is the log's while the chat is in the log. A picker that opens, e.g. of the card
 * a move on the board discards, brings the turn's panel: only it shows the picker, and the board lights nothing meanwhile.
 * A picker of ships doesn't, as the board takes them.
 */
export function useMobilePanel(chatApart: boolean, mobile: boolean) {
  const [picked, setPicked] = useState<{ open: MobilePanel; before: MobilePanel | null }>({ open: 'board', before: null });
  const picker = useSelection((state) => (state.picking?.pick?.kind === 'ShipPick' ? null : state.picking));
  const shown = (one: MobilePanel) => (one === 'chat' && !chatApart ? 'log' : one);
  const panel = shown(picked.open);
  const before = picked.before && shown(picked.before);
  const pick = (next: MobilePanel) => setPicked((now) => (shown(now.open) === next ? now : { open: next, before: shown(now.open) }));
  useEffect(() => {
    if (mobile && picker && panel !== 'turn') {
      pick('turn');
      // the preview the tap on the board opened would lie over the picker
      closeLayers();
    }
    // only as a picker opens: the player may look at the board again while it is open
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [mobile, picker]);
  return { panel, previous: before !== panel ? before : null, panels: mobilePanels(chatApart), pick };
}

export interface PanelSwitchProps {
  panel: MobilePanel;
  // the panel open before this one, where a double tap goes
  previous: MobilePanel | null;
  panels: MobilePanel[];
  onPick(panel: MobilePanel): void;
  // the game waits for the viewer, whose decision is in the turn's panel
  yourMove: boolean;
  // what came in the chat since it was last open, and the panel it shows in (none in a sandbox)
  unread: number;
  chatIn: MobilePanel | null;
  room: Room | null;
}

/**
 * The mobile layout's switch over the bottom right of the screen, two arrows on its face: a tap or a click lists the
 * panels in a native popover over it, under the way back to the games and the settings, which are otherwise only on the
 * turn's panel, and a double tap or click goes back to the panel open before, as the list's last line says. It goes red
 * while the game waits for the viewer away from the turn's panel, and counts what came in the chat away from the chat's.
 */
export function PanelSwitch({ panel, previous, panels, onPick, yourMove, unread, chatIn, room }: PanelSwitchProps) {
  const id = useId();
  const pop = useRef<HTMLDivElement>(null);
  const lastTap = useRef(-Infinity);
  // the hint words it for what opened the panels
  const [mouse, setMouse] = useState(false);
  const asks = yourMove && panel !== 'turn';
  const news = chatIn !== null && panel !== chatIn ? unread : 0;
  const attention = [asks ? 'your move' : '', news > 0 ? `${news} new ${news === 1 ? 'message' : 'messages'}` : ''].filter(Boolean).join(', ');
  const settings = settingsAttention(room);
  const name = `Panels: ${LABELS[panel]}${attention ? `, ${attention}` : ''}`;
  // the first tap or click opens the panels as any does; the second, instead of closing them, closes them and goes back
  const tap = (event: MouseEvent<HTMLButtonElement>) => {
    const now = performance.now();
    if (event.detail !== 2 && now - lastTap.current > DOUBLE_TAP_MS) {
      lastTap.current = now;
      return;
    }
    lastTap.current = -Infinity;
    event.preventDefault();
    pop.current?.hidePopover?.();
    if (previous) {
      onPick(previous);
    }
  };
  const close = () => {
    // the tap that opened the panels pairs with no tap after a pick from them
    lastTap.current = -Infinity;
    pop.current?.hidePopover?.();
  };
  return (
    <>
      <button
        type="button"
        className={`panel-switch-open ${asks ? 'asks' : ''}`.trim()}
        popoverTarget={id}
        aria-label={name}
        title={name}
        onPointerDown={(event) => setMouse(event.pointerType === 'mouse')}
        onClick={tap}
      >
        <span className="panel-switch-face cf">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
            {/* two arrows, one each way */}
            <path d="M4 8h15M15 4l4 4-4 4" />
            <path d="M20 16H5M9 12l-4 4 4 4" />
          </svg>
        </span>
        {news > 0 && (
          <span className="unread" aria-hidden="true">
            {news}
          </span>
        )}
      </button>
      <div ref={pop} id={id} popover="auto" role="dialog" aria-label="panels" className="panel-switch-pop">
        <Link to="/play">
          <BackIcon />
          <span className="panel-name">Back to games</span>
        </Link>
        <button
          type="button"
          aria-haspopup="dialog"
          aria-label={settings.words ? `Settings: ${settings.words}` : undefined}
          onClick={() => {
            // closed first: in the top layer it would lie over the settings
            close();
            useSettings.getState().show();
          }}
        >
          <GearIcon />
          <span className="panel-name">Settings</span>
          {settings.count > 0 && (
            <span className="unread" aria-hidden="true">
              {settings.count}
            </span>
          )}
        </button>
        <hr />
        {panels.map((one) => (
          <button
            key={one}
            type="button"
            className={one === panel ? 'on' : undefined}
            aria-current={one === panel ? 'true' : undefined}
            onClick={() => {
              onPick(one);
              close();
            }}
          >
            <PanelIcon panel={one} />
            <span className="panel-name">{LABELS[one]}</span>
            {one === 'turn' && yourMove && <span className="panel-asks">your move</span>}
            {one === chatIn && unread > 0 && (
              <span className="unread" aria-label={`${unread} new`}>
                {unread}
              </span>
            )}
          </button>
        ))}
        <p className="panel-switch-hint muted">{mouse ? 'Double click for previous' : 'Double tap for previous'}</p>
      </div>
    </>
  );
}

function BackIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
      <path d="M20 12H4M11 5l-7 7 7 7" />
    </svg>
  );
}

function PanelIcon({ panel }: { panel: MobilePanel }) {
  if (panel === 'board') {
    // the battlestar of the fuel's dial, a mask in the color around it
    const style = { '--icon': `url("${resourceIconUrl('fuel')}")` } as CSSProperties;
    return <span className="panel-icon-board" style={style} aria-hidden="true" />;
  }
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
      {ICONS[panel]}
    </svg>
  );
}

const ICONS: Record<Exclude<MobilePanel, 'board'>, ReactNode> = {
  // two players
  players: (
    <>
      <circle cx="9" cy="8" r="3.5" />
      <path d="M2.5 20.5c.6-3.9 3.1-6 6.5-6s5.9 2.1 6.5 6" />
      <path d="M15.5 4.7a3.5 3.5 0 0 1 0 6.6M17.5 14.8c2.2.8 3.5 2.7 4 5.7" />
    </>
  ),
  // a speech bubble
  chat: <path d="M4 5h16v11h-9l-5 4v-4H4z" />,
  // lines of a list
  log: (
    <>
      <path d="M9 6h11M9 12h11M9 18h11" />
      <path d="M4 6h1.5M4 12h1.5M4 18h1.5" />
    </>
  ),
  // a sand clock: the glass between its two plates, the sand running from the top into the bottom
  turn: (
    <>
      <path d="M5 3h14M5 21h14" />
      <path d="M7 3v3.5l4 5.5-4 5.5V21M17 3v3.5L13 12l4 5.5V21" />
      <path d="M9.4 8h5.2L12 11.2zM9 20h6l-3-3z" fill="currentColor" stroke="none" />
    </>
  ),
};
