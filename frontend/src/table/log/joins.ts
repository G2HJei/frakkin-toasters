// Lines of the log that together say one thing, told as one. The table plays the log line by line as the updates come, so
// a line that has shown must not change: a join goes only over lines that nothing parts (`parts`), and where one line
// says what another one is about to, the other never shows. Only a launch takes the place of the line that queued it
// once its player has said where to (`launchSaid`). That players were asked in an interrupt window is hidden from the
// others (their passes are left out of the log), so a join can't depend on whether anyone was: a window parts the lines
// around it whoever could play there.
import { mergedArt } from '../../art/refs';
import {
  andParts,
  constantLabel,
  destinationTakenParts,
  fleetChangesParts,
  type FleetChange,
  LOSS_CAUSES,
  partsText,
  type Part,
  sharedParts,
  type Share,
  shipMovesParts,
} from '../../labels/describe';
import { factKind, sameShipMove, type FactContext } from '../../labels/facts';
import type { FactProjection, LogEntry, ScopeLog } from '../../wire/types';
import type { LogLine } from './story';

/** What a player gets or loses in an event of his own, as others beside him do: "is dealt 1 Loyalty Card". */
export interface Shared {
  deed: string;
  shares: Share[];
}

/** What the fleet gains and loses, after the words of what cost it or of who chose it (`before`), or alone. */
export interface FleetLine {
  before: Part[] | null;
  changes: FleetChange[];
}

export type Scopes = ReadonlyMap<number, ScopeLog>;

const PARTING = new Set(['OpenInterruptWindowEvent', 'ReopenInterruptWindowEvent', 'NoOpEvent']);

/** Whether an entry parts the lines around it: the table waits there for an interrupt card or an answer. */
export function parts(entry: LogEntry): boolean {
  return entry.kind === 'ChoiceLog' || (entry.kind === 'ScopeLog' && PARTING.has(entry.event ?? ''));
}

/**
 * Adds a line to its step's lines, unless one of them says it already or tells it with its own words.
 *
 * @param parted whether an entry between the last line and this one `parts` them
 * @returns whether the last line tells it now, as its own or joined
 */
export function addLine(lines: LogLine[], line: LogLine, parted: boolean, scopes: Scopes, context: FactContext): boolean {
  const last = lines.length - 1;
  const previous = lines[last];
  if (previous && previous.actor === line.actor && previous.ships && line.ships && sameShipMove(previous.ships.move, line.ships.move)) {
    const ships = { ...previous.ships, names: [...previous.ships.names, ...line.ships.names] };
    lines[last] = { ...previous, ships, words: shipMovesParts(ships.names, ships.move), told: [...previous.told, ...line.told], art: [...previous.art, ...line.art] };
    return true;
  }
  if (previous && saysTheLook(previous, line)) {
    lines[last] = withFacts(previous, line);
    return true;
  }
  if (launchSaid(lines, line) || sendSaid(lines, line) || (previous && hitSaid(previous, line, scopes))) {
    return false;
  }
  const joined = previous && !parted && previous.check === line.check && previous.checkPart === line.checkPart ? join(previous, line, scopes, context) : null;
  if (joined) {
    lines[last] = joined;
  } else {
    lines.push(line);
  }
  return true;
}

function withFacts(said: LogLine, line: LogLine): LogLine {
  return { ...said, told: [...said.told, ...line.told], art: mergedArt([said.art, line.art]) };
}

export function eventOf(line: LogLine): string {
  return line.entry.kind === 'ScopeLog' ? (line.entry.event ?? '') : '';
}

function tellsOnly(line: LogLine, kind: string): boolean {
  return line.told.length > 0 && line.told.every((fact) => factKind(fact) === kind);
}

function shownIn(line: LogLine, kind: string): Record<string, unknown> | null {
  const fact = line.told.find((one) => one.kind === 'Shown' && factKind(one) === kind);
  return fact?.kind === 'Shown' ? (fact.fact as unknown as Record<string, unknown>) : null;
}

// Whether a line's event comes of another scope, whatever lies between them.
export function comesOf(line: LogLine, fits: (scope: ScopeLog) => boolean, scopes: Scopes): boolean {
  let scope = line.entry.kind === 'ScopeLog' ? scopes.get(line.entry.parentId) : undefined;
  while (scope && !fits(scope)) {
    scope = scopes.get(scope.parentId);
  }
  return scope !== undefined;
}

function join(previous: LogLine, line: LogLine, scopes: Scopes, context: FactContext): LogLine | null {
  if (areaSaid(previous, line, scopes)) {
    return line;
  }
  const shared = sharedBy(previous, line);
  if (shared) {
    return {
      ...withFacts(previous, line),
      actor: null,
      character: null,
      cylon: undefined,
      shared,
      words: sharedParts(shared.deed, shared.shares, context),
      art: [],
      automatic: previous.automatic && line.automatic,
    };
  }
  const fleet = fleetOf(previous, line);
  if (fleet) {
    const words = fleet.before ? [...fleet.before, { text: ': ' }, ...fleetChangesParts(fleet.changes, context, 'the fleet')] : fleetChangesParts(fleet.changes, context);
    // another ship destroyed right after is a line of its own, with its own cost
    return { ...withFacts(previous, line), fleet, words, ships: undefined, source: previous.entry.kind === 'ChoiceLog' ? line.source : previous.source };
  }
  if (goesOn(previous, line)) {
    return { ...withFacts(previous, line), ships: undefined, words: andParts(previous.words, line.words) };
  }
  const reached = reachedBy(previous, line);
  if (reached) {
    const pick = previous.entry.kind === 'ScopeLog' ? (previous.entry.details as unknown as Record<string, unknown> | null) : null;
    // the words name the cards the viewer sees
    return { ...withFacts(previous, line), words: destinationTakenParts(pick, reached, context), art: [] };
  }
  return null;
}

const RAIDERS_ACT = new Set(['ActivateRaiderEvent', 'AttackGalacticaEvent', 'AttackViperEvent', 'DestroyCivilianShipEvent']);

// "The raiders at Space 4 activate", where what they do follows, which says it. It stays where a player picks what they
// do: it is what he was asked about.
function areaSaid(previous: LogLine, line: LogLine, scopes: Scopes): boolean {
  const area = previous.entry;
  return (
    area.kind === 'ScopeLog' &&
    area.event === 'ActivateRaiderAreaEvent' &&
    previous.actor === null &&
    line.actor === null &&
    RAIDERS_ACT.has(eventOf(line)) &&
    comesOf(line, (scope) => scope.scopeId === area.scopeId, scopes)
  );
}

function sharedBy(previous: LogLine, line: LogLine): Shared | null {
  if (!previous.shared || !line.shared || previous.shared.deed !== line.shared.deed || tagOf(previous) !== tagOf(line)) {
    return null;
  }
  const players = previous.shared.shares.map((share) => share.player);
  return line.shared.shares.some((share) => players.includes(share.player)) ? null : { deed: line.shared.deed, shares: [...previous.shared.shares, ...line.shared.shares] };
}

function tagOf(line: LogLine): string {
  return line.source ? partsText([line.source]) : '';
}

const DESTROY_CIVILIAN_SHIP = new Set(['DestroyCivilianShipEvent', 'DrawAndDestroyCivilianShipsEvent', 'DestroyStackedShipEvent']);

// The losses a civilian ship costs go on its line, which says why, those a player chose on the line of the choice, and
// what one cause does to the fleet is one line.
function fleetOf(previous: LogLine, line: LogLine): FleetLine | null {
  if (!line.fleet) {
    return null;
  }
  const sameScope = previous.entry === line.entry;
  if (!previous.fleet) {
    const costs = sameScope && DESTROY_CIVILIAN_SHIP.has(eventOf(line)) && tagOf(line) === LOSS_CAUSES.civilianShip && shownIn(previous, 'BoardFact.ResourceDecreased') === null;
    return costs ? { before: previous.words, changes: line.fleet.changes } : null;
  }
  if (previous.entry.kind === 'ChoiceLog') {
    const chosen = line.entry.kind === 'ScopeLog' && line.entry.parentId === previous.entry.scopeId;
    return chosen ? { before: previous.fleet.before, changes: [...previous.fleet.changes, ...line.fleet.changes] } : null;
  }
  const siblings = previous.entry.kind === 'ScopeLog' && line.entry.kind === 'ScopeLog' && previous.entry.parentId === line.entry.parentId;
  const together = previous.fleet.before ? sameScope : tagOf(previous) === tagOf(line) && (line.source !== null || siblings);
  return together ? { before: previous.fleet.before, changes: [...previous.fleet.changes, ...line.fleet.changes] } : null;
}

const PLACE_ON_FLEET_BOARD = new Set(['PlaceShipOnCylonFleetBoardEvent', 'PlaceShipOnCylonFleetBoardResultEvent']);

// The two halves of one step: the ship a Cylon activation puts on the Cylon Fleet board and the pursuit it advances, and
// the ships a jump takes off the main board.
function goesOn(previous: LogLine, line: LogLine): boolean {
  return (
    (PLACE_ON_FLEET_BOARD.has(eventOf(previous)) && eventOf(line) === 'AdvancePursuitTrackEvent' && tellsOnly(line, 'BoardFact.PursuitAdvanced')) ||
    (eventOf(previous) === 'ReturnVipersToReservesEvent' && eventOf(line) === 'MoveCylonShipsToFleetBoardEvent')
  );
}

// The fleet reaches the destination picked right before, which "Misjump" and the card drawn after it isn't.
function reachedBy(previous: LogLine, line: LogLine): Record<string, unknown> | null {
  const picks = previous.entry;
  const reaches = line.entry;
  if (picks.kind !== 'ScopeLog' || picks.event !== 'ChooseDestinationEvent' || reaches.kind !== 'ScopeLog' || reaches.parentId !== picks.scopeId) {
    return null;
  }
  return shownIn(line, 'GameFact.DestinationReached');
}

const SENDS = new Set(['SendToBrigEvent', 'SendToSickbayEvent']);

// "is sent to the Brig", where the line of what sent him said so: "sends Tom Zarek to the Brig", "goes to the Brig".
function sendSaid(lines: LogLine[], line: LogLine): boolean {
  const sent = line.entry;
  const to = shownIn(line, 'PlayerFact.CharacterMoved')?.to;
  if (sent.kind !== 'ScopeLog' || !SENDS.has(sent.event ?? '') || typeof to !== 'string' || line.actor === null) {
    return false;
  }
  const place = constantLabel('Location', to);
  const at = lines.findLastIndex(
    (said) =>
      said.entry.kind === 'ScopeLog' &&
      said.entry.scopeId === sent.parentId &&
      said.checkPart === line.checkPart &&
      (said.actor === line.actor || said.words.some((part) => part.player === line.actor)) &&
      partsText(said.words).includes(place),
  );
  if (at < 0) {
    return false;
  }
  // after other lines (the hand he discards first), the line that said it can't tell the move without playing it early
  if (at === lines.length - 1) {
    lines[at] = withFacts(lines[at], line);
  }
  return true;
}

// "Galactica is hit", after the attack's roll that says "hit".
function hitSaid(previous: LogLine, line: LogLine, scopes: Scopes): boolean {
  return (
    previous.hits === true && eventOf(line) === 'DamageBattlestarEvent' && line.actor === null && line.told.length === 0 && comesOf(line, (scope) => scope.event === 'AttackGalacticaEvent', scopes)
  );
}

// The events that launch a viper by queuing the launch, whose line says it already. The Hangar Deck's says less
// ("launches in a viper"), an activation's the same, the CAG's pilot action's also that he acts again, which the action
// it grants shows: the launch's line, which names the ship, its pilot and where it goes from, takes their place.
const SAY_LESS_THAN_THE_LAUNCH = new Set(['HangarDeckEvent', 'ActivateViperEvent', 'ActivateUnmannedViperEvent', 'GrantedViperActivationEvent', 'CagPilotActionEvent']);
// The cards' and the CAG title's, which say it with the card played or the title passed: the launch joins their line.
const SAY_THE_LAUNCH = new Set(['CombatVeteranEvent', 'ProtectTheFleetEvent', 'PassCagTitleEvent']);

// Tells a launch on the line of the event that queued it, which said it: false where it is a line of its own.
function launchSaid(lines: LogLine[], line: LogLine): boolean {
  const launch = line.entry;
  if (launch.kind !== 'ScopeLog' || launch.event !== 'LaunchViperEvent') {
    return false;
  }
  // the CAG title passes first, on a line of its own ("Kara Thrace becomes CAG")
  const at = lines.findLastIndex((said) => said.entry.kind === 'ScopeLog' && said.entry.scopeId === launch.parentId);
  const said = lines[at];
  if (!said || said.actor !== line.actor || said.toldByFacts) {
    return false;
  }
  if (SAY_LESS_THAN_THE_LAUNCH.has(eventOf(said)) && at === lines.length - 1) {
    lines[at] = { ...withFacts(line, said), told: [...said.told, ...line.told], source: said.source ?? line.source, automatic: said.automatic || line.automatic };
    return true;
  }
  if (SAY_THE_LAUNCH.has(eventOf(said))) {
    lines[at] = withFacts(said, line);
    return true;
  }
  return false;
}

// The abilities and actions whose words say already that the player looks at the top card ("looks at the top Crisis
// Card"): the look they queue joins their line.
const SAY_THE_LOOK = new Set(['ReconEvent', 'HumanFleetLookAtTopCrisisCardEvent', 'HumanFleetLookAtTopDestinationCardEvent']);

function saysTheLook(previous: LogLine, line: LogLine): boolean {
  const said = previous.entry;
  const look = line.entry;
  return (
    said.kind === 'ScopeLog' &&
    look.kind === 'ScopeLog' &&
    look.event === 'LookAtTopCardEvent' &&
    look.parentId === said.scopeId &&
    SAY_THE_LOOK.has(said.event ?? '') &&
    !previous.toldByFacts &&
    previous.actor === line.actor
  );
}

/** What a line's facts change for the fleet, null where it tells anything else. */
export function fleetChanges(facts: FactProjection[]): FleetChange[] | null {
  const changes = facts.map((fact) => {
    const kind = factKind(fact);
    if (fact.kind !== 'Shown' || (kind !== 'BoardFact.ResourceDecreased' && kind !== 'BoardFact.ResourceIncreased')) {
      return null;
    }
    const { resource, amount } = fact.fact as unknown as { resource: string; amount: number };
    return { gained: kind === 'BoardFact.ResourceIncreased', resource, amount };
  });
  return changes.length > 0 && changes.every((change) => change !== null) ? changes : null;
}
