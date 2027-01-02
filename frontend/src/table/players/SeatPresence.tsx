import { BotVisor } from '../session/BotMenu';
import type { SeatState } from '../tableContext';

export function SeatPresence({ state }: { state: SeatState | null }) {
  if (!state) {
    return null;
  }
  if (state === 'vacant') {
    return <span className="presence-chip vacant">vacant seat</span>;
  }
  // a bot is always there: never away
  if (state === 'bot') {
    return <BotVisor />;
  }
  return (
    <>
      <span className={`presence ${state}`} role="img" aria-label={state === 'online' ? 'connected' : 'disconnected'} title={state === 'online' ? 'Connected' : 'Disconnected'} />
      {state === 'away' && <span className="presence-chip">away</span>}
    </>
  );
}
