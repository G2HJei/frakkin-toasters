// A click on the board or a mat that would send waits here (`useSelection`'s `asking`): the board shows what it does,
// with the button that does it beside what was clicked. What the board can't show is told in words.
import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { closeLayers } from '../art/closeOnClick';
import { useTable } from '../table/tableContext';
import type { Answer, Move } from './answers';
import { boardBox, clickedBox, drawingOf, lineBetween, middleOf, moved, type Box, type Drawing } from './boardDrawing';
import { confirmLabel, moveSentence } from './moveLabels';
import { outcomeOf } from './outcome';
import { useSelection, type Asking } from './selection';
import { shipsApart, shipsOf } from './shipsApart';

export function ConfirmMove({ onMove }: { onMove(move: Move, event: Answer | null): void }) {
  const asking = useSelection((state) => state.asking);
  return asking && <AskedMove key={asking.id} asking={asking} onMove={onMove} />;
}

const cancel = () => useSelection.getState().cancel();

function AskedMove({ asking: { move, target, anchor }, onMove }: { asking: Asking; onMove(move: Move, event: Answer | null): void }) {
  const table = useTable();
  const ref = useRef<HTMLDivElement>(null);
  const outcome = outcomeOf(move, table);
  const [board] = useState(boardBox);
  const measure = () => {
    const click = anchor && moved(anchor, board, boardBox());
    const drawing = outcome && drawingOf(outcome, table.objective ?? null, click);
    return { drawing, beside: clickedBox(target, click, drawing) };
  };
  const [{ drawing, beside }, setMeasured] = useState(measure);
  const measured = useRef(measure);
  measured.current = measure;
  useEffect(() => {
    const again = () => setMeasured(measured.current());
    window.addEventListener('resize', again);
    // a scroll doesn't bubble: the board's own, on a phone that lies on its side
    window.addEventListener('scroll', again, true);
    return () => {
      window.removeEventListener('resize', again);
      window.removeEventListener('scroll', again, true);
    };
  }, []);

  // what the same tap opened (the target's hint, a pile's cargo), which would lie over the board and take the next tap
  useEffect(() => closeLayers(), []);

  useLayoutEffect(() => {
    if (ref.current) {
      placeBeside(ref.current, beside, !!drawing?.from && middleOf(drawing.from).y > middleOf(drawing.to).y);
    }
  }, [drawing, beside]);

  useEffect(() => {
    // before the click reaches a target, which then asks about its own move; a double click's second click is no answer
    const click = (event: MouseEvent) => {
      if (event.detail <= 1 && !(event.target instanceof Node && ref.current?.contains(event.target))) {
        cancel();
      }
    };
    const key = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !event.defaultPrevented) {
        cancel();
      }
    };
    document.addEventListener('click', click, true);
    window.addEventListener('keydown', key);
    return () => {
      document.removeEventListener('click', click, true);
      window.removeEventListener('keydown', key);
    };
  }, []);

  const sentence = moveSentence(move, shipsApart(table, shipsOf([move])));
  const told = !drawing || !drawing.outcome.whole;
  const send = () => {
    useSelection.getState().clear();
    onMove(move, move.event);
  };
  return (
    <>
      {drawing && <OutcomeDrawing drawing={drawing} />}
      <div ref={ref} className={`answer-pop confirm-move${told ? '' : ' bare'}`} role="dialog" aria-label={sentence}>
        {told && <p>{sentence}</p>}
        <div className="actions">
          {/* focused for Enter: a click on the board leaves the focus nowhere */}
          <button type="button" className="primary" autoFocus onClick={send}>
            {confirmLabel(move, outcome?.act ?? null)}
          </button>
          <button type="button" className="link" aria-label="Cancel" title="Cancel" onClick={cancel}>
            {told ? 'Cancel' : '✕'}
          </button>
        </div>
      </div>
    </>
  );
}

const GAP = 14;
const MARGIN = 8;

// never over what was clicked, where a second click would answer, and off the line that comes to it from below
function placeBeside(element: HTMLElement, box: Box | null, fromBelow: boolean) {
  const { width, height } = element.getBoundingClientRect();
  const at = box ?? { x: window.innerWidth / 2, y: window.innerHeight / 2, width: 0, height: 0 };
  const below = at.y + at.height + GAP;
  const above = at.y - GAP - height;
  const [fitsBelow, fitsAbove] = [below + height <= window.innerHeight - MARGIN, above >= MARGIN];
  const top = fitsAbove && (fromBelow || !fitsBelow) ? above : below;
  const clamp = (value: number, size: number, room: number) => Math.max(MARGIN, Math.min(value, room - MARGIN - size));
  element.style.left = `${clamp(middleOf(at).x - width / 2, width, window.innerWidth)}px`;
  element.style.top = `${clamp(top, height, window.innerHeight)}px`;
}

const LINE_GAP = 6;
const HEAD = 9;
const RETICLE_OUT = 6;

function OutcomeDrawing({ drawing: { outcome, from, to, ghost } }: { drawing: Drawing }) {
  const attack = outcome.act === 'attack';
  const middle = middleOf(to);
  const reticle = Math.max(to.width, to.height) / 2 + RETICLE_OUT;
  const line = from && lineBetween(from, attack ? { x: middle.x - reticle, y: middle.y - reticle, width: 2 * reticle, height: 2 * reticle } : to, LINE_GAP);
  const turn = line ? (Math.atan2(line.end.y - line.start.y, line.end.x - line.start.x) * 180) / Math.PI : 0;
  return (
    <svg className={`outcome ${outcome.act}`} aria-hidden="true">
      {line && (
        <g className="way">
          <line x1={line.start.x} y1={line.start.y} x2={line.end.x} y2={line.end.y} />
          <polygon points={`${HEAD},0 ${-HEAD / 2},${HEAD * 0.7} ${-HEAD / 2},${-HEAD * 0.7}`} transform={`translate(${line.end.x} ${line.end.y}) rotate(${turn})`} />
        </g>
      )}
      {attack && (
        <g className="reticle" transform={`translate(${middle.x} ${middle.y})`}>
          <circle r={reticle} />
          {[0, 90, 180, 270].map((angle) => (
            <line key={angle} x1={reticle - RETICLE_OUT} x2={reticle + RETICLE_OUT} transform={`rotate(${angle})`} />
          ))}
        </g>
      )}
      {ghost && <image className={outcome.from?.type === 'character' ? 'ghost standee' : 'ghost'} href={ghost} {...to} preserveAspectRatio="xMidYMid meet" />}
    </svg>
  );
}
