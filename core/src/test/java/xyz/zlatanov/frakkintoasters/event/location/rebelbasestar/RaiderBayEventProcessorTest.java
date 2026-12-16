package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.action.ViperActivationRoundEvent;
import xyz.zlatanov.frakkintoasters.event.character.OfferAlertViperPilotEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaiderAreasEvent;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.Allegiance.CYLON;
import static xyz.zlatanov.frakkintoasters.state.board.Allegiance.HUMAN;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard.FIGHTING_BLIND;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.*;

/**
 * "Raider Bay" on a Rebel Basestar allied with the humans: Kara "Starbuck" Thrace (player 1) stands on it with a miracle
 * token.
 */
class RaiderBayEventProcessorTest extends EventTestHarness<RaiderBayEvent> {

    @BeforeEach
    void setUp() {
        ops.placeRebelBasestar(HUMAN);
        player(1).character(KARA_STARBUCK_THRACE);
        moveTo(RAIDER_BAY, KARA_STARBUCK_THRACE);
        ops.player(1).gainMiracleToken();
    }

    // Only the 2 raiders it places activate, not the one already there (rule 9.10.2).
    @Test
    void twoRaidersArePlacedAndOnlyTheyActivate() {
        ops.galactica().placeRaider(GALACTICA_SPACE_3);
        val before = raiderIds();

        execute(new RaiderBayEvent(1, null, GALACTICA_SPACE_3, RAIDER));

        val placed = raiderIds().stream().filter(id -> !before.contains(id)).sorted().toList();
        assertEquals(2, placed.size());
        assertFollowup(all(new ActivateRaiderAreasEvent(placed)));
        assertFalse(player(1).hasMiracleToken());
    }

    // 4 unmanned vipers, each activated once by the player.
    @Test
    void fourVipersArePlacedAndActivated() {
        val ids = plainVipersInReserves().subList(0, 4);

        execute(new RaiderBayEvent(1, null, GALACTICA_SPACE_3, VIPER));

        assertEquals(ids, galacticaBoard.shipsIn(GALACTICA_SPACE_3, Viper.class).stream().map(Ship::id).sorted().toList());
        assertFollowup(all(ids.stream().map(id -> new ViperActivationRoundEvent(1, id, 1, false))
                .toArray(ViperActivationRoundEvent[]::new)));
    }

    // Lee "Apollo" Adama's "Alert Viper Pilot" is offered on those vipers before they activate (rule 9.10.2).
    @Test
    void alertViperPilotIsOfferedOnThePlacedVipers() {
        player(2).character(LEE_APOLLO_ADAMA);
        moveTo(COMMAND, LEE_APOLLO_ADAMA);
        val ids = plainVipersInReserves().subList(0, 4);

        execute(new RaiderBayEvent(1, null, GALACTICA_SPACE_3, VIPER));

        assertFollowup(all(new OfferAlertViperPilotEvent(ids),
                new ViperActivationRoundEvent(1, ids.get(0), 1, false),
                new ViperActivationRoundEvent(1, ids.get(1), 1, false),
                new ViperActivationRoundEvent(1, ids.get(2), 1, false),
                new ViperActivationRoundEvent(1, ids.get(3), 1, false)));
    }

    // With fewer than 4 plain vipers left, the Mark VIIs and the assault raptors, which count as vipers (rule 11.3.2.2),
    // make up the rest, and with fewer still, what is left goes: here 2 vipers and the assault raptor.
    @Test
    void aShortSupplyPlacesWhatIsLeft() {
        val plain = plainVipersInReserves();
        for (int i = 0; i < plain.size() - 2; i++) {
            ops.galactica().launchHumanFighter(VIPER, GALACTICA_SPACE_1, null);
        }
        val expected = new ArrayList<>(plainVipersInReserves());
        galacticaBoard.reserves().stream().filter(AssaultRaptor.class::isInstance).map(Ship::id).forEach(expected::add);

        execute(new RaiderBayEvent(1, null, GALACTICA_SPACE_3, VIPER));

        assertShipCount(GALACTICA_SPACE_3, Viper.class, 2);
        assertShipCount(GALACTICA_SPACE_3, AssaultRaptor.class, 1);
        assertFollowup(all(expected.stream().map(id -> new ViperActivationRoundEvent(1, id, 1, false))
                .toArray(ViperActivationRoundEvent[]::new)));
    }

    // "Assault raptors are treated as vipers, not raptors, for all game effects." (rule 11.3.2.2)
    @Test
    void anAssaultRaptorIsPlacedWhenNoViperIsLeft() {
        galacticaBoard.reserves().stream().filter(Viper.class::isInstance).forEach(viper -> ops.ship(viper.id()).destroy());
        val id = galacticaBoard.reserves().stream().filter(AssaultRaptor.class::isInstance).map(Ship::id).findFirst().orElseThrow();

        execute(new RaiderBayEvent(1, null, GALACTICA_SPACE_3, VIPER));

        assertShipCount(GALACTICA_SPACE_3, AssaultRaptor.class, 1);
        assertFollowup(all(new ViperActivationRoundEvent(1, id, 1, false)));
    }

    // A Super Crisis Card pays as well as the token, which the player keeps then.
    @Test
    void aSuperCrisisCardPays() {
        superCrisisDeck.nextCard(FIGHTING_BLIND);
        ops.player(1).drawSuperCrisisCard();

        execute(new RaiderBayEvent(1, FIGHTING_BLIND, GALACTICA_SPACE_3, RAIDER));

        assertTrue(player(1).superCrisisCards().isEmpty());
        assertTrue(player(1).hasMiracleToken());
        assertFollowup(all(new ActivateRaiderAreasEvent(raiderIds().stream().sorted().toList())));
    }

    @Test
    void notWithoutAMiracleToken() {
        ops.player(1).loseMiracleTokens();

        assertInvalid(new RaiderBayEvent(1, null, GALACTICA_SPACE_3, RAIDER));
    }

    @Test
    void notWithASuperCrisisCardHeDoesntHold() {
        assertInvalid(new RaiderBayEvent(1, FIGHTING_BLIND, GALACTICA_SPACE_3, RAIDER));
    }

    // Once another "Cylon Civil War" turns the marker, a human there can't activate it (rule 9.10.1).
    @Test
    void notForTheOtherSide() {
        ops.placeRebelBasestar(CYLON);

        assertInvalid(new RaiderBayEvent(1, null, GALACTICA_SPACE_3, RAIDER));
    }

    @Test
    void notOnTheCylonFleetBoard() {
        assertInvalid(new RaiderBayEvent(1, null, CYLON_FLEET_SPACE_1, RAIDER));
    }

    @Test
    void notWithoutASpaceArea() {
        assertInvalid(new RaiderBayEvent(1, null, null, RAIDER));
    }

    @Test
    void onlyRaidersOrVipers() {
        assertInvalid(new RaiderBayEvent(1, null, GALACTICA_SPACE_3, HEAVY_RAIDER));
    }

    private List<Integer> raiderIds() {
        return galacticaBoard.shipsIn(GALACTICA_SPACE_3, Raider.class).stream().map(Ship::id).toList();
    }

    private List<Integer> plainVipersInReserves() {
        return galacticaBoard.reserves().stream()
                .filter(ship -> ship.getClass() == Viper.class)
                .map(Ship::id)
                .toList();
    }
}
