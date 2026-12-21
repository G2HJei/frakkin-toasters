// The words of New Caprica's end: what the Admiral's order leaves behind (rule 14.6), on its answer and in the results.

export interface LeftOnNewCaprica {
  // the civilian ships in the Locked and Prepared stacks, which are destroyed
  ships: number;
  // the human players on New Caprica's locations, who are executed
  humans: number;
}

const counted = (count: number, one: string, many: string) => `${count} ${count === 1 ? one : many}`;

/** "leaves 3 ships and 2 humans on New Caprica", or "leaves no one on New Caprica". */
export function leftBehindText({ ships, humans }: LeftOnNewCaprica): string {
  const parts = [...(ships > 0 ? [counted(ships, 'ship', 'ships')] : []), ...(humans > 0 ? [counted(humans, 'human', 'humans')] : [])];
  return parts.length === 0 ? 'leaves no one on New Caprica' : `leaves ${parts.join(' and ')} on New Caprica`;
}

// New Caprica's locations, where a character stands "on New Caprica"
export const NEW_CAPRICA_LOCATIONS: ReadonlySet<string> = new Set([
  'DETENTION',
  'MEDICAL_CENTER',
  'RESISTANCE_HQ',
  'OCCUPATION_AUTHORITY',
  'BREEDERS_CANYON',
  'SHIPYARD',
]);

// the sends whose words name the "Brig" or "Sickbay" for their target
const SENDS = new Set(['SendToBrigEvent', 'SendToSickbayEvent', 'CylonPowerSendToBrigEvent', 'CylonPowerSendToSickbayEvent', 'ChooseCharacterForBrigEvent']);

/**
 * A send's words with the place its target goes to: a character on New Caprica goes to "Detention" for the "Brig"
 * (rule 9.8.2) and to the "Medical Center" for "Sickbay" (FAQ errata). An option names no place before it runs.
 */
export function sentTo(template: string, kind: string, event: Record<string, unknown>, locationOf?: (playerNumber: number) => string | null): string {
  const target = event.targetPlayerNumber;
  if (!SENDS.has(kind) || typeof target !== 'number' || !NEW_CAPRICA_LOCATIONS.has(locationOf?.(target) ?? '')) {
    return template;
  }
  return template.replaceAll('{Location:BRIG}', '{Location:DETENTION}').replaceAll('{Location:SICKBAY}', '{Location:MEDICAL_CENTER}');
}
