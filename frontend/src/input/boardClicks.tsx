// What a click on the board and the mats does with the moves: it picks its target, and the only move left is sent, once
// the player confirmed it unless he turned that off.
import { create } from 'zustand';
import { SegmentedSetting } from '../table/settings/Setting';
import type { Move, Target } from './answers';
import { afterPick, goesOnOnBoard } from './boardAnswers';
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

/** A click on a lit target, which no open picker of ships takes. */
export function clickTarget(all: Move[], target: Target, anchor: Anchor | null, send: (move: Move) => void) {
  const selection = useSelection.getState();
  const { send: only } = afterPick(all, selection.picked, target);
  if (only && !only.pick) {
    if (useBoardClicks.getState().clicks === 'CONFIRM') {
      selection.ask(only, target, anchor);
      return;
    }
    selection.clear();
    send(only);
    return;
  }
  selection.pick(target, goesOnOnBoard(all, selection.picked, target) ? null : anchor);
  if (only) {
    selection.startPick(only);
  }
}
