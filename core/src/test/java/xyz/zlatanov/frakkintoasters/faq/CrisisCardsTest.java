package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisTargetEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.ship.HeavyRaiderBoardsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.LaunchShipsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.BoardingParty;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class CrisisCardsTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, KARL_HELO_AGATHON, HANGAR_DECK);
        seat(4, TOM_ZAREK, ADMIRALS_QUARTERS);
        president(4);
        admiral(1);
        cag(2);
        destiny(card(1, REPAIR), card(1, REPAIR), card(1, REPAIR), card(1, REPAIR));
    }

    // "The Cylon may choose to apply any negative effect he desires, for whatever reason. Each Cylon may make this choice
    // independently." (Corey)
    @Test
    void eachCylonChoosesWhetherToTakeANegativeEffect() {
        reveal(2, CYLON_REDUCE_MORALE);
        reveal(3, CYLON_SEND_TO_BRIG);
        everyoneHolds(card(1, REPAIR));

        check(SkillCheckType.UNSETTLING_STORIES);
        passUntil(DiscardSkillCardsEvent.class);
        discardsRepair(1);
        assertEquals(2, asked());
        discardsRepair(2);
        assertEquals(3, asked());
        pass();
        discardsRepair(4);
        passAll();

        assertEquals(List.of(SkillCardColor.TREACHERY), colorsHeld(2));
        assertEquals(List.of(SkillCardColor.TREACHERY, SkillCardColor.ENGINEERING), colorsHeld(3));
    }

    // "Each player discards and draws in turn starting with the current player and proceeding clockwise." (Tim)
    @Test
    void eachPlayerDiscardsAndDrawsInTurn() {
        reveal(1, CYLON_REDUCE_MORALE);
        everyoneHolds(card(1, REPAIR));

        check(SkillCheckType.UNSETTLING_STORIES);
        passUntil(DiscardSkillCardsEvent.class);
        for (int player = 1; player <= 4; player++) {
            assertEquals(player, asked());
            for (int other = 1; other <= 4; other++) {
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
        choose(3, new ResolveCrisisSectionEvent(CrisisCard.REQUESTED_RESIGNATION, BOTTOM)); // Helo leaves it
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
