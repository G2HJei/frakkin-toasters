import type { ReactNode } from 'react';
import { Glyph } from '../art/Glyph';

export interface CycleButtonProps {
  label: string;
  value: string | number;
  // what the next click sets
  next: string | number;
  onClick: () => void;
  children: ReactNode;
}

/** One button for a few values in turn, the first again after the last. */
export function CycleButton({ label, value, next, onClick, children }: CycleButtonProps) {
  return (
    <button type="button" className="primary cycle" aria-label={`${label}: ${value}. Click for ${next}`} onClick={onClick}>
      {children}
      <Glyph name="CYCLE" />
    </button>
  );
}
