// The log as a story: the scopes and choices of the journal as lines, by turn and step, each under the player it is
// about. A choice is told by the event it picked, bookkeeping is left out, and an event whose facts say everything is
// told by them.
import { factArtCopies, isCardFace, mergedArt, recordArtCopies, type ValueArt } from '../../art/refs';
import { deckBackArt, deckPlaceArt, pilotArt, tokenArt, type ArtRef } from '../../art/images';
import {
  chosenParts,
  cardParts,
  cardType,
  constantLabel,
  countedNames,
  cylonFleetArrivesParts,
  disasterDrawnParts,
  eventParts,
  fillTemplate,
  hiddenEventParts,
  HOST_NAME,
  isPlayerEvent,
  joinParts,
  locationTraumaParts,
  LOSS_CAUSES,
  optionLabel,
  partsText,
  placeHitParts,
  playerLabel,
  playerPart,
  ragnarAnchorageParts,
  randomTraumaDiscardParts,
  rollModifiedParts,
  rollOutcomeParts,
  saysDeckPlace,
  type Share,
  type ShipMove,
  SKILL_CHECK_DISCARDED,
  skillCheckOutcomeParts,
  skillCheckTitleParts,
  sourcePart,
  STARTING_PLAYER_WORDS,
  timeAddedWords,
  startingTraumaParts,
  traumaDrawParts,
  traumaTokenParts,
  treacheryShuffledParts,
  trialTokensParts,
  unnamedSource,
  UNDO_WORDS,
  waitRevealedParts,
  withoutSubject,
  eventSource,
  type LabelContext,
  type Part,
  type RollLabel,
  type SeenToken,
} from '../../labels/describe';
import { cardsIntoSkillCheck, cardsPutBack, factKind, factSentences, namedCards, repeats, sameCard, sentenceParts, type FactContext, type Sentence } from '../../labels/facts';
import { isCylonCard, isMiracle, negativeAbility, recordNamed, skillCardColor, type SourceRef } from '../../wire/schema';
import { imprisoned, resurrectionLocation } from '../../labels/places';
import { raidersAttackParts } from '../../labels/raiderAttacks';
import { ABILITY_EFFECTS } from '../../labels/templates';
import type { FactProjection, Followup, LogEntry, ScopeLog, ShownCards, SkillCard, TimeAddedLog, UndoLog, WaitRevealedLog } from '../../wire/types';
import { pilesByPlayer, type PlayedCards } from '../skillCards';
import { addLine, fleetChanges, parts, type FleetLine, type Shared } from './joins';
import { resourceCause } from './resourceCause';

export interface LogLine {
  key: string;
  // the scope or the choice it tells
  entry: LogEntry;
  // the player it is about, named above it; null for what happens to the game
  actor: number | null;
  // the actor's character when it happened: an executed player has none until he chooses the next
  character: string | null;
  // who rolls the die it tells, where no name says it
  portrait?: number;
  // the player in its portrait was a revealed Cylon when it happened: from the line of his reveal on
  cylon?: boolean;
  // by the user in his seat instead of his character: the starting player and the choice of a character
  namesUser?: boolean;
  // the host who used one of his tools from his seat
  namedAs?: string;
  words: Part[];
  // the card or ability it comes from, when its words don't name it
  source: Part | null;
  // told by its facts alone: its event has no words of its own
  toldByFacts?: boolean;
  // the journal's facts it tells, for the cards it moves on the table
  told: FactProjection[];
  art: ArtRef[];
  automatic: boolean;
  ships?: { names: Part[]; move: ShipMove };
  shared?: Shared;
  fleet?: FleetLine;
  // it tells an attack's roll that hits
  hits?: boolean;
  roll?: RollTold;
  // it tells a raider's attack: the words for several like it
  attack?: Part[];
  // the lines that played out and that it tells in their place (`raiderAttacks.ts`)
  folded?: LogLine[];
  // the skill check it happens in, whose group of the log it shows in
  check?: CheckStory;
  // in that check: the line that only says it begins, which the group's title says; or a line of what the check did to
  // the game, which shows under its overview
  checkPart?: 'start' | 'effect';
  piles?: CheckPile[];
}

/** What a die shows, or what a card played on it once it showed (`modified`) makes of it. */
export interface RollTold {
  face: number;
  result: number;
  outcome: Part[] | null;
  modified: boolean;
}

/** A player's cards in a skill check, named by the character he played then. */
export interface CheckCards {
  player: number;
  character: string | null;
  // a revealed Cylon then
  cylon?: boolean;
  cards: SkillCard[];
}

/** How many cards went into a skill check face down at once, by who put them in: nobody for the Destiny cards. */
export interface CheckCount {
  player: number | null;
  character: string | null;
  cylon?: boolean;
  count: number;
}

/** A skill check's matching or not matching pile, its cards by who put them in face up; the rest under nobody. */
export interface CheckPile {
  matching: boolean;
  cards: (Omit<CheckCards, 'player'> & { player: number | null })[];
}

/**
 * The piles that hold cards, each card under the player who put it in face up ("Investigative Committee") and the
 * others under nobody (`pilesByPlayer`).
 */
export function checkPiles(matching: SkillCard[], notMatching: SkillCard[], faceUp: CheckCards[]): CheckPile[] {
  const named = (groups: PlayedCards<SkillCard>[]) =>
    groups.map((group) => {
      const by = faceUp.find((one) => one.player === group.player);
      return { ...group, character: by?.character ?? null, cylon: by?.cylon };
    });
  const [matchingBy, notMatchingBy] = pilesByPlayer([matching, notMatching], faceUp);
  return [
    { matching: true, cards: named(matchingBy) },
    { matching: false, cards: named(notMatchingBy) },
  ].filter((pile) => pile.cards.length > 0);
}

/**
 * The face-down cards of a skill check by who put them in, the ones nobody played first: the placements as far as the
 * count holds them, in the order they came, and what it holds beyond them by nobody. A player who put cards in twice
 * ("Fast Learner") has them together.
 */
export function faceDownBy(placed: readonly CheckCount[], count: number): CheckCount[] {
  const groups: CheckCount[] = [];
  const add = (one: CheckCount) => {
    const own = groups.find((group) => group.player === one.player);
    if (own) {
      own.count += one.count;
    } else {
      groups.push({ ...one });
    }
  };
  let left = count;
  for (const one of placed) {
    if (one.count > left) {
      break;
    }
    left -= one.count;
    add(one);
  }
  if (left > 0) {
    add({ player: null, character: null, count: left });
  }
  return [...groups.filter((group) => group.player === null), ...groups.filter((group) => group.player !== null)];
}

/**
 * A skill check as the viewer saw it, from the facts of its scopes: the log groups its lines under its title, and once
 * it is over folds them into what it came to. Its cards are the ones that counted, as they lay when the result was
 * determined: the check's end takes them all out to discard them.
 */
export interface CheckStory {
  // the scope that started it
  key: string;
  title: Part[];
  // its end came, or the game ended in it
  over: boolean;
  // the character a location's check is about
  target: { player: number; character: string | null; cylon?: boolean } | null;
  // the cards played before it, as a tiebreak left them, by who played them
  before: CheckCards[];
  // the cards put in face up ("Investigative Committee"), by who put them in, which name the players of the piles' cards
  faceUp: CheckCards[];
  // the cards put in face down, as they went in: a player's from his hand, the others (the Destiny deck's, Reckless's
  // Treachery cards) by nobody
  faceDown: CheckCount[];
  matching: SkillCard[];
  notMatching: SkillCard[];
  // the interrupt cards played in its windows, before its result took effect
  interrupts: CheckCards[];
  strength: number | null;
  result: string | null;
  // the result, and what changed it: Change of Plans replaced a pass, Iron Will prevented a fail
  outcome: Part[] | null;
}

export interface StepStory {
  // the step the lines happen in, null before the first step of a turn
  step: string | null;
  // when the step began, null without a time: a game's entries stored before their times were
  at: string | null;
  lines: LogLine[];
}

export interface TurnStory {
  // 0 for the setup
  turn: number;
  // the current player of the turn, and his character when it started
  player: number | null;
  character: string | null;
  steps: StepStory[];
}

// A line before the story knows the character its actor played then.
type StoryLine = Omit<LogLine, 'character'>;

// Events told by their facts alone: the steps, the mechanics of a skill check, the rolls, what a card's or a roll's
// result did. Their words would only say that something happens; the facts say what.
const TOLD = new Set([
  'StartTurnEvent',
  'ReceiveSkillsStepEvent',
  'ReceiveSkillCardsEvent',
  'MovementStepEvent',
  'ActionStepEvent',
  'CrisisStepEvent',
  'ActivateCylonShipsStepEvent',
  'PrepareForJumpStepEvent',
  'DiscardStepEvent',
  'EndOfMovementStepEvent',
  'EndOfMovementAbilitiesEvent',
  'EndOfActionStepEvent',
  'ReturnToCrisisStepEvent',
  'EndCapricaCrisisEvent',
  'ChangeOfPlansDrawEvent',
  'EndTurnEvent',
  'ResetActingPlayerEvent',
  'MakeSkillCheckEvent',
  'PlayFromDestinyDeckEvent',
  'RevealCardsBeforeSkillCheckEvent',
  'ResolveCardsBeforeSkillCheckEvent',
  'ResolveRevealedCardsEvent',
  'ResolveConsequencesEvent',
  'TotalSkillCheckStrengthEvent',
  'DetermineSkillCheckResultEvent',
  'ResolveSkillCheckResultEvent',
  'ResolveSkillCheckFailRestEvent',
  'DrawAndResolveRecklessCardsEvent',
  'ABetterMachineEvent',
  'ASecondChanceEvent',
  'BaitEvent',
  'DradisContactEvent',
  'IronWillEvent',
  'InstallUpgradesEvent',
  'PersonalVicesEvent',
  'RedTapeEvent',
  'TrustInstinctsEvent',
  'ViolentOutburstsEvent',
  'RollDieEvent',
  'OpenInterruptWindowEvent',
  'ReopenInterruptWindowEvent',
  'CloseInterruptWindowEvent',
  'DetermineNextPresidentEvent',
  'DetermineNextAdmiralEvent',
  'DetermineNextCagEvent',
  'MakePresidentEvent',
  'MakeAdmiralEvent',
  'MakeCagEvent',
  'LoseResourceEvent',
  'GainResourceEvent',
  'IncreaseJumpPreparationEvent',
  'DecreaseJumpPreparationEvent',
  'ResetJumpPreparationEvent',
  'AdvancePursuitTrackEvent',
  'ActivateRaiderEvent',
  'ActivateHeavyRaidersAndCenturionsEvent',
  'ActivateCylonBasestarEvent',
  'ActivateCylonBasestarsEvent',
  'ActivateRaidersEvent',
  'DamageHumanFighterEvent',
  'DamageGalacticaEvent',
  'DamagePegasusEvent',
  'DamageBasestarEvent',
  'DestroyCenturionEvent',
  'DestroyHeavyRaiderEvent',
  'DestroyRaidersEvent',
  'DestroyRaptorEvent',
  'DestroyCivilianShipEvent',
  // one ship per scope, each queuing the rest: its words would count 2, then 1 more
  'DrawAndDestroyCivilianShipsEvent',
  'MoveCivilianShipEvent',
  'ShuffleCivilianShipIntoDeckEvent',
  'SendToBrigEvent',
  'SendToSickbayEvent',
  'LetCrisisCardStandEvent',
  'ResolveCrisisCardEvent',
  'ResolveCrisisSectionEvent',
  'ResolveDifferentPathEvent',
  'ResolveCrisisSectionThenEvent',
  'ResolveCrisisRollEvent',
  'DiscardPlayedQuorumCardEvent',
  'DiscardPlayedMutinyCardEvent',
  'RemoveMutinyCardFromGameEvent',
  'DiscardSuperCrisisCardEvent',
  'ResolveDestinationCardEvent',
  'ObjectiveInstructionsEvent',
  'KeepCrisisCardInPlayEvent',
  'FinishSleeperAgentPhaseEvent',
  'DiscardTraumaEvent',
  // a secret event comes without its fields, also to its own player: the fact names whom he bans
  'BanCharacterEvent',
  'RevealBansEvent',
]);

// The lines that name a player by his user: "User123 chooses William Adama" names the character he chooses, and before
// that he bans some without having any.
const NAMES_USER = new Set(['SelectCharacterEvent', 'BanCharacterEvent', 'RevealBansEvent']);

// What a card's or a die's result did, a Crisis Card's pass or fail
const TOLD_NAME = /(Result|Pass|Fail|FailResult)Event$/;

// Why an event told by its facts happens, where they don't say: the Treachery cards drawn into a skill check because a
// Reckless card was played before it, by the word of the turn panel's chip for it, and what a card does once the check's
// strength is totaled, long after it took effect and maybe left the check ("Quick Thinking")
const TOLD_SOURCES: Record<string, SourceRef> = {
  DrawAndResolveRecklessCardsEvent: { enum: 'SkillCheckEffect', constant: 'RECKLESS' },
  IronWillEvent: { enum: 'SkillCardType', constant: 'IRON_WILL' },
  InstallUpgradesEvent: { enum: 'SkillCardType', constant: 'INSTALL_UPGRADES' },
  ASecondChanceEvent: { enum: 'SkillCardType', constant: 'A_SECOND_CHANCE' },
};

// The option of a miracle ability's offer that doesn't use it, where it isn't a pass: what happens anyway, which a
// choice picks only there. "Secret Destiny" lets the Crisis Card resolve, "Moral Compass" the option or the different
// path stand, "Modifications" the card's activation icon (`CrisisCardFollowups.activation`).
const MIRACLE_UNUSED = new Set([
  'LetCrisisCardStandEvent',
  'ResolveCrisisCardEvent',
  'ResolveCrisisSectionEvent',
  'ResolveDifferentPathEvent',
  'ActivateRaidersEvent',
  'LaunchRaidersEvent',
  'ActivateHeavyRaidersAndCenturionsEvent',
  'ActivateCylonBasestarsEvent',
]);

function leavesMiracleUnused(event: Record<string, unknown>): boolean {
  // "Escort" lets the civilian ship be destroyed; a player's choice of the ship to destroy comes before the offer
  return MIRACLE_UNUSED.has(String(event.kind)) || (event.kind === 'DestroyCivilianShipEvent' && event.escortOffered === true);
}

// Events about no player that say something even when they change nothing yet: an attack before its roll, a hit
// before its damage, an ability of a skill check before what it does.
const KEEP_EMPTY = new Set([
  'JumpingTheFleetEvent',
  'AttackGalacticaEvent',
  'AttackViperEvent',
  'DamageBattlestarEvent',
  'ResolveSkillCheckAbilityEvent',
  'ActivateRaiderAreaEvent',
  'DestroyCivilianShipsEvent',
  'DamageVipersEvent',
  'SleeperAgentPhaseEvent',
  'EndGameEvent',
  'CylonsWinEvent',
  'DestroyPegasusEvent',
]);

// Effects on several ships that take them one at a time, each queuing the rest as the same event with one less or with
// the ships done so far: the first says what the effect does ("2 vipers are damaged", "moves civilian ships"), the rest
// would count down to 0 or say it again after each ship.
const ONE_AT_A_TIME = new Set(['DamageVipersEvent', 'DestroyCivilianShipsEvent', 'ArrangeCivilianShipsEvent']);

// The first event of an option that ends with the rest of the one-at-a-time effect that offers it, e.g. Dee's move of a
// civilian ship and then the moves left; null for any other option.
function firstOfOneAtATime(option: Followup | null | undefined, offeredBy: ScopeLog | undefined): Record<string, unknown> | null {
  const parts = option?.kind === 'AllOf' ? (option.followups ?? []) : [];
  const [head, last] = [parts[0], parts[parts.length - 1]];
  const kind = offeredBy?.event ?? '';
  if (parts.length < 2 || head?.kind !== 'Single' || last?.kind !== 'Single' || !ONE_AT_A_TIME.has(kind) || last.event?.kind !== kind) {
    return null;
  }
  return head.event as unknown as Record<string, unknown> | null;
}

// What only lets a player act: a move or an action granted, and "Command", which activates 2 unmanned vipers. What he does
// with it tells it, tagged with what let him, so one who passes leaves no trace of it.
const LETS_ACT = new Set(['GrantEvent', 'CommandEvent']);
// The grant whose tag says nothing new: "takes another action" is the line above.
const UNTAGGED_GRANTS = new Set(['MAINTENANCE_ENGINEER']);

// The part that names what let the player act in a scope: the nearest scope above it, but for those without a line.
function letActBy(entry: ScopeLog, scopes: ReadonlyMap<number, ScopeLog>, untold: ReadonlySet<number>, context: FactContext): { player: number; source: Part } | null {
  let scope = scopes.get(entry.parentId);
  while (scope && untold.has(scope.scopeId) && !LETS_ACT.has(scope.event ?? '')) {
    scope = scopes.get(scope.parentId);
  }
  const details = scope?.details as unknown as { playerNumber: number; grantedBy?: string } | null | undefined;
  if (!scope || !details || !untold.has(scope.scopeId) || !LETS_ACT.has(scope.event ?? '') || UNTAGGED_GRANTS.has(details.grantedBy ?? '')) {
    return null;
  }
  const source: SourceRef | null = scope.event === 'CommandEvent' ? { enum: 'Location', constant: 'COMMAND' } : eventSource(scope.event ?? '', details);
  return source ? { player: details.playerNumber, source: sourcePart(source, context) } : null;
}

function withLetActBy(lines: StoryLine[], allowed: { player: number; source: Part } | null): StoryLine[] {
  const at = allowed ? lines.findIndex((line) => line.actor === allowed.player && !line.toldByFacts) : -1;
  if (!allowed || at < 0 || lines[at].source || partsText(lines[at].words).includes(allowed.source.text)) {
    return lines;
  }
  return lines.map((line, index) => (index === at ? { ...line, source: allowed.source } : line));
}

// The order of the moves and actions granted at once ("Executive Order"), which the moves and actions tell.
function onlyGrants(option: Followup | null | undefined): boolean {
  return onlyOf(option, GRANTS);
}

function onlyOf(option: Followup | null | undefined, events: ReadonlySet<string>): boolean {
  const options = option?.kind === 'AllOf' ? (option.followups ?? []) : [];
  return options.length > 0 && options.every((one) => one?.kind === 'Single' && events.has(one.event?.kind ?? ''));
}

const GRANTS = new Set(['GrantEvent']);
// An option of these alone says what the fleet loses and gains, which its line tells as it comes ("A Civilian Convoy").
const FLEET_CHANGES = new Set(['LoseResourceEvent', 'GainResourceEvent']);

// Events about a player that only ask him something: the answer is the story, unless they changed something.
const ASKS = new Set([
  'DetermineSkillCheckAbilitiesOrderEvent',
  'ReplaceMutinousPresidentEvent',
  'GiveTitlesToNextInLineEvent',
  'ViperActivationRoundEvent',
  'UnmannedViperRoundEvent',
  'OrganizedNextEvent',
  'ResolveFinalFiveCardsEvent',
  'ForcedDiscardEvent',
  'OweDiscardEvent',
  'OweDrawEvent',
  'PaidDiscardEvent',
  'ReluctantDiscardEvent',
  // where "Meticulous" may take him elsewhere, it asks where he goes
  'ReturnToResurrectionShipEvent',
]);

// Whether an event finds nothing left to do: the Infiltration it ends is over, or whom it sends to the "Brig" is in it or
// in "Detention" already, a revealed Cylon, or executed since ("Kleptomania" went with his character).
function comesTooLate(kind: string, player: number | null, facts: FactProjection[], context: FactContext): boolean {
  if (kind === 'EndInfiltrationEvent') {
    return facts.length === 0;
  }
  if (player === null || (kind !== 'SleeperAgentEvent' && kind !== 'KleptomaniaBrigEvent')) {
    return false;
  }
  const character = context.characterOf?.(player);
  const replaced = kind === 'KleptomaniaBrigEvent' && !!character && negativeAbility(character) !== 'KLEPTOMANIA';
  return replaced || !!context.revealedCylon?.(player) || imprisoned(context.locationOf?.(player));
}

// The facts that change the table, told before the rest, which is mechanics (cards drawn and discarded, decks
// shuffled).
const STORY = new Set([
  'BoardFact.ResourceDecreased',
  'BoardFact.ResourceIncreased',
  // spends Preventive Policy's armor, and is told before the rest of the loss it saved from
  'GameFact.LossReduced',
  'BoardFact.LocationDamaged',
  'BoardFact.LocationRepaired',
  'BoardFact.PegasusDestroyed',
  'BoardFact.JumpPreparationIncreased',
  'BoardFact.JumpPreparationDecreased',
  'BoardFact.JumpPreparationReset',
  'BoardFact.BoardingPartyAdvanced',
  'BoardFact.PursuitAdvanced',
  // told before the basestar its third damage destroys
  'ShipFact.BasestarDamageAttached',
  'GameFact.DieRolled',
  'GameFact.DieRollReplaced',
  'GameFact.DieRollCardPlayed',
  'GameFact.CrisisCardPlayed',
  'GameFact.DestinationReached',
  'GameFact.GameEnded',
  'GameFact.TurnEndedEarly',
  'GameFact.NukeDiscarded',
  'PlayerFact.CharacterMoved',
  'PlayerFact.CharacterRemoved',
  'PlayerFact.LoyaltyCardRevealed',
  'PlayerFact.FinalFiveCardShown',
  'PlayerFact.MotiveCardRevealed',
  'PlayerFact.AbilityUsed',
  'SkillCheckFact.SkillCheckStarted',
  'SkillCheckFact.DifficultyAdjusted',
  'SkillCheckFact.TotalStrengthDetermined',
  'SkillCheckFact.ResultDetermined',
  'TitleFact.PresidentAssigned',
  'TitleFact.AdmiralAssigned',
  'TitleFact.CagAssigned',
  'TitleFact.QuorumCardPutInPlay',
  'InterruptFact.InterruptCardResolved',
  'InterruptFact.InterruptCardReturned',
  'InterruptFact.RollAbilityResolved',
  'InterruptFact.RollAbilityWithdrawn',
]);

// The answers of several players at once, told by what follows them: the close of an interrupt window, and the reveal of
// the cards played before a skill check, each says what each player played, and the draws and discards everyone picked
// follow, one by one, but for a draw whose cards come with the pick (drawsAtOnce).
const TOLD_AFTER = new Set(['PlayInterruptCardEvent', 'UseRollAbilityEvent', 'PlayCardsBeforeSkillCheckEvent', 'PickDrawEvent', 'PickDiscardEvent']);

function drawsAtOnce(kind: string, facts: FactProjection[]): boolean {
  return kind === 'PickDrawEvent' && facts.some((fact) => factKind(fact) === 'PlayerFact.CardsGained');
}

// An interrupt card that goes back to the hand in a tiebreak, told on its own line as the window's other cards are.
function returnsInterruptCard(one: Sentence): boolean {
  return one.facts.some((fact) => factKind(fact) === 'InterruptFact.InterruptCardReturned');
}

const RESOURCE_LOST = 'BoardFact.ResourceDecreased';
// "The fleet loses 1 morale", without a word why; what Preventive Policy saves names it
const CHANGES = new Set([RESOURCE_LOST, 'BoardFact.ResourceIncreased']);
const RESOURCES = new Set([...CHANGES, 'GameFact.LossReduced']);

// What the fleet gains or loses is told on its own line: "is executed", then "The fleet loses 1 morale", also when a
// civilian ship that carried nothing is destroyed: "The fleet loses nothing".
function changesResource(one: Sentence): boolean {
  return one.nothingLost === true || one.facts.some((fact) => RESOURCES.has(factKind(fact)));
}

// The Loyalty Cards a player reveals where his event doesn't name them: an executed human's, all of them (rule 7.1).
// Who was a Cylon and who wasn't is never only under a line.
function revealsLoyaltyCards(one: Sentence): boolean {
  return one.facts.some((fact) => factKind(fact) === 'PlayerFact.LoyaltyCardRevealed');
}

// The trauma tokens an executed human or an eliminated player discards (rules 7.6, 15.4.1.1), which his event doesn't say.
function losesTrauma(one: Sentence, kind: string): boolean {
  return (kind === 'ExecuteEvent' || kind === 'EliminatePlayerEvent') && one.facts.some((fact) => factKind(fact) === TRAUMA_DISCARDED);
}

// Told on a line of its own after the line of its scope.
function toldApart(one: Sentence): boolean {
  return returnsInterruptCard(one) || changesResource(one) || revealsLoyaltyCards(one) || abilityUses(one.facts).some(hasEffect);
}

interface AbilityUse {
  playerNumber: number;
  ability: string;
}

function abilityUses(facts: FactProjection[]): AbilityUse[] {
  return facts.flatMap((fact) => (fact.kind === 'Shown' && factKind(fact) === 'PlayerFact.AbilityUsed' ? [fact.fact as unknown as AbilityUse] : []));
}

function hasEffect(use: AbilityUse): boolean {
  return use.ability in ABILITY_EFFECTS;
}

// The abilities that queue an event, by the ones whose line names them: a hand discarded, a card drawn.
const SKILL_CARD_DISCARDS = new Set(['DiscardSkillCardsEvent', 'DiscardAllSkillCardsEvent']);
const NAMED_BY_THE_NEXT: Record<string, ReadonlySet<string>> = {
  ALCOHOLIC: SKILL_CARD_DISCARDS,
  LIES_AND_SECRETS: SKILL_CARD_DISCARDS,
  MORAL_DILEMMA: SKILL_CARD_DISCARDS,
  DISREPUTABLE: new Set(['DrawMutinyCardEvent']),
};

// The abilities whose scope shows what they do, a character or a ship that moves: that line names them.
const NAMED_BY_THE_MOVE = new Set(['STRANDED', 'FORCED_TO_EJECT']);

function namedElsewhere(use: AbilityUse): boolean {
  return use.ability in NAMED_BY_THE_NEXT || NAMED_BY_THE_MOVE.has(use.ability);
}

// "For Love" is asked about a discard before it happens.
const ASKED_FOR_LOVE = new Set(['ForcedDiscardEvent', 'ForLoveEvent']);

// The player's ability that queued the event.
function queuingAbility(entry: ScopeLog, player: number, scopes: ReadonlyMap<number, ScopeLog>): string | null {
  let scope = scopes.get(entry.parentId);
  while (scope && ASKED_FOR_LOVE.has(scope.event ?? '')) {
    scope = scopes.get(scope.parentId);
  }
  const queued = abilityUses(scope?.facts ?? []).find((use) => use.playerNumber === player && NAMED_BY_THE_NEXT[use.ability]?.has(entry.event ?? ''));
  return queued?.ability ?? null;
}

// The ability a line of a scope's facts comes from: the one whose effect it tells, or the one that made the move.
function abilityOf(one: Sentence, scope: FactProjection[]): string | null {
  const told = abilityUses(one.facts).find(hasEffect);
  if (told) {
    return told.ability;
  }
  const kinds = one.facts.map(factKind);
  const moved = (use: AbilityUse) => (one.subject === use.playerNumber && kinds.includes('PlayerFact.CharacterMoved')) || kinds.includes('ShipFact.ShipMoved');
  return abilityUses(scope).find((use) => NAMED_BY_THE_MOVE.has(use.ability) && moved(use))?.ability ?? null;
}

function abilityPart(ability: string, context: FactContext): Part {
  return sourcePart({ enum: 'CharacterAbility', constant: ability }, context);
}

// The place a location's hit or a character's injury happens at, which the line of a choice of the damage doesn't name
// ("has Galactica take the damage"): told on a line of its own unless its words name it ("chooses to damage the
// Armory", "goes to Sickbay to destroy …").
function placeHitOrInjured(one: Sentence): string | null {
  for (const fact of one.facts) {
    const shown = fact.kind === 'Shown' ? (fact.fact as unknown as { kind: string; location?: string; to?: string | null }) : null;
    if (shown?.kind === 'BoardFact.LocationDamaged') {
      return shown.location ?? null;
    }
    if (shown?.kind === 'PlayerFact.CharacterMoved' && shown.to === 'SICKBAY') {
      return shown.to;
    }
  }
  return null;
}

// Events whose words say only which ship is hit: a ship their scope destroys gets a line of its own ("The nuke hits
// Basestar", then "Basestar is destroyed").
const SAY_ONLY_THE_HIT = new Set(['NukeBasestarEvent']);

// The characters the host banned would stand on "The game is set up" as if they were in it.
const LOG_VALUE_ART: ValueArt = (value, component) => {
  if (component.name === 'bannedCharacters') {
    return [];
  }
  const pilot = component.name === 'pilot' && component.type.t === 'enum' && component.type.name === 'Character' ? pilotArt(value as string) : null;
  return pilot ? [pilot] : undefined;
};

// A Final Five card that an execution reveals gets a line of its own: the card says why every other player discards 2
// Skill Cards next (rule 5.4.1.2). The event of a card seen by another player names it already, and so does the line of
// the executed player's Loyalty Cards (a journal from before he revealed them has none).
function revealsUnnamedFinalFive(one: Sentence, named: unknown[]): boolean {
  const removed = one.facts.some((fact) => factKind(fact) === 'DeckFact.CardsRemovedFromGame' && fact.kind === 'Shown' && (fact.fact as unknown as { deck: string }).deck === 'LOYALTY');
  return removed && one.given.length > 0 && !one.given.every((card) => named.some((other) => sameCard(card, other)));
}

/** Whether a fact changes the table: a ship that is destroyed, damaged or launched does. */
export function isStoryFact(fact: FactProjection): boolean {
  const kind = factKind(fact);
  if (kind === 'ShipFact.ShipMoved' && fact.kind === 'Shown') {
    const ship = fact.fact as unknown as { from: string | null; to: string | null };
    // a civilian ship drawn from the deck is destroyed, one placed from it only appears
    const placed = ship.from === 'CIVILIAN_DECK' && ship.to !== 'REMOVED';
    return ship.to !== ship.from && ship.to !== 'CYLON_FLEET_SPACE' && ship.from !== 'HUMAN_SUPPLY' && !placed;
  }
  return STORY.has(kind);
}

// A die roll as its facts so far leave it, as the table's turn panel shows it (DieRoll in core): what it is for, the
// face, the cards played on it and what they come to.
interface RollState extends RollLabel {
  modifier: number;
  // "Longshot" set a face that nothing modifies
  fixed: boolean;
  // the player who rolls it
  roller: number | null;
}

const DIE_SHOWN = new Set(['GameFact.DieRolled', 'GameFact.DieRollReplaced']);

function followRoll(roll: RollState | null, entry: ScopeLog): RollState | null {
  let next = roll;
  for (const fact of entry.facts ?? []) {
    const shown = fact.kind === 'Shown' ? (fact.fact as unknown as Record<string, unknown>) : null;
    switch (shown?.kind) {
      case 'GameFact.DieRollStarted': {
        const rollFor = shown.rollFor as RollLabel | null;
        next = { kind: rollFor?.kind, source: rollFor?.source, steps: rollFor?.steps ?? null, value: null, modifier: 0, fixed: false, roller: (shown.roller as number | null | undefined) ?? null };
        break;
      }
      // whoever plays "Best of the Best" rolls it, not the player who attacks
      case 'GameFact.DieRollerChanged':
        next = next && { ...next, roller: shown.playerNumber as number };
        break;
      case 'GameFact.DieRollCardPlayed':
        // "Best of the Best": the result is how many raiders it destroys, not an outcome of the attack's
        next = next && { ...next, modifier: next.modifier + (shown.modifier as number), steps: shown.card === 'BEST_OF_THE_BEST' ? null : next.steps };
        break;
      case 'GameFact.DieRolled':
        // a journal from before the rolls named their player: the acting one, whose scope the roll is
        next = next && { ...next, value: shown.value as number, roller: next.roller ?? entry.actor };
        break;
      case 'GameFact.DieRollReplaced':
        next = next && { ...next, value: shown.value as number, fixed: shown.fixed as boolean, roller: next.roller ?? entry.actor };
        break;
    }
  }
  if (!next || next.value === null || next.value === undefined) {
    return next;
  }
  const result = next.fixed ? next.value : Math.min(HIGHEST_ROLL, Math.max(LOWEST_ROLL, next.value + next.modifier));
  return { ...next, result, outcome: next.steps ? next.steps.filter((step) => step <= result).length : null };
}

const ATTACK_HITS = 'hit';

const LOWEST_ROLL = 1;
const HIGHEST_ROLL = 8;

// A card played on the roll once the die shows ("Calculations") gets a line of what the roll comes to then, after its
// play; one that rerolls it ("Evasive Maneuvers") doesn't, as the new die's line says it.
function withRoll(lines: StoryLine[], roll: RollState, rolledBefore: boolean, entry: ScopeLog, key: string, context: FactContext): StoryLine[] {
  const portrait = roll.roller ?? undefined;
  const outcome = rollOutcomeParts(roll, context);
  const hits = partsText(outcome ?? []) === ATTACK_HITS;
  const told = (modified: boolean): RollTold | undefined =>
    typeof roll.value === 'number' ? { face: roll.value, result: roll.result ?? roll.value, outcome, modified } : undefined;
  const pictured = lines.map((line) => (line.told.some((fact) => DIE_SHOWN.has(factKind(fact))) ? { ...line, portrait, hits, roll: told(false) } : line));
  const facts = entry.facts ?? [];
  const played = facts.flatMap((fact) => (fact.kind === 'Shown' && factKind(fact) === 'GameFact.DieRollCardPlayed' ? [(fact.fact as unknown as { card: string }).card] : []));
  const changed = rolledBefore && played.length > 0 && !played.includes('EVASIVE_MANOEUVRES') && !facts.some((fact) => DIE_SHOWN.has(factKind(fact)));
  if (!changed) {
    return pictured;
  }
  return [...pictured, { entry, automatic: false, key, actor: null, portrait, words: rollModifiedParts(roll, context), source: null, told: [], art: [], hits, roll: told(true) }];
}

function shownFact(entry: LogEntry, kind: string): Record<string, unknown> | null {
  if (entry.kind !== 'ScopeLog') {
    return null;
  }
  const found = (entry.facts ?? []).find((fact) => fact.kind === 'Shown' && fact.fact?.kind === kind);
  return found?.kind === 'Shown' ? (found.fact as unknown as Record<string, unknown>) : null;
}

// What the current player decides by events that name nobody, told under his name whether he chose or not: the tiebreaks
// (the cards he keeps when two conflict, before a skill check or in an interrupt window, who rerolls first, and the order
// of "Change of Plans" and "Intolerant") and the card he takes with "Quick Thinking".
const DECIDED_BY_CURRENT_PLAYER = new Set([
  'TiebreakCardsBeforeSkillCheckEvent',
  'TiebreakInterruptCardsEvent',
  'FirstRerollEvent',
  'OrderChangeOfPlansEvent',
  'QuickThinkingEvent',
]);

// The facts that give a title, borrowed for a turn ("Manipulative") and given back too.
const TITLES_ASSIGNED: Record<string, string> = { 'TitleFact.PresidentAssigned': 'PRESIDENT', 'TitleFact.AdmiralAssigned': 'ADMIRAL', 'TitleFact.CagAssigned': 'CAG' };

const CHARACTER_SELECTED = 'PlayerFact.CharacterSelected';
const CHARACTER_REMOVED = 'PlayerFact.CharacterRemoved';

// The character a fact gives its player, or takes from him (null, an execution's).
export function characterChange(fact: FactProjection): { playerNumber: number; character: string | null } | null {
  const kind = factKind(fact);
  const played = fact.kind === 'Shown' ? (fact.fact as unknown as { playerNumber: number; character: string }) : null;
  if (played && kind === CHARACTER_SELECTED) {
    return { playerNumber: played.playerNumber, character: played.character };
  }
  return played && kind === CHARACTER_REMOVED ? { playerNumber: played.playerNumber, character: null } : null;
}

/** The player a fact reveals as a Cylon, who stays one for the rest of the game. */
export function cylonRevealed(fact: FactProjection): number | null {
  if (fact.kind !== 'Shown' || factKind(fact) !== 'PlayerFact.LoyaltyCardRevealed') {
    return null;
  }
  const { playerNumber, card } = fact.fact as unknown as { playerNumber: number; card: string };
  return isCylonCard(card) ? playerNumber : null;
}

function followCharacters(characters: Map<number, string>, facts: FactProjection[]) {
  for (const fact of facts) {
    const change = characterChange(fact);
    if (change?.character) {
      characters.set(change.playerNumber, change.character);
    } else if (change) {
      characters.delete(change.playerNumber);
    }
  }
}

// What the facts so far say of where the characters stand, which decides where one is sent: on New Caprica "Detention" is
// the "Brig". "Bomb on Colonial 1" alone moves its characters to "Sickbay" without a fact of theirs.
interface Places {
  standing: Map<string, string>;
  // the ship of each character who pilots one
  piloting: Map<string, number>;
  galacticaAway: boolean;
  hubDestroyed: boolean;
}

function followPlaces(places: Places, facts: FactProjection[]) {
  for (const fact of facts) {
    if (fact.kind !== 'Shown' || !fact.fact) {
      continue;
    }
    const shown = fact.fact as unknown as Record<string, unknown>;
    const character = shown.character as string;
    switch (shown.kind) {
      case 'PlayerFact.CharacterMoved':
        places.standing.set(character, shown.to as string);
        places.piloting.delete(character);
        break;
      case 'PlayerFact.CharacterRemovedFromBoards':
      case 'PlayerFact.CharacterRemoved':
        places.standing.delete(character);
        places.piloting.delete(character);
        break;
      case 'ShipFact.PilotChanged':
        if (shown.pilot) {
          places.piloting.set(shown.pilot as string, shown.shipId as number);
        }
        break;
      case 'NewCapricaFact.PhaseStarted':
        places.galacticaAway = true;
        break;
      case 'NewCapricaFact.GalacticaReturned':
        places.galacticaAway = false;
        break;
      case 'BoardFact.CylonOverlayFlipped':
        places.hubDestroyed = true;
        break;
    }
  }
}

const CHECK_STARTED = 'SkillCheckFact.SkillCheckStarted';
const CHECK_ENDED = 'SkillCheckFact.SkillCheckEnded';
const GAME_ENDED = 'GameFact.GameEnded';

// A skill check while the story follows it.
interface CheckState {
  story: CheckStory;
  type: string | null;
  // its result is determined: its cards counted, and the piles as they lie now are the ones that counted
  decided: boolean;
  // its result takes effect: an interrupt card played from here on is part of that (on a die roll)
  resolving: boolean;
  failPrevented: boolean;
  passReplaced: boolean;
}

function openCheck(key: string, entry: ScopeLog, context: FactContext): CheckState {
  const type = (shownFact(entry, CHECK_STARTED)?.type as string | null | undefined) ?? null;
  return {
    story: { key, title: skillCheckTitleParts(type, context), over: false, target: null, before: [], faceUp: [], faceDown: [], matching: [], notMatching: [], interrupts: [], strength: null, result: null, outcome: null },
    type,
    decided: false,
    resolving: false,
    failPrevented: false,
    passReplaced: false,
  };
}

// A line that tells its event says what started the check, though it records nothing else: the top of a Crisis Card
// chosen, or "Moral Compass" changing that choice.
function onlyStarts(line: StoryLine): boolean {
  return line.toldByFacts === true && line.told.length > 0 && line.told.every((fact) => factKind(fact) === CHECK_STARTED);
}

// A line in the check under way: one of what the check did to the game, unless it only runs the check.
function inCheck(line: StoryLine, state: CheckState | null): StoryLine {
  if (!state) {
    return line;
  }
  return { ...line, check: state.story, checkPart: line.checkPart ?? (runsCheck(line, state) ? undefined : 'effect') };
}

// The steps of a skill check, which its overview tells or whose effects have lines of their own.
const CHECK_STEPS = new Set([
  // "Played before", as a tiebreak left them
  'RevealCardsBeforeSkillCheckEvent',
  'TiebreakCardsBeforeSkillCheckEvent',
  // what holds for the whole check: "Inspirational Leader"
  'ResolveCardsBeforeSkillCheckEvent',
  // the piles, and who put no card in: a line among all the check's lines, as the cards a player put in
  'PlayCardsIntoSkillCheckEvent',
  'PlayFromDestinyDeckEvent',
  'ShuffleAndDivideCardsEvent',
  // "Dradis Contact takes effect"
  'ResolveSkillCheckAbilityEvent',
  // the Treachery cards Reckless draws and discards, whose abilities take effect
  'DrawAndResolveRecklessCardsEvent',
  // "Interrupts"
  'TiebreakInterruptCardsEvent',
  // "Strength" and "Result"
  'TotalSkillCheckStrengthEvent',
  'DetermineSkillCheckResultEvent',
  'PoliticalProwessEvent',
  'EndSkillCheckEvent',
]);

// Cards that go into a skill check's piles, from a hand or a deck, or are shown there: the piles show them.
const INTO_CHECK = new Set(['PlayerFact.CardsLost', 'DeckFact.CardsDrawn', 'SkillCheckFact.CardsPlaced', 'SkillCheckFact.CardsShown', 'SkillCheckFact.CardsDrawn', 'SkillCheckFact.CardsDivided']);

// A deck drawn from, stacked or shuffled for a skill check: the Destiny deck refilled, the cards Trust Instincts draws.
const DECK_WORK = new Set(['DeckFact.CardsDrawn', 'DeckFact.CardsAddedOnTop', 'DeckFact.DeckShuffled']);

const PASS_REPLACED = 'SkillCheckFact.PassResultReplaced';

/**
 * Whether a line only runs the skill check, so that it doesn't show under the check's overview: one of its steps, cards
 * played into it, decks that feed it, the interrupt cards played in its windows and a choice the viewer doesn't see,
 * what comes of which has lines of its own. A title that changes hands and a character sent to the Brig always show.
 */
function runsCheck(line: StoryLine, state: CheckState): boolean {
  const kinds = line.told.map(factKind);
  const all = (set: Set<string>) => kinds.length > 0 && kinds.every((kind) => set.has(kind));
  if (changesTitleOrBrig(line)) {
    return false;
  }
  if (line.entry.kind === 'ChoiceLog') {
    return !line.entry.option;
  }
  if (line.entry.kind !== 'ScopeLog') {
    return false;
  }
  if (CHECK_STEPS.has(line.entry.event ?? '')) {
    return true;
  }
  // "puts 2 cards into the skill check", Fast Learner's cards, Force Their Hand's face-up card
  if (all(INTO_CHECK) && kinds.some((kind) => kind.startsWith('SkillCheckFact.'))) {
    return true;
  }
  // told by these facts alone, about nobody: an event that says what they come to ("2 Treachery cards are shuffled into
  // the Destiny deck") shows, and so does a player's choice of them ("has Galactica take the damage")
  if (line.actor === null && line.toldByFacts && all(DECK_WORK)) {
    return true;
  }
  // "Change of Plans" and the pass it replaces, "Declare Emergency": the overview's interrupts and result; a card played
  // on a roll of what the result does shows
  const played = (kind: string) => kind.startsWith('InterruptFact.') || kind === PASS_REPLACED || kind === 'DeckFact.CardsDiscarded';
  return !state.resolving && kinds.length > 0 && kinds.every(played) && kinds.some((kind) => kind !== 'DeckFact.CardsDiscarded');
}

function changesTitleOrBrig(line: StoryLine): boolean {
  const toBrig = (fact: FactProjection) =>
    fact.kind === 'Shown' && factKind(fact) === 'PlayerFact.CharacterMoved' && ['BRIG', 'DETENTION'].includes((fact.fact as unknown as { to: string }).to);
  const chooses = line.entry.kind === 'ScopeLog' && line.entry.event === 'ChooseCharacterForBrigEvent';
  return chooses || line.told.some((fact) => factKind(fact) in TITLES_ASSIGNED || toBrig(fact));
}

// What a scope's facts tell of the check: the cards as they lie until its result is determined (SkillCheck's piles),
// then its strength, its result and the interrupt cards played before the result takes effect.
function followCheck(state: CheckState, facts: FactProjection[], context: FactContext) {
  const check = state.story;
  followFaceDown(check, facts, context);
  for (const fact of facts) {
    if (fact.kind !== 'Shown' || !fact.fact) {
      continue;
    }
    const shown = fact.fact as unknown as Record<string, unknown>;
    switch (shown.kind) {
      case 'SkillCheckFact.TargetChosen': {
        const player = shown.playerNumber as number;
        check.target = { player, ...asThen(player, context) };
        break;
      }
      case 'SkillCheckFact.TotalStrengthDetermined':
        check.strength = shown.totalStrength as number;
        break;
      case 'SkillCheckFact.ResultDetermined':
        check.result = (shown.result as string | null) ?? null;
        state.decided = true;
        break;
      case 'SkillCheckFact.FailResultPrevented':
        state.failPrevented = true;
        break;
      case 'SkillCheckFact.PassResultReplaced':
        state.passReplaced = true;
        break;
      case 'InterruptFact.InterruptCardResolved': {
        const played = shown.card as { playerNumber: number; card: SkillCard } | null;
        if (played && !state.resolving) {
          addCards(check.interrupts, played.playerNumber, [played.card], context);
        }
        break;
      }
      default:
        if (!state.decided) {
          followCards(check, shown, fact.revealed, context);
        }
    }
  }
  check.outcome = check.result ? skillCheckOutcomeParts(check.result, state.failPrevented, state.passReplaced, context) : null;
}

// The cards that go into the check face down, which everyone counts, also where only their player sees them: his, where
// they leave his hand right before (SkillCheckOps.playCards), the others nobody's. The ones he shows ("Investigative
// Committee") lie in that pile too, but face up, which the turn panel counts apart.
function followFaceDown(check: CheckStory, facts: FactProjection[], context: FactContext) {
  facts.forEach((fact, at) => {
    const player = playerLosingSkillCards(facts[at - 1]);
    const count = faceDownPlaced(fact) - (player !== null ? cardsShownBy(facts, player) : 0);
    if (count <= 0) {
      return;
    }
    check.faceDown.push({ player, ...(player !== null ? asThen(player, context) : { character: null }), count });
  });
}

function faceDownPlaced(fact: FactProjection): number {
  if (factKind(fact) !== 'SkillCheckFact.CardsPlaced') {
    return 0;
  }
  if (fact.kind === 'Hidden') {
    return fact.skillCheckPile === 'CARDS' ? fact.count : 0;
  }
  const placed = fact.fact as unknown as { pile: string; cards: unknown[] | null };
  return placed.pile === 'CARDS' ? (placed.cards ?? []).length : 0;
}

function cardsShownBy(facts: FactProjection[], player: number): number {
  return facts.reduce((sum, fact) => {
    const shown = fact.kind === 'Shown' && factKind(fact) === 'SkillCheckFact.CardsShown' ? (fact.fact as unknown as { playerNumber: number; cards: unknown[] | null }) : null;
    return shown?.playerNumber === player ? sum + (shown.cards ?? []).length : sum;
  }, 0);
}

function playerLosingSkillCards(fact: FactProjection | undefined): number | null {
  if (!fact || factKind(fact) !== 'PlayerFact.CardsLost') {
    return null;
  }
  const lost = fact.kind === 'Hidden' ? { playerNumber: fact.playerNumber, pile: fact.pile } : (fact.fact as unknown as { playerNumber: number | null; pile: string | null });
  return lost.pile === 'SKILL' ? (lost.playerNumber ?? null) : null;
}

function followCards(check: CheckStory, shown: Record<string, unknown>, revealed: ShownCards[] | null, context: FactContext) {
  const cards = (shown.cards as SkillCard[] | null) ?? [];
  const pile = shown.pile === 'MATCHING' ? check.matching : shown.pile === 'NON_MATCHING' ? check.notMatching : null;
  switch (shown.kind) {
    case 'SkillCheckFact.PlayedBeforeRevealed':
      check.before = [];
      for (const one of revealed ?? []) {
        addCards(check.before, one.player, one.cards ?? [], context);
      }
      break;
    case 'SkillCheckFact.CardsShown':
      addCards(check.faceUp, shown.playerNumber as number, cards, context);
      break;
    case 'SkillCheckFact.CardsPlaced':
      pile?.push(...cards);
      break;
    case 'SkillCheckFact.CardsDrawn':
      cards.forEach((card) => pile && takeCard(pile, card));
      break;
    case 'SkillCheckFact.CardRemoved': {
      // a tiebreak sends a card played before the check back, an ability takes one out of its pile
      const own = check.before.find((one) => one.player === shown.playerNumber);
      if (own && takeCard(own.cards, shown.card)) {
        check.before = check.before.filter((one) => one.cards.length > 0);
      } else if (!takeCard(check.matching, shown.card)) {
        takeCard(check.notMatching, shown.card);
      }
      break;
    }
  }
}

// Who put a card in face up is known since the shuffle, the face-down ones no longer are.
function withPiles(lines: StoryLine[], check: CheckStory): StoryLine[] {
  return lines.map((line) => {
    const placed = (pile: string) =>
      line.told.flatMap((fact) => {
        const shown = fact.kind === 'Shown' && factKind(fact) === 'SkillCheckFact.CardsPlaced' ? (fact.fact as unknown as { pile: string; cards: SkillCard[] | null }) : null;
        return shown?.pile === pile ? (shown.cards ?? []) : [];
      });
    const piles = checkPiles(placed('MATCHING'), placed('NON_MATCHING'), check.faceUp);
    return piles.length > 0 ? { ...line, words: [], art: [], piles } : line;
  });
}

function addCards(list: CheckCards[], player: number, cards: SkillCard[], context: FactContext) {
  if (cards.length === 0) {
    return;
  }
  const own = list.find((one) => one.player === player);
  if (own) {
    own.cards.push(...cards);
  } else {
    list.push({ player, ...asThen(player, context), cards: [...cards] });
  }
}

function asThen(player: number, context: FactContext): { character: string | null; cylon?: boolean } {
  return { character: context.characterOf?.(player) ?? null, ...(context.revealedCylon?.(player) ? { cylon: true } : {}) };
}

function takeCard(cards: SkillCard[], card: unknown): boolean {
  const at = cards.findIndex((one) => sameCard(one, card));
  if (at >= 0) {
    cards.splice(at, 1);
  }
  return at >= 0;
}

// Who takes a hit, by the ship: the place its damage token hits goes on the line.
const TAKES_THE_DAMAGE = new Set(['DamageGalacticaEvent', 'DamagePegasusEvent']);

const DAMAGE_CHOSEN = new Set(['ChooseGalacticaDamageEvent', 'ChooseGalacticaDamageTokensEvent', 'ChooseBattlestarDamageTokensEvent']);

// A draw of allies names each ally that joins the board: not the Ally deck it draws from, nor the allies set aside on
// the way (rule 8.3.6.1).
const ALLY_DRAWS = new Set(['DrawAllyEvent', 'DealStartingAlliesEvent']);
const ALLY_PLACED = 'AllyFact.AllyPlaced';

// ": Saul Tigh at Command", after the words of a draw of allies
function alliesPlaced(facts: FactProjection[], context: FactContext): Part[] {
  const placed = facts.flatMap((fact) =>
    fact.kind === 'Shown' && factKind(fact) === ALLY_PLACED ? [fillTemplate('{card} at {location}', fact.fact as unknown as Record<string, unknown>, ALLY_PLACED, context)] : [],
  );
  return placed.length > 0 ? [{ text: ': ' }, ...joinParts(placed)] : [];
}

// Events whose line takes the words of one of their facts, which say more than the event can: an encounter the token it
// reveals and who placed it, which the ally holds and the event doesn't name.
const TOLD_BY_FACT: Record<string, string> = { EncounterAllyEvent: 'AllyFact.AllyEncountered' };

function hostTrace(entry: UndoLog | WaitRevealedLog | TimeAddedLog, context: LabelContext): [string, Part[]] {
  switch (entry.kind) {
    case 'UndoLog':
      // the lines of what was undone are gone: the log keeps only that it happened
      return ['undo', [{ text: UNDO_WORDS }]];
    case 'WaitRevealedLog':
      return ['reveal', waitRevealedParts(entry.waitedFor ?? [], context)];
    case 'TimeAddedLog':
      return ['time', [{ text: timeAddedWords(entry.voted, entry.minutes) }]];
  }
}

export function logStory(entries: LogEntry[], table: FactContext): TurnStory[] {
  const learned = withLearnedShips(table, learnedShips(entries));
  // the character each player played when each line happened, by the facts that gave and took it: the log holds the
  // journal from the setup, and the table's characters would name an executed player by the one he chose next
  const characters = new Map<number, string>();
  const characterOf = (playerNumber: number) => characters.get(playerNumber) ?? null;
  const cylons = new Set<number>();
  // the space area of each ship in space when each line happened, by its moves: an escorted civilian ship is back in
  // the deck, which the table doesn't place
  const areas = new Map<number, string>();
  const places: Places = { standing: new Map(), piloting: new Map(), galacticaAway: false, hubDestroyed: false };
  // the die roll under way, which the window before it starts, as the facts so far leave it: its lines say what it
  // comes to
  let roll: RollState | null = null;
  const context: FactContext = {
    ...learned,
    playerName: (playerNumber) => playerLabel(playerNumber, characterOf(playerNumber)),
    characterOf,
    revealedCylon: (playerNumber) => cylons.has(playerNumber),
    playerOf: (character) => [...characters].find(([, played]) => played === character)?.[0] ?? null,
    shipArea: (id) => areas.get(id) ?? null,
    locationOf: (playerNumber) => {
      const character = characterOf(playerNumber) ?? '';
      return places.standing.get(character) ?? areas.get(places.piloting.get(character) ?? -1) ?? null;
    },
    resurrectionLocation: () => resurrectionLocation(places.galacticaAway, places.hubDestroyed),
    rollFor: () => roll,
  };
  const turns: TurnStory[] = [{ turn: 0, player: null, character: null, steps: [{ step: null, at: null, lines: [] }] }];
  // the skill check under way, whose group the lines go into
  let check: CheckState | null = null;
  // each scope, for what its children continue
  const scopes = new Map<number, ScopeLog>();
  // the scopes without a line of their own
  const untold = new Set<number>();
  // whether the table waited for a card or an answer since the last line
  let parted = false;
  const add = (line: StoryLine) => {
    const pictured = line.actor ?? line.portrait ?? null;
    const steps = turns[turns.length - 1].steps;
    const whole = { ...inCheck(line, check), ...(pictured !== null ? asThen(pictured, context) : { character: null }) };
    if (addLine(steps[steps.length - 1].lines, whole, parted, scopes, context)) {
      parted = false;
    }
  };
  // the player who picked the next scope's event in a choice
  let chosenBy: number | null = null;
  // the player who pays the cost of his action, until the discard it costs
  let costOf: number | null = null;
  entries.forEach((entry, index) => {
    parted ||= parts(entry);
    if (entry.kind === 'UndoLog' || entry.kind === 'WaitRevealedLog' || entry.kind === 'TimeAddedLog') {
      const [key, words] = hostTrace(entry, context);
      const seat = entry.playerNumber ?? null;
      const byTheHost = entry.kind !== 'TimeAddedLog' || !entry.voted;
      add({
        key: `${key}-${index}`,
        entry,
        actor: seat,
        namedAs: seat !== null ? HOST_NAME : undefined,
        words: seat !== null || !byTheHost ? words : [{ text: `${HOST_NAME} ` }, ...words],
        source: null,
        told: [],
        art: [],
        automatic: false,
      });
      return;
    }
    if (entry.kind === 'ChoiceLog') {
      const next = entries[index + 1];
      const option = entry.option;
      const event = option?.kind === 'Single' ? (option.event as unknown as Record<string, unknown> | null) : null;
      if (event?.kind === 'PlayerDecisionEvent') {
        // the answer to the decision follows and tells it
        return;
      }
      if (onlyGrants(option)) {
        return;
      }
      if (event && leavesMiracleUnused(event)) {
        // a miracle ability left unused says nothing: what it picked is told as when nobody could use it
        return;
      }
      // a choice the viewer doesn't see is told by the scope it picked all the same, whose facts say what it did ("puts 1
      // card back on top of the Destination deck"); one that goes on with the rest of a one-at-a-time effect by what it
      // does first ("moves Civilian ship from Space 2 to Space 1"), as the rest says nothing
      const first = event ?? firstOfOneAtATime(option, scopes.get(entry.scopeId));
      const picked = next?.kind === 'ScopeLog' && next.parentId === entry.scopeId && (first ? next.event === first.kind : !option);
      if (picked) {
        chosenBy = entry.chooser;
        return;
      }
      add({
        key: `choice-${entry.scopeId}-${index}`,
        entry,
        actor: entry.chooser,
        words: [{ text: option ? `chooses: ${optionLabel(option, context)}` : 'makes a choice' }],
        source: null,
        told: [],
        art: [],
        automatic: false,
        ...(onlyOf(option, FLEET_CHANGES) ? { fleet: { before: [{ text: 'chooses' }], changes: [] } } : {}),
      });
      return;
    }
    const facts = entry.facts ?? [];
    scopes.set(entry.scopeId, entry);
    // the scope that gives a character names its player by it already ("User123 chooses William Adama"), the one that
    // takes it away still by the one he loses ("Sharon Valerii is executed")
    followCharacters(characters, facts.filter((fact) => factKind(fact) === CHARACTER_SELECTED));
    // the line that reveals a Cylon shows him as one already
    facts.forEach((fact) => {
      const revealed = cylonRevealed(fact);
      if (revealed !== null) {
        cylons.add(revealed);
      }
    });
    const started = shownFact(entry, 'GameFact.TurnStarted');
    if (started) {
      turns.push({ turn: started.turn as number, player: entry.actor, character: entry.actor !== null ? characterOf(entry.actor) : null, steps: [{ step: null, at: null, lines: [] }] });
    }
    const changed = shownFact(entry, 'GameFact.StepChanged');
    if (changed) {
      turns[turns.length - 1].steps.push({ step: changed.step as string, at: entry.at ?? null, lines: [] });
    }
    // that an ability of a check takes effect is the story, not that the current player picked it.
    // A tiebreak with one way to keep the cards asks nobody, and he keeps them all the same
    const by = entry.event === 'ResolveSkillCheckAbilityEvent' ? null : chosenBy ?? (DECIDED_BY_CURRENT_PLAYER.has(entry.event ?? '') ? turns[turns.length - 1].player : null);
    const kinds = facts.map(factKind);
    const starts = kinds.includes(CHECK_STARTED);
    if (check && starts) {
      // a check without an end: the next one starts
      check.story.over = true;
      check = null;
    }
    if (check && entry.event === 'ResolveSkillCheckResultEvent') {
      check.resolving = true;
    }
    const rolledBefore = roll?.value !== null && roll?.value !== undefined;
    roll = followRoll(roll, entry);
    const parent = scopes.get(entry.parentId);
    const rest = ONE_AT_A_TIME.has(entry.event ?? '') && parent?.event === entry.event;
    const checkType = check?.type ?? null;
    const told = rest ? [] : scopeLines(entry, index, by, context, parent).map((line) => {
      const change = line.toldByFacts && !line.source ? line.told.map(factKind).find((kind) => CHANGES.has(kind)) : undefined;
      return change ? { ...line, source: resourceCause(entry, change === RESOURCE_LOST, scopes, checkType, context) } : line;
    });
    const queued = told.map((line) => {
      const ability = line.actor !== null && !line.source ? queuingAbility(entry, line.actor, scopes) : null;
      return withShare(ability ? { ...line, source: abilityPart(ability, context) } : line, entry, context);
    });
    if (told.length === 0) {
      untold.add(entry.scopeId);
    }
    const payer = entry.event === 'DiscardSkillCardsEvent' ? costOf : null;
    const costed = withLetActBy(payer !== null ? withCostSource(queued, payer, context) : queued, letActBy(entry, scopes, untold, context));
    const rolled = roll ? withRoll(costed, roll, rolledBefore, entry, `roll-${entry.scopeId}-${index}`, context) : costed;
    const lines = check && entry.event === 'ShuffleAndDivideCardsEvent' ? withPiles(rolled, check.story) : rolled;
    const costs = costPaid(facts);
    if (payer !== null || costs !== undefined) {
      costOf = costs ?? null;
    }
    if (starts) {
      // the action, the choice or the card that starts a check is told above its group, and the line that only says it
      // begins is the group's title
      const opened = openCheck(`check-${entry.scopeId}-${index}`, entry, context);
      lines.filter((line) => !onlyStarts(line)).forEach(add);
      check = opened;
      lines.filter(onlyStarts).forEach((line) => add({ ...line, checkPart: 'start' }));
    } else {
      lines.forEach(add);
    }
    followCharacters(characters, facts);
    if (check) {
      followCheck(check, facts, context);
      if (kinds.includes(CHECK_ENDED) || kinds.includes(GAME_ENDED)) {
        check.story.over = true;
        check = null;
      }
    }
    followShipAreas(areas, facts);
    followPlaces(places, facts);
    chosenBy = null;
  });
  return turns
    .map((turn) => ({
      ...turn,
      steps: turn.steps.filter((step) => step.lines.length > 0).map((step) => ({ ...step, lines: step.lines.map((line) => withDeckPlace(withoutShownArt(withoutOwnPortrait(line), table))) })),
    }))
    .filter((turn) => turn.turn > 0 || turn.steps.some((step) => step.lines.length > 0));
}

function followShipAreas(areas: Map<number, string>, facts: FactProjection[]) {
  for (const fact of facts) {
    const moved = fact.kind === 'Shown' ? (fact.fact as unknown as { kind: string; shipId: number; to: string | null; location: string | null }) : null;
    if (moved?.kind !== 'ShipFact.ShipMoved') {
      continue;
    }
    if (moved.to === 'GALACTICA_SPACE' && moved.location) {
      areas.set(moved.shipId, moved.location);
    } else {
      areas.delete(moved.shipId);
    }
  }
}

function withoutOwnPortrait(line: LogLine): LogLine {
  if (line.actor === null) {
    return line;
  }
  const own = (parts: Part[]) => parts.map((part) => (part.icon && part.player === line.actor && !part.keepsPortrait ? { ...part, icon: null } : part));
  return { ...line, words: own(line.words) };
}

function withoutShownArt(line: LogLine, context: FactContext): LogLine {
  const shown = new Set([...line.words, ...(line.source ? [line.source] : [])].flatMap((part) => [part.art?.key, part.icon?.key]).filter((key) => key));
  const art = line.art.filter((ref) => !shown.has(ref.key));
  const faces = art.filter(isCardFace);
  if (faces.length === 0) {
    return art.length === line.art.length ? line : { ...line, art };
  }
  const text = partsText(line.words);
  const unnamed = faces.filter((ref) => !text.includes(ref.label));
  const words = unnamed.length > 0 ? [...line.words, { text: ': ' }, ...countedNames(unnamed, (one, other) => one.key === other.key, (ref) => [cardNamePart(ref, context)])] : line.words;
  return { ...line, words, art: art.filter((ref) => !isCardFace(ref)) };
}

// one mark couldn't say which of several cards went where
function withDeckPlace(line: LogLine): LogLine {
  const { onTop, toBottom } = cardsPutBack(line.told);
  return onTop + toBottom === 1 && saysDeckPlace(line.words) ? { ...line, art: [deckPlaceArt(onTop === 1 ? 'DECK_TOP' : 'DECK_BOTTOM'), ...line.art] } : line;
}

function cardNamePart(ref: ArtRef, context: FactContext): Part {
  const skillType = /^SkillCardType\/(.+)_\d+$/.exec(ref.key)?.[1];
  const ally = /^AllyCard\/(.+)$/.exec(ref.key)?.[1];
  const icon = ally ? context.iconOf?.('AllyCard', ally) : null;
  return { text: ref.label, art: ref, skillCard: skillType ? skillCardColor(skillType) : null, ...(icon ? { icon } : {}) };
}

// The fields that name a ship of one type, and the events whose ships are all of one type.
const SHIP_FIELDS: [RegExp, string][] = [
  [/^centurion/, 'CENTURION'],
  [/civilian/i, 'CIVILIAN'],
];
const SHIP_EVENTS: Record<string, string> = { DestroyCivilianShipEvent: 'CIVILIAN' };

/**
 * The type of every ship the log's events name by a typed field or that moves where only one type goes: the table shows
 * every other ship, the Cylon supply's too, but not a centurion back in its supply or a civilian ship back in the deck.
 */
function learnedShips(entries: LogEntry[]): Map<number, string> {
  const types = new Map<number, string>();
  const learn = (ids: unknown, type: string) => {
    for (const id of Array.isArray(ids) ? ids : [ids]) {
      if (typeof id === 'number') {
        types.set(id, type);
      }
    }
  };
  for (const entry of entries) {
    if (entry.kind !== 'ScopeLog') {
      continue;
    }
    const details = entry.details as unknown as Record<string, unknown> | null;
    for (const component of details ? (recordNamed(entry.event ?? '')?.components ?? []) : []) {
      const of = typeof component.type.of === 'object' ? component.type.of : null;
      if ((component.type.role ?? of?.role) !== 'ship') {
        continue;
      }
      const name = component.name;
      const type = (name === 'shipId' || name === 'shipIds' ? SHIP_EVENTS[entry.event ?? ''] : undefined) ?? SHIP_FIELDS.find(([pattern]) => pattern.test(name))?.[1];
      if (type) {
        learn(details?.[name], type);
      }
    }
    for (const fact of entry.facts ?? []) {
      const moved = fact.kind === 'Shown' ? (fact.fact as unknown as { kind: string; shipId: number; from: string | null; to: string | null }) : null;
      if (moved?.kind !== 'ShipFact.ShipMoved') {
        continue;
      }
      const zones = [moved.from, moved.to];
      if (zones.includes('CENTURION_SUPPLY') || zones.includes('BOARDING_PARTY')) {
        learn(moved.shipId, 'CENTURION');
      } else if (zones.includes('CIVILIAN_DECK')) {
        learn(moved.shipId, 'CIVILIAN');
      }
    }
  }
  return types;
}

function withLearnedShips(context: FactContext, learned: Map<number, string>): FactContext {
  if (learned.size === 0) {
    return context;
  }
  const shown = (id: number) => context.shipType?.(id) ?? null;
  return {
    ...context,
    shipType: (id) => shown(id) ?? learned.get(id) ?? null,
    shipName: (id) => {
      const type = learned.get(id);
      return !shown(id) && type ? constantLabel('ShipType', type) : (context.shipName?.(id) ?? 'a ship');
    },
  };
}

// The cards a player gets or loses in the events several players have side by side (`SHARED_TEMPLATES`), by the fact that
// moves them.
const SHARED_CARDS: Record<string, string> = {
  DealLoyaltyCardsEvent: 'PlayerFact.CardsGained',
  PersonalVicesEvent: 'PlayerFact.CardsGained',
  DiscardRandomSkillCardsEvent: 'PlayerFact.CardsLost',
};

// What a line can tell with the lines of the other players beside it, with the cards or tokens the viewer sees of it.
function withShare(line: StoryLine, entry: ScopeLog, context: FactContext): StoryLine {
  const share = line.actor !== null ? shareOf(line, line.actor, entry, context) : null;
  return share ? { ...line, shared: { deed: entry.event ?? '', shares: [share] } } : line;
}

function shareOf(line: StoryLine, player: number, entry: ScopeLog, context: FactContext): Share | null {
  const kind = entry.event ?? '';
  const name = playerPart(player, context);
  if (kind === 'DrawStartingTraumaEvent') {
    // a disaster among the tokens splits the draw into lines of its own
    if ((entry.facts ?? []).some((fact) => factKind(fact) === TRAUMA_REVEALED)) {
      return null;
    }
    const [{ tokens }] = traumaRuns(line.told);
    // the count says those that lie face down
    return tokens.length > 0 ? { player, name, count: tokens.length, seen: traumaTokenParts(tokens.filter((token) => token !== null), context) } : null;
  }
  const moved = line.told.filter((fact) => factKind(fact) === SHARED_CARDS[kind]);
  if (moved.length === 0) {
    return null;
  }
  const pile = kind === 'DealLoyaltyCardsEvent' ? 'LOYALTY' : 'SKILL';
  const seen = moved.flatMap((fact) => (fact.kind === 'Shown' ? ((fact.fact as unknown as { cards: unknown[] | null }).cards ?? []) : []));
  const hidden = moved.reduce((sum, fact) => sum + (fact.kind === 'Hidden' ? fact.count : 0), 0);
  return { player, name, count: seen.length + hidden, seen: countedNames(seen, sameCard, (card) => cardParts(card, cardType(null, pile), context)) };
}

const TRAUMA_DRAWN = 'TraumaFact.TokenDrawn';
const TRAUMA_REVEALED = 'TraumaFact.TokenRevealed';
const TRAUMA_DISCARDED = 'TraumaFact.TokensDiscarded';

type Told = Pick<StoryLine, 'words' | 'told'>;

// Trauma tokens drawn one after another, up to the disaster that came after them, if one did: the facts of its draw.
interface TraumaRun {
  tokens: SeenToken[];
  facts: FactProjection[];
  disaster: FactProjection[] | null;
}

function traumaRuns(facts: FactProjection[]): TraumaRun[] {
  const runs: TraumaRun[] = [{ tokens: [], facts: [], disaster: null }];
  for (const fact of facts) {
    const run = runs[runs.length - 1];
    const kind = factKind(fact);
    if (kind === TRAUMA_REVEALED) {
      // the token drawn last is the one shown: the disaster
      const at = run.facts.findLastIndex((one) => factKind(one) === TRAUMA_DRAWN);
      run.tokens.pop();
      run.disaster = [...run.facts.splice(at, 1), fact];
      runs.push({ tokens: [], facts: [], disaster: null });
      continue;
    }
    if (kind === TRAUMA_DRAWN) {
      run.tokens.push(fact.kind === 'Shown' ? ((fact.fact as unknown as { token: string | null }).token ?? null) : null);
    }
    run.facts.push(fact);
  }
  return runs;
}

function discardedTrauma(facts: FactProjection[]): SeenToken[] {
  return facts
    .filter((fact) => factKind(fact) === TRAUMA_DISCARDED)
    .flatMap((fact) => (fact.kind === 'Shown' ? ((fact.fact as unknown as { tokens: string[] | null }).tokens ?? []) : Array.from({ length: fact.count }, () => null)));
}

/**
 * The draws of trauma tokens and the random discard, whose events don't say how many tokens it was nor which ones: a line
 * for the tokens drawn up to a disaster, one for the disaster, and one for the tokens drawn after it, so that the lines
 * add up to the tokens drawn. Null for any other event.
 */
function traumaLines(kind: string, details: Record<string, unknown> | null, facts: FactProjection[], parent: ScopeLog | undefined, context: FactContext): Told[] | null {
  const player = details?.playerNumber;
  if (!details || typeof player !== 'number') {
    return null;
  }
  switch (kind) {
    case 'DrawStartingTraumaEvent': {
      const runs = traumaRuns(facts);
      return runs.flatMap((run, at) => {
        const before = runs.slice(0, at).some((one) => one.tokens.length > 0);
        return [
          ...(run.tokens.length > 0 ? [{ words: startingTraumaParts(player, run.tokens, before, context), told: run.facts }] : []),
          ...(run.disaster ? [{ words: disasterDrawnParts(player, true, context), told: run.disaster }] : []),
        ];
      });
    }
    case 'DrawTraumaEvent': {
      // a disaster ends the draw, and a Cylon's goes on in an event of its own
      const [run] = traumaRuns(facts);
      const stopped = parent?.event === 'TraumaDisasterEvent' ? (parent.details as unknown as { left: number } | null) : null;
      return [
        ...(run.tokens.length > 0 || !run.disaster ? [{ words: traumaDrawParts(player, run.tokens, Number(details.count), stopped?.left ?? null, context), told: run.facts }] : []),
        ...(run.disaster ? [{ words: disasterDrawnParts(player, false, context), told: run.disaster }] : []),
      ];
    }
    case 'TakeLocationTraumaEvent': {
      const [run] = traumaRuns(facts);
      return [{ words: locationTraumaParts(details, run.tokens, run.disaster !== null, context), told: facts }];
    }
    case 'TraumaDisasterEvent':
      // the draw or the token taken that brought it up told it
      return [];
    case 'DiscardRandomTraumaEvent': {
      const tokens = discardedTrauma(facts);
      return tokens.length > 0 ? [{ words: randomTraumaDiscardParts(player, tokens, context), told: facts }] : [];
    }
    default:
      return null;
  }
}

// The Trial's tokens, which everyone sees: a line per player, all the tokens he shows and those he discards of them in
// its two steps (rule 15.4.1).
function trialLines(facts: FactProjection[], context: FactContext): { player: number; line: Told }[] {
  const tokensOf = (fact: FactProjection, kind: string) =>
    fact.kind === 'Shown' && factKind(fact) === kind ? (fact.fact as unknown as { playerNumber: number; tokens: string[] | null }) : null;
  return facts.flatMap((fact) => {
    const shown = tokensOf(fact, 'CrossroadsFact.TrialTokensShown');
    if (!shown) {
      return [];
    }
    const discards = facts.filter((one) => tokensOf(one, 'CrossroadsFact.TrialTokensDiscarded')?.playerNumber === shown.playerNumber);
    const discarded = discards.flatMap((one) => tokensOf(one, 'CrossroadsFact.TrialTokensDiscarded')?.tokens ?? []);
    return [{ player: shown.playerNumber, line: { words: trialTokensParts(shown.playerNumber, shown.tokens ?? [], discarded, context), told: [fact, ...discards] } }];
  });
}

function scopeLines(entry: ScopeLog, index: number, chosenBy: number | null, context: FactContext, parent?: ScopeLog): StoryLine[] {
  const kind = entry.event ?? '';
  const details = entry.details as unknown as Record<string, unknown> | null;
  const facts = entry.facts ?? [];
  const sentences = factSentences(facts, context).filter((one) => !abilityUses(one.facts).some(namedElsewhere));
  const player = isPlayerEvent(kind);
  const actor = chosenBy ?? (player ? ((details?.playerNumber as number | undefined) ?? entry.actor) : null);
  const key = `scope-${entry.scopeId}-${index}`;
  const base = { entry, automatic: entry.automatic };

  if (TOLD_AFTER.has(kind) && !drawsAtOnce(kind, facts)) {
    return [];
  }
  // part of "The game is set up", and its facts would tell it as a rebuild
  if (kind === 'CreateDestinyDeckEvent') {
    return [];
  }
  // the action whose cost an ability makes him pay first: the same event follows once he has, and tells the action
  if (costPaid(facts) != null) {
    return [];
  }
  // all cards of a skill check go to their discard piles (rule 10.3.1): one line says so, whichever they are
  if (kind === 'EndSkillCheckEvent') {
    return sentences.length === 0
      ? []
      : [{ ...base, key, actor: null, words: [{ text: SKILL_CHECK_DISCARDED }], source: null, told: facts, art: [] }];
  }
  // A Better Machine shuffles Treachery cards into the Destiny deck, which its facts alone tell as cards that go on top of
  // the deck
  const shuffledIn = kind === 'ABetterMachineEvent' ? cardsAddedOnTop(facts) : 0;
  if (shuffledIn > 0) {
    return [
      {
        ...base,
        key,
        actor: null,
        words: treacheryShuffledParts(shuffledIn, context),
        source: null,
        told: facts,
        art: mergedArt(facts.map(lineArt)),
      },
    ];
  }
  // the ships of the Cylon Fleet board come as the pursuit reaches its end, and it starts over: one line says so
  const arrivals = kind === 'AdvancePursuitTrackEvent' ? cylonFleetArrivals(facts) : [];
  if (arrivals.length > 0) {
    return [{ ...base, key, actor: null, words: cylonFleetArrivesParts(arrivals, context), source: null, toldByFacts: true, told: facts, art: [] }];
  }
  // Ragnar Anchorage names the types of the ships it repairs, which only its facts tell
  const repaired = kind === 'RagnarAnchorageEvent' ? repairedShips(facts) : [];
  if (repaired.length > 0) {
    return [{ ...base, key, actor: null, words: ragnarAnchorageParts(repaired, context), source: null, told: facts, art: mergedArt(facts.map(lineArt)) }];
  }
  // the card the Admiral chose lies face up (rule 12.1.1 step 5), but the fleet never reaches "Misjump", and its facts tell
  // only a face-down discard and a draw
  if (kind === 'ResolveDestinationCardEvent' && details?.card === 'MISJUMP') {
    return [{ ...base, key, actor: null, words: eventParts(details, context), source: null, told: facts, art: [] }];
  }
  // every jump ends with it
  if (kind === 'ResetJumpPreparationEvent') {
    return [];
  }
  // a player who discards nothing does nothing
  if ((kind === 'DiscardSkillCardsEvent' || kind === 'DiscardQuorumCardsEvent') && details && ((details.cards as unknown[] | null) ?? []).length === 0) {
    return [];
  }
  // nor does one who takes no card with "Quick Thinking"
  if (kind === 'QuickThinkingEvent' && details && !details.cardToRemove) {
    return [];
  }
  // it only asks how many of the tokens are Pegasus', whose answer draws them
  if (kind === 'CylonPowerDamageGalacticaEvent' && !facts.some((fact) => factKind(fact) === 'DeckFact.CardsDrawn')) {
    return [];
  }
  // an empty hand has no card to lose at random
  if (kind === 'DiscardRandomSkillCardsEvent' && !facts.some((fact) => factKind(fact) === 'PlayerFact.CardsLost')) {
    return [];
  }
  // a reveal of no card: nobody played one before the check
  if (kind === 'RevealCardsBeforeSkillCheckEvent' && !facts.some((fact) => fact.kind === 'Shown' && (fact.revealed ?? []).some((one) => (one.cards ?? []).length > 0))) {
    return [];
  }

  const own = (line: Told, about: number | null, at: number): StoryLine => ({
    ...base,
    key: `${key}-${at}`,
    actor: about,
    words: about !== null ? (withoutSubject(line.words, context.playerName(about)) ?? line.words) : line.words,
    source: null,
    told: line.told,
    art: [],
  });
  const trauma = traumaLines(kind, details, facts, parent, context);
  if (trauma) {
    return trauma.map((line, at) => own(line, actor, at));
  }
  if (kind === 'TrialEvent') {
    const trial = trialLines(facts, context);
    const said = new Set(trial.flatMap((one) => one.line.told));
    return [
      { ...base, key, actor: null, words: eventParts(details ?? { kind }, context), source: null, told: facts.filter((fact) => !said.has(fact)), art: [] },
      ...trial.map((one, at) => own(one.line, one.player, at)),
    ];
  }

  const chosen = chosenBy !== null && !player && details ? chosenParts(details, context) : null;
  if (!chosen && (TOLD.has(kind) || TOLD_NAME.test(kind))) {
    const told = storyFirst(withTokensSpent(sentences)).map((one, at) => ({ ...toldLine(one, `${key}-${at}`, base, facts, context), namesUser: NAMES_USER.has(kind) }));
    const why = TOLD_SOURCES[kind];
    return why ? told.map((line) => ({ ...line, source: sourcePart(why, context) })) : told;
  }

  // a pass changes nothing, so it has no line, and a step where nobody did anything has no header either
  if (kind === 'NoOpEvent') {
    return [];
  }
  if ((LETS_ACT.has(kind) && sentences.length === 0) || comesTooLate(kind, actor, facts, context)) {
    return [];
  }

  if (sentences.length === 0) {
    if (!player && chosenBy === null && !KEEP_EMPTY.has(kind)) {
      return [];
    }
    if (player && (ASKS.has(kind) || kind.startsWith('Offer'))) {
      return [];
    }
  }

  const toldByFact = TOLD_BY_FACT[kind] ? sentences.find((one) => one.facts.some((fact) => fact.kind === 'Shown' && factKind(fact) === TOLD_BY_FACT[kind])) : undefined;
  const told =
    chosen ??
    toldByFact?.parts ??
    (details ? eventParts({ ...details, ...factsForWords(details, facts) }, context) : hiddenEventParts(kind, actor, context, { count: cardsIntoSkillCheck(facts), ...cardsPutBack(facts) }));
  // an "Investigative Committee" shows the cards a player puts in
  const shownFaceUp = kind === 'PlayCardsIntoSkillCheckEvent' && facts.some((fact) => factKind(fact) === 'SkillCheckFact.CardsShown');
  const words = shownFaceUp ? [...told, { text: ' face up' }] : ALLY_DRAWS.has(kind) ? [...told, ...alliesPlaced(facts, context)] : told;
  const line = actor !== null && !chosen ? (withoutSubject(words, context.playerName(actor)) ?? words) : words;
  const named = namedCards(details);
  const source = unnamedSource(kind, details, words, context) ?? unnamedAbility(facts, actor, words, context);
  const said = (one: Sentence) => repeats(one, line, named, actor, context);
  const revealed = sentences.filter(revealsLoyaltyCards).flatMap((one) => one.given);
  const unnamedPlace = (one: Sentence) => {
    const place = placeHitOrInjured(one);
    return place !== null && !partsText(line).includes(constantLabel('Location', place));
  };
  const destroysHitShip = (one: Sentence) => SAY_ONLY_THE_HIT.has(kind) && one.ships !== undefined;
  const ownLine = (one: Sentence) => toldApart(one) || losesTrauma(one, kind) || revealsUnnamedFinalFive(one, [...named, ...revealed]) || unnamedPlace(one) || destroysHitShip(one);
  const hitPlace = chosen && TAKES_THE_DAMAGE.has(kind) ? shownFact(entry, 'BoardFact.LocationDamaged') : null;
  const tellsHitPlace = (one: Sentence) => hitPlace !== null && one.facts.every((fact) => fact.kind === 'Shown' && (fact.fact as unknown) === hitPlace);
  const ownLines = sentences.filter((one) => ownLine(one) && !said(one) && !tellsHitPlace(one));
  const starting = kind === 'StartGameEvent' ? startingPlayerLines(facts, key, base) : [];
  const apart = new Set([...ownLines.flatMap((one) => one.facts), ...starting.flatMap((one) => one.told)]);
  const loyaltyBack = ownLines.some(revealsLoyaltyCards) ? deckBackArt('LOYALTY') : null;
  const apartArt = new Set([...ownLines.flatMap((one) => one.facts.flatMap(lineArt)), ...(loyaltyBack ? [loyaltyBack] : [])].map((ref) => ref.key));
  const kept = facts.filter((fact) => !apart.has(fact));
  const pictured = ALLY_DRAWS.has(kind) ? kept.filter((fact) => factKind(fact) === ALLY_PLACED) : kept;
  const keptArt = mergedArt([recordArtCopies(details, undefined, LOG_VALUE_ART), ...pictured.map((fact) => lineArt(fact).filter((ref) => !apartArt.has(ref.key)))]).filter((ref) => !(DAMAGE_CHOSEN.has(kind) && ref.key.startsWith('GalacticaDamage/')));
  return [
    {
      ...base,
      key,
      actor,
      namesUser: NAMES_USER.has(kind),
      words: hitPlace ? [...line, ...placeHitParts(hitPlace, context)] : line,
      source,
      told: kept,
      art: [...keptArt, ...tokensSpent(kept)],
      attack: (details && raidersAttackParts(kind, details, context)) ?? undefined,
    },
    ...ownLines.map((one, at) => toldLine(one, `${key}-apart-${at}`, base, facts, context)),
    ...starting,
  ];
}

// Who the setup gives the current player token: he chooses his character first and takes the first turn. Nobody has a
// character yet, so he goes by his user.
function startingPlayerLines(facts: FactProjection[], key: string, base: { entry: LogEntry; automatic: boolean }): StoryLine[] {
  return facts.flatMap((fact) =>
    fact.kind === 'Shown' && factKind(fact) === 'GameFact.CurrentPlayerChanged'
      ? [{ ...base, key: `${key}-starting`, actor: (fact.fact as unknown as { playerNumber: number }).playerNumber, namesUser: true, words: [{ text: STARTING_PLAYER_WORDS }], source: null, told: [fact], art: [] }]
      : [],
  );
}

// What the words of an event need besides its fields.
function factsForWords(details: Record<string, unknown>, facts: FactProjection[]): Record<string, unknown> {
  const looked = facts.filter((fact) => factKind(fact) === 'PlayerFact.CivilianShipRevealed').length;
  return {
    $location: repairedLocation(facts),
    // "Efficient" has Dee look at every civilian ship, whichever ones her event names
    $lookedAt: looked === 1 ? 'a' : looked || null,
    // a Cylon sent to the "Medical Center" may stand there already
    $stays: !facts.some((fact) => factKind(fact) === 'PlayerFact.CharacterMoved'),
    ...(details.kind === 'CylonPowerDamagePilesEvent'
      ? {
          $galacticaTokens: tokensDrawn(facts, 'GALACTICA_DAMAGE'),
          pegasusTokens: details.pegasusTokens || null,
          // the current player may be the one who revealed himself
          revealerPlayerNumber: details.revealerPlayerNumber === details.playerNumber ? null : details.revealerPlayerNumber,
        }
      : {}),
  };
}

function tokensDrawn(facts: FactProjection[], deck: string): number {
  const drawn = facts.filter((fact) => factKind(fact) === 'DeckFact.CardsDrawn').map((fact) => (fact.kind === 'Shown' ? (fact.fact as unknown as { deck: string; cards: string[] }) : fact));
  return drawn.filter((one) => one.deck === deck).reduce((sum, one) => sum + ('cards' in one ? one.cards.length : (one.count ?? 0)), 0);
}

// for a template's `{$location}`: a Repair card repairs where its player stands, which its event doesn't name
function repairedLocation(facts: FactProjection[]): string | null {
  const repaired = facts.find((fact) => fact.kind === 'Shown' && factKind(fact) === 'BoardFact.LocationRepaired');
  return repaired?.kind === 'Shown' ? (repaired.fact as unknown as { location: string }).location : null;
}

// the ships moved back into the "Reserves": a repair, from the damaged ones or from out of the game
function repairedShips(facts: FactProjection[]): number[] {
  return facts.flatMap((fact) => {
    if (fact.kind !== 'Shown' || factKind(fact) !== 'ShipFact.ShipMoved') {
      return [];
    }
    const move = fact.fact as unknown as { shipId: number; to: string };
    return move.to === 'RESERVES' ? [move.shipId] : [];
  });
}

// The player who pays the cost an ability puts on his action (`GameFact.ActionCostPaid`), null once the action follows,
// undefined in a scope that records neither.
function costPaid(facts: FactProjection[]): number | null | undefined {
  const paid = facts.find((fact) => fact.kind === 'Shown' && factKind(fact) === 'GameFact.ActionCostPaid');
  return paid?.kind === 'Shown' ? ((paid.fact as unknown as { playerNumber: number | null }).playerNumber ?? null) : undefined;
}

// The discard an action costs names the ability that costs it, as the scope that asked for it has no line: every cost
// is the negative ability of the player's sheet ("Reluctant", "Terminal Illness", "Conflicted Loyalties").
function withCostSource(lines: StoryLine[], player: number, context: FactContext): StoryLine[] {
  const ability = negativeAbility(context.characterOf?.(player));
  if (!ability) {
    return lines;
  }
  const source = abilityPart(ability, context);
  return lines.map((line) => (line.actor === player && !line.source ? { ...line, source } : line));
}

// The actor's ability that made his event what it is, unless its words or another line name it: "Amoral" picks Tory
// Foster's option of a Crisis Card, "Efficient" shows Dee every civilian ship.
function unnamedAbility(facts: FactProjection[], actor: number | null, words: Part[], context: FactContext): Part | null {
  const used = abilityUses(facts).find((use) => use.playerNumber === actor && !hasEffect(use) && !namedElsewhere(use));
  const part = used ? abilityPart(used.ability, context) : null;
  return part && !partsText(words).includes(part.text) ? part : null;
}

function toldLine(one: Sentence, key: string, base: { entry: LogEntry; automatic: boolean }, scope: FactProjection[], context: FactContext): StoryLine {
  const ability = abilityOf(one, scope);
  const source = one.nothingLost ? { text: LOSS_CAUSES.civilianShip } : ability ? abilityPart(ability, context) : null;
  const changes = one.nothingLost ? [] : fleetChanges(one.facts);
  return {
    ...base,
    key,
    actor: one.subject,
    words: sentenceParts(one, one.subject, context),
    source,
    toldByFacts: true,
    told: one.facts,
    art: [...mergedArt(one.facts.map(lineArt)), ...tokensSpent(one.facts)],
    ships: one.ships,
    ...(changes ? { fleet: { before: null, changes } } : {}),
  };
}

// The ships that leave the Cylon Fleet board, none where the scope records anything but their arrival.
function cylonFleetArrivals(facts: FactProjection[]): Record<string, unknown>[] {
  const moves = facts.filter((fact) => factKind(fact) === 'ShipFact.ShipMoved');
  const only = facts.every((fact) => fact.kind === 'Shown' && (moves.includes(fact) || factKind(fact) === 'BoardFact.PursuitAdvanced' || factKind(fact) === 'BoardFact.PursuitReset'));
  return only ? moves.map((fact) => (fact as { fact: unknown }).fact as Record<string, unknown>) : [];
}

const MIRACLE_TOKEN_LOST = 'PlayerFact.MiracleTokenLost';

function tokensSpent(facts: FactProjection[]): ArtRef[] {
  const token = tokenArt('MIRACLE');
  const spent = facts.filter((fact) => factKind(fact) === MIRACLE_TOKEN_LOST).length;
  return token ? Array.from({ length: spent }, () => token) : [];
}

function withTokensSpent(sentences: Sentence[]): Sentence[] {
  const out: Sentence[] = [];
  for (const one of sentences) {
    const onlySpends = one.facts.length > 0 && one.facts.every((fact) => factKind(fact) === MIRACLE_TOKEN_LOST);
    const use = onlySpends ? out.findIndex((other) => other.subject === one.subject && usesMiracle(other)) : -1;
    if (use >= 0) {
      out[use] = { ...out[use], facts: [...out[use].facts, ...one.facts] };
    } else {
      out.push(one);
    }
  }
  return out;
}

function usesMiracle(one: Sentence): boolean {
  return one.facts.some((fact) => fact.kind === 'Shown' && factKind(fact) === 'PlayerFact.AbilityUsed' && isMiracle((fact.fact as unknown as { ability: string | null }).ability));
}

function lineArt(fact: FactProjection): ArtRef[] {
  const kind = factKind(fact);
  if (kind === 'DeckFact.DeckShuffled' || kind === 'GameFact.DieRollCardPlayed' || kind.startsWith('TraumaFact.')) {
    return [];
  }
  const art = factArtCopies(fact, LOG_VALUE_ART);
  return kind === ALLY_PLACED ? art.filter((ref) => !ref.key.startsWith('Location/')) : art;
}

function cardsAddedOnTop(facts: FactProjection[]): number {
  const added = facts.filter((fact) => factKind(fact) === 'DeckFact.CardsAddedOnTop');
  return added.reduce((sum, fact) => sum + (fact.kind === 'Hidden' ? (fact.count ?? 0) : ((fact.fact as unknown as { cards: unknown[] | null }).cards ?? []).length), 0);
}

function storyFirst(sentences: Sentence[]): Sentence[] {
  const isStory = (one: Sentence) => changesResource(one) || one.facts.some(isStoryFact);
  return [...sentences.filter(isStory), ...sentences.filter((one) => !isStory(one))];
}

export function lineText(line: LogLine): string {
  return partsText(line.words);
}

