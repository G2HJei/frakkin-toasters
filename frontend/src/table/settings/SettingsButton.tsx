import type { Room } from '../../api/queries';
import { TipButton } from '../TipButton';
import { useSettings } from './SettingsDialog';

/** The vacant seats and the open votes, which need the players while the seats are out of sight in the settings. */
export function settingsAttention(room: Room | null): { count: number; words: string } {
  const seats = room && room.mode === 'STANDARD' && room.status !== 'LOBBY' ? room : null;
  const vacant = seats?.vacantSeats.length ?? 0;
  const votes = seats?.votes.length ?? 0;
  const words = [vacant > 0 ? `${vacant} vacant ${vacant === 1 ? 'seat' : 'seats'}` : '', votes > 0 ? `${votes} ${votes === 1 ? 'vote' : 'votes'}` : '']
    .filter(Boolean)
    .join(', ');
  return { count: vacant + votes, words };
}

/**
 * A gear at the right of the turn panel's tab, beside the reference's book, which opens the settings
 * (`SettingsDialog`), and counts what needs the players there (`settingsAttention`).
 */
export function SettingsButton({ room }: { room: Room | null }) {
  const open = useSettings((state) => state.open);
  const { count, words: attention } = settingsAttention(room);

  return (
    <TipButton
      name="Settings"
      hotkey="S"
      note={attention}
      className={['tab-button', 'settings-open', 'cf', open && 'open', attention && 'attention'].filter(Boolean).join(' ')}
      aria-haspopup="dialog"
      aria-expanded={open}
      aria-label={attention ? `Settings: ${attention}` : 'Settings'}
      onClick={() => useSettings.getState().show()}
    >
      <GearIcon />
      {attention && (
        <span className="unread" aria-hidden="true">
          {count}
        </span>
      )}
    </TipButton>
  );
}

// a ring and eight teeth, in the button's color
export function GearIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true">
      <circle cx="12" cy="12" r="5.5" strokeWidth="3" />
      <path d="M12 1.5v5M12 17.5v5M1.5 12h5M17.5 12h5M4.6 4.6l3.5 3.5M15.9 15.9l3.5 3.5M4.6 19.4l3.5-3.5M15.9 8.1l3.5-3.5" strokeWidth="3.2" />
    </svg>
  );
}
