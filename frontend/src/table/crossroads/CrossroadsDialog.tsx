import { useEffect, useMemo, useRef } from 'react';
import type { CrossroadsStep } from '../../wire/types';
import { reducedMotion } from '../board/motion';
import { TableDialog } from '../TableDialog';
import { useTable } from '../tableContext';
import { CrossroadsBoard, pressStageKey, WHAT } from './CrossroadsBoard';
import { hideCrossroads, useCrossroads } from './crossroadsStore';
import { crossroadsView, needsMainBoard } from './crossroadsView';

// as the cards are dealt, after the battle's ships have landed on the main board (they glide for 650 ms)
const AFTER_THE_BATTLE = 1200;

/**
 * The Crossroads phase of the Ionian Nebula, on a board of its own over the table (frontend-table.md, "The Crossroads").
 * It opens by itself as the cards are dealt and as the Trial begins, for every viewer; between those, it stays as he left
 * it. It steps aside for an answer on the main board ("Scanned"'s raiders, "Miraculous Return"'s basestar and viper),
 * and comes back once it is given. The board's "Crossroads" button opens it from the phase's start to the game's end.
 */
export function CrossroadsDialog() {
  const { game, sandbox, askedPlayer } = useTable();
  const open = useCrossroads((state) => state.open);
  const view = useMemo(() => (game ? crossroadsView(game, sandbox, askedPlayer) : null), [game, sandbox, askedPlayer]);
  useOpenings(view?.step ?? null, needsMainBoard(game?.input));
  // the next table starts afresh
  useEffect(() => () => useCrossroads.getState().reset(), []);

  return (
    <TableDialog
      open={open && view !== null}
      label="The Crossroads"
      title="The Crossroads"
      note={view && WHAT[view.step]}
      className="crossroads-dialog"
      onClose={hideCrossroads}
      onKeyDown={pressStageKey}
    >
      {view && <CrossroadsBoard view={view} />}
    </TableDialog>
  );
}

function useOpenings(step: CrossroadsStep | null, needsBoard: boolean) {
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);
  useEffect(() => {
    const store = useCrossroads.getState();
    const before = store.seen;
    useCrossroads.setState({ seen: step });
    if (step === null || step === 'BATTLE') {
      return;
    }
    // a game joined after the phase opens nothing by itself
    if (before === undefined && step === 'OVER') {
      useCrossroads.setState({ dealt: true, tried: true });
      return;
    }
    if (!store.dealt) {
      useCrossroads.setState({ dealt: true });
      if (step === 'PICKS' || step === 'REVEALS') {
        // a phase that began at this game waits for the battle's ships; a table opened during it shows it at once
        if (before === null && !reducedMotion()) {
          timer.current = setTimeout(() => useCrossroads.getState().show(), AFTER_THE_BATTLE);
        } else {
          useCrossroads.getState().show();
        }
        return;
      }
    }
    if (!store.tried && (step === 'TRIAL' || step === 'OVER')) {
      useCrossroads.setState({ tried: true });
      useCrossroads.getState().show();
    }
  }, [step]);
  // a quick answer may change the step before the deal's opening: that one still comes, until the table goes
  useEffect(
    () => () => {
      if (timer.current) {
        clearTimeout(timer.current);
      }
    },
    [],
  );

  useEffect(() => {
    const store = useCrossroads.getState();
    if (needsBoard && store.open) {
      useCrossroads.setState({ open: false, aside: true });
    } else if (!needsBoard && store.aside) {
      store.show();
    }
  }, [needsBoard]);
}
