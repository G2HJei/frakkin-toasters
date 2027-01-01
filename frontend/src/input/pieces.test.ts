import { describe, expect, it } from 'vitest';
import { enumValues, recordNamed, schema, type TypeRef } from '../wire/schema';
import { targetsOf, type Answer, type Move } from './answers';
import { OUTCOMES } from './outcome';

// its picker takes the cards from the hand, where they light
const PICKS_CARDS = ['DiscardQuorumCardsEvent', 'DiscardSkillCardsEvent', 'PickDiscardEvent', 'PlayCardsBeforeSkillCheckEvent', 'PlayCardsIntoSkillCheckEvent'];

// about cards and decks that lie on no board and no mat
const ABOUT_CARDS = [
  'BanCharacterEvent',
  'ChooseCrisisSectionEvent',
  'ChooseDestinationEvent',
  'DatastreamPickEvent',
  'DetermineSkillCheckAbilitiesOrderEvent',
  'DiscardFromDestinyDeckEvent',
  'DrawSkillCardsEvent',
  'DrawSkillCardsOfColorEvent',
  'LookAtTopCardEvent',
  'PickDrawEvent',
  'PlaceCrisisCardsEvent',
  'PlaceDestinationCardsEvent',
  'PlaceMissionCardsEvent',
  'PoliticalProwessEvent',
  'ReorderTopCrisisCardsEvent',
  'ResolveCapricaCrisisCardEvent',
  'SelectCharacterEvent',
  'SetTheAgendaChoiceEvent',
];

// what the engine goes on with, and the options that only say what is asked next
const STEPS = [
  'ArrangeCivilianShipsEvent',
  'BasestarBridgeAbilityResultEvent',
  'ConsiderQuorumCardsEvent',
  'DealLoyaltyCardsEvent',
  'DiscardAllSkillCardsEvent',
  'DiscardRandomSkillCardsEvent',
  'DiscardRandomTraumaEvent',
  'DrawAllyEvent',
  'DrawMutinyCardEvent',
  'DrawStartingTraumaEvent',
  'EndRemoteActionEvent',
  'ExecuteEvent',
  'FinishCylonRevealEvent',
  'FinishExecutionEvent',
  'GasCloudEvent',
  'GiveTitlesToNextInLineEvent',
  'GrantEvent',
  'HubDestroyedDrawEvent',
  'KeepChangeOfPlansEvent',
  'LaunchScoutResultEvent',
  'NoOpEvent',
  'OfferEvacuationEvent',
  'OfferMoveAnywhereEvent',
  'OfferOccupationForceDestructionEvent',
  'OfferPilotLaunchEvent',
  'OfferPrepareOrEvacuateEvent',
  'OfferTraumaDiscardEvent',
  'OfferUnmannedViperActivationEvent',
  'OweDiscardEvent',
  'OweDrawEvent',
  'PlayerDecisionEvent',
  'PresidentDetentionResultEvent',
  'PresidentDetentionRollEvent',
  'RemoveChosenAllyEvent',
  'ReplaceMutinousPresidentEvent',
  'RevealCrossroadsCardEvent',
  'RevealMutineerEvent',
  'SetTheAgendaLookEvent',
  'TakeBackChangeOfPlansEvent',
  'TakeDestinyCardsEvent',
  'TraumaDisasterEvent',
];

// The answers on the board or the mats whose effect it doesn't show before they are sent. A new one goes into
// `OUTCOMES`, or here by why nothing certain shows.

// a die, a skill check or a card nobody has seen decides
const DECIDED_LATER = [
  'AdmiralsQuartersEvent',
  'AirlockEvent',
  'AttackOccupationForcesResultEvent',
  'BasestarBridgeAbilityEvent',
  'BasestarBridgeEvent',
  'BreedersCanyonCylonEvent',
  'BridgeEvent',
  'BrigEvent',
  'CapricaDrawAndResolveCrisisCardsEvent',
  'CapricaPlaySuperCrisisCardEvent',
  'ChooseADifferentPathEvent',
  'ChooseAllyDrawerEvent',
  'ChooseCrossroadsResultEvent',
  'ControversialSpeechEvent',
  'CrossroadsTargetEvent',
  'DetainHumanEvent',
  'DetainHumanResultEvent',
  'DetentionEvent',
  'EncounterAllyEvent',
  'EncourageMutinyEvent',
  'FoodRationingEvent',
  'InspirationalSpeechEvent',
  'LaunchScoutEvent',
  'NukeResultEvent',
  'PlayCrossroadsTokenEvent',
  'ReleaseCylonMugshotsEvent',
  'ReligiousVisionsEvent',
  'ResistanceHqEvent',
  'ResolveSuperCrisisCardEvent',
  'RiskShipsEvent',
  'RuinedReputationEvent',
  'ScoutForFuelEvent',
  'SecretDestinyEvent',
];

// a player chooses what it does next: an action or a card of his, the colors he draws, a ship
const CHOSEN_NEXT = [
  'AbusePowerChoiceEvent',
  'AbusePowerEvent',
  'AcceptProphecyEvent',
  'AdaptableEvent',
  'AggressiveTacticsEvent',
  'BaitAndSwitchEvent',
  'CagAbilityEvent',
  'CommandEvent',
  'CommunicationsEvent',
  'ConsolidatePowerEvent',
  'CriticalSituationEvent',
  'DatastreamEvent',
  'DefendPresidencyEvent',
  'DelusionalIntuitionEvent',
  'DutifulAgainEvent',
  'DutifulEvent',
  'ExecutiveOrderEvent',
  'FastLearnerEvent',
  'ForwardThinkerEvent',
  'GlimpseTheFaceOfGodEvent',
  'HangarDeckEvent',
  'HumanFleetLookAtTopCrisisCardEvent',
  'HumanFleetLookAtTopDestinationCardEvent',
  'HybridTankEvent',
  'InfluentialEvent',
  'MaintenanceEngineerEvent',
  'MaximumFirepowerEvent',
  'OfferDutifulEvent',
  'OfferForwardThinkerEvent',
  'OfferMementoEvent',
  'OrganizedEvent',
  'OrganizedLocationEvent',
  'OrganizedNextEvent',
  'PlayQuorumCardWithoutTargetEvent',
  'PopularInfluenceEvent',
  'QuarantineEvent',
  'RaptorPilotEvent',
  'ResignationEvent',
  'ResoluteEvent',
  'ShipyardCylonEvent',
  'SkilledPoliticianChoiceEvent',
  'SkilledPoliticianEvent',
  'TakeQuorumCardEvent',
  'UnmannedViperRoundEvent',
  'UnorthodoxPlanEvent',
  'ViperActivationRoundEvent',
];

// cards looked at, turned over, discarded or put back, and what changes a skill check, a roll or a choice on a card
const ONLY_CARDS = [
  'BlindDevotionEvent',
  'ChooseSuperCrisisSectionEvent',
  'CommandAuthorityEvent',
  'ConsultTheOracleEvent',
  'CylonDetectorEvent',
  'CylonHatredEvent',
  'DeceitfulEvent',
  'Discard1MutinyCardEvent',
  'DiscardDownTo1MutinyCardEvent',
  'DiscardHeldQuorumCardEvent',
  'EngineRoomEvent',
  'FastLearnerIntoCheckEvent',
  'ForceTheirHandEvent',
  'FriendsInLowPlacesEvent',
  'GlimpseTheFaceOfGodPlaceEvent',
  'HereticDiscardEvent',
  'HumanDelusionEvent',
  'LogicBoundEvent',
  'LookAtAllLoyaltyCardsEvent',
  'LookAtLoyaltyCardEvent',
  'MoralCompassEvent',
  'MysteriousIntuitionEvent',
  'PlaceLockedShipEvent',
  'PlayInterruptCardEvent',
  'QuickFixEvent',
  'ReconEvent',
  'ReorderTopQuorumCardsEvent',
  'RevealMotiveCardEvent',
  'RevealPersonalGoalEvent',
  'TacticalPlotEvent',
  'UseArbitratorEvent',
  'UseChiefOfStaffEvent',
  'UseProbationEvent',
  'UseRollAbilityEvent',
];

function example(type: TypeRef, depth: number): unknown {
  switch (type.t) {
    case 'enum':
      return enumValues(type.name ?? '')[0];
    case 'int':
      return 2;
    case 'list':
      return [example(type.of as TypeRef, depth)];
    case 'ref':
      return depth > 2 ? null : exampleOf(type.name ?? '', depth + 1);
    default:
      return null;
  }
}

function exampleOf(record: string, depth = 0): Record<string, unknown> {
  return Object.fromEntries((recordNamed(record)?.components ?? []).map(({ name, type }) => [name, example(type, depth)]));
}

const onTable = (kind: string, values: Record<string, unknown> = {}) => {
  const event = { kind, ...exampleOf(kind), playerNumber: 1, ...values } as Answer;
  const move: Move = { option: null, followup: null, event, submits: true, pick: null };
  return targetsOf(move).filter((target) => target.type !== 'kind');
};

const kinds = Object.keys(schema.types).filter((name) => recordNamed(name)?.interfaces.includes('PlayerEvent'));

describe('the answers', () => {
  it('each have something on the board or the mats to click, but the ones about cards and the steps of the engine', () => {
    expect(kinds.filter((kind) => onTable(kind).length === 0).sort()).toEqual([...PICKS_CARDS, ...ABOUT_CARDS, ...STEPS].sort());
  });

  it('light what they are about where no field names it: the title an action belongs to, the character of an ability', () => {
    const piecesOf = (kind: string) => onTable(kind).flatMap((target) => (target.type === 'piece' ? [target.piece] : []));

    expect(piecesOf('OrderGalacticaToLeaveEvent')).toEqual(['title:ADMIRAL']);
    expect(piecesOf('CoupEvent')).toEqual(['ability:1']);
    expect(piecesOf('DiscardTraumaEvent')).toEqual(['trauma:1']);
  });

  it('light the component a value stands for, or the lack of one', () => {
    const bridge = (ability: string) => onTable('BasestarBridgeAbilityEvent', { ability });
    expect(bridge('GALACTICA_DAMAGE')).toEqual([{ type: 'piece', piece: 'hull:galactica' }]);
    expect(bridge('BASESTAR_OR_RAIDERS')).toEqual(['BASESTAR', 'RAIDER'].map((type) => ({ type: 'piece', piece: `supply:${type}` })));

    // the two options of "Binary Star" with one civilian ship left
    expect(onTable('PlaceCivilianShipsInFrontEvent')).toEqual([{ type: 'location', location: 'GALACTICA_SPACE_7_8' }]);
    expect(onTable('PlaceShipsEvent', { basestars: 0, raiders: 0, civilianShips: 1, cylonArea: null })).toEqual([{ type: 'location', location: 'GALACTICA_SPACE_1' }]);

    expect(onTable('ResistanceBombingsPassEvent', { targetPlayerNumber: null })).toEqual([{ type: 'piece', piece: 'all-forces' }]);
    const nobody = (card: string) => onTable('ChooseCrisisTargetEvent', { card, targetPlayerNumber: null });
    expect(nobody('THE_CIRCLE')).toEqual([{ type: 'piece', piece: 'current-player' }]);
    expect(nobody('REQUESTED_RESIGNATION')).toEqual([{ type: 'player', playerNumber: 1 }]);
  });

  it('each show what they do before they are sent, but the ones nothing certain shows of', () => {
    expect(kinds.filter((kind) => onTable(kind).length > 0 && !OUTCOMES[kind]).sort()).toEqual([...DECIDED_LATER, ...CHOSEN_NEXT, ...ONLY_CARDS].sort());
  });
});
