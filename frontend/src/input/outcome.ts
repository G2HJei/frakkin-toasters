// What a move does on the table, for an answer that is looked at before it is sent (ConfirmMove): the pieces that go and
// where, what is attacked and from where, what a resource changes by. A move whose effect the table doesn't show, or
// that a die or a skill check decides (most cards, many locations), has none of it and is told in words.
import { cardArt, deckBackArt, skillBackArt, skillCardArt, skillColorBackArt, tokenArt, traumaArt, type ArtRef } from '../art/images';
import { BEHIND_GALACTICA, brigFrom, imprisoned, IN_FRONT_OF_GALACTICA, onNewCaprica, sickbayFrom } from '../labels/places';
import { lossReduction, type ResourceKey } from '../table/changes';
import { shownCharacter, type TableContext } from '../table/tableContext';
import { enumValues, recordNamed } from '../wire/schema';
import type { SkillCard } from '../wire/types';
import { followupEvents, type Answer, type Move } from './answers';
import { isServerFilled } from './eventModel';
import { isCardPlay } from './moveLabels';
import { damagedBy } from './pieces';

/** Something on the table, as its marks name it (`data-motion`, `data-location`, `data-pile-of`, `data-piece`). */
export type Spot =
  | { type: 'ship'; id: number }
  | { type: 'character'; character: string }
  | { type: 'location'; location: string }
  | { type: 'pile'; pile: string }
  | { type: 'hull'; hull: 'galactica' | 'pegasus' }
  | { type: 'reserves' }
  | { type: 'forces'; location: string }
  | { type: 'track'; track: 'JumpPreparation' | 'BoardingParty'; position: string }
  | { type: 'resource'; resource: string }
  | { type: 'title'; title: string }
  | { type: 'mat'; playerNumber: number; character: string | null }
  | { type: 'trauma'; playerNumber: number }
  | { type: 'location-trauma'; location: string }
  | { type: 'ally'; card: string };

/** `give` is a card, a token or a title that comes to somebody, whose button says what gives it. */
export type Act = 'launch' | 'move' | 'escort' | 'attack' | 'repair' | 'give' | 'change';

export interface Effect {
  act: Act;
  // null where nothing on the table does it
  from: Spot | null;
  to: Spot;
  // what a resource changes by, or how many pieces go where it is more than one
  amount?: number;
  // the image of what comes, where no piece at `from` shows it: a card, a token out of the supply
  image?: string;
}

export interface Outcome {
  effects: Effect[];
  // they are all the move does; otherwise the words tell the rest (a card discarded for the move, a card played)
  whole: boolean;
}

interface Shown {
  // the components they show, or that add nothing to them
  shows: string[];
  effects(event: Answer, table: TableContext): (Effect | null)[];
}

const ship = (id: unknown): Spot => ({ type: 'ship', id: id as number });
const location = (name: unknown): Spot => ({ type: 'location', location: name as string });
const pile = (name: string): Spot => ({ type: 'pile', pile: name });
const RESERVES: Spot = { type: 'reserves' };
const GALACTICA: Spot = { type: 'hull', hull: 'galactica' };
const PEGASUS: Spot = { type: 'hull', hull: 'pegasus' };

const UNPREPARED: Spot = pile('LOCKED_CIVILIAN_SHIPS');
const PREPARED: Spot = pile('PREPARED_CIVILIAN_SHIPS');

const idsOf = (value: unknown): number[] => (Array.isArray(value) ? value : []);
const attack = (to: Spot, from: Spot | null = null): Effect => ({ act: 'attack', from, to });
const escort = (id: unknown): Effect => ({ act: 'escort', from: ship(id), to: pile('CIVILIAN') });
const toReserves = (id: number): Effect => ({ act: 'repair', from: ship(id), to: RESERVES });

// the ships of a type are alike in the Reserves, so any of them shows the launch
function launch(types: unknown[], to: unknown, table: TableContext): Effect[] {
  const reserves = [...(table.game?.galactica?.reserves ?? [])];
  return types.flatMap((type) => {
    const at = reserves.findIndex((candidate) => candidate.type === type);
    return at < 0 ? [] : [{ act: 'launch', from: ship(reserves.splice(at, 1)[0].id), to: location(to) }];
  });
}

// one activation of a viper (rule 11.1.1): the fields of the three others are null
function activation(field: string): Shown {
  return {
    shows: [field],
    effects: (event, table) => {
      const viper = (event[field] ?? {}) as Record<string, unknown>;
      if (viper.launchLocation) {
        return launch([viper.launchShipType], viper.launchLocation, table);
      }
      if (viper.moveLocation) {
        return [{ act: 'move', from: ship(viper.humanFighterId), to: location(viper.moveLocation) }];
      }
      if (typeof viper.attackCylonShipId === 'number') {
        return [attack(ship(viper.attackCylonShipId), ship(viper.humanFighterId))];
      }
      return typeof viper.escortCivilianShipId === 'number' ? [escort(viper.escortCivilianShipId)] : [];
    },
  };
}

function playerOf(playerNumber: unknown, table: TableContext) {
  return table.game?.players?.find((player) => player.number === playerNumber);
}

type Player = ReturnType<typeof playerOf>;
type Who = (event: Answer, table: TableContext) => Player;

const named = (field: string): Who => (event, table) => playerOf(event[field], table);
const actor = named('playerNumber');

function goTo(player: Player, to: Spot | null): Effect | null {
  const character = shownCharacter(player);
  return character && to ? { act: 'move', from: { type: 'character', character }, to } : null;
}

// the place is a field, or where the rules send him from where he is
function goes(who: string, to: string | ((from: string | null, table: TableContext) => string | null)): Shown {
  return {
    shows: typeof to === 'string' ? [who, to] : [who],
    effects: (event, table) => {
      const player = playerOf(event[who] ?? (who === 'playerNumber' ? table.askedPlayer : null), table);
      const destination = typeof to === 'string' ? event[to] : to(player?.location ?? null, table);
      return [goTo(player, destination ? location(destination) : null)];
    },
  };
}

const sent = (player: Player, to: (from: string | null) => string | null): Effect | null => goTo(player, spotOf(to(player?.location ?? null)));

const resurrection = (_: string | null, table: TableContext) => table.resurrectionLocation?.() ?? 'RESURRECTION_SHIP';
// a character in the "Brig" or "Detention" stays there (rule 9.3.2)
const sickbay = (from: string | null) => (imprisoned(from) ? null : sickbayFrom(from));
const brig = (from: string | null) => (imprisoned(from) ? null : brigFrom(from));
// what he loses by it and where he goes his hidden Loyalty Cards decide
const executed = (player: Player): Effect | null => {
  const character = shownCharacter(player);
  return character ? attack({ type: 'character', character }) : null;
};
const executes = (field: string): Shown => ({ shows: [field], effects: (event, table) => [executed(playerOf(event[field], table))] });

function moves(piece: string | { pile: string }, to: string): Shown {
  return {
    shows: typeof piece === 'string' ? [piece, to] : [to],
    effects: (event) => [event[to] ? { act: 'move', from: typeof piece === 'string' ? ship(event[piece]) : pile(piece.pile), to: location(event[to]) } : null],
  };
}

function attacks(target: string, { from = null, area = false, shows = [] }: { from?: string | Spot | null; area?: boolean; shows?: string[] } = {}): Shown {
  return {
    shows: [target, ...(typeof from === 'string' ? [from] : []), ...shows],
    effects: (event) => {
      const attacker = typeof from === 'string' ? (typeof event[from] === 'number' ? ship(event[from]) : GALACTICA) : from;
      const hit = Array.isArray(event[target]) ? (event[target] as unknown[]) : [event[target]];
      return hit.map((one) => (one === null || one === undefined ? null : attack(area ? location(one) : ship(one), attacker)));
    },
  };
}

const escorts = (civilianShip: string): Shown => ({ shows: [civilianShip], effects: (event) => [typeof event[civilianShip] === 'number' ? escort(event[civilianShip]) : null] });

/** What a loss costs as the table stands: a reduction that waits for it, and no more than there is. */
function change(resource: string, by: number, table: TableContext): Effect | null {
  const key = resource.toLowerCase() as ResourceKey;
  const game = table.game;
  const lost = game && by < 0 ? Math.min(Math.max(-by - lossReduction(game, key), 0), game.galactica?.[key] ?? 0) : 0;
  const amount = by < 0 ? -lost : by;
  return amount === 0 ? null : { act: 'change', from: null, to: { type: 'resource', resource }, amount };
}

const changes = (shows: string[], of: (event: Answer) => [string, number][]): Shown => ({
  shows,
  effects: (event, table) => of(event).map(([resource, by]) => change(resource, by, table)),
});

function damages(...fields: string[]): Shown {
  return {
    shows: fields,
    effects: (event, table) =>
      fields
        .flatMap((field) => event[field] ?? [])
        .map((token) => {
          const hit = damagedBy(token as string);
          return 'piece' in hit ? change(token as string, -1, table) : attack(location(hit.location));
        }),
  };
}

function places(type: string, to: string, count: (shipType: string, event: Answer) => number): Shown {
  return {
    shows: [type, to],
    effects: (event) => (event[type] && event[to] ? [{ act: 'move', from: pile(event[type] as string), to: location(event[to]), amount: count(event[type] as string, event) }] : []),
  };
}

const matOf = (player: NonNullable<Player>): Spot => ({ type: 'mat', playerNumber: player.number, character: shownCharacter(player) });

/** A card or a token comes to a player, from another one's mat or from the supply. */
function given(art: ArtRef | null, to: Player, { from, amount = 1 }: { from?: Player; amount?: number } = {}): Effect | null {
  return art && to && amount > 0 ? { act: 'give', from: from && from !== to ? matOf(from) : null, to: matOf(to), amount, image: art.url } : null;
}

const deckOf = (deck: string, table: TableContext) => table.game?.decks?.find((candidate) => candidate.deck === deck);

/** The cards a player draws come to him face down, as many as are left. */
function drawn(deck: string, player: Player, count: number, table: TableContext): Effect | null {
  const pile = deckOf(deck, table);
  return given(deckBackArt(deck) ?? skillColorBackArt(deck), player, { amount: pile ? Math.min(count, pile.size + (pile.discardSize ?? 0)) : count });
}

const draws = (deck: string, count: number, who: Who = actor, shows: string[] = []): Shown => ({
  shows,
  effects: (event, table) => [drawn(deck, who(event, table), count, table)],
});

// there is more to it, which the words tell
const AND_MORE: Shown = { shows: [], effects: () => [null] };

const handOf = (player: Player) => player?.skillCards?.count ?? 0;

/** Galactica is away during New Caprica's occupation: nothing is placed on her board, and nothing leaves it (rule 14.4). */
const away = (table: TableContext) => table.game?.newCaprica?.step === 'OCCUPIED';

/**
 * Ships placed in a space area, as many as are left (rule 13.4). A Cylon ship comes from the Cylon Fleet board once the
 * supply is out (rule 11.4.2).
 */
function placed(type: string, area: string, count: number, table: TableContext): Effect[] {
  if (count <= 0 || away(table)) {
    return [];
  }
  const ofType = (ships: { id: number; type: string | null }[] | null | undefined) => (ships ?? []).filter((one) => one.type === type);
  const supply = type === 'CIVILIAN' ? (deckOf('CIVILIAN_SHIPS', table)?.size ?? 0) : ofType(table.game?.cylonSupply?.ships).length;
  const amount = Math.min(count, supply);
  return [
    ...(amount > 0 ? [{ act: 'move', from: pile(type), to: location(area), amount } as const] : []),
    ...ofType(table.game?.cylonFleet?.ships)
      .slice(0, count - amount)
      .map(({ id }) => ({ act: 'move', from: ship(id), to: location(area) }) as const),
  ];
}

const destroysDrawnShips = (count: number, table: TableContext): Effect | null => {
  const amount = Math.min(count, deckOf('CIVILIAN_SHIPS', table)?.size ?? count);
  return amount > 0 ? { ...attack(pile('CIVILIAN')), amount } : null;
};

const holderOf = (title: string, table: TableContext) => {
  const titles = table.game?.titles as Record<string, unknown> | null | undefined;
  return table.game?.players?.find((player) => player.character && player.character === titles?.[title.toLowerCase()]);
};

const titled = (title: string): Who => (_, table) => holderOf(title, table);

function giveTitle(title: string, player: Player, table: TableContext): Effect | null {
  return player && holderOf(title, table) !== player ? { act: 'give', from: { type: 'title', title }, to: matOf(player) } : null;
}

const givesTitle = (title: string, who: Who, shows: string[] = []): Shown => ({ shows, effects: (event, table) => [giveTitle(title, who(event, table), table)] });

// an Assign card lies before its holder, and its player draws 2 Politics Cards
const assigns = (politics: number): Shown => ({
  shows: ['holderPlayerNumber'],
  effects: (event, table) => {
    const from = actor(event, table);
    return [given(cardArt('QuorumCard', recordNamed(event.kind)?.quorumCard), playerOf(event.holderPlayerNumber, table), { from }), drawn('POLITICS', from, politics, table)];
  },
});

const jumpSpace = (position: string): Spot => ({ type: 'track', track: 'JumpPreparation', position });

const jump = (table: TableContext): Effect => ({ act: 'move', from: jumpSpace(table.game?.galactica?.jumpPreparation ?? ''), to: jumpSpace('JUMP') });

/** The marker of the jump preparation track goes back or on, as far as the track does. */
function jumpTrack(by: number, table: TableContext): Effect | null {
  const steps = enumValues('JumpPreparation');
  const at = steps.indexOf(table.game?.galactica?.jumpPreparation ?? '');
  const to = Math.min(Math.max(at + by, 0), steps.length - 1);
  return at >= 0 && to !== at ? { act: 'move', from: jumpSpace(steps[at]), to: jumpSpace(steps[to]) } : null;
}

// Each basestar launches them, but one whose hangar is disabled (rule 11.7.3). With too few left the current player
// shares them out, which shows none.
function fromEachBasestar(type: string, each: number, table: TableContext): Effect[] {
  const board = table.game?.galactica;
  const basestars = (board?.ships ?? []).filter((one) => one.type === 'BASESTAR' && !(one.damage ?? []).includes('DISABLED_HANGAR_BAY'));
  // the ones on the Cylon Fleet board come once the supply is out (rule 11.4.2)
  const left = [...(table.game?.cylonSupply?.ships ?? []), ...(table.game?.cylonFleet?.ships ?? [])].filter((one) => one.type === type).length;
  return left < basestars.length * each ? [] : basestars.map(({ location: area }) => ({ act: 'launch', from: pile(type), to: location(area), amount: each }));
}

const makes = (title: string): Shown => ({
  shows: ['character'],
  effects: (event, table) => [giveTitle(title, table.game?.players?.find((player) => player.character === event.character), table)],
});

const damagedVipers = (count: unknown, table: TableContext) =>
  (table.game?.galactica?.damagedVipers ?? [])
    .map((viper) => viper.id)
    .sort((a, b) => a - b)
    .slice(0, count as number)
    .map(toReserves);

const both = (...all: Shown[]): Shown => ({ shows: all.flatMap(({ shows }) => shows), effects: (event, table) => all.flatMap(({ effects }) => effects(event, table)) });

// the plain ones first, as "Raider Bay" launches them (choices.md)
const VIPERS = ['VIPER', 'VIPER_MARK_VII', 'ASSAULT_RAPTOR'];

const inSpace = (table: TableContext) => [...(table.game?.galactica?.ships ?? [])].sort((a, b) => a.id - b.id);

// the pilots land on the "Hangar Deck", as when the fleet jumps (rule 11.2.3)
function vipersReturn(table: TableContext): (Effect | null)[] {
  return inSpace(table)
    .filter(({ type }) => !away(table) && VIPERS.includes(type ?? ''))
    .flatMap(({ id, pilot }) => [
      { act: 'move', from: ship(id), to: RESERVES } as const,
      ...(pilot ? [goTo(table.game?.players?.find(({ character }) => character === pilot), location('HANGAR_DECK'))] : []),
    ]);
}

// each unmanned viper destroys a raider of its area that no viper before it does
function unmannedStrike(table: TableContext): Effect[] {
  const ships = inSpace(table);
  const hit = new Set<number>();
  return ships
    .filter(({ type, pilot }) => VIPERS.includes(type ?? '') && !pilot)
    .flatMap((viper) => {
      const raider = ships.find(({ id, type, location: area }) => type === 'RAIDER' && area === viper.location && !hit.has(id));
      return raider && hit.add(raider.id) ? [attack(ship(raider.id), ship(viper.id))] : [];
    });
}

const OCCUPATION_TRACK = ['OCCUPATION_AUTHORITY', 'BREEDERS_CANYON', 'SHIPYARD'];

// a force past the last location leaves the board, and the next ship of the stacks is destroyed
function forceMoves(from: unknown, table: TableContext): Effect | null {
  const next = OCCUPATION_TRACK[OCCUPATION_TRACK.indexOf(from as string) + 1];
  if (next) {
    return { act: 'move', from: { type: 'forces', location: from as string }, to: location(next) };
  }
  const { lockedShips, preparedShips } = table.game?.newCaprica ?? {};
  return lockedShips?.size ? attack(UNPREPARED) : preparedShips?.size ? attack(PREPARED) : null;
}

function forcePlaced(at: unknown, table: TableContext): Effect | null {
  const force = tokenArt('OCCUPATION_FORCE');
  return force && (table.game?.newCaprica?.occupationForcesInSupply ?? 0) > 0 ? { act: 'move', from: null, to: location(at), image: force.url } : null;
}

// Every ship still in the stacks is destroyed, and the humans left on New Caprica are executed (rule 14.6).
function galacticaLeaves(table: TableContext): (Effect | null)[] {
  const { lockedShips, preparedShips } = table.game?.newCaprica ?? {};
  const lost = (stack: Spot, amount = 0) => (amount > 0 ? [{ ...attack(stack), amount }] : []);
  const left = (table.game?.players ?? []).filter(({ human, location: at }) => human && onNewCaprica(at));
  return [...lost(UNPREPARED, lockedShips?.size), ...lost(PREPARED, preparedShips?.size), ...left.map(executed)];
}

// the Crisis Cards whose chosen player is told by the card, or who nobody is chosen (ChooseCrisisTargetEvent)
function crisisTarget(event: Answer, table: TableContext): Effect | null {
  const target = playerOf(event.targetPlayerNumber, table);
  switch (event.card) {
    case 'AN_AMBITIOUS_OPERATION':
      return given(tokenArt('MIRACLE'), target);
    case 'SECRET_MEETINGS':
      return drawn('MUTINY', target, 1, table);
    case 'INTERROGATION':
      return goTo(target, spotOf(sickbay(target?.location ?? null)));
    case 'THE_CIRCLE':
      return target ? giveTitle('PRESIDENT', target, table) : executed(playerOf(table.game?.turn?.currentPlayer, table));
    case 'REQUESTED_RESIGNATION': {
      const chooser = actor(event, table);
      return target ? giveTitle('PRESIDENT', target, table) : goTo(chooser, spotOf(brig(chooser?.location ?? null)));
    }
    default:
      return null;
  }
}

const spotOf = (place: string | null): Spot | null => (place ? location(place) : null);
const ICON_RAIDERS = 3;
const BRIDGE_RAIDERS = 3;
// the damage tokens "You Are a Cylon: Damage Galactica" draws from both piles
const DAMAGE_DRAWN = 5;
const RAIDER_BAY = { RAIDER: 2, VIPER: 4 } as Record<string, number>;
const SELF_DEFENSE = { RAIDER: 3, HEAVY_RAIDER: 1 } as Record<string, number>;

export const OUTCOMES: Record<string, Shown> = {
  ActivateViperEvent: activation('activation'),
  ActivateUnmannedViperEvent: activation('activation'),
  GrantedViperActivationEvent: activation('activation'),
  CagPilotActionEvent: activation('activation'),
  ProtectTheFleetEvent: activation('activation'),
  PassCagTitleEvent: both(activation('activation'), { shows: ['targetPlayerNumber'], effects: (event, table) => [giveTitle('CAG', playerOf(event.targetPlayerNumber, table), table)] }),
  CombatVeteranEvent: activation('first'),
  LaunchViperEvent: {
    shows: ['shipType', 'location', 'pilot', 'unmannedViperId'],
    // an unmanned viper he boards is in space already
    effects: (event, table) =>
      (event.unmannedViperId ?? null) === null
        ? launch([event.shipType], event.location, table)
        : [goTo(playerOf(event.playerNumber, table), ship(event.unmannedViperId))],
  },
  LaunchReservesEvent: { shows: ['area', 'shipTypes'], effects: (event, table) => launch((event.shipTypes ?? []) as unknown[], event.area, table) },
  AlertViperPilotEvent: { shows: ['viperId'], effects: (event, table) => [goTo(playerOf(event.playerNumber, table), ship(event.viperId))] },

  MoveEvent: goes('playerNumber', 'destination'),
  MoveAnywhereEvent: goes('playerNumber', 'destination'),
  FullThrottleEvent: goes('playerNumber', 'destination'),
  LeaveBrigEvent: goes('playerNumber', 'destination'),
  MoveFromDetentionEvent: goes('playerNumber', 'destination'),
  MoveToGalacticaEvent: goes('playerNumber', 'destination'),
  PlaceInSetupLocationEvent: goes('playerNumber', 'location'),
  HumanFleetInfiltrateEvent: goes('playerNumber', 'galacticaLocation'),
  MeticulousEvent: goes('playerNumber', 'location'),
  ReturnToResurrectionShipEvent: goes('playerNumber', resurrection),
  RevealCylonEvent: goes('playerNumber', resurrection),
  VisionsEvent: goes('playerNumber', resurrection),
  MoveFromBrigEvent: goes('targetPlayerNumber', 'destination'),
  PresidentialPardonEvent: goes('targetPlayerNumber', 'destination'),
  AttorneyEvent: goes('targetPlayerNumber', 'destination'),
  MakeADealEvent: goes('targetPlayerNumber', 'destination'),
  SendHumanOnNewCapricaEvent: goes('targetPlayerNumber', 'location'),
  SendToBrigEvent: goes('targetPlayerNumber', brigFrom),
  ChooseCharacterForBrigEvent: goes('targetPlayerNumber', brigFrom),
  CylonPowerSendToBrigEvent: goes('targetPlayerNumber', brigFrom),
  ArrestOrderEvent: goes('targetPlayerNumber', brigFrom),
  KleptomaniaBrigEvent: goes('playerNumber', brig),
  SleeperAgentEvent: goes('playerNumber', brig),
  SendToSickbayEvent: goes('targetPlayerNumber', sickbay),
  // he discards cards too
  CylonPowerSendToSickbayEvent: both(goes('targetPlayerNumber', sickbay), AND_MORE),
  SacrificeEvent: both(goes('playerNumber', () => 'SICKBAY'), attacks('shipIds')),
  PeacefulResistanceEvent: goes('playerNumber', sickbay),
  ArmedResistanceEvent: { shows: [], effects: (_, table) => [sent(holderOf('ADMIRAL', table), sickbay)] },
  ViolentProtestEvent: both({ shows: [], effects: (_, table) => [sent(holderOf('PRESIDENT', table), sickbay)] }, draws('POLITICS', 2)),
  HumanPrisonerTakeHandEvent: both(
    { shows: [], effects: (event, table) => [given(skillBackArt(), actor(event, table), { from: playerOf(event.targetPlayerNumber, table), amount: handOf(playerOf(event.targetPlayerNumber, table)) })] },
    goes('targetPlayerNumber', sickbay),
  ),
  EndInfiltrationEvent: goes('playerNumber', resurrection),
  RevealCylonOnExecutionEvent: both(goes('playerNumber', resurrection), AND_MORE),
  // it costs him 3 Skill Cards, and he draws a Super Crisis Card
  HubDestroyedEvent: both(goes('playerNumber', () => 'CYLON_FLEET'), draws('SUPER_CRISIS', 1), AND_MORE),

  ExecuteEvent: executes('playerNumber'),
  ExecutePrisonerEvent: executes('targetPlayerNumber'),
  DischargeOfAFirearmEvent: executes('targetPlayerNumber'),
  IntolerantEvent: executes('targetPlayerNumber'),
  EmotionallyFragileEvent: executes('playerNumber'),
  ChooseTrialEliminationEvent: executes('eliminatedPlayerNumber'),
  AllyTargetEvent: {
    shows: ['card', 'targetPlayerNumber'],
    effects: (event, table) => {
      const target = playerOf(event.targetPlayerNumber, table);
      return [event.card === 'HELENA_CAIN' ? executed(target) : event.card === 'SAUL_TIGH' ? sent(target, brig) : null];
    },
  },
  ChooseCrisisTargetEvent: { shows: ['card', 'targetPlayerNumber'], effects: (event, table) => [crisisTarget(event, table)] },

  MoveCivilianShipEvent: moves('civilianShipId', 'location'),
  PlaceCivilianShipEvent: moves({ pile: 'CIVILIAN' }, 'location'),
  EvacuateCivilianShipEvent: moves({ pile: 'PREPARED_CIVILIAN_SHIPS' }, 'area'),
  ReturnCivilianShipEvent: escorts('shipId'),
  QuarantineChoiceEvent: escorts('civilianShipId'),
  ScavengingForPartsEvent: escorts('civilianShipId'),

  PlaceShipEvent: places('shipType', 'location', () => 1),
  PlaceBattleShipsEvent: places('shipType', 'location', (_, event) => event.count as number),
  BasestarBridgeShipsEvent: places('shipType', 'location', (type) => (type === 'RAIDER' ? BRIDGE_RAIDERS : 1)),
  LaunchShipsEvent: {
    shows: ['basestarId', 'shipType', 'count'],
    effects: (event, table) => {
      const area = table.ship(event.basestarId as number)?.location;
      return [area ? { act: 'launch', from: pile(event.shipType as string), to: location(area), amount: event.count as number } : null];
    },
  },
  RaiderBayEvent: {
    shows: ['shipType', 'area'],
    effects: (event, table) =>
      event.shipType === 'VIPER'
        ? launch(
            (table.game?.galactica?.reserves ?? [])
              .map(({ type }) => type)
              .filter((type) => VIPERS.includes(type ?? ''))
              .sort((a, b) => VIPERS.indexOf(a ?? '') - VIPERS.indexOf(b ?? ''))
              .slice(0, RAIDER_BAY.VIPER),
            event.area,
            table,
          )
        : [{ act: 'launch', from: pile('RAIDER'), to: location(event.area), amount: RAIDER_BAY.RAIDER }],
  },
  CylonPowerPlaceCenturionEvent: {
    shows: [],
    effects: () => [{ act: 'move', from: pile('CENTURION'), to: { type: 'track', track: 'BoardingParty', position: 'START' } }],
  },
  CylonPowerDecreaseJumpTrackEvent: { shows: [], effects: (_, table) => [jumpTrack(-2, table)] },
  CylonFleetEvent: {
    shows: [],
    effects: (event, table) => (event.typeToActivate ? [] : [...fromEachBasestar('RAIDER', 2, table), ...fromEachBasestar('HEAVY_RAIDER', 1, table)]),
  },
  // it waits at the dial for its next loss
  PreventivePolicyEvent: { shows: ['resource'], effects: (event) => [{ act: 'give', from: null, to: { type: 'resource', resource: event.resource as string } }] },
  ModificationsEvent: { shows: [], effects: (event, table) => (event.activation === 'LAUNCH_RAIDERS' ? fromEachBasestar('RAIDER', ICON_RAIDERS, table) : []) },
  LaunchRaidersEvent: { shows: ['raidersPerBasestar', 'icon'], effects: (event, table) => fromEachBasestar('RAIDER', event.raidersPerBasestar as number, table) },
  ShipyardEvent: {
    shows: ['launchArea'],
    effects: (event) => [event.launchArea ? { act: 'move', from: PREPARED, to: location(event.launchArea) } : { act: 'move', from: UNPREPARED, to: PREPARED }],
  },
  PrepareCivilianShipEvent: { shows: [], effects: () => [{ act: 'move', from: UNPREPARED, to: PREPARED }] },
  PlaceShipsEvent: {
    shows: ['basestars', 'raiders', 'civilianShips', 'cylonArea'],
    effects: (event, table) => {
      const area = (event.cylonArea as string | null) ?? IN_FRONT_OF_GALACTICA;
      return [
        ...placed('BASESTAR', area, event.basestars as number, table),
        ...placed('RAIDER', area, event.raiders as number, table),
        ...placed('CIVILIAN', BEHIND_GALACTICA, event.civilianShips as number, table),
      ];
    },
  },
  PlaceCivilianShipsInFrontEvent: { shows: ['count'], effects: (event, table) => placed('CIVILIAN', IN_FRONT_OF_GALACTICA, event.count as number, table) },
  PanicEvent: { shows: [], effects: (_, table) => placed('CIVILIAN', BEHIND_GALACTICA, 1, table) },
  NegotiationEvent: both({ shows: [], effects: (_, table) => placed('BASESTAR', IN_FRONT_OF_GALACTICA, 1, table) }, draws('POLITICS', 1)),
  // the basestar he takes off goes back to the supply
  PrimacyEvent: {
    shows: ['removedBasestarId', 'placeRaidersAndCivilianShip'],
    effects: (event, table) => [
      ...(typeof event.removedBasestarId === 'number' ? [{ act: 'move', from: ship(event.removedBasestarId), to: pile('BASESTAR') } as const] : placed('BASESTAR', IN_FRONT_OF_GALACTICA, 1, table)),
      ...(event.placeRaidersAndCivilianShip ? [...placed('RAIDER', IN_FRONT_OF_GALACTICA, 3, table), ...placed('CIVILIAN', BEHIND_GALACTICA, 1, table)] : []),
    ],
  },
  ClippedWingsEvent: both({ shows: [], effects: (_, table) => [...damagedVipers(Infinity, table), ...vipersReturn(table)] }, draws('TREACHERY', 2)),
  ActivateOccupationForceEvent: { shows: ['location'], effects: (event, table) => [forceMoves(event.location, table)] },
  OccupationAuthorityCylonEvent: both({ shows: [], effects: (_, table) => [forcePlaced('OCCUPATION_AUTHORITY', table)] }, AND_MORE),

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
  DestroyRaidersEvent: attacks('shipIds'),
  DestroyBasestarEvent: attacks('basestarId'),
  DamageBasestarEvent: attacks('basestarId'),
  DamageChosenBasestarEvent: attacks('basestarId'),
  DamageChosenViperEvent: attacks('humanFighterId'),
  DamageHumanFighterEvent: attacks('shipId'),
  DogfightEvent: attacks('viperId'),
  GasGiantEvent: attacks('viperId'),
  // the viper is lost in the civilian ship's stead
  EscortEvent: attacks('viperId'),
  AuthorizationOfBrutalForceEvent: attacks('shipIds'),
  CollateralDamageEvent: attacks('area', { area: true }),
  ScanRaidersEvent: attacks('area', { area: true }),
  UnauthorizedUsageEvent: attacks('area', { area: true }),
  DestroyShipsInAreaEvent: attacks('area', { area: true }),
  DestroyCylonShipsEvent: attacks('area', { area: true }),
  CivilianSelfDefenseEvent: {
    shows: ['target'],
    effects: (event, table) => {
      const area = table.ship(event.civilianShipId as number)?.location;
      const targets = (table.game?.galactica?.ships ?? []).filter((one) => one.type === event.target && one.location === area).map(({ id }) => id);
      return targets.sort((a, b) => a - b).slice(0, SELF_DEFENSE[event.target as string] ?? 0).map((id) => attack(ship(id)));
    },
  },
  AttackOccupationForcesEvent: {
    shows: [],
    effects: (event, table) => {
      const at = playerOf(event.playerNumber, table)?.location;
      return [at ? attack({ type: 'forces', location: at }) : null];
    },
  },
  OrderGalacticaToLeaveEvent: both({ shows: [], effects: (_, table) => galacticaLeaves(table) }, AND_MORE),
  UnmannedVipersStrikeEvent: { shows: [], effects: (_, table) => unmannedStrike(table) },
  DestroyOccupationForceEvent: { shows: ['location'], effects: (event) => [attack({ type: 'forces', location: event.location as string })] },

  // which token it is the draw decides
  DamageGalacticaEvent: { shows: [], effects: () => [attack(GALACTICA)] },
  CylonPowerDamageGalacticaEvent: { shows: [], effects: () => [attack(GALACTICA)] },
  CylonPowerDamagePilesEvent: {
    shows: [],
    effects: (event, table) => {
      const left = ['GALACTICA_DAMAGE', 'PEGASUS_DAMAGE'].reduce((sum, deck) => sum + (deckOf(deck, table)?.size ?? 0), 0);
      const pegasus = event.pegasusTokens as number;
      const galactica = Math.min(DAMAGE_DRAWN, left) - pegasus;
      return [...(galactica > 0 ? [{ ...attack(GALACTICA), amount: galactica }] : []), ...(pegasus > 0 ? [{ ...attack(PEGASUS), amount: pegasus }] : []), null];
    },
  },
  DamagePegasusEvent: { shows: [], effects: () => [attack(PEGASUS)] },
  ChooseGalacticaDamageEvent: damages('resolved'),
  ChooseGalacticaDamageTokensEvent: damages('resolved'),
  ChooseBattlestarDamageTokensEvent: damages('galacticaResolved', 'pegasusResolved'),

  TheStrongSurviveEvent: { shows: [], effects: (_, table) => [destroysDrawnShips(1, table), jumpTrack(1, table)] },
  DrawAndDestroyCivilianShipsEvent: { shows: ['count'], effects: (event, table) => [destroysDrawnShips(event.count as number, table)] },
  TestTheLimitsEvent: { shows: [], effects: (_, table) => [jumpTrack(1, table)] },
  BreedersCanyonEvent: both({ shows: [], effects: (_, table) => [jumpTrack(1, table)] }, AND_MORE),
  // the fleet jumps whatever the roll, which decides what it costs
  FTLControlEvent: both({ shows: [], effects: (_, table) => [jump(table)] }, AND_MORE),
  BlindJumpEvent: { shows: [], effects: (_, table) => [jump(table), destroysDrawnShips(2, table)] },
  RaptorSpecialistEvent: { shows: ['choice'], effects: () => [{ act: 'repair', from: null, to: RESERVES }] },
  WeaponsArmedEvent: { shows: [], effects: (_, table) => [{ act: 'repair', from: null, to: RESERVES }, ...fromEachBasestar('RAIDER', 2, table)] },
  ReturnAssaultRaptorEvent: { shows: ['shipId'], effects: (event) => [{ act: 'move', from: ship(event.shipId), to: RESERVES }] },
  RepairDamagedVipersEvent: { shows: ['count'], effects: (event, table) => damagedVipers(event.count, table) },
  // the raptors it repairs are off the board
  RagnarAnchorageEvent: { shows: ['vipers'], effects: (event, table) => damagedVipers(event.vipers, table) },
  RepairLocationsEvent: { shows: ['locations'], effects: (event) => ((event.locations ?? []) as string[]).map((name) => ({ act: 'repair', from: null, to: location(name) })) },
  RepairEvent: {
    shows: ['viperIds'],
    // without vipers it repairs the location of who plays it
    effects: (event, table) => {
      const vipers = idsOf(event.viperIds);
      const at = playerOf(event.playerNumber, table)?.location;
      return vipers.length > 0 ? vipers.map(toReserves) : [Array.isArray(event.viperIds) && at ? { act: 'repair', from: null, to: location(at) } : null];
    },
  },
  NeedsOfThePeoplePassEvent: { shows: ['location'], effects: (event) => [event.location ? { act: 'repair', from: null, to: location(event.location) } : null] },
  ResourcesForGalacticaEvent: {
    shows: ['location', 'viperIds'],
    effects: (event) => [event.location ? { act: 'repair', from: null, to: location(event.location) } : null, ...idsOf(event.viperIds).map(toReserves)],
  },

  GainResourceEvent: changes(['resource', 'amount'], (event) => [[event.resource as string, event.amount as number]]),
  LoseResourceEvent: changes(['resource', 'amount'], (event) => [[event.resource as string, -(event.amount as number)]]),
  ChangeResourceEvent: changes(['resource', 'amount'], (event) => [[event.resource as string, event.amount as number]]),
  BroadcastEvent: changes(['resource'], (event) => [[event.resource as string, 2]]),
  UnconventionalTacticsEvent: changes(['resource'], (event) => [['POPULATION', -1], [event.resource as string, 1]]),
  UnsavoryConnectionsEvent: changes(['resource'], (event) => [[event.resource as string, 1]]),
  NoOneGetsLeftBehindEvent: changes([], () => [['FUEL', -1], ['POPULATION', 2]]),
  CylonPowerReduceMoraleEvent: changes([], () => [['MORALE', -1]]),
  EulogyEvent: changes([], () => [['MORALE', 1]]),
  EnactProductionQuotasEvent: changes([], () => [['FOOD', 1], ['MORALE', -1]]),
  EstablishDogsvilleEvent: changes([], () => [['POPULATION', 1], ['MORALE', -1]]),
  StateOfEmergencyEvent: changes([], () => [['FOOD', -1]]),
  // the forces he destroys without a target are picked next
  ResistanceBombingsPassEvent: both(changes([], () => [['MORALE', -1]]), executes('targetPlayerNumber')),
  FeedThePeopleEvent: both(changes([], () => [['FOOD', 1]]), { shows: [], effects: (_, table) => [jumpTrack(-2, table)] }),
  NecessaryRiskEvent: {
    shows: ['area'],
    effects: (event, table) => [
      change('FOOD', 1, table),
      ...(event.area ? [{ act: 'move', from: pile('BASESTAR'), to: location(event.area) } as const, { act: 'move', from: pile('RAIDER'), to: location(event.area), amount: 3 } as const] : []),
    ],
  },

  MakePresidentEvent: makes('PRESIDENT'),
  MakeAdmiralEvent: makes('ADMIRAL'),
  MakeCagEvent: makes('CAG'),
  ManipulativeEvent: { shows: ['title'], effects: (event, table) => [giveTitle(event.title as string, playerOf(event.playerNumber, table), table)] },
  PresidentialOrderEvent: {
    shows: ['title', 'targetPlayerNumber'],
    effects: (event, table) => [giveTitle(event.title as string, playerOf(event.targetPlayerNumber, table), table)],
  },
  CoupEvent: {
    shows: [],
    effects: (event, table) => {
      const player = playerOf(event.playerNumber, table);
      const freed = imprisoned(player?.location) ? [goTo(player, location(player?.location === 'DETENTION' ? 'RESISTANCE_HQ' : 'COMMAND'))] : [];
      return [...freed, giveTitle('ADMIRAL', player, table)];
    },
  },
  DeclareMartialLawEvent: givesTitle('PRESIDENT', titled('ADMIRAL')),
  AssumeCommandEvent: givesTitle('ADMIRAL', actor),
  ImpeachmentEvent: givesTitle('PRESIDENT', actor),

  AssignArbitratorEvent: assigns(2),
  AssignChiefOfStaffEvent: assigns(2),
  AssignMissionSpecialistEvent: assigns(2),
  AssignVicePresidentEvent: assigns(2),
  ProbationEvent: assigns(0),
  BuildNukeEvent: { shows: [], effects: (_, table) => [given(tokenArt('NUKE'), holderOf('ADMIRAL', table))] },
  CultLeaderEvent: {
    shows: ['targetPlayerNumber', 'give'],
    effects: (event, table) => {
      const [he, other] = [actor(event, table), playerOf(event.targetPlayerNumber, table)];
      return [event.give ? given(tokenArt('MIRACLE'), other, { from: he }) : given(tokenArt('MIRACLE'), he, { from: other })];
    },
  },
  GiveLoyaltyCardsEvent: {
    shows: ['recipientPlayerNumber'],
    effects: (event, table) => [given(deckBackArt('LOYALTY'), playerOf(event.recipientPlayerNumber, table), { from: actor(event, table) })],
  },
  ChooseExtraLoyaltyCardEvent: { shows: ['targetPlayerNumber'], effects: (event, table) => [given(deckBackArt('LOYALTY'), playerOf(event.targetPlayerNumber, table))] },
  NecessaryStepsEvent: {
    shows: [],
    effects: (event, table) => [given(cardArt('MutinyCard', event.given as string), playerOf(event.drawerPlayerNumber, table), { from: actor(event, table) })],
  },
  PopularInfluenceChoiceEvent: {
    shows: [],
    effects: (event, table) => [given(cardArt('QuorumCard', event.given as string), holderOf('PRESIDENT', table), { from: actor(event, table) })],
  },
  PassMutineerCardEvent: {
    shows: [],
    effects: (event, table) => [given(cardArt('LoyaltyCard', 'MUTINEER'), playerOf(event.recipientPlayerNumber, table), { from: actor(event, table) })],
  },
  BlackmailEvent: { shows: [], effects: (event, table) => [given(skillBackArt(), actor(event, table), { from: holderOf('PRESIDENT', table), amount: 3 })] },
  CrypticMessageEvent: {
    shows: ['targetPlayerNumber'],
    effects: (event, table) => {
      const [he, other] = [actor(event, table), playerOf(event.targetPlayerNumber, table)];
      return [given(skillBackArt(), other, { from: he, amount: handOf(he) }), given(skillBackArt(), he, { from: other, amount: handOf(other) })].filter((effect) => effect !== null);
    },
  },
  IntimateEvent: {
    shows: ['targetPlayerNumber', 'deck'],
    effects: (event, table) => {
      const other = playerOf(event.targetPlayerNumber, table);
      return [given(skillBackArt(), actor(event, table), { from: other, amount: Math.min(1, handOf(other)) }), drawn(event.deck as string, other, 1, table)];
    },
  },
  PoliticallyAdroitEvent: {
    shows: ['targetPlayerNumber'],
    effects: (event, table) => [given(skillCardArt(event.card as SkillCard | null), playerOf(event.targetPlayerNumber, table), { from: actor(event, table) })],
  },
  TreatmentGiveEvent: {
    shows: ['targetPlayerNumber'],
    effects: (event, table) => [given(skillBackArt(), playerOf(event.targetPlayerNumber, table), { from: actor(event, table), amount: ((event.cards ?? []) as unknown[]).length })],
  },

  DrawTraumaEvent: {
    shows: ['count'],
    effects: (event, table) => {
      const [token, player] = [traumaArt(null), actor(event, table)];
      return [token && player ? { act: 'give', from: null, to: { type: 'trauma', playerNumber: player.number }, amount: event.count as number, image: token.url } : null];
    },
  },
  DiscardTraumaEvent: {
    shows: ['discardLimit'],
    effects: (event) => [{ act: 'change', from: null, to: { type: 'trauma', playerNumber: event.playerNumber as number }, amount: -((event.tokens ?? []) as unknown[]).length }],
  },
  PlaceTraumaOnAllyEvent: {
    shows: ['card', 'token'],
    effects: (event) => {
      const token = traumaArt(event.token as string);
      return [token && { act: 'give', from: { type: 'trauma', playerNumber: event.playerNumber as number }, to: { type: 'ally', card: event.card as string }, image: token.url }];
    },
  },
  TakeLocationTraumaEvent: {
    shows: ['location'],
    effects: (event, table) => {
      const player = actor(event, table);
      return [player ? { act: 'give', from: { type: 'location-trauma', location: event.location as string }, to: matOf(player) } : null];
    },
  },

  PresidentTitleActionEvent: draws('QUORUM', 1, titled('PRESIDENT')),
  DrawQuorumCardEvent: draws('QUORUM', 1, titled('PRESIDENT')),
  QuorumChamberEvent: both(draws('QUORUM', 1, titled('PRESIDENT')), AND_MORE),
  OccupationAuthorityEvent: both(draws('QUORUM', 1, titled('PRESIDENT')), AND_MORE),
  SetTheAgendaEvent: draws('QUORUM', 2, titled('PRESIDENT')),
  PresidentsOfficeEvent: draws('POLITICS', 2),
  ResearchLabEvent: { shows: ['skillCardColor'], effects: (event, table) => [drawn(event.skillCardColor as string, actor(event, table), 1, table)] },
  CaptainsCabinEvent: {
    shows: ['color'],
    effects: (event, table) => (table.game?.players ?? []).filter(({ character }) => character).map((player) => drawn(event.color as string, player, 1, table)),
  },
  ResurrectionShipEvent: draws('SUPER_CRISIS', 1),
  DontTrustAnyoneEvent: draws('SUPER_CRISIS', 2),
  // "Necessary Steps" may pick the card, and the draw may send him to the "Brig" (rule 5.2.3.2)
  AdministrationEvent: both(draws('MUTINY', 1), AND_MORE),
  PressRoomEvent: both(draws('MUTINY', 1, named('targetPlayer'), ['targetPlayer']), AND_MORE),
  ExploitAWeaknessEvent: draws('MUTINY', 1, named('targetHumanPlayer'), ['targetHumanPlayer']),
  DrawMutinyCardEvent: draws('MUTINY', 1),
  SelfishActEvent: draws('MUTINY', 1),
  BetrayalOfTrustEvent: draws('TREACHERY', 2),
  DrawSkillCardsOfColorEvent: {
    shows: ['color', 'count'],
    effects: (event, table) => [drawn(event.color as string, actor(event, table), event.count as number, table)],
  },
  MementoEvent: both(draws('PILOTING', 3), AND_MORE),
  ForLoveEvent: both(draws('TREACHERY', 1), AND_MORE),
  ForLoveOnPaidDiscardEvent: both(draws('TREACHERY', 1), AND_MORE),
  StarPlayerEvent: {
    shows: ['color'],
    effects: (event, table) => [drawn(event.color as string, actor(event, table), ((event.discards ?? []) as unknown[]).length, table)],
  },
  TreatmentEvent: {
    shows: ['targetPlayerNumber', 'colors'],
    effects: (event, table) => [...((event.colors ?? []) as string[]).map((color) => drawn(color, actor(event, table), 1, table)), null],
  },
  // every other human loses a random card first
  CylonPowerDrawTreacheryEvent: {
    shows: [],
    effects: (event, table) => {
      const he = actor(event, table);
      const humans = (table.game?.players ?? []).filter((player) => player !== he && player.human && player.character);
      return [...humans.map((human) => drawn('TREACHERY', human, 1, table)), drawn('TREACHERY', he, 2, table), null];
    },
  },
};

// a shape's example holds picks nobody made yet
function eventsOf(move: Move): Answer[] {
  const component = move.pick?.component;
  return move.event ? [component ? { ...move.event, [component]: null } : move.event] : followupEvents(move.followup);
}

export function outcomeOf(move: Move, table: TableContext): Outcome | null {
  let whole = true;
  const effects = eventsOf(move).flatMap((event) => {
    const shown = OUTCOMES[event.kind];
    const own = shown?.effects(event, table) ?? [];
    const rest = (recordNamed(event.kind)?.components ?? []).filter((component) => !shown?.shows.includes(component.name) && !isServerFilled(component));
    whole &&= own.length > 0 && own.every((effect) => effect !== null) && !isCardPlay(event) && rest.every(({ name }) => event[name] === null || event[name] === undefined);
    return own.filter((effect): effect is Effect => effect !== null);
  });
  return effects.length > 0 ? { effects, whole } : null;
}
