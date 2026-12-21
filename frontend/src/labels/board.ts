// The names of the board's sections, which the board labels.

export const BOARD_LABELS = {
  pursuit: 'Pursuit track',
  cylonLocations: 'Cylon locations',
  cylonReserves: 'Cylon reserves',
  demetrius: 'Demetrius',
  rebelBasestar: 'Rebel Basestar',
  colonialOne: 'Colonial One',
  newCaprica: 'New Caprica',
  pegasus: 'Pegasus',
  damagedVipers: 'Damaged vipers',
  shipReserves: 'Ship reserves',
  jump: 'Jump preparation',
} as const;

export type BoardLabel = keyof typeof BOARD_LABELS;

// the warning plate on Galactica's hull while it is critically damaged, and what its popover explains
export const CRITICAL_DAMAGE_LABEL = 'Critical damage';

export const CRITICAL_DAMAGE_EXPLAINED = 'Galactica is destroyed when 6 of its locations are damaged, and the Cylons win.';

// the shield around a resource whose next loss this turn is smaller, the card that raised it and what its popover
// explains
export const LOSS_REDUCTION_CARD = 'PREVENTIVE_POLICY';

export function lossReductionExplained(resource: string, amount: number): string {
  return `The next ${resource} loss this turn is reduced by ${amount}.`;
}

// While Galactica is away from New Caprica (rule 14.4), the plates over its board and Pegasus', and the words at the
// jump track's end: where it was "Jump", Galactica's return, then that it stays in orbit and the track is done.
export const AWAY_PLATES = {
  galactica: { title: 'Galactica away', line: 'returns at the jump track’s end' },
  pegasus: { title: 'Pegasus away', line: 'returns with Galactica' },
} as const;

export const JUMP_TRACK_END = {
  OCCUPIED: 'Galactica returns',
  IN_ORBIT: 'In orbit',
} as const;
