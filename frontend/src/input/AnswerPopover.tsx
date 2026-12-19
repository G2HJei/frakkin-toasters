import { useRef } from 'react';
import { usePlaceNear } from '../art/nearPointer';
import { shipArt } from '../art/images';
import { Table, useTable, type TableContext } from '../table/tableContext';
import { BoardPicks, Groups } from './AnswerPanel';
import { ArtSlot } from './ArtSlot';
import { PassHold } from './PickerParts';
import { isNoOp } from './answerArt';
import { moves, narrow, targetKey, targetsOf, type Answer, type Move } from './answers';
import { shipPartGroup } from './parts';
import { hintOf, useAnswering } from './boardAnswers';
import { useSelection, type Anchor } from './selection';
import { inBoardOrder, shipsApart, shipsOf, withoutAlike } from './shipsApart';

export function AnswerPopover({ onMove }: { onMove(move: Move, event: Answer | null): void }) {
  const table = useTable();
  const picked = useSelection((state) => state.picked);
  const anchor = useSelection((state) => state.anchor);
  const picking = useSelection((state) => state.picking);
  const stack = useSelection((state) => state.stack);
  const { offer } = useAnswering();
  const all = moves(table.game?.input);
  const left = inBoardOrder(withoutAlike(narrow(all, picked), table), table);
  // every answer left but a pass lit on the board, where a click picks it: the panel holds the pass
  const onBoard = left.filter((move) => !isNoOp(move)).every((move) => targetsOf(move).some((target) => offer.targets.has(targetKey(target))));
  // ships picked as the elements of a picker's part show pressed in the panel, and the board takes the next one
  const shown =
    stack === null && picked.length > 0 && anchor !== null && picking === null && left.length > 1 && !onBoard && shipPartGroup(all, picked) === null;
  const ref = useRef<HTMLDivElement>(null);
  usePlaceNear(ref, stack ? stack.anchor : shown ? anchor : null);
  if (stack) {
    return (
      <div ref={ref} className="answer-pop" role="dialog" aria-label="ships of the stack">
        <StackShips ids={stack.ids} anchor={stack.anchor} table={table} />
      </div>
    );
  }
  if (!shown) {
    return null;
  }
  const send = (move: Move) => {
    useSelection.getState().clear();
    onMove(move, move.event);
  };
  return (
    <div ref={ref} className="answer-pop" role="dialog" aria-label="answers here">
      <div className="selection-bar">
        <span className="muted">{left.length} answers</span>
        <button type="button" className="link" onClick={() => useSelection.getState().back()}>
          Back
        </button>
        <button type="button" className="link" onClick={() => useSelection.getState().clear()}>
          Clear
        </button>
      </div>
      {/* a group opens here, next to the click */}
      <Table.Provider value={shipsApart(table, shipsOf(left))}>
        <BoardPicks.Provider value={true}>
          <PassHold>
            <Groups moves={left} onMove={send} onOpen={(kind) => useSelection.getState().pick({ type: 'kind', kind }, anchor)} />
          </PassHold>
        </BoardPicks.Provider>
      </Table.Provider>
    </div>
  );
}

// Only the lit ships of the stack clicked, whose ships differ (a stack of interchangeable ones picks its first on a click),
// civilian ships by their numbers in it, each picked as a click on it would, and its picked ones pressed, a click taking
// it back.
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
              title={taken ? 'Deselect' : (offer.hint ?? hintOf(offer.targets.get(`ship:${id}`) ?? [], named))}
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
