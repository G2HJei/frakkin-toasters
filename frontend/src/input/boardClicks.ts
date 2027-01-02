// What a click on the board and the mats does with the moves: it picks its target, and the only move left waits for the
// player to confirm it (`ConfirmMove`).
import type { TableContext } from '../table/tableContext';
import type { Move, Target } from './answers';
import { afterPick } from './boardAnswers';
import { placingShape } from './placements';
import { useSelection, type Anchor } from './selection';

/** Whether the open picker shows beside the last click: cards put back on a deck are placed in the panel alone. */
export function opensBeside({ anchor, picked, picking }: { anchor: Anchor | null; picked: Target[]; picking: Move | null }): boolean {
  return anchor !== null && picked.length > 0 && picking !== null && !placingShape(picking);
}

/** An answer picked beside the board, which waits as a click on its own target does. */
export function answerBeside(move: Move) {
  const { picked, anchor, ask } = useSelection.getState();
  // answers are listed there only for what was picked
  ask(move, picked.at(-1)!, anchor);
}

/** A click on a lit target, which no open picker takes. */
export function clickTarget(all: Move[], target: Target, anchor: Anchor | null, table: TableContext) {
  const selection = useSelection.getState();
  const { send: only } = afterPick(all, selection.picked, target, table);
  if (only && !only.pick) {
    selection.ask(only, target, anchor);
    return;
  }
  selection.pick(target, anchor);
  if (only) {
    selection.startPick(only);
  }
}
