import { useEffect, useMemo, type CSSProperties } from 'react';
import type { CrossroadsStep } from '../../wire/types';
import { BOARD_BUTTONS, BOARD_WIDTH } from '../board/layout';
import { useLastInput } from '../playback';
import { useTable } from '../tableContext';
import { CrossroadsBoard, WHAT } from './CrossroadsBoard';
import { useCrossroads, useCrossroadsShown } from './crossroadsStore';
import { crossroadsView, needsMainBoard } from './crossroadsView';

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
 * comes back once what it did has played.
 */
export function CrossroadsPhase() {
  const { game, sandbox, askedPlayer } = useTable();
  const shown = useCrossroadsShown();
  const view = useMemo(() => (game ? crossroadsView(game, sandbox, askedPlayer) : null), [game, sandbox, askedPlayer]);
  useOpenings(view?.step ?? null, needsMainBoard(useLastInput()));
  // the next table starts afresh
  useEffect(() => () => useCrossroads.getState().reset(), []);
  if (!shown || !view) {
    return null;
  }
  return (
    <section className="crossroads-phase" aria-label="The Crossroads">
      <header className="crossroads-head" data-motion-in="crossroads-head">
        <span className="cr-corner" style={CORNER} aria-hidden="true" />
        <div>
          <h2>The Crossroads</h2>
          <p data-motion={`what:${view.step}`}>{WHAT[view.step]}</p>
        </div>
      </header>
      <CrossroadsBoard view={view} />
    </section>
  );
}

function useOpenings(step: CrossroadsStep | null, needsBoard: boolean) {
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
        useCrossroads.getState().show();
        return;
      }
    }
    if (!store.tried && (step === 'TRIAL' || step === 'OVER')) {
      useCrossroads.setState({ tried: true });
      useCrossroads.getState().show();
    }
  }, [step]);
  useEffect(() => {
    const store = useCrossroads.getState();
    if (needsBoard && store.shown) {
      useCrossroads.setState({ shown: false, aside: true });
    } else if (!needsBoard && store.aside) {
      store.show();
    }
  }, [needsBoard]);
}
