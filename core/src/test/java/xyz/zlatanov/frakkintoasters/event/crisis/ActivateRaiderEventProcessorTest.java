package xyz.zlatanov.frakkintoasters.event.crisis;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.AttackGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.AttackViperEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LOUANNE_KAT_KATRAINE;

class ActivateRaiderEventProcessorTest extends EventTestHarness<ActivateRaiderEvent> {

    Raider              raider;
    CivilianShip        civilianShip;
    CivilianShip        secondCivilianShip;
    Viper               unmannedViper;
    Viper               pilotedViper;
    AssaultRaptor       pilotedAssaultRaptor;
    ActivateRaiderEvent event;

    @BeforeEach
    void setUp() {
        raider = raider();
        civilianShip = civilianShip();
        secondCivilianShip = civilianShip();
        unmannedViper = viper();
        pilotedViper = viper().pilot(KARA_STARBUCK_THRACE);
        pilotedAssaultRaptor = assaultRaptor().pilot(LOUANNE_KAT_KATRAINE);
        event = new ActivateRaiderEvent(raider.id());
    }

    @Test
    void shouldAttackGalacticaWhenNoCivilianShipsOnBoard() {
        place(GALACTICA_SPACE_2, raider);
        execute(new ActivateRaiderEvent(raider.id()));
        assertFollowup(new AttackGalacticaEvent(raider.id()));
    }

    @Test
    void shouldMoveRaiderTowardNearestCivilianShip() {
        place(GALACTICA_SPACE_3, raider);
        place(GALACTICA_SPACE_2, civilianShip);

        execute(event);

        assertEquals(GALACTICA_SPACE_1, locate(raider));
    }

    @Test
    void shouldMoveClockwiseWhenEquidistantCivilianShips() {
        place(GALACTICA_SPACE_3, raider);
        place(GALACTICA_SPACE_1, civilianShip);
        place(GALACTICA_SPACE_5_6, secondCivilianShip);

        execute(event);

        assertEquals(GALACTICA_SPACE_1, locate(raider));
    }

    @Test
    void shouldMoveRaiderTowardNearestCivilianCounterClockwise() {
        place(GALACTICA_SPACE_3, raider);
        place(GALACTICA_SPACE_5_6, civilianShip);

        execute(event);

        assertEquals(GALACTICA_SPACE_5_6, locate(raider));
    }

    @Test
    void shouldDestroyCivilianShipWhenNoVipersInArea() {
        place(GALACTICA_SPACE_2, raider, civilianShip);

        execute(new ActivateRaiderEvent(raider.id()));

        assertFollowup(new DestroyCivilianShipEvent(civilianShip.id()));
        assertEquals(GALACTICA_SPACE_2, locate(raider));
    }

    @Test
    void shouldLetPlayerChooseWhenMultipleCivilianShipsInArea() {
        place(GALACTICA_SPACE_2, raider, civilianShip, secondCivilianShip);
        execute(new ActivateRaiderEvent(raider.id()));
        assertFollowup(
                one(
                        new DestroyCivilianShipEvent(civilianShip.id()),
                        new DestroyCivilianShipEvent(secondCivilianShip.id())));
    }

    @Test
    void shouldAttackUnmannedViperFirst() {
        place(GALACTICA_SPACE_2, raider, unmannedViper, pilotedViper);
        execute(new ActivateRaiderEvent(raider.id()));
        assertFollowup(new AttackViperEvent(raider.id(), unmannedViper.id()));
    }

    @Test
    void alikeUnmannedVipersNeedNoChoice() {
        val secondUnmannedViper = viper();
        place(GALACTICA_SPACE_2, raider, secondUnmannedViper, unmannedViper, pilotedViper);
        execute(new ActivateRaiderEvent(raider.id()));
        assertFollowup(new AttackViperEvent(raider.id(), Math.min(unmannedViper.id(), secondUnmannedViper.id())));
    }

    @Test
    void shouldLetPlayerChooseBetweenUnmannedVipersOfTwoKinds() {
        place(GALACTICA_SPACE_2, raider, unmannedViper);
        val markSeven = viperMarkVIIAt(GALACTICA_SPACE_2);
        execute(new ActivateRaiderEvent(raider.id()));
        assertFollowup(
                one(
                        new AttackViperEvent(raider.id(), unmannedViper.id()),
                        new AttackViperEvent(raider.id(), markSeven.id())));
    }

    @Test
    void shouldAttackPilotedViperWhenNoUnmannedVipers() {
        place(GALACTICA_SPACE_2, raider, pilotedViper);
        execute(new ActivateRaiderEvent(raider.id()));
        assertFollowup(new AttackViperEvent(raider.id(), pilotedViper.id()));
    }

    @Test
    void shouldLetPlayerChooseBetweenTwoPilotedVipers() {
        place(GALACTICA_SPACE_2, raider, pilotedViper, pilotedAssaultRaptor);
        execute(new ActivateRaiderEvent(raider.id()));
        assertFollowup(
                one(
                        new AttackViperEvent(raider.id(), pilotedViper.id()),
                        new AttackViperEvent(raider.id(), pilotedAssaultRaptor.id())));
    }

    @Test
    void shouldPreferViperOverCivilianShip() {
        place(GALACTICA_SPACE_2, raider, unmannedViper, civilianShip);
        execute(new ActivateRaiderEvent(raider.id()));
        assertFollowup(new AttackViperEvent(raider.id(), unmannedViper.id()));
    }


    // "Run Interference": "The first 4 raiders activating in your space area automatically miss (do not roll for them)."
    @Test
    void shouldMissWhileRunInterferenceCoversItsSpaceArea() {
        place(GALACTICA_SPACE_2, raider, pilotedViper);
        ops.interrupts().raidersWillMiss(GALACTICA_SPACE_2, 2);

        execute(event);

        assertEquals(Map.of(GALACTICA_SPACE_2, 1), game.turn().raidersToMiss());
    }

    @Test
    void shouldAttackOnceRunInterferenceCoversAnotherSpaceArea() {
        place(GALACTICA_SPACE_2, raider, pilotedViper);
        ops.interrupts().raidersWillMiss(GALACTICA_SPACE_4, 2);

        execute(event);

        assertFollowup(new AttackViperEvent(raider.id(), pilotedViper.id()));
    }
}
