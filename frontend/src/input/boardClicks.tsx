// What a click on the board and the mats does with the moves: it picks its target, and the only move left is sent, once
// the player confirmed it unless he turned that off.
import { create } from 'zustand';
import { SegmentedSetting } from '../table/settings/Setting';
import type { TableContext } from '../table/tableContext';
import type { Move, Target } from './answers';
import { afterPick } from './boardAnswers';
import { placingShape } from './placements';
import { useSelection, type Anchor } from './selection';

/** Whether a click that would answer shows what it does and waits for its confirmation (`ConfirmMove`). */
export type BoardClicks = 'CONFIRM' | 'AT_ONCE';

const CHOICES: BoardClicks[] = ['CONFIRM', 'AT_ONCE'];
const LABELS: Record<BoardClicks, string> = { CONFIRM: 'On', AT_ONCE: 'Off' };
const TITLES: Record<BoardClicks, string> = {
  CONFIRM: 'A click on the board or a mat shows what it does, and waits for you to confirm it',
  AT_ONCE: 'A click on the board or a mat acts at once',
};
const KEY = 'frakkin:board-clicks';

// kept in this browser for every game; storage can be off or full (a private window), and the table then forgets
function readClicks(): BoardClicks {
  try {
    const value = window.localStorage.getItem(KEY);
    return CHOICES.find((choice) => choice === value) ?? 'CONFIRM';
  } catch {
    return 'CONFIRM';
  }
}

interface BoardClicksState {
  clicks: BoardClicks;
  set(clicks: BoardClicks): void;
}

export const useBoardClicks = create<BoardClicksState>((set) => ({
  clicks: readClicks(),
  set: (clicks) => {
    try {
      window.localStorage.setItem(KEY, clicks);
    } catch {
      // forgotten, see above
    }
    set({ clicks });
  },
}));

export function BoardClicksSwitch() {
  const clicks = useBoardClicks((state) => state.clicks);
  return <SegmentedSetting name="Confirm board clicks" options={CHOICES} labels={LABELS} titles={TITLES} value={clicks} onChange={useBoardClicks.getState().set} />;
}

/** Whether the open picker shows beside the last click: cards put back on a deck are placed in the panel alone. */
export function opensBeside({ anchor, picked, picking }: { anchor: Anchor | null; picked: Target[]; picking: Move | null }): boolean {
  return anchor !== null && picked.length > 0 && picking !== null && !placingShape(picking);
}

/** An answer picked beside the board, which goes as a click on its own target does. */
export function answerBeside(move: Move, send: (move: Move) => void) {
  const selection = useSelection.getState();
  const target = selection.picked.at(-1);
  if (target && useBoardClicks.getState().clicks === 'CONFIRM') {
    selection.ask(move, target, selection.anchor);
    return;
  }
  selection.clear();
  send(move);
}

/** A click on a lit target, which no open picker takes. */
export function clickTarget(all: Move[], target: Target, anchor: Anchor | null, table: TableContext, send: (move: Move) => void) {
  const selection = useSelection.getState();
  const { send: only } = afterPick(all, selection.picked, target, table);
  if (only && !only.pick) {
    if (useBoardClicks.getState().clicks === 'CONFIRM') {
      selection.ask(only, target, anchor);
      return;
    }
    selection.clear();
    send(only);
    return;
  }
  selection.pick(target, anchor);
  if (only) {
    selection.startPick(only);
  }
}
