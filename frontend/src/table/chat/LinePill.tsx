import type { ReactNode } from 'react';

export interface LinePillProps {
  // the choice of one among all the lines
  group: string;
  // the line as he would say it
  text: string;
  picked: boolean;
  disabled?: boolean;
  onPick(): void;
  // the line's words, with a choice of each thing it names in their place
  children: ReactNode;
}

/** A line he picks with a click anywhere on it, but on one of its choices, which changes it. */
export function LinePill({ group, text, picked, disabled = false, onPick, children }: LinePillProps) {
  return (
    <label className={['line-pill', 'cf', picked && 'picked', disabled && 'disabled'].filter(Boolean).join(' ')}>
      <input type="radio" name={group} aria-label={text} checked={picked} disabled={disabled} onChange={onPick} />
      {children}
    </label>
  );
}

/** What a line names, among the line's words. */
export function LineChoice({ label, value, onChange, children }: { label: string; value: string; onChange(value: string): void; children: ReactNode }) {
  return (
    <select className="line-choice" aria-label={label} value={value} onChange={(event) => onChange(event.target.value)}>
      {children}
    </select>
  );
}
