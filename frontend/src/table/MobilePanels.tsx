import { useId, useRef, type ReactNode } from 'react';

/** The mobile layout's panels, one on the screen at a time: the log, the chat apart from it, the turn, the board, the mats. */
export type MobilePanel = 'log' | 'chat' | 'turn' | 'board' | 'players';

const LABELS: Record<MobilePanel, string> = { log: 'Log', chat: 'Chat', turn: 'Turn', board: 'Board', players: 'Players' };

export interface PanelSwitchProps {
  panel: MobilePanel;
  panels: MobilePanel[];
  onPick(panel: MobilePanel): void;
  // the game waits for the viewer, whose decision is in the turn's panel
  yourMove: boolean;
  // what came in the chat since it was last open, and the panel it shows in (none in a sandbox)
  unread: number;
  chatIn: MobilePanel | null;
}

/**
 * The mobile layout's switch over the bottom right of the screen, with the open panel's icon: it lists the panels in a
 * native popover over it. It goes red while the game waits for the viewer away from the turn's panel, and counts what
 * came in the chat away from the chat's.
 */
export function PanelSwitch({ panel, panels, onPick, yourMove, unread, chatIn }: PanelSwitchProps) {
  const id = useId();
  const pop = useRef<HTMLDivElement>(null);
  const asks = yourMove && panel !== 'turn';
  const news = chatIn !== null && panel !== chatIn ? unread : 0;
  const attention = [asks ? 'your move' : '', news > 0 ? `${news} new ${news === 1 ? 'message' : 'messages'}` : ''].filter(Boolean).join(', ');
  const name = `Panels: ${LABELS[panel]}${attention ? `, ${attention}` : ''}`;
  return (
    <>
      <button type="button" className={`panel-switch-open ${asks ? 'asks' : ''}`.trim()} popoverTarget={id} aria-label={name} title={name}>
        <span className="panel-switch-face cf">
          <PanelIcon panel={panel} />
        </span>
        {news > 0 && (
          <span className="unread" aria-hidden="true">
            {news}
          </span>
        )}
      </button>
      <div ref={pop} id={id} popover="auto" role="dialog" aria-label="panels" className="panel-switch-pop">
        {panels.map((one) => (
          <button
            key={one}
            type="button"
            className={one === panel ? 'on' : undefined}
            aria-current={one === panel ? 'true' : undefined}
            onClick={() => {
              onPick(one);
              pop.current?.hidePopover?.();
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
      </div>
    </>
  );
}

function PanelIcon({ panel }: { panel: MobilePanel }) {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
      {ICONS[panel]}
    </svg>
  );
}

const ICONS: Record<MobilePanel, ReactNode> = {
  // lines of a list
  log: (
    <>
      <path d="M9 6h11M9 12h11M9 18h11" />
      <path d="M4 6h1.5M4 12h1.5M4 18h1.5" />
    </>
  ),
  // a speech bubble
  chat: <path d="M4 5h16v11h-9l-5 4v-4H4z" />,
  // an arrow round, as the turn goes round the table
  turn: (
    <>
      <path d="M19.5 12a7.5 7.5 0 1 1-2.2-5.3" />
      <path d="M19.5 3v4.5H15" />
    </>
  ),
  // the dradis
  board: (
    <>
      <circle cx="12" cy="12" r="8.5" />
      <circle cx="12" cy="12" r="4" />
      <path d="M12 2.5v19M2.5 12h19" />
    </>
  ),
  // two players
  players: (
    <>
      <circle cx="9" cy="8" r="3.5" />
      <path d="M2.5 20.5c.6-3.9 3.1-6 6.5-6s5.9 2.1 6.5 6" />
      <path d="M15.5 4.7a3.5 3.5 0 0 1 0 6.6M17.5 14.8c2.2.8 3.5 2.7 4 5.7" />
    </>
  ),
};
