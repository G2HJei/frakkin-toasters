// The places an event's words name where the rules put another in their stead: the "Brig" and "Sickbay" of a character on
// New Caprica, the "Resurrection Ship" while Galactica is away or once the hub is destroyed. An event names none of them.
import type { LabelContext } from './describe';

const PRISONS: ReadonlySet<string> = new Set(['BRIG', 'DETENTION']);

// where a character stands "on New Caprica"
const NEW_CAPRICA_LOCATIONS: ReadonlySet<string> = new Set([
  'DETENTION',
  'MEDICAL_CENTER',
  'RESISTANCE_HQ',
  'OCCUPATION_AUTHORITY',
  'BREEDERS_CANYON',
  'SHIPYARD',
]);

// whom the words send to the "Brig" or "Sickbay" or free from the "Brig", by the component that names him
const SENT: Record<string, string> = {
  SendToBrigEvent: 'targetPlayerNumber',
  SendToSickbayEvent: 'targetPlayerNumber',
  CylonPowerSendToBrigEvent: 'targetPlayerNumber',
  CylonPowerSendToSickbayEvent: 'targetPlayerNumber',
  ChooseCharacterForBrigEvent: 'targetPlayerNumber',
  MoveFromBrigEvent: 'targetPlayerNumber',
  PresidentialPardonEvent: 'targetPlayerNumber',
  AdmiralsQuartersEvent: 'targetPlayer',
  KleptomaniaBrigEvent: 'playerNumber',
  'GameFact.SentToBrigAtEndOfTurn': 'playerNumber',
};

const RESURRECTS = new Set(['FinishCylonRevealEvent', 'ReturnToResurrectionShipEvent', 'EndInfiltrationEvent']);

// The check of a prison and the way out of it, which "Organized" and "Resolute" let a player take from elsewhere: the
// prison, and the words for one who isn't in it
const FROM_AFAR: Record<string, { prison: string; words: string }> = {
  BrigEvent: { prison: 'BRIG', words: '{playerNumber} activates {Location:BRIG}' },
  LeaveBrigEvent: { prison: 'BRIG', words: '{playerNumber} moves to {destination}' },
  DetentionEvent: { prison: 'DETENTION', words: '{playerNumber} activates {Location:DETENTION}' },
  MoveFromDetentionEvent: { prison: 'DETENTION', words: '{playerNumber} moves to {destination}' },
};

/** The template of an event or a fact with the places its player goes to or leaves (rules 9.5.1, 9.8.2, 9.8.3, FAQ errata). */
export function withPlaces(template: string, kind: string, value: Record<string, unknown>, context: LabelContext): string {
  if (RESURRECTS.has(kind)) {
    return template.replaceAll('{Location:RESURRECTION_SHIP}', `{Location:${context.resurrectionLocation?.() ?? 'RESURRECTION_SHIP'}}`);
  }
  const player = value[SENT[kind] ?? 'playerNumber'];
  const at = typeof player === 'number' ? context.locationOf?.(player) : null;
  if (!at) {
    return template;
  }
  const afar = FROM_AFAR[kind];
  if (afar) {
    return at === afar.prison ? template : afar.words;
  }
  return SENT[kind] && NEW_CAPRICA_LOCATIONS.has(at)
    ? template.replaceAll('{Location:BRIG}', '{Location:DETENTION}').replaceAll('{Location:SICKBAY}', '{Location:MEDICAL_CENTER}')
    : template;
}

// where the Cylons start the game, and where the civilian ships do
export const IN_FRONT_OF_GALACTICA = 'GALACTICA_SPACE_7_8';
export const BEHIND_GALACTICA = 'GALACTICA_SPACE_1';

/** Where a character at `location` is sent to the "Brig": "Detention" on New Caprica (rule 9.8.2). */
export function brigFrom(location: string | null | undefined): string {
  return NEW_CAPRICA_LOCATIONS.has(location ?? '') ? 'DETENTION' : 'BRIG';
}

export const onNewCaprica = (location: string | null | undefined): boolean => NEW_CAPRICA_LOCATIONS.has(location ?? '');

/** Where a character at `location` is sent to "Sickbay": the "Medical Center" on New Caprica (rule 9.8.3). */
export function sickbayFrom(location: string | null | undefined): string {
  return NEW_CAPRICA_LOCATIONS.has(location ?? '') ? 'MEDICAL_CENTER' : 'SICKBAY';
}

/** Where the "Resurrection Ship" is: the "Medical Center" while Galactica is away, else "Hub Destroyed" once it is. */
export function resurrectionLocation(galacticaAway: boolean, hubDestroyed: boolean): string {
  return galacticaAway ? 'MEDICAL_CENTER' : hubDestroyed ? 'HUB_DESTROYED' : 'RESURRECTION_SHIP';
}

export function imprisoned(location: string | null | undefined): boolean {
  return PRISONS.has(location ?? '');
}
