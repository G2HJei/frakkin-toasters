package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.event.ResolveCapricaCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AggressiveTacticsEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DeclareMartialLawEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.MeticulousEvent;
import xyz.zlatanov.frakkintoasters.event.character.QuickFixEvent;
import xyz.zlatanov.frakkintoasters.event.character.ReligiousVisionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisTargetEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.PlaceBattleShipsEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CapricaDrawAndResolveCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.HybridTankEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.HybridTankEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.ReorderTopCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.GalacticaReturnsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBattlestarEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageChosenViperEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamagePegasusEvent;
import xyz.zlatanov.frakkintoasters.event.ship.HeavyRaiderBoardsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.LaunchShipsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActivateCylonShipsStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.DiscardStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CylonActivation;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.BoardingParty;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class CrisisCardsTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
        seat(4, TOM_ZAREK, ADMIRALS_QUARTERS);
        president(4);
        admiral(1);
        cag(2);
        destiny(card(1, REPAIR), card(1, REPAIR), card(1, REPAIR), card(1, REPAIR));
    }

    // "The Cylon may choose to apply any negative effect he desires, for whatever reason. Each Cylon may make this choice
    // independently." (Corey) He would hardly ever, so we don't ask him: he keeps his cards, and draws the Treachery
    // (choices.md).
    @Test
    void aCylonIsNotAskedWhetherToTakeANegativeEffect() {
        reveal(2, CYLON_REDUCE_MORALE);
        reveal(3, CYLON_SEND_TO_BRIG);
        everyoneHolds(card(1, REPAIR));

        check(SkillCheckType.UNSETTLING_STORIES);
        passUntil(DiscardSkillCardsEvent.class);
        discardsRepair(1);
        assertEquals(4, asked());
        discardsRepair(4);
        passAll();

        assertEquals(List.of(SkillCardColor.TREACHERY, SkillCardColor.ENGINEERING), colorsHeld(2));
        assertEquals(List.of(SkillCardColor.TREACHERY, SkillCardColor.ENGINEERING), colorsHeld(3));
    }

    // "Each player discards and draws in turn starting with the current player and proceeding clockwise." (Tim)
    @Test
    void eachPlayerDiscardsAndDrawsInTurn() {
        reveal(1, CYLON_REDUCE_MORALE);
        everyoneHolds(card(1, REPAIR));

        check(SkillCheckType.UNSETTLING_STORIES);
        passUntil(DiscardSkillCardsEvent.class);
        for (int player = 2; player <= 4; player++) {
            assertEquals(player, asked());
            assertEquals(List.of(SkillCardColor.TREACHERY, SkillCardColor.ENGINEERING), colorsHeld(1)); // the Cylon ignores the discard
            for (int other = 2; other <= 4; other++) {
                assertEquals(other < player ? List.of(SkillCardColor.TREACHERY) : List.of(SkillCardColor.ENGINEERING), colorsHeld(other));
            }
            discardsRepair(player);
        }
        passAll();
    }

    // "If there are any Centurions on board, move them all one space forward": those that board now start on the track.
    @Test
    void theCenturionsMoveBeforeOthersBoard() {
        setUp(ops -> {
            ops.galactica().placeCenturion();
            ops.galactica().placeHeavyRaider(GALACTICA_SPACE_4);
            ops.galactica().placeHeavyRaider(GALACTICA_SPACE_3);
        });

        run(new ActivateHeavyRaidersAndCenturionsEvent());

        assertEquals(List.of(BoardingParty.START, BoardingParty.POSITION_1), boarding());
        assertEquals(List.of(GALACTICA_SPACE_1), heavyRaiders());
    }

    // "The current player chooses which heavy raiders, that are next to a launch tube, board Galactica until all Centurions
    // are on the boarding party track. The heavy raiders next to a launch tube that cannot board ... stay on the main board,
    // without moving."
    @Test
    void theCurrentPlayerChoosesWhichHeavyRaidersBoardWithTooFewCenturions() {
        setUp(ops -> {
            ops.galactica().removeCenturionsFromGame(3);
            ops.galactica().placeHeavyRaider(GALACTICA_SPACE_4);
            ops.galactica().placeHeavyRaider(GALACTICA_SPACE_2);
            ops.galactica().placeHeavyRaider(GALACTICA_SPACE_3);
        });

        run(new ActivateHeavyRaidersAndCenturionsEvent());

        assertEquals(1, asked());
        assertEquals(List.of(GALACTICA_SPACE_1, GALACTICA_SPACE_2, GALACTICA_SPACE_4), heavyRaiders());
        choose(1, new HeavyRaiderBoardsEvent(heavyRaiderAt(GALACTICA_SPACE_4)));
        assertIdle();
        assertEquals(List.of(BoardingParty.START), boarding());
        assertEquals(List.of(GALACTICA_SPACE_1, GALACTICA_SPACE_2), heavyRaiders());
    }

    // "Take the extra heavy raider(s) from the lowest-numbered sectors on the Cylon Fleet board until you have taken enough."
    @Test
    void theBasestarsLaunchFromTheLowestAreaOfTheCylonFleetBoard() {
        setUp(ops -> {
            ops.galactica().placeBasestar(GALACTICA_SPACE_3);
            ops.galactica().placeBasestar(GALACTICA_SPACE_5_6);
            onTheCylonFleetBoard(ops, CYLON_FLEET_SPACE_2, CYLON_FLEET_SPACE_4, CYLON_FLEET_SPACE_7_8);
        });

        run(new ActivateHeavyRaidersAndCenturionsEvent());

        assertEquals(List.of(GALACTICA_SPACE_3, GALACTICA_SPACE_5_6), heavyRaiders());
        assertEquals(List.of(CYLON_FLEET_SPACE_7_8), cylonFleetHeavyRaiders());
    }

    // "If you still can't take enough, current player chooses where to place them."
    @Test
    void theCurrentPlayerChoosesWhichBasestarLaunchesTheLastHeavyRaider() {
        setUp(ops -> {
            ops.galactica().placeBasestar(GALACTICA_SPACE_3);
            ops.galactica().placeBasestar(GALACTICA_SPACE_5_6);
            ops.galactica().removeFromGame(HeavyRaider.class, game().cylonShips().available(HEAVY_RAIDER) - 1);
        });
        val basestars = ids(Basestar.class);

        run(new ActivateHeavyRaidersAndCenturionsEvent());

        assertEquals(Set.of(single(new LaunchShipsEvent(basestars.getFirst(), HEAVY_RAIDER, 1)),
                single(new LaunchShipsEvent(basestars.getLast(), HEAVY_RAIDER, 1))), options());
        assertEquals(1, asked());
    }

    // "Roll the die and place a heavy raider on the Cylon Fleet board in the indicated location. Advance the pursuit track"
    @Test
    void withoutBasestarsAHeavyRaiderJoinsTheCylonFleetBoard() {
        rolls(4);
        run(new ActivateHeavyRaidersAndCenturionsEvent());
        passUntil(PlaceCivilianShipEvent.class); // the CAG's, for the first step of the marker

        assertEquals(List.of(CYLON_FLEET_SPACE_4), cylonFleetHeavyRaiders());
        assertEquals(1, pursuit());
    }

    // "Not playing with Cylon Fleet module OR at least 1 Centurion is on board: STOP"
    @Test
    void withACenturionOnBoardNoHeavyRaiderJoinsTheCylonFleetBoard() {
        setUp(ops -> ops.galactica().placeCenturion());

        run(new ActivateHeavyRaidersAndCenturionsEvent());

        assertIdle();
        assertEquals(List.of(BoardingParty.POSITION_1), boarding());
        assertEquals(List.of(), cylonFleetHeavyRaiders());
        assertEquals(0, pursuit());
    }

    // "Are all the heavy raiders already on the main game board and/or Cylon Fleet board?" "Advance the pursuit track. ...
    // Take the contents of the single sector with the highest number that also contains a heavy raider and place on the main
    // game board."
    @Test
    void withEveryHeavyRaiderInPlayTheHighestAreaArrives() {
        setUp(ops -> {
            onTheCylonFleetBoard(ops, CYLON_FLEET_SPACE_2, CYLON_FLEET_SPACE_4);
            ops.cylonFleet().place(ShipType.RAIDER, CYLON_FLEET_SPACE_4);
            ops.cylonFleet().place(ShipType.RAIDER, CYLON_FLEET_SPACE_7_8);
        });

        run(new ActivateHeavyRaidersAndCenturionsEvent());
        assertAsksFor(PlaceCivilianShipEvent.class);

        assertEquals(List.of(GALACTICA_SPACE_4), heavyRaiders());
        assertEquals(1, raiders().size());
        assertEquals(List.of(CYLON_FLEET_SPACE_2), cylonFleetHeavyRaiders());
        assertEquals(1, pursuit());
    }

    // "Is it legal to choose to send the character to Brig or Sickbay, if that character is already there?" "Yes, if the
    // effect requires sending the specific character, as opposed to "choose a human/player."" (Zach)
    @Test
    void aPresidentInTheBrigMayStillChooseToGoThereForRequestedResignation() {
        setUp(ops -> {
            ops.player(4).sendTo(BRIG);
            ops.playCrisisCard(CrisisCard.REQUESTED_RESIGNATION);
        });

        run(new ResolveCrisisCardEvent(CrisisCard.REQUESTED_RESIGNATION));
        choose(1, new ChooseCrisisSectionEvent(1, CrisisCard.REQUESTED_RESIGNATION, BOTTOM));
        submit(4, new ChooseCrisisTargetEvent(4, CrisisCard.REQUESTED_RESIGNATION, null));

        assertIdle();
        assertAt(BRIG, TOM_ZAREK);
        assertEquals(TOM_ZAREK, game().president());
    }

    // "Can a player with no loyalty cards be chosen?" "No, the effect instructs you to "inspect a loyalty card (belonging to
    // any player)"" (Zach)
    @Test
    void aPlayerWithoutALoyaltyCardIsNotExamined() {
        deal(2, NOT_CYLON);
        hand(1, card(5, EXECUTIVE_ORDER), card(4, EXECUTIVE_ORDER));

        check(SkillCheckType.INFORMING_THE_PUBLIC);
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        while (asked() != 1) {
            pass();
        }
        submit(1, new PlayCardsIntoSkillCheckEvent(1, List.of(card(5, EXECUTIVE_ORDER), card(4, EXECUTIVE_ORDER))));
        passUntil(LookAtLoyaltyCardEvent.class);

        assertRefused(1, new LookAtLoyaltyCardEvent(1, 3));
        submit(1, new LookAtLoyaltyCardEvent(1, 2));
        assertEquals(List.of(new PlayerFact.LoyaltyCardSeen(1, 2, NOT_CYLON)), facts(PlayerFact.LoyaltyCardSeen.class));
    }

    @Test
    void withoutAnyLoyaltyCardNobodyIsAskedToLook() {
        hand(1, card(5, EXECUTIVE_ORDER), card(4, EXECUTIVE_ORDER));

        check(SkillCheckType.INFORMING_THE_PUBLIC);
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        while (asked() != 1) {
            pass();
        }
        submit(1, new PlayCardsIntoSkillCheckEvent(1, List.of(card(5, EXECUTIVE_ORDER), card(4, EXECUTIVE_ORDER))));
        passAll();

        assertEquals(List.of(), facts(PlayerFact.LoyaltyCardSeen.class));
    }

    // "If you are at distance 6 and pass Legendary Discovery, remove all civilian ship from space areas and place them in the
    // locked pile at New Caprica. All other ships remain on the board. Reset the jump track." (Corey)
    @Test
    void legendaryDiscoveryLandsOnNewCaprica() {
        legendaryDiscoveryAt6(ops -> {
            ops.galactica().placeCivilianShip(GALACTICA_SPACE_3);
            ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
            ops.galactica().placeRaider(GALACTICA_SPACE_1);
            ops.galactica().placeBasestar(GALACTICA_SPACE_1);
            ops.galactica().launchHumanFighter(ShipType.VIPER, GALACTICA_SPACE_2, null);
            ops.galactica().increaseJumpPreparation();
        });

        assertEquals(7, game().distanceTraveled());
        assertTrue(game().galacticaAway());
        assertEquals(List.of(), ids(CivilianShip.class));
        assertEquals(12, game().boards().newCaprica().lockedShips().size());
        assertEquals(List.of(1, 1, 1), List.of(raiders().size(), ids(Basestar.class).size(), ids(Viper.class).size()));
        assertEquals(JumpPreparation.START, galactica().jumpPreparation());
    }

    // "When Galactica returns to orbit, set up the Battle of New Caprica, but do not remove any ships from the board. The
    // current player chooses where to place ships if there are not enough left in the reserves." (Corey)
    @Test
    void theCurrentPlayerPlacesTheLastShipsAtGalacticasReturn() {
        legendaryDiscoveryAt6(ops -> {
            ops.galactica().placeBasestar(GALACTICA_SPACE_1);
            while (game().cylonShips().available(ShipType.RAIDER) > 5) {
                ops.galactica().placeRaider(GALACTICA_SPACE_1);
            }
            while (reserves().size() > 3) {
                ops.ship(reserves().getFirst()).destroy();
            }
        });
        val raiders = raiders().size();

        run(new GalacticaReturnsEvent());
        assertEquals(1, asked());
        choose(1, new PlaceBattleShipsEvent(ShipType.BASESTAR, GALACTICA_SPACE_3, 1, null, 0));
        choose(1, new PlaceBattleShipsEvent(ShipType.RAIDER, GALACTICA_SPACE_5_6, 2, GALACTICA_SPACE_3, 3));
        choose(1, new PlaceBattleShipsEvent(ShipType.VIPER, GALACTICA_SPACE_2, 1, GALACTICA_SPACE_4, 2));
        assertIdle();

        assertEquals(List.of(1, 2), List.of(galactica().shipsIn(GALACTICA_SPACE_2, HumanFighter.class).size(),
                galactica().shipsIn(GALACTICA_SPACE_4, HumanFighter.class).size()));
        assertEquals(1, galactica().shipsIn(GALACTICA_SPACE_1, Basestar.class).size());
        assertEquals(raiders, galactica().shipsIn(GALACTICA_SPACE_1, Raider.class).size());
        assertEquals(1, galactica().shipsIn(GALACTICA_SPACE_3, Basestar.class).size());
        assertEquals(3, galactica().shipsIn(GALACTICA_SPACE_3, Raider.class).size());
        assertEquals(2, galactica().shipsIn(GALACTICA_SPACE_5_6, Raider.class).size());
        assertEquals(0, galactica().shipsIn(GALACTICA_SPACE_5_6, Basestar.class).size());
    }

    private List<Integer> reserves() {
        return galactica().reserves().stream().filter(HumanFighter.class::isInstance).map(Ship::id).toList();
    }

    // Passed with 20 against 2 from the Destiny deck
    private void legendaryDiscoveryAt6(Consumer<GameOps> before) {
        newGame(4, ObjectiveCard.NEW_CAPRICA);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, CHIEF_GALEN_TYROL, RESEARCH_LAB);
        seat(3, TOM_ZAREK, HANGAR_DECK);
        seat(4, GAIUS_BALTAR, ADMIRALS_QUARTERS);
        president(4);
        admiral(1);
        cag(2);
        destiny(card(1, REPAIR), card(1, REPAIR));
        hand(1, card(5, LAUNCH_SCOUT), card(5, LAUNCH_SCOUT), card(5, LAUNCH_SCOUT), card(5, LAUNCH_SCOUT));
        setUp(ops -> {
            ops.sandbox().reachDestination(DestinationCard.ASTEROID_FIELD);
            ops.sandbox().reachDestination(DestinationCard.CYLON_AMBUSH);
            before.accept(ops);
        });
        assertEquals(6, game().distanceTraveled());

        check(SkillCheckType.LEGENDARY_DISCOVERY);
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        while (asked() != 1) {
            pass();
        }
        submit(1, new PlayCardsIntoSkillCheckEvent(1, List.of(card(5, LAUNCH_SCOUT), card(5, LAUNCH_SCOUT), card(5, LAUNCH_SCOUT), card(5, LAUNCH_SCOUT))));
        passAll();
    }

    // "Cylon players (including non-infiltrating Cylon leaders) always skip this step." (Corey)
    @Test
    void cylonPlayersSkipTheActivateCylonShipsStep() {
        setUp(ops -> {
            ops.galactica().placeRaider(GALACTICA_SPACE_1);
            ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
            ops.playCrisisCard(CrisisCard.THE_CIRCLE);
        });
        assertEquals(CylonActivation.ACTIVATE_RAIDERS, CrisisCard.THE_CIRCLE.activation());

        reveal(1, CYLON_REDUCE_MORALE);
        run(new ActivateCylonShipsStepEvent());
        assertEquals(List.of(), facts(ShipFact.ShipMoved.class));

        seat(1, CAVIL, CYLON_FLEET);
        run(new ActivateCylonShipsStepEvent());
        assertEquals(List.of(), facts(ShipFact.ShipMoved.class));

        setUp(ops -> ops.player(1).infiltrateGalactica(COMMAND));
        run(new ActivateCylonShipsStepEvent());
        assertEquals(1, facts(ShipFact.ShipMoved.class).size()); // an Infiltrating leader has the step
    }

    // "The turn ends immediately and the rest of the symbols on the card are ignored." (Corey)
    @Test
    void theIconsAreIgnoredOnceACrisisExecutesTheCurrentPlayer() {
        deal(1, CYLON_REDUCE_MORALE);
        executedByTheCircle();

        assertFalse(player(1).isHuman());
        assertNoIcons();
    }

    @Test
    void theIconsAreIgnoredOnceACrisisExecutesAnInfiltratingLeader() {
        seat(1, CAVIL, CYLON_FLEET);
        setUp(ops -> ops.player(1).infiltrateGalactica(COMMAND));
        executedByTheCircle();

        assertNoIcons();
    }

    // "The turn ends immediately, i.e., before Cylon Ships are activated, before the Jump icon gets processed, and before
    // Boomer's Reconnaissance." (the rulebook)
    @Test
    void aBoomerChosenAfterTheExecutionHasNoReconnaissance() {
        deal(1, NOT_CYLON);
        executedByTheCircle();
        submit(1, new SelectCharacterEvent(1, SHARON_BOOMER_VALERII));

        assertNoIcons();
    }

    private void executedByTheCircle() {
        setUp(ops -> {
            ops.galactica().placeRaider(GALACTICA_SPACE_1);
            ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
        });
        stack(CRISIS, CrisisCard.THE_CIRCLE);
        assertTrue(CrisisCard.THE_CIRCLE.prepareForJump());

        run(new CrisisStepEvent(), new ActivateCylonShipsStepEvent(), new PrepareForJumpStepEvent(), new DiscardStepEvent());
        choose(4, new ChooseCrisisSectionEvent(4, CrisisCard.THE_CIRCLE, TOP));
        passUntil(ChooseCrisisTargetEvent.class);
        submit(4, new ChooseCrisisTargetEvent(4, CrisisCard.THE_CIRCLE, null));
    }

    private void assertNoIcons() {
        assertIdle();
        assertEquals(List.of(), facts(ShipFact.ShipMoved.class));
        assertEquals(JumpPreparation.START, galactica().jumpPreparation());
    }

    // "Players are allowed to add and subtract the revealed strengths on Skill Cards before proceeding to the "Total
    // Strength" step." (Tim)
    @Test
    void callySeesTheRevealedStrengthsBeforeQuickFix() {
        seat(1, CALLANDRA_CALLY_TYROL, ARMORY);
        hand(2, card(4, MAXIMUM_FIREPOWER));

        check(SkillCheckType.UNSETTLING_STORIES);
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        while (asked() != 2) {
            pass();
        }
        submit(2, new PlayCardsIntoSkillCheckEvent(2, List.of(card(4, MAXIMUM_FIREPOWER))));
        passUntil(QuickFixEvent.class);

        assertNull(game().activeSkillCheck().totalStrength());
        assertEquals(List.of(1, 1, 4), game().activeSkillCheck().dividedCards().stream().map(SkillCard::value).sorted().toList());
        choose(1, new QuickFixEvent(1, card(4, MAXIMUM_FIREPOWER)));
    }

    // "The second choice on Fulfiller of Prophecy restarts the whole "draw a crisis and resolve it" process, so both their
    // abilities activate again"
    @Test
    void fulfillerOfProphecyGivesRoslinTwoNewCrisisCards() {
        seat(1, LAURA_ROSLIN, COMMAND);
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        stack(CRISIS, CrisisCard.FULFILLER_OF_PROPHECY, CrisisCard.THE_CIRCLE, CrisisCard.AMBUSHED_BY_THE_PRESS, CrisisCard.FOOD_SHORTAGE);

        run(new CrisisStepEvent(), new ActivateCylonShipsStepEvent());
        choose(1, new ReligiousVisionsEvent(1, CrisisCard.FULFILLER_OF_PROPHECY, CrisisCard.THE_CIRCLE));
        fulfillsTheProphecy();
        passUntil(ReligiousVisionsEvent.class);

        assertEquals(Set.of(single(new ReligiousVisionsEvent(1, CrisisCard.AMBUSHED_BY_THE_PRESS, CrisisCard.FOOD_SHORTAGE)),
                single(new ReligiousVisionsEvent(1, CrisisCard.FOOD_SHORTAGE, CrisisCard.AMBUSHED_BY_THE_PRESS))), options());
    }

    @Test
    void fulfillerOfProphecyGivesBaltarDelusionalIntuitionAgain() {
        seat(1, GAIUS_BALTAR, COMMAND);
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        stack(CRISIS, CrisisCard.FULFILLER_OF_PROPHECY, CrisisCard.AMBUSHED_BY_THE_PRESS);

        run(new CrisisStepEvent(), new ActivateCylonShipsStepEvent());
        submit(1, new DrawSkillCardsEvent(1, Map.of(SkillCardColor.POLITICS, 1)));
        fulfillsTheProphecy();
        passUntil(DrawSkillCardsEvent.class);

        submit(1, new DrawSkillCardsEvent(1, Map.of(SkillCardColor.POLITICS, 1)));
    }

    // The current player picks the second option, and discards his only card. The basestar misses.
    private void fulfillsTheProphecy() {
        rolls(1);
        choose(1, new ChooseCrisisSectionEvent(1, CrisisCard.FULFILLER_OF_PROPHECY, BOTTOM));
        passUntil(DiscardSkillCardsEvent.class);
        submit(1, new DiscardSkillCardsEvent(1, player(1).skillCards().cards()));
    }

    // "Since this step doesn't exist, no additional crisis cards are drawn." (Zach)
    @Test
    void fulfillerOfProphecyAtCapricaDrawsNoOtherCard() {
        reveal(1, CYLON_REDUCE_MORALE);
        setUp(ops -> ops.player(1).moveTo(CAPRICA));
        stack(CRISIS, CrisisCard.FULFILLER_OF_PROPHECY, CrisisCard.THE_CIRCLE, CrisisCard.AMBUSHED_BY_THE_PRESS);

        run(new CapricaDrawAndResolveCrisisCardsEvent(1), new CrisisStepEvent(), new ActivateCylonShipsStepEvent());
        choose(1, new ResolveCapricaCrisisCardEvent(1, CrisisCard.FULFILLER_OF_PROPHECY, CrisisCard.THE_CIRCLE));
        choose(1, new ChooseCrisisSectionEvent(1, CrisisCard.FULFILLER_OF_PROPHECY, BOTTOM));
        passAll();

        assertEquals(CrisisCard.AMBUSHED_BY_THE_PRESS, game().decks().deck(CRISIS).cards().getFirst());
    }

    // The same from "Caprica" in a human's turn (a "State of Emergency"), which has an Activate Cylon Ships step of its own
    @Test
    void fulfillerOfProphecyAtCapricaDoesNotSendAHumansTurnBack() {
        reveal(2, CYLON_REDUCE_MORALE);
        setUp(ops -> ops.player(2).moveTo(CAPRICA));
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        stack(CRISIS, CrisisCard.FULFILLER_OF_PROPHECY, CrisisCard.THE_CIRCLE, CrisisCard.AMBUSHED_BY_THE_PRESS, CrisisCard.FOOD_SHORTAGE);

        run(new CapricaDrawAndResolveCrisisCardsEvent(2), new CrisisStepEvent(), new ActivateCylonShipsStepEvent());
        choose(2, new ResolveCapricaCrisisCardEvent(2, CrisisCard.FULFILLER_OF_PROPHECY, CrisisCard.THE_CIRCLE));
        fulfillsTheProphecy();
        passUntil(ChooseCrisisSectionEvent.class); // of the turn's own Crisis Card
        choose(4, new ChooseCrisisSectionEvent(4, CrisisCard.AMBUSHED_BY_THE_PRESS, TOP));
        passAll();

        assertEquals(CrisisCard.FOOD_SHORTAGE, game().decks().deck(CRISIS).cards().getFirst());
    }

    // "The current player makes the choice of which 3 vipers to damage. You can mix and match from any vipers on the board or
    // in the reserves." (Corey)
    @Test
    void trainingSnafuDamagesThreeVipersOfAnyPlaces() {
        val launched = viperIn(GALACTICA_SPACE_1);

        check(SkillCheckType.TRAINING_SNAFU);
        passUntil(DamageChosenViperEvent.class);
        assertEquals(1, asked());
        choose(1, new DamageChosenViperEvent(1, launched));
        choose(1, options().iterator().next());
        choose(1, options().iterator().next());

        assertIdle();
        assertEquals(List.of(ShipZone.GALACTICA_SPACE, ShipZone.RESERVES, ShipZone.RESERVES),
                facts(ShipFact.ShipMoved.class).stream().filter(moved -> moved.to() == ShipZone.DAMAGED).map(ShipFact.ShipMoved::from).toList());
    }

    // "Can the current player choose to damage Pegasus?" "Yes, and he can choose and resolve each token before choosing the
    // next." (Corey)
    @Test
    void eachOfTwoDamageTokensIsChosenAndResolvedInTurn() {
        admiral(3);

        run(new DamageBattlestarEvent(), new DamageBattlestarEvent());
        assertEquals(1, asked());
        assertEquals(Set.of(single(new DamageGalacticaEvent()), single(new DamagePegasusEvent())), options());
        choose(1, new DamagePegasusEvent());
        assertEquals(1, game().boards().pegasus().damagedLocations().size());
        assertAsksFor(DamageGalacticaEvent.class);
        choose(1, new DamageGalacticaEvent());
        assertIdle();
    }

    // "If players are using the Cylon Fleet option, the CAG places them according to the usual rules for ship placement."
    @Test
    void theCagPlacesTheShipsOfMedalOfDistinction() {
        viperIn(GALACTICA_SPACE_4);
        setUp(ops -> {
            ops.galactica().placeBasestar(GALACTICA_SPACE_3);
            ops.playCrisisCard(CrisisCard.MEDAL_OF_DISTINCTION);
        });

        run(new ResolveCrisisCardEvent(CrisisCard.MEDAL_OF_DISTINCTION));
        choose(1, new ChooseCrisisSectionEvent(1, CrisisCard.MEDAL_OF_DISTINCTION, TOP));
        passUntil(PlaceCivilianShipEvent.class);
        assertEquals(2, asked());
        submit(2, new PlaceCivilianShipEvent(2, GALACTICA_SPACE_1));
        assertEquals(2, asked());
        assertRefused(2, new PlaceCivilianShipEvent(2, GALACTICA_SPACE_1)); // another area has none yet
        submit(2, new PlaceCivilianShipEvent(2, GALACTICA_SPACE_4));
    }

    // "Can pilots in the Brig launch if the top option of "Return to Duty" is selected?" "No. You cannot escape the Brig
    // this way." (Tim)
    @Test
    void returnToDutyLeavesAPilotInTheBrig() {
        seat(3, LEE_APOLLO_ADAMA, HANGAR_DECK);
        setUp(ops -> {
            ops.player(2).sendTo(BRIG);
            ops.galactica().placeBasestar(GALACTICA_SPACE_3);
            ops.playCrisisCard(CrisisCard.RETURN_TO_DUTY);
        });
        cag(3);

        run(new ResolveCrisisCardEvent(CrisisCard.RETURN_TO_DUTY));
        choose(3, new ChooseCrisisSectionEvent(3, CrisisCard.RETURN_TO_DUTY, TOP));
        passUntil(LaunchViperEvent.class);
        assertEquals(3, asked());
        pass();

        assertIdle();
        assertAt(BRIG, LOUANNE_KAT_KATRAINE);
    }

    // "Human players can no longer use their miracle abilities. Cylon leaders can still use their miracle abilities when they
    // are not Infiltrating. Miracle tokens can still be used for other effects, such as activating locations on the Rebel
    // Basestar game board."
    @Test
    void theFarmStopsTheMiracleAbilitiesOfHumans() {
        newGame(4, ObjectiveCard.EARTH);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, CAVIL, CYLON_FLEET);
        seat(3, TOM_ZAREK, COMMAND);
        seat(4, WILLIAM_ADAMA, COMMAND);
        president(3);
        admiral(4);
        setUp(ops -> {
            ops.keepCrisisCardInPlay(SkillCheckType.THE_FARM);
            ops.placeRebelBasestar(Allegiance.HUMAN);
        });
        assertEquals(List.of(1, 1), List.of(player(1).miracleTokens(), player(2).miracleTokens()));

        assertInvalid(new DeclareMartialLawEvent(1));
        setUp(ops -> ops.player(1).moveTo(HYBRID_TANK));
        run(new HybridTankEvent(1, null));
        submit(1, new ReorderTopCrisisCardsEvent(1, HybridTankEventProcessor.top(game())));
        assertEquals(0, player(1).miracleTokens());

        run(new AggressiveTacticsEvent(2));
        assertFalse(idle());
    }

    // "As soon as Aaron Doral uses his action to end his infiltration he is no longer considered a Human player and is no
    // longer subject to the penalties of "The Farm."" (Zach)
    @Test
    void doralUsesHisMiracleDespiteTheFarm() {
        seat(1, AARON_DORAL, HUMAN_FLEET);
        setUp(ops -> {
            ops.player(1).infiltrateGalactica(COMMAND);
            ops.keepCrisisCardInPlay(SkillCheckType.THE_FARM);
        });
        assertEquals(1, player(1).miracleTokens());

        run(new ReturnToResurrectionShipEvent(1));
        choose(1, new MeticulousEvent(1, CAPRICA));

        assertAt(CAPRICA, AARON_DORAL);
        assertEquals(0, player(1).miracleTokens());
    }

    // One heavy raider in each area, and none left in the supply
    private void onTheCylonFleetBoard(GameOps ops, Location... areas) {
        ops.galactica().removeFromGame(HeavyRaider.class, game().cylonShips().available(HEAVY_RAIDER) - areas.length);
        for (val area : areas) {
            ops.cylonFleet().place(HEAVY_RAIDER, area);
        }
    }

    private List<BoardingParty> boarding() {
        return galactica().boardingPartyTrack().values().stream().sorted().toList();
    }

    private List<Location> heavyRaiders() {
        return galactica().shipsInSpace(HeavyRaider.class).stream().map(galactica()::locate).sorted().toList();
    }

    private int heavyRaiderAt(Location area) {
        return galactica().shipsIn(area, HeavyRaider.class).getFirst().id();
    }

    private List<Location> cylonFleetHeavyRaiders() {
        val fleet = game().boards().cylonFleet();
        return fleet.shipsInSpace(HeavyRaider.class).stream().map(fleet::locate).sorted().toList();
    }

    private int pursuit() {
        return game().boards().cylonFleet().pursuitTrack().ordinal();
    }

    private void everyoneHolds(SkillCard card) {
        for (int player = 1; player <= 4; player++) {
            hand(player, card);
        }
    }

    private void discardsRepair(int player) {
        assertEquals(player, asked());
        submit(player, new DiscardSkillCardsEvent(player, List.of(card(1, REPAIR))));
    }

    private List<SkillCardColor> colorsHeld(int player) {
        return player(player).skillCards().cards().stream()
                .map(card -> card.type().color())
                .toList();
    }
}
