package xyz.zlatanov.frakkintoasters.event.crisis;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.ActivateUnmannedViperEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.HANGAR_DECK;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;

class OfferUnmannedViperActivationEventProcessorTest extends EventTestHarness<OfferUnmannedViperActivationEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(KARA_STARBUCK_THRACE);
        cag(KARA_STARBUCK_THRACE);
    }

    @Test
    void theCagMayActivateAViperOfTheReserves() {
        moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);

        execute(new OfferUnmannedViperActivationEvent(1));

        assertFollowup(one(new PlayerDecisionEvent<>(1, ActivateUnmannedViperEvent.class), new NoOpEvent(1)));
    }

    // "Review Camera Footage" damaged the vipers of the "Reserves" before it got there (F-78b08a).
    @Test
    void nothingWithoutAViperToActivate() {
        moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);
        galacticaBoard.reserves().stream()
                .filter(HumanFighter.class::isInstance)
                .map(Ship::id)
                .toList()
                .forEach(id -> galacticaBoard.removeFromReserves((int) id));

        execute(new OfferUnmannedViperActivationEvent(1));
    }

    // A pilot may activate an unmanned viper too: rule 11.1 only bars a ship another player pilots.
    @Test
    void aCagWhoIsPilotingMayActivateAnUnmannedViper() {
        viperAt(GALACTICA_SPACE_1).pilot(KARA_STARBUCK_THRACE);

        execute(new OfferUnmannedViperActivationEvent(1));

        assertFollowup(one(new PlayerDecisionEvent<>(1, ActivateUnmannedViperEvent.class), new NoOpEvent(1)));
    }
}
