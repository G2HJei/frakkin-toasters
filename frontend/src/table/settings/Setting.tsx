import { useId, type ReactNode } from 'react';

export interface SettingProps {
  name: string;
  // what the chosen option does: its title shows only under a mouse
  note?: ReactNode;
  // the control, which the note describes by its id
  children?(noteId: string): ReactNode;
}

/** One of the settings' "Display": its name, its control, and a line about what is chosen. */
export function Setting({ name, note, children }: SettingProps) {
  const noteId = useId();
  return (
    <div className="setting">
      <h4 className="setting-name">{name}</h4>
      {children?.(noteId)}
      {note && (
        <p id={noteId} className="setting-note">
          {note}
        </p>
      )}
    </div>
  );
}

export interface SegmentedProps<T extends string> {
  // its accessible name, which it doesn't show
  name: string;
  options: T[];
  labels: Record<T, string>;
  titles?: Record<T, string>;
  noteId?: string;
  value: T;
  onChange(value: T): void;
}

/** Options side by side as one control, the chosen one lit. */
export function Segmented<T extends string>({ name, options, labels, titles, noteId, value, onChange }: SegmentedProps<T>) {
  const group = useId();
  return (
    <div className="pass-modes" role="radiogroup" aria-label={name} aria-describedby={noteId}>
      {options.map((option) => (
        <label key={option} className={option === value ? 'on' : undefined} title={titles?.[option]}>
          <input type="radio" name={group} value={option} checked={option === value} onChange={() => onChange(option)} />
          {labels[option]}
        </label>
      ))}
    </div>
  );
}

export interface SegmentedSettingProps<T extends string> extends Omit<SegmentedProps<T>, 'noteId'> {
  titles: Record<T, string>;
}

/** A setting with a segmented control. */
export function SegmentedSetting<T extends string>(props: SegmentedSettingProps<T>) {
  return (
    <Setting name={props.name} note={props.titles[props.value]}>
      {(noteId) => <Segmented {...props} noteId={noteId} />}
    </Setting>
  );
}
