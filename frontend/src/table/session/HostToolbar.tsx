import { useGameStore } from '../../live/gameStore';

export interface HostToolbarProps {
  onUndo(): void;
  onRevealWaitedFor(): void;
}

// The host's undo works as a sandbox's: the server goes back to the last pause where a player had a choice. The reveal
// is for a secret pause of others, the only one whose heading doesn't say whom the game waits for.
export function HostToolbar({ onUndo, onRevealWaitedFor }: HostToolbarProps) {
  const secret = useGameStore((state) => state.game?.input?.kind === 'Waiting');
  return (
    <section className="host-toolbar" aria-label="host">
      <h3 className="settings-head">Host</h3>
      <div className="toolbar">
        <button type="button" onClick={onUndo}>
          Undo
        </button>
        <button
          type="button"
          disabled={!secret}
          title={secret ? 'The log names them to everyone' : 'Only while the game waits for someone in secret'}
          onClick={onRevealWaitedFor}
        >
          Reveal who the game waits for
        </button>
      </div>
    </section>
  );
}
