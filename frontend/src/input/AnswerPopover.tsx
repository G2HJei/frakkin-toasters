// What a click on the board or a mat leaves to answer, beside it: which of several answers is meant, or the picker of
// what the answer takes besides. Nothing where the board asks the next part itself, with what it lights.
import { useEffect, useRef, type ReactNode } from 'react';
import { closeLayers } from '../art/closeOnClick';
import { usePlaceNear } from '../art/nearPointer';
import { shipArt } from '../art/images';
import { Table, useTable, type TableContext } from '../table/tableContext';
import { BoardPicks, Groups, openPick, PickWidget } from './AnswerPanel';
import { ArtSlot } from './ArtSlot';
import { Destination } from './Destination';
import { PassHold } from './PickerParts';
import { isNoOp } from './answerArt';
import { narrow, tableMoves, type Answer, type Move } from './answers';
import { boardPartGroup, fillsAnswer } from './parts';
import { boardAsks, litHint, useAnswering } from './boardAnswers';
import { answerBeside } from './boardClicks';
import { placingShape } from './placements';
import { ResetPicks, useEscapeResets } from './ResetPicks';
import { useSelection, type Anchor } from './selection';
import { inBoardOrder, shipsApart, shipsOf, withoutAlike } from './shipsApart';

export function AnswerPopover({ onMove }: { onMove(move: Move, event: Answer | null): void }) {
  const table = useTable();
  const picked = useSelection((state) => state.picked);
  const anchor = useSelection((state) => state.anchor);
  const picking = useSelection((state) => state.picking);
  const filled = useSelection((state) => state.filled);
  const stack = useSelection((state) => state.stack);
  const asking = useSelection((state) => state.asking);
  const { offer } = useAnswering();
  const ref = useRef<HTMLDivElement>(null);
  const all = tableMoves(table.game);
  const fits = narrow(all, picked);

  const send = (move: Move, event: Answer | null = move.event) => {
    useSelection.getState().clear();
    onMove(move, event);
  };
  const back = () => {
    useSelection.getState().back();
    // the click that opened the picker, as it was the only answer left
    if (picking && fits.length === 1) {
      useSelection.getState().back();
    }
  };

  // what the popover holds, with the moves it names
  const beside = (): { label: string; count: string | null; moves: Move[]; content: ReactNode } | null => {
    if (!anchor || (picked.length === 0 && filled.length === 0)) {
      return null;
    }
    const { shape, sole } = openPick(table, picked, picking);
    if (shape) {
      // the cards of a hand lie apart from the board, so an answer clicked there shows them again
      const bare = !!offer.elements && (sole || shape.pick?.kind === 'ShipPick');
      return placingShape(shape)
        ? null
        : { label: 'what it takes', count: null, moves: [shape], content: <PickWidget move={shape} again={bare ? 'BARE' : 'WHOLE'} onSend={(event) => send(shape, event)} /> };
    }
    const group = boardPartGroup(all, picked);
    if (group && !fillsAnswer(group, picked)) {
      return null;
    }
    const left = group ? group.moves : inBoardOrder(withoutAlike(fits, table), table);
    // a pass is the panel's
    const plays = left.filter((move) => !isNoOp(move));
    if (!group && (left.length < 2 || boardAsks(plays, offer, table))) {
      return null;
    }
    const open = (kind: string) => useSelection.getState().pick({ type: 'kind', kind }, anchor);
    return {
      label: 'answers here',
      count: group ? null : `${left.length} answers`,
      moves: left,
      content: <Groups moves={left} onMove={send} onRow={(move) => answerBeside(move, send)} onOpen={open} />,
    };
  };
  const shown = asking || stack ? null : beside();
  useEscapeResets(!asking && (picked.length > 0 || picking !== null || stack !== null));
  const at = stack ? stack.anchor : shown ? anchor : null;
  usePlaceNear(ref, at);
  // what the same tap opened (the target's hint) would lie over it
  useEffect(() => {
    if (at) {
      closeLayers();
    }
  }, [at]);
  if (stack) {
    return (
      <div ref={ref} className="answer-pop" role="dialog" aria-label="ships of the stack">
        <StackShips ids={stack.ids} anchor={stack.anchor} table={table} />
      </div>
    );
  }
  if (!shown) {
    return !asking && anchor && picked.length > 0 ? <ResetPicks anchor={anchor} /> : null;
  }
  return (
    <>
      <div ref={ref} className="answer-pop" role="dialog" aria-label={shown.label}>
        <div className="selection-bar">
          {shown.count && <span className="muted">{shown.count}</span>}
          <button type="button" className="link" onClick={back}>
            Back
          </button>
          <button type="button" className="link" onClick={() => useSelection.getState().clear()}>
            Clear
          </button>
        </div>
        <Table.Provider value={shipsApart(table, shipsOf(shown.moves))}>
          <BoardPicks.Provider value={true}>
            <PassHold>{shown.content}</PassHold>
          </BoardPicks.Provider>
        </Table.Provider>
      </div>
      <Destination target={picked.at(-1) ?? null} moves={shown.moves} beside={ref} />
    </>
  );
}

// Only the lit ships of the stack clicked, whose ships differ (a stack of interchangeable ones picks its first on a
// click), civilian ships by their numbers in it. A click on a picked one takes it back.
function StackShips({ ids, anchor, table }: { ids: number[]; anchor: Anchor; table: TableContext }) {
  const { offer, onTarget, onUnpick } = useAnswering();
  const named = shipsApart(table, ids);
  const ordered = [...ids].sort((a, b) => (table.civilianNumber(a) ?? 0) - (table.civilianNumber(b) ?? 0) || a - b);
  return (
    <>
      <div className="selection-bar">
        <span className="muted">Which ship?</span>
        <button type="button" className="link" onClick={() => useSelection.getState().back()}>
          Back
        </button>
      </div>
      <div className="chips">
        {ordered.map((id) => {
          const name = named.shipName?.(id) ?? 'a ship';
          const art = shipArt(table.ship(id)?.type ?? '');
          const taken = offer.unpicks?.has(`ship:${id}`) ?? false;
          return (
            <button
              key={id}
              type="button"
              className={`chip answer-row${taken ? ' picked' : ''}`}
              aria-label={name}
              aria-pressed={taken}
              title={taken ? 'Deselect' : litHint(offer, `ship:${id}`, named)}
              onClick={() => (taken ? onUnpick?.({ type: 'ship', id }) : onTarget({ type: 'ship', id }, anchor))}
            >
              <ArtSlot refs={art ? [art] : []} />
              <span>{name}</span>
            </button>
          );
        })}
      </div>
    </>
  );
}
