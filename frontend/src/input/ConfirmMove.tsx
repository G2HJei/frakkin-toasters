// A click on the board or a mat that would send waits here (`useSelection`'s `asking`): the table shows what it does,
// with the button that does it beside what was clicked. What the table can't show is told in words. An answer that is
// only looked at shows the same (`PreviewMove`).
import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { closeLayers } from '../art/closeOnClick';
import { useLayout } from '../table/layout';
import { signed } from '../table/changes';
import { useTable } from '../table/tableContext';
import { canonical, type Answer, type Move } from './answers';
import { boardBox, clickedBox, drawingsOf, lineBetween, middleOf, moved, scrollMatsTo, useMeasured, type Box, type Drawing } from './boardDrawing';
import { Destination } from './Destination';
import { confirmLabel, moveSentence } from './moveLabels';
import { outcomeOf } from './outcome';
import { useSelection, type Anchor, type Asking } from './selection';
import { shipsApart, shipsOf } from './shipsApart';

export function ConfirmMove({ onMove }: { onMove(move: Move, event: Answer | null): void }) {
  const asking = useSelection((state) => state.asking);
  return asking && <AskedMove key={asking.id} asking={asking} onMove={onMove} />;
}

/**
 * What the answer under the pointer or the focus does, in the panel or a popover, and the one an open picker holds or is
 * about, which its button sends. Without a pointer a row isn't looked at before it is tapped: a phone shows the picker's.
 */
export function PreviewMove() {
  const phone = useLayout() === 'mobile';
  const asking = useSelection((state) => state.asking);
  const hovered = useSelection((state) => state.hovered);
  const chosen = useSelection((state) => state.chosen);
  const picking = useSelection((state) => state.picking);
  const move = (phone ? null : hovered) ?? chosen ?? picking;
  return asking || !move ? null : <Previewed key={canonical([move.option, move.event])} move={move} />;
}

function Previewed({ move }: { move: Move }) {
  const { drawings } = useDrawings(move, null);
  return <Drawings drawings={drawings} />;
}

const cancel = () => useSelection.getState().cancel();

/** The effects of a move as the screen shows them, drawn anew when the board moves under them. */
function useDrawings(move: Move, anchor: Anchor | null) {
  const table = useTable();
  const outcome = outcomeOf(move, table);
  const [board] = useState(boardBox);
  const measure = () => {
    const click = anchor && moved(anchor, board, boardBox());
    return { click, ...(outcome ? drawingsOf(outcome, table.objective ?? null, click) : { drawings: [], whole: false }) };
  };
  const [drawn, setDrawn] = useState(measure);
  useMeasured(() => setDrawn(measure()));
  // the scroll measures it again
  const [about] = useState(outcome);
  useEffect(() => {
    if (about) {
      scrollMatsTo(about);
    }
  }, [about]);
  return { ...drawn, act: outcome?.effects[0].act ?? null };
}

function AskedMove({ asking: { move, target, anchor }, onMove }: { asking: Asking; onMove(move: Move, event: Answer | null): void }) {
  const table = useTable();
  const ref = useRef<HTMLDivElement>(null);
  const { drawings, whole, click: at, act } = useDrawings(move, anchor);

  // what the same tap opened (the target's hint, a pile's cargo), which would lie over the board and take the next tap
  useEffect(() => closeLayers(), []);

  useLayoutEffect(() => {
    if (ref.current) {
      placeBeside(ref.current, clickedBox(target, at, drawings), drawings.some(({ from, to }) => from && middleOf(from).y > middleOf(to).y));
    }
  }, [drawings, at, target]);

  useEffect(() => {
    // before the click reaches a target, which then asks about its own move; a double click's second click is no answer
    const click = (event: MouseEvent) => {
      if (event.detail <= 1 && !(event.target instanceof Element && event.target.closest('.confirm-move, .destination'))) {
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
  const told = !whole;
  const send = () => {
    useSelection.getState().clear();
    onMove(move, move.event);
  };
  return (
    <>
      <Drawings drawings={drawings} />
      <div ref={ref} className={`answer-pop confirm-move${told ? '' : ' bare'}`} role="dialog" aria-label={sentence}>
        {told && <p>{sentence}</p>}
        <div className="actions">
          {/* focused for Enter: a click on the board leaves the focus nowhere */}
          <button type="button" className="primary" autoFocus onClick={send}>
            {confirmLabel(move, act)}
          </button>
          <button type="button" className="link" aria-label="Cancel" title="Cancel" onClick={cancel}>
            {told ? 'Cancel' : '✕'}
          </button>
        </div>
      </div>
      <Destination target={target} moves={[move]} beside={ref} />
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

function Drawings({ drawings }: { drawings: Drawing[] }) {
  return drawings.map((drawing, index) => <EffectDrawing key={index} drawing={drawing} />);
}

function EffectDrawing({ drawing: { effect, from, to, ghost } }: { drawing: Drawing }) {
  const attack = effect.act === 'attack';
  const middle = middleOf(to);
  const reticle = Math.max(to.width, to.height) / 2 + RETICLE_OUT;
  const line = from && lineBetween(from, attack ? { x: middle.x - reticle, y: middle.y - reticle, width: 2 * reticle, height: 2 * reticle } : to, LINE_GAP);
  const turn = line ? (Math.atan2(line.end.y - line.start.y, line.end.x - line.start.x) * 180) / Math.PI : 0;
  return (
    <svg className={`move-effect ${effect.act}`} data-effect={effect.act} aria-hidden="true">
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
      {!attack && !ghost && <rect className="spot" {...to} />}
      {ghost && <image className={effect.from?.type === 'character' ? 'ghost standee' : 'ghost'} href={ghost} {...to} preserveAspectRatio="xMidYMid meet" />}
      {effect.act === 'change' ? (
        <text className="amount" x={middle.x} y={to.y} textAnchor="middle">{signed(effect.amount ?? 0)}</text>
      ) : (
        (effect.amount ?? 1) > 1 && <text className="amount" x={to.x + to.width} y={to.y} textAnchor="middle">×{effect.amount}</text>
      )}
    </svg>
  );
}
