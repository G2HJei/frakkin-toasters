// How long the table shows a line before the next one: enough to read it, and until what it moves and changes has
// played (TablePlayback knows how long that takes).
import { partsText } from '../labels/describe';
import { NO_CHANGES, type Changes } from './changes';
import type { Beat } from './playback';

// to read a line: its letters, on top of the time to see that it came
const LINE = 700;
const LETTER = 12;
const LONGEST_LINE = 1600;
// a number that floats up or a location's pulse (styles.css: float-up, damaged-pulse, critical-on)
const EFFECT = 1400;
// to see a piece or a card in its place
const PAUSE = 200;
// to read a die, a card the turn begins to resolve or a skill check's cards
const READ = 1000;

const READ_CARDS = /^(Crisis|SuperCrisis|Destination|Mission)Card\//;

/**
 * @param moved how long until the beat's pieces and cards have arrived
 * @return 0 for a beat that tells and moves nothing
 */
export function lengthOf(beat: Beat, moved = 0, changes: Changes = NO_CHANGES): number {
  if (!beat.line && beat.besides.length === 0 && beat.cards.length === 0) {
    return moved > 0 ? moved + PAUSE : 0;
  }
  const letters = beat.line ? partsText(beat.line.words).length : 0;
  const effects = changes.resources.length > 0 || changes.distance !== 0 || changes.nukes !== 0 || changes.damaged.length > 0 || changes.critical;
  const plays = moved + (effects ? EFFECT : 0);
  return Math.max(Math.min(LINE + letters * LETTER, LONGEST_LINE), plays > 0 ? plays + PAUSE : 0) + (reads(beat, changes) ? READ : 0);
}

function reads(beat: Beat, changes: Changes): boolean {
  const resolved = beat.cards.some(({ face, to }) => (to.at === 'crisis' || to.at === 'distance') && READ_CARDS.test(face?.key ?? ''));
  return changes.rolled || resolved || beat.line?.piles !== undefined;
}
