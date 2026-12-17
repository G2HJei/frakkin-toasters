/** The red line above the first thing that is new to the viewer, in the log and in the chat: a click marks all as seen. */
export function NewMark({ onSeen }: { onSeen?(): void }) {
  return (
    <li className="last-seen" aria-label="new">
      <button type="button" className="link" title="Mark all as seen" onClick={() => onSeen?.()}>
        new
      </button>
    </li>
  );
}
