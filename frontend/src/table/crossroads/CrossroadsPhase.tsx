import { useEffect, useMemo, useRef, type CSSProperties } from 'react';
import type { CrossroadsStep } from '../../wire/types';
import { BOARD_BUTTONS, BOARD_WIDTH } from '../board/layout';
import { reducedMotion } from '../board/motion';
import { useTable } from '../tableContext';
import { CrossroadsBoard, pressStageKey, WHAT } from './CrossroadsBoard';
import { useCrossroads, useCrossroadsShown } from './crossroadsStore';
import { crossroadsView, needsMainBoard } from './crossroadsView';

// as the cards are dealt, after the battle's ships have landed on the main board (they glide for 650 ms)
const AFTER_THE_BATTLE = 1200;

// the room the buttons over the column's corner take (BoardButtons), at the board's scale
const CORNER: CSSProperties = {
  width: `${(100 * BOARD_BUTTONS.width) / BOARD_WIDTH}%`,
  aspectRatio: `${BOARD_BUTTONS.width} / ${BOARD_BUTTONS.height}`,
};

/**
 * The Crossroads phase of the Ionian Nebula, on a board of its own in the main board's place (frontend-table.md, "The
 * Crossroads"): the switch beside the decks button swaps the two from the phase's start to the game's end. It comes by
 * itself as the cards are dealt and as the Trial begins, for every viewer; between those, it stays as he left it. It
 * gives way to the main board for an answer there ("Scanned"'s raiders, "Miraculous Return"'s basestar and viper), and
 * comes back once it is given.
 */
export function CrossroadsPhase() {
  const { game, sandbox, askedPlayer } = useTable();
  const shown = useCrossroadsShown();
  const view = useMemo(() => (game ? crossroadsView(game, sandbox, askedPlayer) : null), [game, sandbox, askedPlayer]);
  useOpenings(view?.step ?? null, needsMainBoard(game?.input));
  useStageKeys(shown);
  // the next table starts afresh
  useEffect(() => () => useCrossroads.getState().reset(), []);
  if (!shown || !view) {
    return null;
  }
  return (
    <section className="crossroads-phase" aria-label="The Crossroads">
      <header className="crossroads-head">
        <span className="cr-corner" style={CORNER} aria-hidden="true" />
        <div>
          <h2>The Crossroads</h2>
          <p>{WHAT[view.step]}</p>
        </div>
      </header>
      <CrossroadsBoard view={view} />
    </section>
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
    // a game joined after the phase shows nothing by itself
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
  // a quick answer may change the step before the deal's switch: that one still comes, until the table goes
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
    if (needsBoard && store.shown) {
      useCrossroads.setState({ shown: false, aside: true });
    } else if (!needsBoard && store.aside) {
      store.show();
    }
  }, [needsBoard]);
}

// the keys 1 to 9 press the stage's buttons while the board shows
function useStageKeys(shown: boolean) {
  useEffect(() => {
    if (!shown) {
      return;
    }
    window.addEventListener('keydown', pressStageKey);
    return () => window.removeEventListener('keydown', pressStageKey);
  }, [shown]);
}
