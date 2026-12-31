import { useEffect, useRef, useState, type FocusEvent, type PointerEvent, type ReactNode } from 'react';
import { closesOnClick, isTap } from '../art/closeOnClick';
import { tellsAverage } from '../labels/statistics';

const AWAY = 14;
const MARGIN = 8;
const WIDTH = 280;
const NUMBER = /(<?\d+(?:[.,]\d+)*%?)/;

interface Tip {
  mark: Element;
  x: number;
  y: number;
}

/**
 * Shows what a mark in it tells (`data-tip`, its first line the heading): on hover, on a tap, and on a button's focus.
 * It goes around a panel, not in one: a filter on the panel would misplace the tip, and the next panel would cover it.
 */
export function Tips({ children }: { children: ReactNode }) {
  const [tip, setTip] = useState<Tip | null>(null);
  const showing = useRef<Element | null>(null);
  const pop = useRef<HTMLDivElement>(null);
  showing.current = tip?.mark ?? null;

  useEffect(() => closesOnClick({ shown: () => pop.current, showing: () => showing.current, close: () => setTip(null) }), []);
  useEffect(() => {
    const hide = () => setTip(null);
    window.addEventListener('scroll', hide, { passive: true });
    return () => window.removeEventListener('scroll', hide);
  }, []);

  const markOf = (event: PointerEvent | FocusEvent) => (event.target as Element).closest('[data-tip]');
  const beside = (mark: Element | null) => {
    const box = mark?.getBoundingClientRect();
    setTip(mark && box ? { mark, x: box.x + box.width / 2, y: box.y } : null);
  };
  const hover = (event: PointerEvent) => {
    const mark = event.pointerType === 'mouse' ? markOf(event) : null;
    if (event.pointerType === 'mouse') {
      setTip(mark && { mark, x: event.clientX, y: event.clientY });
    }
  };
  return (
    <div
      className="stats"
      onPointerMove={hover}
      onPointerLeave={(event) => event.pointerType === 'mouse' && setTip(null)}
      onPointerUp={(event) => isTap(event) && beside(markOf(event))}
      onFocus={(event) => event.target.matches(':focus-visible') && beside(markOf(event))}
      onBlur={() => setTip(null)}
    >
      {children}
      {tip && (
        <div ref={pop} className="stats-tip" role="tooltip" style={place(tip)}>
          {tip.mark
            .getAttribute('data-tip')
            ?.split('\n')
            .map((line) => (
              <div key={line} className={tellsAverage(line) ? 'average' : undefined}>
                {line.split(NUMBER).map((part, index) => (index % 2 === 1 ? <b key={index}>{part}</b> : part))}
              </div>
            ))}
        </div>
      )}
    </div>
  );
}

function place({ x, y }: Tip) {
  const { clientWidth, clientHeight } = document.documentElement;
  const low = y > clientHeight * 0.75;
  const right = x > clientWidth - WIDTH - AWAY - MARGIN;
  return {
    top: low ? undefined : Math.max(MARGIN, y - AWAY),
    bottom: low ? clientHeight - y + AWAY : undefined,
    left: right ? undefined : x + AWAY,
    right: right ? Math.max(MARGIN, clientWidth - x + AWAY) : undefined,
  };
}
