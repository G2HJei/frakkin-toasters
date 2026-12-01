export interface HostToolbarProps {
  onUndo(): void;
}

// The host's undo works as a sandbox's: the server goes back to the last pause where a player had a choice.
export function HostToolbar({ onUndo }: HostToolbarProps) {
  return (
    <section className="host-toolbar" aria-label="host">
      <h3 className="settings-head">Host</h3>
      <div className="toolbar">
        <button type="button" onClick={onUndo}>
          Undo
        </button>
      </div>
    </section>
  );
}
