// The pieces of the table an answer is about that none of its fields names as a place, a ship, a player or a card: the
// dial of a resource, the Reserves or the supply a ship comes from, the title an action belongs to, the character whose
// ability it is. They light and take a click as the places and the ships do.
import { BEHIND_GALACTICA, IN_FRONT_OF_GALACTICA } from '../labels/places';
import { recordNamed } from '../wire/schema';
import type { Target } from './answers';

/**
 * `resource:` a resource's dial, `reserve:` the ships of a type in the "Reserves", `damaged` the damaged vipers,
 * `supply:` a pile ships or centurions come from, as the board names it (`data-pile-of`), `hull:` Galactica or Pegasus,
 * `track:` a track's marker, `forces` the occupation forces where the asked player stands and `all-forces` the ones of
 * every location, `unmanned` the vipers in space nobody pilots, `resurrection` the place Cylons go back to, `title:` a
 * title and `nukes` the nukes at their holder, `ability:` the character of a player, for his abilities, `character:` a
 * character named by his name, `current-player` the player whose turn it is, `trauma:` the trauma tokens of a player.
 */
export type Piece =
  | `resource:${string}`
  | `reserve:${string}`
  | 'damaged'
  | `supply:${string}`
  | 'hull:galactica'
  | 'hull:pegasus'
  | `track:${string}`
  | 'forces'
  | 'all-forces'
  | 'unmanned'
  | 'current-player'
  | 'resurrection'
  | `title:${string}`
  | 'nukes'
  | `ability:${number}`
  | `character:${string}`
  | `trauma:${number}`;

const KIND_PIECES: Record<string, Piece[]> = {
  PresidentTitleActionEvent: ['title:PRESIDENT'],
  DefendPresidencyEvent: ['title:PRESIDENT'],
  DrawQuorumCardEvent: ['title:PRESIDENT'],
  OrderGalacticaToLeaveEvent: ['title:ADMIRAL'],
  LaunchNukeEvent: ['nukes'],
  DiscardNukeTokenEvent: ['nukes'],
  CagPilotActionEvent: ['title:CAG'],
  PassCagTitleEvent: ['title:CAG'],

  NoOneGetsLeftBehindEvent: ['resource:FUEL', 'resource:POPULATION'],
  CylonPowerReduceMoraleEvent: ['resource:MORALE'],
  CylonPowerDecreaseJumpTrackEvent: ['track:JumpPreparation'],
  CylonPowerPlaceCenturionEvent: ['supply:CENTURION'],
  CylonPowerDamageGalacticaEvent: ['hull:galactica'],
  CylonPowerDamagePilesEvent: ['hull:galactica', 'hull:pegasus'],
  DamageGalacticaEvent: ['hull:galactica'],
  DamagePegasusEvent: ['hull:pegasus'],

  RepairDamagedVipersEvent: ['damaged'],
  RagnarAnchorageEvent: ['damaged'],
  DrawAndDestroyCivilianShipsEvent: ['supply:CIVILIAN'],
  PrepareCivilianShipEvent: ['supply:LOCKED_CIVILIAN_SHIPS'],
  AttackOccupationForcesEvent: ['forces'],
  PlaceLockedShipEvent: ['supply:LOCKED_CIVILIAN_SHIPS'],
  UnmannedVipersStrikeEvent: ['unmanned'],
  ReturnToResurrectionShipEvent: ['resurrection'],
  ShipyardEvent: ['supply:LOCKED_CIVILIAN_SHIPS'],

  LaunchRaidersEvent: ['supply:RAIDER'],
  ActivateRaidersEvent: ['supply:RAIDER'],
  ActivateHeavyRaidersAndCenturionsEvent: ['supply:HEAVY_RAIDER'],
  ActivateCylonBasestarsEvent: ['supply:BASESTAR'],
};

const reserve = (type: string): Piece => `reserve:${type}`;
const supply = (type: string): Piece => `supply:${type}`;
const title = (name: string): Piece => `title:${name}`;
const character = (name: string): Piece => `character:${name}`;

const ACTIVATED: Record<string, string> = {
  ACTIVATE_RAIDERS: 'RAIDER',
  LAUNCH_RAIDERS: 'RAIDER',
  ACTIVATE_HEAVY_RAIDERS: 'HEAVY_RAIDER',
  ACTIVATE_BASESTARS: 'BASESTAR',
};

// what the abilities of the "Basestar Bridge" are about
const BRIDGE_ABILITIES: Record<string, Piece[]> = {
  CAG_PLACES_CIVILIAN_SHIP: ['supply:CIVILIAN'],
  JUMP_OR_PURSUIT: ['track:JumpPreparation', 'track:Pursuit'],
  BASESTAR_OR_RAIDERS: ['supply:BASESTAR', 'supply:RAIDER'],
  GALACTICA_DAMAGE: ['hull:galactica'],
};
const bridgeAbility = (ability: string): Piece[] => BRIDGE_ABILITIES[ability] ?? [];

// by record and field, what a value of it stands for
const FIELD_PIECES: Record<string, (value: string) => Piece | Piece[]> = {
  'ViperActivation.launchShipType': reserve,
  'LaunchViperEvent.shipType': reserve,
  'LaunchReservesEvent.shipTypes': reserve,
  // "Cylon Refinery" risks vipers, the two others a raptor
  'RiskShipsEvent.risk': (risk) => reserve(risk === 'CYLON_REFINERY' ? 'VIPER' : 'RAPTOR'),
  'RaiderBayEvent.shipType': (type) => (type === 'VIPER' ? reserve(type) : supply(type)),
  'BasestarBridgeEvent.firstAbility': bridgeAbility,
  'BasestarBridgeAbilityEvent.ability': bridgeAbility,
  'BasestarBridgeShipsEvent.shipType': supply,
  'LaunchShipsEvent.shipType': supply,
  'PlaceShipEvent.shipType': supply,
  'PlaceBattleShipsEvent.shipType': supply,
  'CylonFleetEvent.typeToActivate': supply,
  'ModificationsEvent.activation': (activation) => supply(ACTIVATED[activation] ?? activation),
  'ManipulativeEvent.title': title,
  'PresidentialOrderEvent.title': title,
  'AssignTitleEvent.title': title,
  'AssignTitleEvent.character': character,
  'MakePresidentEvent.character': character,
  'MakeAdmiralEvent.character': character,
  'MakeCagEvent.character': character,
  'MoveCharacterEvent.character': character,
};

// The lists whose elements are each a target of their own. Every other list is a pick of cards, or tells what the event
// did before.
const LISTS: ReadonlySet<string> = new Set([
  'RepairEvent.viperIds',
  'ResourcesForGalacticaEvent.viperIds',
  'AuthorizationOfBrutalForceEvent.shipIds',
  'SacrificeEvent.shipIds',
  'RepairLocationsEvent.locations',
  'LaunchReservesEvent.shipTypes',
  'ChooseGalacticaDamageTokensEvent.resolved',
  'ChooseBattlestarDamageTokensEvent.galacticaResolved',
  'ChooseBattlestarDamageTokensEvent.pegasusResolved',
]);

// the damage tokens a player draws and doesn't take
const NOT_TAKEN: ReadonlySet<string> = new Set(['ChooseGalacticaDamageEvent.returned']);

export const listsTargets = (record: string, field: string): boolean => LISTS.has(`${record}.${field}`);
export const namesNothing = (record: string, field: string): boolean => NOT_TAKEN.has(`${record}.${field}`);

export function piecesOfField(record: string, field: string, value: string): Piece[] {
  return [FIELD_PIECES[`${record}.${field}`]?.(value) ?? []].flat();
}

const location = (name: string): Target => ({ type: 'location', location: name });

// what an event is about by the values of its fields, or by the lack of one
const BY_VALUES: Record<string, (event: Record<string, unknown>) => Target[]> = {
  PlaceCivilianShipsInFrontEvent: () => [location(IN_FRONT_OF_GALACTICA)],
  PlaceShipsEvent: ({ basestars, raiders, civilianShips, cylonArea }) => [
    ...(!cylonArea && (basestars || raiders) ? [location(IN_FRONT_OF_GALACTICA)] : []),
    ...(civilianShips ? [location(BEHIND_GALACTICA)] : []),
  ],
  // without a Cylon to execute he destroys occupation forces
  ResistanceBombingsPassEvent: ({ targetPlayerNumber }) => (targetPlayerNumber === null ? [{ type: 'piece', piece: 'all-forces' }] : []),
  // with nobody chosen "The Circle" has the current player executed, and "Requested Resignation" sends the chooser to the "Brig"
  ChooseCrisisTargetEvent: ({ card, targetPlayerNumber, playerNumber }) =>
    targetPlayerNumber !== null ? [] : card === 'THE_CIRCLE' ? [{ type: 'piece', piece: 'current-player' }] : [{ type: 'player', playerNumber: playerNumber as number }],
  CylonPowerDrawTreacheryEvent: ({ playerNumber }) => [{ type: 'player', playerNumber: playerNumber as number }],
};

// Galactica's tokens that hit no location take a fuel or a food (rule 11.7.2.1)
const RESOURCE_DAMAGE: ReadonlySet<string> = new Set(['FUEL', 'FOOD']);

/** What a damage token hits: its location, or the resource it takes. */
export function damagedBy(token: string): { location: string } | { piece: Piece } {
  return RESOURCE_DAMAGE.has(token) ? { piece: `resource:${token}` } : { location: token };
}

const WITH_TRAUMA: ReadonlySet<string> = new Set(['DiscardTraumaEvent', 'DrawTraumaEvent']);

/** What an event is about that none of its fields names, its player's character among it where it is his ability. */
export function aboutOf(event: Record<string, unknown> & { kind: string }): Target[] {
  const record = recordNamed(event.kind);
  const player = record?.interfaces.includes('PlayerEvent') && typeof event.playerNumber === 'number' ? event.playerNumber : null;
  const ability =
    record?.source?.enum === 'CharacterAbility' ||
    (record?.components ?? []).some(({ name, type }) => type.t === 'enum' && type.name === 'CharacterAbility' && !!event[name]);
  const pieces: Piece[] = [
    ...(KIND_PIECES[event.kind] ?? []),
    ...(ability && player !== null ? [`ability:${player}` as const] : []),
    ...(WITH_TRAUMA.has(event.kind) && player !== null ? [`trauma:${player}` as const] : []),
  ];
  return [...pieces.map((piece): Target => ({ type: 'piece', piece })), ...(BY_VALUES[event.kind]?.(event) ?? [])];
}
