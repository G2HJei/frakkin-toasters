export interface HostToolbarProps {
  onUndo(): void;
}

// The host's undo works as a sandbox's: the server goes back to the last pause where a player had a choice.
export function HostToolbar({ onUndo }: HostToolbarProps) {
  return (
    <section className="panel cf host-toolbar" aria-label="host">
      <div className="toolbar">
        <button type="button" onClick={onUndo}>
          Undo
        </button>
      </div>
    </section>
  );
}
