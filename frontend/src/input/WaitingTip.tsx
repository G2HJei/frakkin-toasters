import { useEffect, useState } from 'react';
import { TIPS } from '../labels/tips';

// long enough to read a tip twice
export const TIP_SHOWN_FOR = 20_000;

// the tips in an order of their own for this page, so a wait doesn't show the one the last wait did
let order: number[] = [];
let shown = 0;

export function nextTip(): string {
  if (order.length === 0) {
    order = TIPS.map((_, index) => index);
    for (let index = order.length - 1; index > 0; index--) {
      const other = Math.floor(Math.random() * (index + 1));
      [order[index], order[other]] = [order[other], order[index]];
    }
  }
  return TIPS[order[shown++ % order.length]];
}

/**
 * A tip at the foot of the input panel while the game waits for someone else: the next one each wait, and every 20
 * seconds of it.
 */
export function WaitingTip() {
  const [tip, setTip] = useState(nextTip);
  useEffect(() => {
    const timer = window.setInterval(() => setTip(nextTip()), TIP_SHOWN_FOR);
    return () => window.clearInterval(timer);
  }, []);
  return (
    <p className="waiting-tip">
      <span className="waiting-tip-label">Tip</span>
      {tip}
    </p>
  );
}
