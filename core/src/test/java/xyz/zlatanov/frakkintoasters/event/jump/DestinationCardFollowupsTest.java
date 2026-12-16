package xyz.zlatanov.frakkintoasters.event.jump;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.RiskShipsEvent.Risk;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBattlestarEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyRaptorEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceCivilianShipsInFrontEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceRaidersBehindEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipsEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.ship.Raptor;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.gain;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.lose;
import static xyz.zlatanov.frakkintoasters.event.jump.DestinationCardFollowups.afterReset;
import static xyz.zlatanov.frakkintoasters.event.jump.DestinationCardFollowups.effects;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.*;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;

class DestinationCardFollowupsTest extends TestHarness {

    private static final int ADMIRAL = 2;

    @BeforeEach
    void anAdmiral() {
        player(ADMIRAL).character(WILLIAM_ADAMA);
        admiral(WILLIAM_ADAMA);
    }

    @ParameterizedTest
    @EnumSource(value = DestinationCard.class, mode = EnumSource.Mode.EXCLUDE, names = "MISJUMP")
    void everyCardHasItsEffects(DestinationCard card) {
        effects(game, card); // Misjump draws another card instead, and is resolved by ResolveDestinationCardEventProcessor
    }

    @Test
    void misjumpHasNoEffectsOfItsOwn() {
        assertThrows(FrakCallTheAdmiralException.class, () -> effects(game, MISJUMP));
    }

    @Test
    void theDistanceIsPrintedOnTheCard() {
        assertEquals(3, ASTEROID_FIELD.distance());
        assertEquals(1, ICY_MOON.distance());
        assertEquals(0, MISJUMP.distance());
        assertEquals(21, DestinationCard.values().length); // "Mining Asteroid" needs the "Scar" Crisis Card
    }

    @Test
    void justLosingResources() {
        assertEquals(single(lose(FUEL, 2)), effects(game, BARREN_PLANET));
        assertEquals(single(lose(FUEL, 3)), effects(game, DESOLATE_MOON));
        assertEquals(all(lose(FUEL, 1), lose(MORALE, 1)), effects(game, DEEP_SPACE));
        assertEquals(all(lose(FUEL, 1), lose(POPULATION, 1)), effects(game, RADIOACTIVE_CLOUD));
        assertEquals(all(lose(FUEL, 1), gain(FOOD, 1)), effects(game, ALGAE_PLANET));
    }

    @Test
    void shipsArePlacedInFrontOfAndBehindGalactica() {
        assertEquals(all(lose(FUEL, 1), new PlaceShipsEvent(1, 3, 3)), effects(game, CYLON_AMBUSH));
        assertEquals(all(lose(FUEL, 2), new PlaceRaidersBehindEvent(3)), effects(game, CYLON_RAIDERS));
        assertEquals(all(lose(FUEL, 1), new DerelictBasestarEvent()), effects(game, DERELICT_BASESTAR));
        assertEquals(all(lose(FUEL, 1), new PlaceCivilianShipsInFrontEvent(1), new PlaceShipsEvent(0, 0, 1)),
                effects(game, BINARY_STAR));
    }

    @Test
    void damageAndDestruction() {
        assertEquals(all(lose(FUEL, 2), new DrawAndDestroyCivilianShipsEvent(1)), effects(game, ASTEROID_FIELD));
        assertEquals(all(lose(FUEL, 1), new DamageBattlestarEvent()), effects(game, DYING_STAR));
        assertEquals(all(lose(FUEL, 1), new DestroyRaptorEvent()), effects(game, REMOTE_PLANET));
    }

    // The Admiral may risk the ships, but only if there are enough of them in the "Reserves" (rule 13.5).
    @Test
    void theAdmiralMayRiskShips() {
        assertEquals(all(single(lose(FUEL, 1)), one(new RiskShipsEvent(ADMIRAL, Risk.ICY_MOON), new NoOpEvent(ADMIRAL))),
                effects(game, ICY_MOON));
        assertEquals(all(single(lose(FUEL, 1)), one(new RiskShipsEvent(ADMIRAL, Risk.TYLIUM_PLANET), new NoOpEvent(ADMIRAL))),
                effects(game, TYLIUM_PLANET));
        assertEquals(all(single(lose(FUEL, 1)), one(new RiskShipsEvent(ADMIRAL, Risk.CYLON_REFINERY), new NoOpEvent(ADMIRAL))),
                effects(game, CYLON_REFINERY));
    }

    @Test
    void theAdmiralCantRiskRaptorsThatAreNotInTheReserves() {
        galacticaBoard.reserves().stream()
                .filter(ship -> ship instanceof xyz.zlatanov.frakkintoasters.state.ship.Raptor)
                .forEach(raptor -> ops.ship(raptor.id()).destroy());

        assertEquals(single(lose(FUEL, 1)), effects(game, ICY_MOON));
    }

    @Test
    void theAdmiralMayTradeMoraleForFuelWithAConvoy() {
        assertEquals(all(
                        single(lose(FUEL, 3)),
                        single(gain(POPULATION, 1)),
                        one(all(lose(MORALE, 1), gain(FUEL, 1)), single(new NoOpEvent(ADMIRAL)))),
                effects(game, A_CIVILIAN_CONVOY));
    }

    // One option per kind: an assault raptor counts as a viper (rule 11.3.2.2), in a space area too, where it may stay at
    // the jump. The Mark VIIs in the "Damaged Vipers" box can't be used.
    @Test
    void theAdmiralMayDestroyAViperForFuel() {
        val stayed = assaultRaptorAt(GALACTICA_SPACE_2).id();
        ops.ship(galacticaBoard.damagedShips().iterator().next().id()).repair();

        assertEquals(one(new GasGiantEvent(ADMIRAL, inReserves(Viper.class)), new GasGiantEvent(ADMIRAL, inReserves(ViperMarkVII.class)),
                new GasGiantEvent(ADMIRAL, stayed), new NoOpEvent(ADMIRAL)), effects(game, GAS_GIANT));
    }

    private int inReserves(Class<? extends Ship> type) {
        return galacticaBoard.reserves().stream().filter(ship -> ship.getClass() == type).mapToInt(Ship::id).min().orElseThrow();
    }

    @Test
    void noOfferWithoutAViperToDestroy() {
        galacticaBoard.reserves().stream().toList().stream()
                .filter(HumanFighter.class::isInstance)
                .forEach(fighter -> ops.ship(fighter.id()).destroy());

        assertEquals(NONE, effects(game, GAS_GIANT));
    }

    // With one civilian ship left for "Binary Star"'s two, the current player decides which isn't placed (rule 13.4).
    @Test
    void theCurrentPlayerPlacesTheLastCivilianShipOfABinaryStar() {
        while (game.decks().civilianShipsLeft() > 1) {
            ops.galactica().destroyDrawnCivilianShip();
        }

        assertEquals(all(single(lose(FUEL, 1)), one(new PlaceCivilianShipsInFrontEvent(1), new PlaceShipsEvent(0, 0, 1))),
                effects(game, BINARY_STAR));
    }

    @Test
    void theLionsHeadNebulaAdvancesTheTrackAfterTheReset() {
        assertEquals(single(lose(FUEL, 4)), effects(game, LIONS_HEAD_NEBULA));
        assertEquals(all(new IncreaseJumpPreparationEvent(), new IncreaseJumpPreparationEvent()), afterReset(LIONS_HEAD_NEBULA));
        assertEquals(NONE, afterReset(ICY_MOON));
    }

    @Test
    void theAdmiralLooksAtTheCrisisDeck() {
        assertEquals(single(new GasCloudEvent(ADMIRAL)), effects(game, GAS_CLOUD));
    }

    // "The Admiral may repair up to 3 vipers and 1 raptor": how many is his choice, none too (a hidden Cylon's).
    @Test
    void theAdmiralChoosesHowManyShipsToRepairOrNone() {
        galacticaBoard.reserves().stream().filter(Raptor.class::isInstance).findFirst()
                .ifPresent(raptor -> ops.ship(raptor.id()).destroy());

        assertEquals(one(new RagnarAnchorageEvent(ADMIRAL, 3, 1), new RagnarAnchorageEvent(ADMIRAL, 3, 0),
                        new RagnarAnchorageEvent(ADMIRAL, 2, 1), new RagnarAnchorageEvent(ADMIRAL, 2, 0),
                        new RagnarAnchorageEvent(ADMIRAL, 1, 1), new RagnarAnchorageEvent(ADMIRAL, 1, 0),
                        new RagnarAnchorageEvent(ADMIRAL, 0, 1), new NoOpEvent(ADMIRAL)),
                effects(game, RAGNAR_ANCHORAGE));
    }

    @Test
    void ragnarAnchorageAsksNothingWithNothingToRepair() {
        galacticaBoard.damagedShips().forEach(viper -> ops.ship(viper.id()).repair());

        assertEquals(NONE, effects(game, RAGNAR_ANCHORAGE));
    }
}
