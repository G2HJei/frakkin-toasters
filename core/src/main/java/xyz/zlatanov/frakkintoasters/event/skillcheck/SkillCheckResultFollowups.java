package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.IntolerantEvent;
import xyz.zlatanov.frakkintoasters.event.character.IntolerantEventProcessor;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.RemoteActions;
import xyz.zlatanov.frakkintoasters.event.board.DecreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.board.PlaceCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.character.DeceitfulDiscards;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.KeepCrisisCardInPlayEvent;
import xyz.zlatanov.frakkintoasters.event.deck.ShuffleTreacheryIntoDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.FlipCylonOverlayEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.PlaceRebelBasestarEvent;
import xyz.zlatanov.frakkintoasters.event.mission.MissionResolvedEvent;
import xyz.zlatanov.frakkintoasters.event.mission.TurnMissionFaceDownEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.*;
import xyz.zlatanov.frakkintoasters.event.ship.*;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.*;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import xyz.zlatanov.frakkintoasters.event.jump.ObjectiveInstructionsEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.MoveFromDetentionEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.OfferOccupationForceDestructionEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.OfferPrepareOrEvacuateEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PlaceOccupationForceEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DestroyStackedShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SimultaneousDiscards;
import xyz.zlatanov.frakkintoasters.event.player.SimultaneousDraws;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;

import java.util.Optional;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.*;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.*;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.MoveFromDetentionEventProcessor.hasDestination;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.MoveFromDetentionEventProcessor.inDetention;
import static xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEventProcessor.canBecomePresident;
import static xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEventProcessor.anyoneToExamine;
import static xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEventProcessor.canExamine;
import static xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent.Area.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.*;
import static xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.FAILED;
import static xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.PASSED;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;

/**
 * Builds the followup of the active skill check's result, i.e. the pass, partial pass or fail effects printed on the
 * card. Effects shared by several skill checks use generic events (e.g. {@link DamageGalacticaEvent}), effects unique
 * to one skill check use the specialized events in {@code event.skillcheck.result}. "No effect" results give
 * {@link Followup#NONE}. Skill checks with the same result are grouped together.
 */
public class SkillCheckResultFollowups {

    private static final int LOW_SUPPLIES_FOOD_THRESHOLD = 6;

    private final GameView          game;
    // "Deceitful": one of Romo Lampkin's discards of a Crisis Card's check is smaller. A builder serves one result.
    private final DeceitfulDiscards deceitful;

    public SkillCheckResultFollowups(GameView game) {
        this.game = game;
        deceitful = DeceitfulDiscards.of(game, game.activeSkillCheck().type().onCrisisCard());
    }

    public Followup followup() {
        val skillCheck = game.activeSkillCheck();
        return switch (skillCheck.result()) {
            case PASS -> pass(skillCheck.type());
            case PARTIAL_PASS -> partialPass(skillCheck.type());
            case FAIL -> fail(skillCheck.type());
        };
    }

    private Followup pass(SkillCheckType type) {
        return switch (type) {
            // game board locations, acting on the character chosen by the location action
            case ADMIRALS_QUARTERS -> intolerant(sendTo(Location.BRIG, target()));
            case AIRLOCK -> single(new ExecuteEvent(target()));
            // "Pass this skill check to move to any location", on Galactica only (rule 9.2.4)
            case BRIG -> inBrig(game.player(target())) || RemoteActions.actsAt(game, target(), Location.BRIG)
                    ? single(new PlayerDecisionEvent<>(target(), LeaveBrigEvent.class, DESTINATION_GALACTICA))
                    : NONE;
            // "a character on New Caprica, human or Cylon": a Cylon player too, as at "Resistance Bombing"
            // (rule A2.3.11.1)
            case RESISTANCE_HQ -> single(new ExecuteEvent(target(), false, false, true));
            case DETENTION -> (inDetention(game, game.player(target())) || RemoteActions.actsAt(game, target(), Location.DETENTION))
                    && hasDestination(game, game.player(target()))
                    ? single(new PlayerDecisionEvent<>(target(), MoveFromDetentionEvent.class))
                    : NONE;
            case COLONIAL_DAY, IN_THE_RING, JOES_BAR -> single(gain(MORALE, 1));
            case FORCED_WATER_MINING, SCOUTING_FOR_WATER, THE_BLACK_MARKET -> single(gain(FOOD, 1));
            case SCOUTING_FOR_FUEL -> single(gain(FUEL, 1));
            case REUNITE_THE_FLEET -> single(gain(POPULATION, 1));
            case SABOTAGE_INVESTIGATED -> single(lose(FOOD, 1));
            case EARTH_IN_RUINS, ENEMY_OF_MY_ENEMY -> single(lose(MORALE, 1));
            case CRIPPLED_RAIDER, NETWORK_COMPUTERS, CONSULT_THE_PRISONER, MYSTERIOUS_GUIDE, THE_PASSAGE,
                 HYBRID_IN_PANIC -> single(new IncreaseJumpPreparationEvent());
            case INFORMING_THE_PUBLIC, TERRORIST_INVESTIGATIONS, CODE_BLUE -> anyoneToExamine(game, currentPlayer())
                    ? single(new PlayerDecisionEvent<>(currentPlayer(), LookAtLoyaltyCardEvent.class))
                    : NONE;
            case MANDATORY_TESTING -> canExamine(game, president(), currentPlayer())
                    ? single(new LookAtLoyaltyCardEvent(president(), currentPlayer()))
                    : NONE;
            case GUILT_BY_COLLUSION -> mayChooseCharacterForBrig(currentPlayer());
            case FAMILIAR_FACE -> mayChooseCharacterForBrig(admiral());
            case REBUILD_TRUST -> each(this::inBrig, p -> optional(p,
                    new PlayerDecisionEvent<>(p, LeaveBrigEvent.class, DESTINATION_GALACTICA)));
            case FULFILLER_OF_PROPHECY -> single(new DrawSkillCardsOfColorEvent(currentPlayer(), POLITICS, 1));
            case MEDICAL_BREAKTHROUGH -> SimultaneousDraws.of(humans(), human -> 1);
            case TEMPLE_OF_THE_FIVE -> optional(currentPlayer(),
                    new PlayerDecisionEvent<>(currentPlayer(), DrawSkillCardsEvent.class, DRAW_EXACTLY_2));
            case REACTOR_CRITICAL -> single(treachery(currentPlayer(), 2));
            case FOOTAGE_TRANSMITTED -> eachPlayer(p -> single(treachery(p, 1)));
            case CONSULT_THE_HYBRID -> all(new DrawMutinyCardEvent(currentPlayer()), new ConsultTheHybridPassEvent());
            case FLEET_MOBILIZATION -> all(new ActivateCylonBasestarsEvent(), new LaunchRaidersEvent());
            case ANALYZE_ENEMY_FIGHTER -> single(new AnalyzeEnemyFighterPassEvent());
            // "Place this card next to the Kobol Objective card. It counts as 1 distance.", which can reach a distance of the
            // Objective Card (rule 12.4)
            case LEGENDARY_DISCOVERY -> all(new KeepCrisisCardInPlayEvent(type), new ObjectiveInstructionsEvent(game.distanceTraveled()));
            case STANDOFF_WITH_PEGASUS -> single(new StandoffWithPegasusPassEvent());
            case CYLON_GENOCIDE -> single(new CylonGenocidePassEvent());
            case MYSTERIOUS_MESSAGE -> single(new MysteriousMessagePassEvent());
            case SET_A_TRAP -> single(new SetATrapPassEvent());
            case STRANGE_BEACON -> single(new StrangeBeaconPassEvent());
            // Mission Cards (rule 9.9.3): the basestars off the main board, one of them out of the game
            case MISSION_ATTACK_ON_THE_COLONY -> mission(PASSED, single(new AttackOnTheColonyPassEvent()));
            // the Rebel Basestar joins on the human side
            case MISSION_CYLON_CIVIL_WAR -> mission(PASSED, single(new PlaceRebelBasestarEvent(Allegiance.HUMAN)));
            // the Cylon Locations overlay turns to "Hub Destroyed"
            case MISSION_DESTROY_THE_HUB -> mission(PASSED, single(new FlipCylonOverlayEvent()));
            // the card's distance counts at once, and it lies next to the Objective Card after the next jump
            case MISSION_DIGGING_UP_THE_PAST, MISSION_THE_SEARCH_FOR_HOME -> mission(PASSED);
            // 2 food, and a damaged location of the current player's choice repaired
            case MISSION_NEEDS_OF_THE_PEOPLE -> mission(PASSED, single(gain(FOOD, 2)), needsOfThePeopleRepair());
            // a miracle token for every human player without one
            case MISSION_RESCUE_HERA -> mission(PASSED, single(new RescueHeraPassEvent()));
            // the heavy raiders and centurions off the main board, 2 of each out of the game
            case MISSION_THE_RED_STRIPES -> mission(PASSED, single(new TheRedStripesPassEvent()));
            // New Caprica crises (rule A2.3.11)
            case LABOR_UNION_STRIKE -> single(gain(MORALE, 1));
            // "prepare or evacuate 1 civilian ship"
            case DECODE_CYLON_MAPS, ORGANIZE_THE_PILOTS, RECOVER_LAUNCH_KEYS -> prepareOrEvacuate();
            // ... and then the jump track's +1
            case INTRA_ATMOS_ENTRY -> allOf(prepareOrEvacuate(), single(new IncreaseJumpPreparationEvent()));
            // "Each human player may draw 2 Skill Cards"
            case DISSENT_AMONG_CYLONS -> SimultaneousDraws.mayDraw2(humans());
            // "destroy 1 occupation force": the current player picks where tokens stand in several
            case PREPARE_FOR_A_FIGHT -> single(new OfferOccupationForceDestructionEvent(currentPlayer()));
            // "The current player may move 1 character from "Detention" to any other New Caprica location."
            case RESCUE_DETAINEES, SECOND_THOUGHTS -> currentPlayerMaySomeoneFromDetention();
            case RESISTANCE_BOMBINGS -> ResistanceBombingsPassEventProcessor.offer(game);
            case ARRESTS_AT_NIGHT, BETRAYED_FROM_WITHIN, BRUTAL_TREATMENT, CENTURION_AMBUSH, CONTACT_INFORMANT,
                 CONTACT_RAPTOR, HELD_FOR_QUESTIONING, HIDING_UNDERGROUND, MEET_LIAISON_OFFICER, NCP_RECRUITMENT,
                 PLAYING_WITH_EMOTIONS, PREPARE_THE_CIVILIANS -> NONE;
            case ADMIRAL_GRILLED, A_TRAITOR_ACCUSED, BOMB_THREAT, CRASH_LANDING, CYLON_ACCUSATION, CYLON_SCREENINGS,
                 CYLON_TRACKING_DEVICE, CYLON_VIRUS, DETECTOR_SABOTAGE, ELECTIONS_LOOM, HANGAR_ACCIDENT,
                 JUMP_COMPUTER_FAILURE, KEEP_TABS_ON_VISITOR, LOSS_OF_A_FRIEND, LOW_SUPPLIES, MISSING_G4_EXPLOSIVES,
                 PRISONER_REVOLT, PRISON_LABOR, RESISTANCE, SECURITY_BREACH, SEND_SURVEY_TEAM, TERRORIST_BOMBER,
                 THE_OLYMPIC_CARRIER, UNEXPECTED_REUNION, UNIDENTIFIED_SHIP, WATER_SABOTAGED, WEAPON_MALFUNCTION,
                 WITCH_HUNT, AN_OFFER_OF_PEACE, DEFENDING_A_PRISONER, REVIEW_GALACTICAS_LOG, TRAINING_SNAFU,
                 UNSETTLING_STORIES, AIRLOCK_LEAK, CENTURION_ASSAULT, DIVISIVE_BEHAVIOR, GUILTY_CONSCIENCE,
                 HAUNTED_BY_THE_PAST, HERA_RESCUED, HIDDEN_IDENTITY, POWER_FAILURE, RAPTOR_MALFUNCTION,
                 THREAT_OF_SUPER_NOVA, UNEXPLAINED_DEATHS, UNFAIR_BIAS, A_DESPERATE_PACT, DOMESTIC_DISPUTE,
                 GALACTICA_FALLING_APART, GIVE_IN_TO_DESPAIR, INCITEMENT_TO_MUTINY, INSUBORDINATE_CREW,
                 ONE_LAST_COCKTAIL, QUORUM_IN_UPROAR, RALLYING_SUPPORT, RELIGIOUS_TURMOIL, SECRET_MEETINGS,
                 BOMB_ON_COLONIAL_1, CYLON_INTRUDERS, FIRE_ALL_MISSILES, HUMAN_PRISONER, INBOUND_NUKES, THE_FARM ->
                    NONE;
        };
    }

    private Followup partialPass(SkillCheckType type) {
        return switch (type) {
            case ELECTIONS_LOOM, WITCH_HUNT -> single(lose(MORALE, 1));
            case HANGAR_ACCIDENT, PRISONER_REVOLT, THE_OLYMPIC_CARRIER -> single(lose(POPULATION, 1));
            case RESISTANCE, THE_FARM -> single(lose(FOOD, 1));
            case GIVE_IN_TO_DESPAIR -> all(lose(FOOD, 1), treachery(currentPlayer(), 3));
            case LOSS_OF_A_FRIEND, HYBRID_IN_PANIC -> currentPlayerDiscards(discard(currentPlayer(), 2));
            case REVIEW_GALACTICAS_LOG -> single(discard(admiral(), 3));
            case AN_OFFER_OF_PEACE, INCITEMENT_TO_MUTINY -> single(new ShuffleTreacheryIntoDestinyDeckEvent(2));
            case CYLON_INTRUDERS -> single(new PlaceCenturionsEvent(1));
            case FOOTAGE_TRANSMITTED -> each(p -> !p.isHuman(), p -> single(treachery(p, 2)));
            case MANDATORY_TESTING, TERRORIST_INVESTIGATIONS, MEDICAL_BREAKTHROUGH -> NONE;
            case BETRAYED_FROM_WITHIN -> game.currentPlayer().isHuman()
                    ? all(discardRandom(currentPlayer(), 2), treachery(currentPlayer(), 2))
                    : NONE;
            case DISSENT_AMONG_CYLONS, INTRA_ATMOS_ENTRY, LABOR_UNION_STRIKE, RESISTANCE_BOMBINGS -> NONE;
            default -> throw new FrakCallTheAdmiralException(); // no partial pass result printed
        };
    }

    private Followup fail(SkillCheckType type) {
        return switch (type) {
            case DIVISIVE_BEHAVIOR, SECRET_MEETINGS, GUILT_BY_COLLUSION, MANDATORY_TESTING, TERRORIST_INVESTIGATIONS ->
                    single(lose(MORALE, 1));
            case COLONIAL_DAY, INFORMING_THE_PUBLIC, EARTH_IN_RUINS, GIVE_IN_TO_DESPAIR, REBUILD_TRUST ->
                    single(lose(MORALE, 2));
            case ANALYZE_ENEMY_FIGHTER, CRIPPLED_RAIDER, FULFILLER_OF_PROPHECY, UNIDENTIFIED_SHIP ->
                    single(lose(POPULATION, 1));
            case WATER_SABOTAGED -> single(lose(FOOD, 2));
            case HYBRID_IN_PANIC, REACTOR_CRITICAL -> single(lose(FUEL, 1));
            case LOW_SUPPLIES ->
                    single(lose(MORALE, game.boards().galactica().food() < LOW_SUPPLIES_FOOD_THRESHOLD ? 2 : 1));
            case PRISON_LABOR -> all(lose(MORALE, 1), lose(FOOD, 1));
            case RESISTANCE -> all(lose(FOOD, 1), lose(FUEL, 1));
            case FORCED_WATER_MINING -> all(lose(POPULATION, 1), lose(MORALE, 1));
            case THE_OLYMPIC_CARRIER, UNEXPLAINED_DEATHS -> all(lose(MORALE, 1), lose(POPULATION, 1));
            case ONE_LAST_COCKTAIL -> all(lose(FOOD, 1), lose(MORALE, 1));
            case THE_BLACK_MARKET -> all(lose(FOOD, 2), lose(MORALE, 1));
            case SABOTAGE_INVESTIGATED -> all(lose(MORALE, 1), lose(FUEL, 1), lose(FOOD, 1));
            case INBOUND_NUKES -> all(lose(FUEL, 1), lose(FOOD, 1), lose(POPULATION, 1));
            case CYLON_ACCUSATION -> single(sendTo(Location.BRIG, currentPlayer()));
            case CODE_BLUE, HIDDEN_IDENTITY, JOES_BAR -> all(lose(MORALE, 1), sendTo(Location.BRIG, currentPlayer()));
            case TERRORIST_BOMBER, IN_THE_RING, DOMESTIC_DISPUTE ->
                    all(lose(MORALE, 1), sendTo(SICKBAY, currentPlayer()));
            case SEND_SURVEY_TEAM -> all(sendTo(SICKBAY, currentPlayer()), new DestroyRaptorEvent());
            case AIRLOCK_LEAK -> all(new DamageBattlestarEvent(), sendTo(SICKBAY, currentPlayer()));
            case CENTURION_ASSAULT -> all(new DestroyRaptorEvent(), sendTo(SICKBAY, currentPlayer()));
            case SET_A_TRAP -> all(new PlaceCenturionsEvent(1), sendTo(SICKBAY, currentPlayer()));
            case A_TRAITOR_ACCUSED -> ChooseCharacterForBrigEventProcessor.offer(game, currentPlayer());
            case WITCH_HUNT, SECURITY_BREACH, ADMIRAL_GRILLED, ELECTIONS_LOOM, LOSS_OF_A_FRIEND, REVIEW_GALACTICAS_LOG,
                 RELIGIOUS_TURMOIL, MEDICAL_BREAKTHROUGH, REUNITE_THE_FLEET, UNSETTLING_STORIES, UNEXPECTED_REUNION,
                 FAMILIAR_FACE, INSUBORDINATE_CREW, CYLON_SCREENINGS, A_DESPERATE_PACT -> thenRest(lose(MORALE, 1));
            case MISSING_G4_EXPLOSIVES -> allOf(single(lose(FOOD, 1)), sendCharactersIn(Location.BRIG, ARMORY));
            case WEAPON_MALFUNCTION ->
                    allOf(single(new DamageVipersEvent(2, SPACE)), sendCharactersIn(SICKBAY, WEAPONS_CONTROL));
            case CYLON_VIRUS -> allOf(sendCharactersIn(SICKBAY, FTL_CONTROL), single(new PlaceCenturionsEvent(1)));
            case DETECTOR_SABOTAGE ->
                    allOf(sendCharactersIn(SICKBAY, RESEARCH_LAB), single(new KeepCrisisCardInPlayEvent(type)));
            case BOMB_ON_COLONIAL_1 -> thenRest(lose(MORALE, 2));
            case CONSULT_THE_PRISONER ->
                    allOf(eachPlayerDiscards1(), single(sendTo(Location.BRIG, currentPlayer())));
            case MYSTERIOUS_GUIDE ->
                    allOf(single(lose(FUEL, 1)), currentPlayerDiscards(discardAll(currentPlayer())));
            case UNFAIR_BIAS -> allOf(single(new DamageBattlestarEvent()),
                    currentPlayerDiscards(discardAll(currentPlayer())));
            case GUILTY_CONSCIENCE -> currentPlayerDiscards(discardRandom(currentPlayer(), 3));
            case HAUNTED_BY_THE_PAST -> eachPlayer(p -> discardUnlessCylon(game, p, discardRandom(p, 1)));
            case QUORUM_IN_UPROAR ->
                    all(new QuorumInUproarFailEvent(), discardRandom(president(), 2));
            case RALLYING_SUPPORT ->
                    all(lose(POPULATION, 1), new DrawMutinyCardEvent(currentPlayer()), treachery(currentPlayer(), 1));
            case FOOTAGE_TRANSMITTED -> allOf(each(p -> !p.isHuman(), p -> single(treachery(p, 2))),
                    single(new FootageTransmittedFailEvent()));
            case AN_OFFER_OF_PEACE -> all(lose(MORALE, 1), new ShuffleTreacheryIntoDestinyDeckEvent(2));
            case CONSULT_THE_HYBRID -> all(lose(FOOD, 1), new ShuffleTreacheryIntoDestinyDeckEvent(2));
            case INCITEMENT_TO_MUTINY -> single(new ShuffleTreacheryIntoDestinyDeckEvent(4));
            case PRISONER_REVOLT -> allOf(single(lose(POPULATION, 1)), presidentChoosesAnotherPresident());
            case THREAT_OF_SUPER_NOVA -> all(lose(POPULATION, 1), new DamageBattlestarEvent());
            case GALACTICA_FALLING_APART -> all(lose(MORALE, 1), new DamageBattlestarEvent());
            case ENEMY_OF_MY_ENEMY -> all(lose(MORALE, 2), new DamageBattlestarEvent());
            case CYLON_INTRUDERS -> all(new DamageBattlestarEvent(), new PlaceCenturionsEvent(2));
            case NETWORK_COMPUTERS -> all(lose(POPULATION, 1), new PlaceCenturionsEvent(1));
            case JUMP_COMPUTER_FAILURE -> all(lose(POPULATION, 1), new DecreaseJumpPreparationEvent());
            case POWER_FAILURE, STRANGE_BEACON, TEMPLE_OF_THE_FIVE -> single(new DecreaseJumpPreparationEvent());
            case SCOUTING_FOR_FUEL, SCOUTING_FOR_WATER -> all(lose(FUEL, 1), new DestroyRaptorEvent());
            case LEGENDARY_DISCOVERY -> all(lose(FOOD, 1), new DestroyRaptorEvent());
            case HERA_RESCUED -> all(lose(MORALE, 2), new DestroyRaptorEvent());
            case RAPTOR_MALFUNCTION -> all(new DamageBattlestarEvent(), new DestroyRaptorEvent());
            case CYLON_TRACKING_DEVICE -> all(new DestroyRaptorEvent(), new PlaceShipsEvent(1, 0, 2));
            case HANGAR_ACCIDENT -> all(lose(POPULATION, 1), new DamageVipersEvent(2, RESERVES));
            case STANDOFF_WITH_PEGASUS -> all(lose(POPULATION, 1), lose(MORALE, 1), new DamageVipersEvent(1, SPACE));
            case TRAINING_SNAFU -> single(new DamageVipersEvent(3, SPACE_OR_RESERVES));
            case BOMB_THREAT -> all(lose(MORALE, 1), new DrawAndDestroyCivilianShipsEvent(1));
            case FIRE_ALL_MISSILES -> single(new DrawAndDestroyCivilianShipsEvent(2));
            case MYSTERIOUS_MESSAGE -> all(new LaunchRaidersEvent(), new ActivateCylonBasestarsEvent());
            case CYLON_GENOCIDE -> all(lose(MORALE, 1), new ActivateCylonBasestarsEvent(), new LaunchRaidersEvent(),
                    new ActivateHeavyRaidersAndCenturionsEvent());
            case FLEET_MOBILIZATION -> all(lose(MORALE, 1), new ActivateCylonBasestarsEvent(),
                    new ActivateRaidersEvent(), new ActivateHeavyRaidersAndCenturionsEvent(),
                    new LaunchRaidersEvent());
            case CRASH_LANDING -> single(new CrashLandingFailEvent());
            case KEEP_TABS_ON_VISITOR -> single(new KeepTabsOnVisitorFailEvent());
            case DEFENDING_A_PRISONER -> all(lose(MORALE, 1), new DefendingAPrisonerFailEvent());
            case THE_PASSAGE -> single(new DestroyCivilianShipsEvent(2));
            case HUMAN_PRISONER -> single(new HumanPrisonerFailEvent());
            case THE_FARM -> all(lose(FOOD, 1), lose(POPULATION, 1), new KeepCrisisCardInPlayEvent(type));
            case ADMIRALS_QUARTERS, AIRLOCK, BRIG, RESISTANCE_HQ, DETENTION -> NONE;
            // New Caprica crises (rule A2.3.11); "if the current player is on New Caprica" reads where he is then
            case DISSENT_AMONG_CYLONS, NCP_RECRUITMENT, PLAYING_WITH_EMOTIONS, RESCUE_DETAINEES, SECOND_THOUGHTS ->
                    single(lose(MORALE, 1));
            case HIDING_UNDERGROUND -> single(lose(FOOD, 1));
            case CONTACT_INFORMANT, RESISTANCE_BOMBINGS -> all(lose(MORALE, 1), lose(POPULATION, 1));
            case ARRESTS_AT_NIGHT, HELD_FOR_QUESTIONING, PREPARE_FOR_A_FIGHT ->
                    allOf(single(lose(MORALE, 1)), currentPlayerOnNewCapricaTo(Location.DETENTION));
            case BRUTAL_TREATMENT -> allOf(single(lose(MORALE, 1)), currentPlayerOnNewCapricaTo(MEDICAL_CENTER));
            case CENTURION_AMBUSH -> allOf(single(lose(POPULATION, 1)), currentPlayerOnNewCapricaTo(MEDICAL_CENTER));
            case LABOR_UNION_STRIKE -> allOf(single(lose(FOOD, 1)), currentPlayerOnNewCapricaTo(Location.DETENTION));
            case RECOVER_LAUNCH_KEYS ->
                    allOf(single(lose(POPULATION, 1)), currentPlayerOnNewCapricaTo(Location.DETENTION));
            case BETRAYED_FROM_WITHIN -> onCurrentPlayer(new ExecuteEvent(currentPlayer()));
            case CONTACT_RAPTOR -> allOf(single(lose(MORALE, 1)), currentPlayerDiscards(discard(currentPlayer(), 2)));
            case DECODE_CYLON_MAPS -> all(lose(MORALE, 1), new PlaceOccupationForceEvent(OCCUPATION_AUTHORITY));
            case PREPARE_THE_CIVILIANS -> all(lose(FOOD, 1), new PlaceOccupationForceEvent(OCCUPATION_AUTHORITY));
            // "Galactica is damaged if it is in orbit": no damage while it is away (rule 14.4.4)
            case INTRA_ATMOS_ENTRY -> game.galacticaAway()
                    ? single(lose(FUEL, 1))
                    : all(lose(FUEL, 1), new DamageBattlestarEvent());
            case MEET_LIAISON_OFFICER -> all(lose(FUEL, 1), new DestroyRaptorEvent());
            // the top Locked ship, else the top Prepared one
            case ORGANIZE_THE_PILOTS -> single(new DestroyStackedShipEvent());
            // Mission Cards (rule 9.9.3): a basestar in front of Galactica, which is damaged
            case MISSION_ATTACK_ON_THE_COLONY ->
                    mission(FAILED, all(new PlaceShipsEvent(1, 0, 0), new DamageBattlestarEvent()));
            // the Rebel Basestar joins on the Cylon side
            case MISSION_CYLON_CIVIL_WAR -> mission(FAILED, single(new PlaceRebelBasestarEvent(Allegiance.CYLON)));
            // 1 population, every viper in space back to the "Reserves" (decision 14 of the plan: piloted ones too, as
            // at a jump), then 2 vipers damaged
            case MISSION_DESTROY_THE_HUB -> mission(FAILED, all(lose(POPULATION, 1), new ReturnVipersToReservesEvent(true),
                    new DamageVipersEvent(2, SPACE_OR_RESERVES)));
            // 2 Treachery Cards into the Destiny deck, and the card face down: it counts nothing
            case MISSION_DIGGING_UP_THE_PAST ->
                    mission(FAILED, all(new ShuffleTreacheryIntoDestinyDeckEvent(2), new TurnMissionFaceDownEvent()));
            // 1 food, and a Treachery Card for every human player
            case MISSION_NEEDS_OF_THE_PEOPLE ->
                    mission(FAILED, single(lose(FOOD, 1)), eachHuman(p -> single(treachery(p, 1))));
            // 1 morale and a raptor
            case MISSION_RESCUE_HERA -> mission(FAILED, all(lose(MORALE, 1), new DestroyRaptorEvent()));
            // a heavy raider in front of Galactica and a centurion at the start of the Boarding Party track
            case MISSION_THE_RED_STRIPES -> mission(FAILED, all(new TheRedStripesFailEvent(), new PlaceCenturionsEvent(1)));
            // 1 fuel, and the card face down: it counts nothing
            case MISSION_THE_SEARCH_FOR_HOME -> mission(FAILED, all(lose(FUEL, 1), new TurnMissionFaceDownEvent()));
        };
    }

    public static boolean failHasRest(SkillCheckType type) {
        return switch (type) {
            case WITCH_HUNT, SECURITY_BREACH, BOMB_ON_COLONIAL_1, ADMIRAL_GRILLED, ELECTIONS_LOOM, LOSS_OF_A_FRIEND,
                 REVIEW_GALACTICAS_LOG, RELIGIOUS_TURMOIL, MEDICAL_BREAKTHROUGH, REUNITE_THE_FLEET, UNSETTLING_STORIES,
                 UNEXPECTED_REUNION, FAMILIAR_FACE, INSUBORDINATE_CREW, CYLON_SCREENINGS, A_DESPERATE_PACT -> true;
            default -> false;
        };
    }

    // What follows the morale loss of a fail that goes on to name someone (ResolveSkillCheckFailRestEvent).
    public Followup failRest() {
        val type = game.activeSkillCheck().type();
        return switch (type) {
            case WITCH_HUNT -> chooseCharacterForSickbay(game);
            case SECURITY_BREACH -> sendCharactersIn(SICKBAY, COMMAND);
            case BOMB_ON_COLONIAL_1 -> allOf(
                    sendCharactersIn(SICKBAY, QUORUM_CHAMBER, PRESS_ROOM, PRESIDENTS_OFFICE, Location.ADMINISTRATION),
                    single(new KeepCrisisCardInPlayEvent(type)));
            case ADMIRAL_GRILLED -> single(discard(admiral(), 2));
            case ELECTIONS_LOOM -> single(discard(president(), 4));
            case LOSS_OF_A_FRIEND -> currentPlayerDiscards(discard(currentPlayer(), 2));
            case REVIEW_GALACTICAS_LOG -> single(discard(admiral(), 5));
            case RELIGIOUS_TURMOIL -> eachPlayerDiscards1();
            case MEDICAL_BREAKTHROUGH, REUNITE_THE_FLEET, UNSETTLING_STORIES -> eachPlayerDiscardsAndDrawsTreachery();
            case UNEXPECTED_REUNION -> currentPlayerDiscards(discardAll(currentPlayer()));
            case FAMILIAR_FACE -> single(discardAll(admiral()));
            case INSUBORDINATE_CREW -> each(p -> p.mutinyCards().isEmpty(), p -> single(new DrawMutinyCardEvent(p)));
            case CYLON_SCREENINGS -> lookAtLoyaltyCardOfPresidentOrAdmiral();
            case A_DESPERATE_PACT -> single(new DetermineNextPresidentEvent(president()));
            default -> throw new FrakCallTheAdmiralException("The fail of " + type + " has no rest");
        };
    }

    private static Followup thenRest(Event first) {
        return all(first, new ResolveSkillCheckFailRestEvent());
    }

    // A Mission Card's outcome goes first, so a passed distance mission counts before anything else happens.
    private Followup mission(MissionOutcome outcome, Followup... effects) {
        return allOf(Stream.concat(Stream.of(single(new MissionResolvedEvent(outcome))), Arrays.stream(effects))
                .toArray(Followup[]::new));
    }

    // Inside a mission's effects the current player chooses (decision 9 of the plan, choices.md).
    private Followup needsOfThePeopleRepair() {
        return NeedsOfThePeoplePassEventProcessor.canRepair(game)
                ? single(new PlayerDecisionEvent<>(currentPlayer(), NeedsOfThePeoplePassEvent.class))
                : NONE;
    }

    private int currentPlayer() {
        return game.turn().currentPlayerNumber();
    }

    private int president() {
        return game.playerNumber(game.president());
    }

    private int admiral() {
        return game.playerNumber(game.admiral());
    }

    private int target() {
        return Optional.ofNullable(game.activeSkillCheck().targetPlayerNumber())
                .orElseThrow(FrakCallTheAdmiralException::new);
    }

    private boolean inBrig(PlayerView player) {
        return game.boards().galactica().charactersIn(Location.BRIG).contains(player.character());
    }

    private List<PlayerView> playersFromCurrent() {
        return playersFrom(game, currentPlayer());
    }

    private Followup eachPlayer(IntFunction<Followup> followup) {
        return each(p -> true, followup);
    }

    // "Each human player"
    private Followup eachHuman(IntFunction<Followup> followup) {
        return each(PlayerView::isHuman, followup);
    }

    private List<PlayerView> humans() {
        return playersFromCurrent().stream().filter(PlayerView::isHuman).toList();
    }

    private Followup each(Predicate<PlayerView> filter, IntFunction<Followup> followup) {
        return allOf(playersFromCurrent().stream()
                .filter(filter)
                .map(p -> followup.apply(p.number()))
                .toArray(Followup[]::new));
    }

    private Event discard(int playerNumber, int count) {
        return deceitful.discard(playerNumber, count);
    }

    private Event discardRandom(int playerNumber, int count) {
        return deceitful.discardRandom(playerNumber, count);
    }

    private Event discardAll(int playerNumber) {
        return deceitful.discardAll(playerNumber);
    }

    // A revealed Cylon can be the current player of a check when he resolves a Crisis Card at "Caprica".
    private Followup currentPlayerDiscards(Event discard) {
        return discardUnlessCylon(game, currentPlayer(), discard);
    }

    // He ignores an execution (rule 6.1.2.1).
    private Followup onCurrentPlayer(Event penalty) {
        return game.currentPlayer().isHuman() ? single(penalty) : NONE;
    }

    // A revealed Cylon ignores being sent to "Sickbay" or the "Brig" (rule 6.1.2.1), e.g. at "Caprica".
    // "Intolerant": Helena Cain may have the target executed instead, on a strong enough pass.
    private Followup intolerant(Event toTheBrig) {
        return IntolerantEventProcessor.user(game)
                .map(cain -> one(new IntolerantEvent(cain.number(), target()), toTheBrig))
                .orElse(single(toTheBrig));
    }

    private Event sendTo(Location destination, int playerNumber) {
        if (!game.player(playerNumber).isHuman()) {
            return new NoOpEvent(playerNumber);
        }
        return switch (destination) {
            case SICKBAY -> new SendToSickbayEvent(playerNumber);
            case BRIG -> new SendToBrigEvent(playerNumber);
            default -> throw new FrakCallTheAdmiralException();
        };
    }

    private Followup mayChooseCharacterForBrig(int chooser) {
        val decision = ChooseCharacterForBrigEventProcessor.offer(game, chooser);
        return decision == NONE ? NONE : one(decision, single(new NoOpEvent(chooser)));
    }

    private Followup sendCharactersIn(Location destination, Location... locations) {
        return all(Arrays.stream(locations)
                .flatMap(location -> game.boards().galactica().charactersIn(location).stream())
                .map(game::playerNumber)
                .sorted()
                .map(playerNumber -> sendTo(destination, playerNumber))
                .toArray(Event[]::new));
    }

    // Only asked when another player can take the title, so the decision has an answer.
    private Followup presidentChoosesAnotherPresident() {
        val anyoneEligible = game.players().stream().anyMatch(p -> canBecomePresident(game, p.character()));
        return anyoneEligible ? single(new PlayerDecisionEvent<>(president(), MakePresidentEvent.class)) : NONE;
    }

    // A revealed Cylon ignores it (rule 6.1.2.1), and one in "Detention" stays there.
    private Followup currentPlayerOnNewCapricaTo(Location location) {
        val current = game.currentPlayer();
        if (!current.isHuman() || !game.onNewCaprica(current) || game.imprisoned(current)) {
            return NONE;
        }
        return single(location == Location.DETENTION
                ? new SendToBrigEvent(current.number(), Location.DETENTION)
                : new SendToSickbayEvent(current.number()));
    }

    // The current player prepares or evacuates, only what can happen (choices.md, "New Caprica").
    private Followup prepareOrEvacuate() {
        return single(new OfferPrepareOrEvacuateEvent(currentPlayer()));
    }

    private Followup currentPlayerMaySomeoneFromDetention() {
        val current = currentPlayer();
        val options = new ArrayList<Event>();
        playersFromCurrent().stream()
                .filter(player -> inDetention(game, player))
                .forEach(player -> LocationsArea.NEW_CAPRICA.locations().stream()
                        .filter(destination -> MoveFromBrigEventProcessor.isValidDestination(Location.DETENTION,
                                destination))
                        .forEach(destination -> options.add(new MoveFromBrigEvent(player.number(), destination))));
        if (options.isEmpty()) {
            return NONE;
        }
        options.add(new NoOpEvent(current)); // "may"
        return one(options.toArray(Event[]::new));
    }

    // Each in turn, a Cylon player too: he ignores the discard, and draws the Treachery Card (Tim Uren in the BoardGameGeek
    // FAQ).
    private Followup eachPlayerDiscardsAndDrawsTreachery() {
        return eachPlayer(p -> allOf(discardUnlessCylon(game, p, discard(p, 1)), single(treachery(p, 1))));
    }

    private Followup eachPlayerDiscards1() {
        return SimultaneousDiscards.of(game, playersFromCurrent(),
                (player, kind) -> single(deceitful.discard(player, 1, kind)));
    }

    private Followup lookAtLoyaltyCardOfPresidentOrAdmiral() {
        return one(IntStream.of(president(), admiral())
                .distinct()
                .filter(target -> canExamine(game, currentPlayer(), target))
                .mapToObj(target -> new LookAtLoyaltyCardEvent(currentPlayer(), target))
                .toArray(Event[]::new));
    }
}
