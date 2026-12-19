import { factKind } from '../labels/facts';
import { useGameStore } from '../live/gameStore';
import { useTable } from '../table/tableContext';
import type { LogEntry } from '../wire/types';
import { CARDS_INTO_CHECK, modeOf, useAutoPass } from './autoPass';
import { useOwnPlayers } from './AutoPassDialog';

const CHECK_STARTED = 'SkillCheckFact.SkillCheckStarted';
const CARDS_INTO = 'PlayCardsIntoSkillCheckEvent';

/**
 * The players who put their cards into the skill check under way, or were passed: since the log's latest start of a
 * check.
 */
export function answeredIntoCheck(log: LogEntry[]): Set<number> {
  const answered = new Set<number>();
  for (let at = log.length - 1; at >= 0; at--) {
    const entry = log[at];
    if (entry.kind !== 'ScopeLog') {
      continue;
    }
    if (entry.event === CARDS_INTO) {
      answered.add(entry.actor);
    }
    if ((entry.facts ?? []).some((fact) => factKind(fact) === CHECK_STARTED)) {
      break;
    }
  }
  return answered;
}

/**
 * "Don't play cards into this skill check": from the start of a check until the viewer's players put their cards in,
 * while the others are asked (InputPanel leaves it out while he is), as long as the live game is still at the check the
 * table shows. A button with its checkbox inside, which the whole
 * label checks. Checked, the toggle of the cards into a check passes once (autoPass.ts), and the engine drops it unused
 * at the end of the check.
 */
export function SkipCheckCards() {
  const table = useTable();
  const log = useGameStore((state) => state.log);
  const live = useGameStore((state) => state.game) ?? table.game;
  const modes = useAutoPass((state) => state.modes);
  const own = useOwnPlayers();
  const asked = live?.input?.kind === 'Decide' || live?.input?.kind === 'Choose';
  if (!table.game?.skillCheck || table.game.outcome || live?.skillCheck?.type !== table.game.skillCheck.type || (asked && live !== table.game)) {
    return null;
  }
  const answered = answeredIntoCheck(log);
  if (!own.some((player) => !answered.has(player.number))) {
    return null;
  }
  const checked = modeOf(modes, CARDS_INTO_CHECK) === 'PASS_ONCE';
  return (
    <label className="skip-check-cards cf">
      <input
        type="checkbox"
        checked={checked}
        onChange={(event) => useAutoPass.getState().set(CARDS_INTO_CHECK, event.target.checked ? 'PASS_ONCE' : 'ASK')}
      />
      <span>
        Don't play cards <strong>into</strong> this skill check
      </span>
    </label>
  );
}
