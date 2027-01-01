// What a move does on the board, for a click that waits for its confirmation (ConfirmMove): the piece that goes and
// where, or what is attacked and from where. A move whose effect the board doesn't show (most cards, a location whose
// action ends in a skill check) has none, and is told in words.
import { brigFrom } from '../labels/places';
import { shownCharacter, type TableContext } from '../table/tableContext';
import { recordNamed } from '../wire/schema';
import type { Answer, Move } from './answers';
import { isServerFilled } from './eventModel';
import { isCardPlay } from './moveLabels';

/** Something on the board, as its marks name it (`data-motion`, `data-location`, `data-pile-of`, `data-piece`). */
export type Spot =
  | { type: 'ship'; id: number }
  | { type: 'character'; character: string }
  | { type: 'location'; location: string }
  | { type: 'pile'; pile: string }
  | { type: 'hull'; hull: 'galactica' | 'pegasus' };

export type Act = 'launch' | 'move' | 'escort' | 'attack';

export interface Outcome {
  act: Act;
  // null where nothing on the board does it
  from: Spot | null;
  to: Spot;
  // it is all the move does; otherwise the words tell the rest (a card discarded for the move, a card played)
  whole: boolean;
}

interface Shown {
  // the components it shows, or that add nothing to it
  shows: string[];
  outcome(event: Answer, table: TableContext): Omit<Outcome, 'whole'> | null;
}

const ship = (id: unknown): Spot => ({ type: 'ship', id: id as number });
const location = (name: unknown): Spot => ({ type: 'location', location: name as string });

// the ships of a type are alike in the Reserves, so any of them shows the launch
function launch(type: unknown, to: unknown, table: TableContext): Omit<Outcome, 'whole'> | null {
  const reserve = table.game?.galactica?.reserves?.find((candidate) => candidate.type === type);
  return reserve ? { act: 'launch', from: ship(reserve.id), to: location(to) } : null;
}

// one activation of a viper (rule 11.1.1): the fields of the three others are null
function activation(field: string): Shown {
  return {
    shows: [field],
    outcome: (event, table) => {
      const viper = (event[field] ?? {}) as Record<string, unknown>;
      if (viper.launchLocation) {
        return launch(viper.launchShipType, viper.launchLocation, table);
      }
      if (viper.moveLocation) {
        return { act: 'move', from: ship(viper.humanFighterId), to: location(viper.moveLocation) };
      }
      if (typeof viper.attackCylonShipId === 'number') {
        return { act: 'attack', from: ship(viper.humanFighterId), to: ship(viper.attackCylonShipId) };
      }
      return typeof viper.escortCivilianShipId === 'number' ? { act: 'escort', from: ship(viper.escortCivilianShipId), to: { type: 'pile', pile: 'CIVILIAN' } } : null;
    },
  };
}

function characterOf(playerNumber: unknown, table: TableContext) {
  return table.game?.players?.find((player) => player.number === playerNumber);
}

function goes(who: string, to: string | ((from: string | null) => string)): Shown {
  return {
    shows: typeof to === 'string' ? [who, to] : [who],
    outcome: (event, table) => {
      const player = characterOf(event[who] ?? (who === 'playerNumber' ? table.askedPlayer : null), table);
      const character = shownCharacter(player);
      const destination = typeof to === 'string' ? event[to] : to(player?.location ?? null);
      return character && destination ? { act: 'move', from: { type: 'character', character }, to: location(destination) } : null;
    },
  };
}

function moves(piece: string | { pile: string }, to: string): Shown {
  return {
    shows: typeof piece === 'string' ? [piece, to] : [to],
    outcome: (event) =>
      event[to] ? { act: 'move', from: typeof piece === 'string' ? ship(event[piece]) : { type: 'pile', pile: piece.pile }, to: location(event[to]) } : null,
  };
}

function attacks(target: string, { from = null, area = false, shows = [] }: { from?: string | Spot | null; area?: boolean; shows?: string[] } = {}): Shown {
  return {
    shows: [target, ...(typeof from === 'string' ? [from] : []), ...shows],
    outcome: (event) => {
      const attacker = typeof from === 'string' ? (typeof event[from] === 'number' ? ship(event[from]) : GALACTICA) : from;
      return event[target] === null || event[target] === undefined ? null : { act: 'attack', from: attacker, to: area ? location(event[target]) : ship(event[target]) };
    },
  };
}

const GALACTICA: Spot = { type: 'hull', hull: 'galactica' };
const PEGASUS: Spot = { type: 'hull', hull: 'pegasus' };

export const OUTCOMES: Record<string, Shown> = {
  ActivateViperEvent: activation('activation'),
  ActivateUnmannedViperEvent: activation('activation'),
  GrantedViperActivationEvent: activation('activation'),
  CagPilotActionEvent: activation('activation'),
  ProtectTheFleetEvent: activation('activation'),
  PassCagTitleEvent: activation('activation'),
  CombatVeteranEvent: activation('first'),
  LaunchViperEvent: {
    shows: ['shipType', 'location', 'pilot'],
    // an unmanned viper he boards is in space already
    outcome: (event, table) => ((event.unmannedViperId ?? null) === null ? launch(event.shipType, event.location, table) : null),
  },

  MoveEvent: goes('playerNumber', 'destination'),
  MoveAnywhereEvent: goes('playerNumber', 'destination'),
  FullThrottleEvent: goes('playerNumber', 'destination'),
  LeaveBrigEvent: goes('playerNumber', 'destination'),
  MoveFromDetentionEvent: goes('playerNumber', 'destination'),
  MoveToGalacticaEvent: goes('playerNumber', 'destination'),
  HumanFleetInfiltrateEvent: goes('playerNumber', 'galacticaLocation'),
  MoveFromBrigEvent: goes('targetPlayerNumber', 'destination'),
  PresidentialPardonEvent: goes('targetPlayerNumber', 'destination'),
  AttorneyEvent: goes('targetPlayerNumber', 'destination'),
  MakeADealEvent: goes('targetPlayerNumber', 'destination'),
  SendHumanOnNewCapricaEvent: goes('targetPlayerNumber', 'location'),
  SendToBrigEvent: goes('targetPlayerNumber', brigFrom),
  ChooseCharacterForBrigEvent: goes('targetPlayerNumber', brigFrom),
  CylonPowerSendToBrigEvent: goes('targetPlayerNumber', brigFrom),

  MoveCivilianShipEvent: moves('civilianShipId', 'location'),
  PlaceCivilianShipEvent: moves({ pile: 'CIVILIAN' }, 'location'),
  EvacuateCivilianShipEvent: moves({ pile: 'PREPARED_CIVILIAN_SHIPS' }, 'area'),

  AttackViperEvent: attacks('humanFighterId', { from: 'raiderId' }),
  // an attack no fighter makes is Galactica's
  AttackCylonShipEvent: attacks('cylonShipId', { from: 'humanFighterId', shows: ['roller'] }),
  WeaponsControlEvent: attacks('cylonShipId', { from: GALACTICA }),
  MainBatteriesEvent: attacks('spaceLocation', { from: GALACTICA, area: true }),
  LaunchNukeEvent: attacks('area', { from: GALACTICA, area: true }),
  NukeBasestarEvent: attacks('basestarId', { from: GALACTICA, shows: ['result'] }),
  PegasusCicEvent: attacks('basestarId', { from: PEGASUS }),
  ArmoryEvent: attacks('centurionId'),
  SendAMessageEvent: attacks('centurionId'),
  DestroyCivilianShipEvent: attacks('shipId', { shows: ['escortOffered'] }),
  DestroyHeavyRaiderEvent: attacks('shipId'),
  DestroyBasestarEvent: attacks('basestarId'),
  DamageBasestarEvent: attacks('basestarId'),
  DamageChosenBasestarEvent: attacks('basestarId'),
  DamageChosenViperEvent: attacks('humanFighterId'),
  GasGiantEvent: attacks('viperId'),
  CollateralDamageEvent: attacks('area', { area: true }),
  ScanRaidersEvent: attacks('area', { area: true }),
  UnauthorizedUsageEvent: attacks('area', { area: true }),
  DestroyShipsInAreaEvent: attacks('area', { area: true }),
  DestroyCylonShipsEvent: attacks('area', { area: true }),
};

export function outcomeOf(move: Move, table: TableContext): Outcome | null {
  const event = move.event;
  const shown = event ? OUTCOMES[event.kind] : undefined;
  const outcome = event && shown ? shown.outcome(event, table) : null;
  if (!event || !shown || !outcome) {
    return null;
  }
  const rest = (recordNamed(event.kind)?.components ?? []).filter((component) => !shown.shows.includes(component.name) && !isServerFilled(component));
  return { ...outcome, whole: !isCardPlay(event) && rest.every(({ name }) => event[name] === null || event[name] === undefined) };
}
