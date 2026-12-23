package xyz.zlatanov.frakkintoasters.event.action.quorum;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.DestroyRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyHeavyRaiderEvent;

import java.util.Set;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_3;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_7_8;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.CIVILIAN_SELF_DEFENSE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER;

class CivilianSelfDefenseEventProcessorTest extends EventTestHarness<CivilianSelfDefenseEvent> {

    private int civilianShip;

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        president(LAURA_ROSLIN);
        presidentHand.addOnTop(CIVILIAN_SELF_DEFENSE);
        civilianShip = civilianShipAt(GALACTICA_SPACE_1).id();
    }

    // Only the raiders in the civilian ship's area, 3 at most.
    @Test
    void raidersBesideTheShipAreDestroyed() {
        val a = raiderAt(GALACTICA_SPACE_1).id();
        val b = raiderAt(GALACTICA_SPACE_1).id();
        raiderAt(GALACTICA_SPACE_7_8);

        execute(new CivilianSelfDefenseEvent(1, civilianShip, RAIDER));

        assertFollowup(all(single(new DestroyRaidersEvent(Set.of(a, b))),
                rollDie(1, CivilianSelfDefenseResultEventProcessor.ROLL_FOR, new CivilianSelfDefenseResultEvent(civilianShip))));
    }

    @Test
    void aHeavyRaiderBesideTheShip() {
        val heavyRaider = heavyRaiderAt(GALACTICA_SPACE_1).id();

        execute(new CivilianSelfDefenseEvent(1, civilianShip, HEAVY_RAIDER));

        assertFollowup(all(single(new DestroyHeavyRaiderEvent(heavyRaider)),
                rollDie(1, CivilianSelfDefenseResultEventProcessor.ROLL_FOR, new CivilianSelfDefenseResultEvent(civilianShip))));
    }

    @Test
    void notWithoutThatShipBesideIt() {
        raiderAt(GALACTICA_SPACE_7_8);

        assertInvalid(new CivilianSelfDefenseEvent(1, civilianShip, RAIDER));
    }

    // The civilian ship is a legal target without a Cylon ship beside it, but not while another one has one ("You must
    // choose a legal target if able", Corey Konieczka in the BoardGameGeek FAQ).
    @Test
    void onlyTheRollWithoutCylonShipsBesideAnyCivilianShip() {
        civilianShipAt(GALACTICA_SPACE_3);
        raiderAt(GALACTICA_SPACE_7_8);

        execute(new CivilianSelfDefenseEvent(1, civilianShip, null));

        assertFollowup(rollDie(1, CivilianSelfDefenseResultEventProcessor.ROLL_FOR, new CivilianSelfDefenseResultEvent(civilianShip)));
    }

    @Test
    void notOnlyTheRollWithACylonShipBesideAnotherCivilianShip() {
        civilianShipAt(GALACTICA_SPACE_3);
        raiderAt(GALACTICA_SPACE_3);

        assertInvalid(new CivilianSelfDefenseEvent(1, civilianShip, null));
    }

    @Test
    void onlyRaidersOrHeavyRaiders() {
        raiderAt(GALACTICA_SPACE_1);

        assertInvalid(new CivilianSelfDefenseEvent(1, civilianShip, VIPER));
    }
}
