import type { ButtonHTMLAttributes, ReactNode } from 'react';
import { useTip } from './Tip';

export interface TipButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  // what it does, which its tip says (useTip)
  name: string;
  hotkey?: string;
  note?: ReactNode;
}

export function TipButton({ name, hotkey, note, children, ...button }: TipButtonProps) {
  const { anchor, tip } = useTip<HTMLButtonElement>(
    <>
      <span className="tip-name">{name}</span>
      {note && <span className="tip-note">{note}</span>}
      {hotkey && (
        <span className="tip-key">
          hotkey: <kbd>{hotkey}</kbd>
        </span>
      )}
    </>,
  );
  return (
    <>
      <button type="button" aria-keyshortcuts={hotkey} {...button} {...anchor}>
        {children}
      </button>
      {tip}
    </>
  );
}
